package com.example.data

import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.core.Formatters
import com.example.core.SlidingWindowRateLimiter
import com.example.core.UrlSecurityValidator
import com.example.core.UrlValidationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface EnqueueResult {
    data class Added(val id: Long, val fileName: String) : EnqueueResult
    data class AlreadyQueued(val url: String) : EnqueueResult
    data class Rejected(val reason: String) : EnqueueResult
}

class DownloadEngine(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val errorLogDao: ErrorLogDao,
    private val rateLimiter: SlidingWindowRateLimiter,
    private val healthMonitor: HealthMonitor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val pauseFlags = ConcurrentHashMap<Long, Boolean>()
    private val cancelFlags = ConcurrentHashMap<Long, Boolean>()
    private val schedulerMutex = Mutex()

    private val _isQueueRunning = MutableStateFlow(false)
    val isQueueRunning: StateFlow<Boolean> = _isQueueRunning.asStateFlow()

    @Volatile
    private var currentPrefs: AppPreferences = AppPreferences()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(UrlSecurityValidator.safeDns)
        .addNetworkInterceptor(UrlSecurityValidator.redirectSafetyInterceptor)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun updatePreferences(prefs: AppPreferences) {
        currentPrefs = prefs
        rateLimiter.maxRequestsPerMinute = prefs.rateLimitPerMinute
    }

    private fun downloadsDir(): File {
        val dir = File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun enqueueAnalyzed(media: AnalyzedMedia, qualityLabel: String = "Original", startImmediately: Boolean = false): EnqueueResult {
        if (!media.isDirectDownloadAuthorized) {
            return EnqueueResult.Rejected(media.policyMessage)
        }
        if (downloadDao.countPendingForUrl(media.url) > 0) {
            return EnqueueResult.AlreadyQueued(media.url)
        }
        val nextOrder = downloadDao.getMaxQueueOrder() + 1
        val entity = DownloadItemEntity(
            url = media.url,
            title = media.title,
            fileName = media.suggestedFileName,
            mimeType = media.mimeType,
            mediaType = media.mediaKind.name,
            sourcePlatform = media.platform.displayName,
            qualityLabel = qualityLabel,
            thumbnailUrl = media.thumbnailUrl,
            status = DownloadStatus.QUEUED.name,
            queueOrder = nextOrder,
            totalBytes = media.fileSizeBytes,
            supportsRange = media.supportsRange,
        )
        val id = downloadDao.insert(entity)
        if (startImmediately) {
            startItemNow(id)
        } else if (currentPrefs.autoStartQueue) {
            startQueueProcessing()
        }
        return EnqueueResult.Added(id, entity.fileName)
    }

    suspend fun enqueueRawUrl(rawUrl: String): EnqueueResult {
        val check = UrlSecurityValidator.validate(rawUrl)
        if (check is UrlValidationResult.Invalid) {
            return EnqueueResult.Rejected(check.reason)
        }
        val valid = check as UrlValidationResult.Valid
        val platform = com.example.core.PlatformDetector.detect(valid.normalizedUrl)
        if (!platform.supportsDirectDownloadByDefault) {
            return EnqueueResult.Rejected("${platform.displayName}: ${platform.policySummary}")
        }
        if (downloadDao.countPendingForUrl(valid.normalizedUrl) > 0) {
            return EnqueueResult.AlreadyQueued(valid.normalizedUrl)
        }
        val ext = Formatters.guessExtension(null, valid.normalizedUrl)
        val mediaType = Formatters.guessMediaType(null, ext)
        val rawName = valid.normalizedUrl.substringBefore('?').substringBefore('#').substringAfterLast('/').ifBlank { "media_item" }
        val safeName = UrlSecurityValidator.sanitizeFileName(rawName, ext)
        val title = safeName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').ifBlank { "Queued Media" }
        val nextOrder = downloadDao.getMaxQueueOrder() + 1
        val entity = DownloadItemEntity(
            url = valid.normalizedUrl,
            title = title,
            fileName = safeName,
            mimeType = guessMimeFromExt(ext),
            mediaType = mediaType,
            sourcePlatform = platform.displayName,
            qualityLabel = "Original",
            thumbnailUrl = if (mediaType == "IMAGE") valid.normalizedUrl else null,
            status = DownloadStatus.QUEUED.name,
            queueOrder = nextOrder,
        )
        val id = downloadDao.insert(entity)
        return EnqueueResult.Added(id, safeName)
    }

    fun startQueueProcessing() {
        _isQueueRunning.value = true
        scope.launch { pumpQueue() }
    }

    fun pauseQueueProcessing() {
        _isQueueRunning.value = false
        activeJobs.keys.toList().forEach { id ->
            pauseItem(id, keepQueueRunning = false)
        }
    }

    fun startItemNow(id: Long) {
        pauseFlags.remove(id)
        cancelFlags.remove(id)
        scope.launch {
            if (activeJobs.containsKey(id)) return@launch
            val item = downloadDao.getById(id) ?: return@launch
            launchDownloadJob(item)
        }
    }

    fun pauseItem(id: Long, keepQueueRunning: Boolean = true) {
        pauseFlags[id] = true
        activeJobs[id]?.cancel()
        scope.launch {
            downloadDao.updateStatus(id, DownloadStatus.PAUSED.name, null)
            if (!keepQueueRunning && activeJobs.isEmpty()) {
                DownloadForegroundService.stop(context)
            }
        }
    }

    fun resumeItem(id: Long) {
        pauseFlags.remove(id)
        cancelFlags.remove(id)
        scope.launch {
            val item = downloadDao.getById(id) ?: return@launch
            if (currentPrefs.sequentialQueueMode && activeJobs.isNotEmpty()) {
                val nextOrder = downloadDao.getMaxQueueOrder() + 1
                downloadDao.update(
                    item.copy(
                        status = DownloadStatus.QUEUED.name,
                        queueOrder = nextOrder,
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                startQueueProcessing()
            } else {
                launchDownloadJob(item)
            }
        }
    }

    fun retryItem(id: Long) {
        resumeItem(id)
    }

    fun cancelItem(id: Long) {
        cancelFlags[id] = true
        activeJobs[id]?.cancel()
        scope.launch {
            val item = downloadDao.getById(id)
            if (item != null) {
                File(downloadsDir(), "${item.fileName}.part").delete()
            }
            downloadDao.updateStatus(id, DownloadStatus.CANCELLED.name, "Cancelled by user.")
            if (activeJobs.isEmpty()) {
                DownloadForegroundService.stop(context)
            }
            if (_isQueueRunning.value) pumpQueue()
        }
    }

    suspend fun deleteItem(id: Long, deleteLocalFile: Boolean = true) {
        cancelFlags[id] = true
        activeJobs[id]?.cancel()
        val item = downloadDao.getById(id)
        if (deleteLocalFile && item != null) {
            item.localPath?.let { path -> runCatching { File(path).delete() } }
            runCatching { File(downloadsDir(), "${item.fileName}.part").delete() }
        }
        downloadDao.deleteById(id)
    }

    suspend fun moveToTrash(id: Long) {
        pauseItem(id)
        downloadDao.setTrashed(id, true)
    }

    suspend fun restoreFromTrash(id: Long) {
        downloadDao.setTrashed(id, false)
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val dir = downloadsDir()
        var count = 0
        // Mark & remove trashed records cleanly
        downloadDao.emptyTrash()
        dir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach {
            if (it.delete()) count++
        }
        count
    }

    suspend fun setVaultLocked(id: Long, locked: Boolean) {
        downloadDao.setVaultLocked(id, locked)
    }

    suspend fun saveItemToGallery(item: DownloadItemEntity): String? = withContext(Dispatchers.IO) {
        val file = item.localPath?.let { File(it) }?.takeIf { it.exists() } ?: return@withContext null
        val uriStr = MediaStoreGallerySaver.saveToDeviceGallery(
            context = context,
            sourceFile = file,
            fileName = item.fileName,
            mimeType = item.mimeType,
            mediaKind = item.mediaKindEnum
        )
        if (uriStr != null) {
            downloadDao.update(item.copy(galleryUri = uriStr, updatedAt = System.currentTimeMillis()))
        }
        uriStr
    }

    suspend fun cleanAppCacheAndTemp(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        fun deleteRecursive(f: File) {
            if (f.isDirectory) {
                f.listFiles()?.forEach { deleteRecursive(it) }
            } else {
                val len = f.length()
                if (f.delete()) freed += len
            }
        }
        context.cacheDir?.listFiles()?.forEach { deleteRecursive(it) }
        downloadsDir().listFiles()?.filter { it.name.endsWith(".part") }?.forEach {
            val len = it.length()
            if (it.delete()) freed += len
        }
        freed
    }

    suspend fun moveQueueItem(id: Long, moveUp: Boolean, orderedQueue: List<DownloadItemEntity>) {
        val index = orderedQueue.indexOfFirst { it.id == id }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in orderedQueue.indices) return
        downloadDao.swapQueueOrder(orderedQueue[index].id, orderedQueue[targetIndex].id)
    }

    suspend fun clearQueued() = downloadDao.clearQueued()

    suspend fun clearHistory() = downloadDao.clearHistory()

    private suspend fun pumpQueue() {
        schedulerMutex.withLock {
            if (!_isQueueRunning.value) return
            val maxParallel = if (currentPrefs.sequentialQueueMode) 1 else currentPrefs.maxConcurrentDownloads.coerceIn(1, 3)
            while (activeJobs.size < maxParallel) {
                val next = downloadDao.getNextQueued() ?: break
                if (activeJobs.containsKey(next.id)) break
                launchDownloadJob(next)
            }
            if (activeJobs.isEmpty()) {
                _isQueueRunning.value = false
                DownloadForegroundService.stop(context)
            }
        }
    }

    private fun launchDownloadJob(initial: DownloadItemEntity) {
        val id = initial.id
        pauseFlags.remove(id)
        cancelFlags.remove(id)
        val job = scope.launch {
            executeDownload(id)
        }
        activeJobs[id] = job
        job.invokeOnCompletion {
            activeJobs.remove(id)
            scope.launch {
                if (activeJobs.isEmpty()) {
                    DownloadForegroundService.stop(context)
                }
                if (_isQueueRunning.value) {
                    pumpQueue()
                }
            }
        }
    }

    private suspend fun executeDownload(id: Long) = withContext(Dispatchers.IO) {
        val item = downloadDao.getById(id) ?: return@withContext
        val redacted = UrlSecurityValidator.redactForLogs(item.url)

        val validation = UrlSecurityValidator.validate(item.url)
        if (validation is UrlValidationResult.Invalid) {
            failItem(id, item.title, "SSRF_BLOCKED", redacted, validation.reason)
            return@withContext
        }

        val (isOnline, _) = healthMonitor.getNetworkStatus()
        if (!isOnline) {
            failItem(id, item.title, "OFFLINE", redacted, "No internet connection. Retry when online.")
            return@withContext
        }

        if (!rateLimiter.tryAcquire()) {
            failItem(id, item.title, "RATE_LIMIT", redacted, "Rate limit reached. Pause briefly and retry.")
            return@withContext
        }

        // Preflight low storage check (at least 16 MB safety margin + known remaining bytes)
        val targetDir = downloadsDir()
        val freeBytes = runCatching { StatFs(targetDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
        val partFile = File(targetDir, "${item.fileName}.part")
        val finalFile = File(targetDir, item.fileName)
        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val expectedRemaining = if (item.totalBytes > existingBytes) item.totalBytes - existingBytes else 16L * 1024L * 1024L
        if (freeBytes < expectedRemaining + 8L * 1024L * 1024L) {
            failItem(
                id,
                item.title,
                "LOW_STORAGE",
                redacted,
                "Insufficient storage (${Formatters.formatBytes(freeBytes)} free)."
            )
            return@withContext
        }

        downloadDao.updateStatus(id, DownloadStatus.ACTIVE.name, null)
        DownloadForegroundService.update(context, item.title, item.progressPercent)

        val requestBuilder = Request.Builder()
            .url(item.url)
            .header("User-Agent", "AjmeriDownloader/10.0.0 (Android)")
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        try {
            val maxBytes = currentPrefs.maxFileSizeMb.toLong() * 1024L * 1024L
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 416) {
                    // Range already satisfied — finalize existing file if non-empty
                    if (existingBytes > 0L) {
                        partFile.renameTo(finalFile)
                        completeItem(item, finalFile, existingBytes, existingBytes)
                        return@withContext
                    }
                }
                if (!response.isSuccessful && response.code != 206) {
                    failItem(
                        id,
                        item.title,
                        "HTTP_${response.code}",
                        redacted,
                        "Server responded with HTTP ${response.code}."
                    )
                    return@withContext
                }

                val isResumed = response.code == 206 && existingBytes > 0L
                val acceptRanges = response.code == 206 ||
                    response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                val body = response.body ?: throw IOException("Empty response body.")
                val contentLength = body.contentLength()
                val totalBytes = when {
                    isResumed && contentLength > 0L -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> item.totalBytes
                }

                val actualMime = response.header("Content-Type")?.substringBefore(';')?.trim()
                    ?.takeIf { it.isNotBlank() && !it.contains("octet-stream") }
                    ?: item.mimeType
                if (actualMime.contains("text/html", ignoreCase = true)) {
                    failItem(
                        id,
                        item.title,
                        "NOT_MEDIA",
                        redacted,
                        "Server returned an HTML page instead of a media file."
                    )
                    return@withContext
                }

                if (totalBytes > maxBytes) {
                    failItem(
                        id,
                        item.title,
                        "MAX_SIZE",
                        redacted,
                        "File exceeds configured admin limit (${currentPrefs.maxFileSizeMb} MB)."
                    )
                    return@withContext
                }

                var downloaded = if (isResumed) existingBytes else 0L
                val buffer = ByteArray(16 * 1024)
                var lastUiUpdateMs = System.currentTimeMillis()
                var bytesSinceUpdate = 0L

                val outStream = if (isResumed) {
                    FileOutputStream(partFile, true)
                } else {
                    if (partFile.exists()) partFile.delete()
                    FileOutputStream(partFile, false)
                }

                outStream.use { fos ->
                    body.byteStream().use { input ->
                        while (true) {
                            if (cancelFlags[id] == true || pauseFlags[id] == true) {
                                fos.flush()
                                throw CancellationException("Paused or cancelled")
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            downloaded += read
                            bytesSinceUpdate += read

                            if (downloaded > maxBytes) {
                                throw IOException("Exceeded max file size limit (${currentPrefs.maxFileSizeMb} MB).")
                            }

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastUiUpdateMs
                            if (elapsed >= 200L) {
                                val speed = ((bytesSinceUpdate * 1000L) / elapsed.coerceAtLeast(1L))
                                downloadDao.updateProgress(id, downloaded, totalBytes, speed, acceptRanges, now)
                                val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt() else 0
                                DownloadForegroundService.update(context, "${item.title} · $pct%", pct)
                                lastUiUpdateMs = now
                                bytesSinceUpdate = 0L
                            }
                        }
                        fos.flush()
                    }
                }

                // Atomic move into final path
                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                completeItem(item.copy(mimeType = actualMime, supportsRange = acceptRanges), finalFile, downloaded, totalBytes.coerceAtLeast(downloaded))
            }
        } catch (e: CancellationException) {
            if (cancelFlags[id] == true) {
                partFile.delete()
                downloadDao.updateStatus(id, DownloadStatus.CANCELLED.name, "Cancelled by user.")
            } else {
                downloadDao.updateStatus(id, DownloadStatus.PAUSED.name, null)
            }
            throw e
        } catch (e: Exception) {
            failItem(
                id,
                item.title,
                "IO_ERROR",
                redacted,
                e.localizedMessage ?: "Network interruption during download."
            )
        }
    }

    private suspend fun completeItem(
        item: DownloadItemEntity,
        finalFile: File,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        val galleryUriString = MediaStoreGallerySaver.saveToDeviceGallery(
            context = context,
            sourceFile = finalFile,
            fileName = item.fileName,
            mimeType = item.mimeType,
            mediaKind = item.mediaKindEnum
        )
        val safUriString = exportToSafIfConfigured(finalFile, item.fileName, item.mimeType)
        downloadDao.update(
            item.copy(
                status = DownloadStatus.COMPLETED.name,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                localPath = finalFile.absolutePath,
                safUri = safUriString,
                galleryUri = galleryUriString,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        )
        val locationNote = when {
            galleryUriString != null && safUriString != null -> "saved to Gallery & folder"
            galleryUriString != null -> "saved to mobile Gallery"
            safUriString != null -> "saved to selected folder"
            else -> "saved to App Vault"
        }
        DownloadNotifications.postCompletionNotification(
            context = context,
            id = item.id,
            title = item.title,
            success = true,
            detail = "${Formatters.formatBytes(downloadedBytes)} $locationNote"
        )
    }

    private fun exportToSafIfConfigured(source: File, fileName: String, mimeType: String): String? {
        val treeStr = currentPrefs.safTreeUri ?: return null
        return runCatching {
            val treeUri = Uri.parse(treeStr)
            val treeDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return null
            val safeMime = mimeType.ifBlank { "application/octet-stream" }
            val existing = treeDoc.findFile(fileName)
            existing?.delete()
            val targetDoc = treeDoc.createFile(safeMime, fileName) ?: return null
            context.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            }
            targetDoc.uri.toString()
        }.getOrNull()
    }

    suspend fun exportExistingToSaf(item: DownloadItemEntity, treeUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            val path = item.localPath ?: return@withContext false
            val source = File(path)
            if (!source.exists()) return@withContext false
            val result = runCatching {
                val treeDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext false
                val targetDoc = treeDoc.createFile(item.mimeType.ifBlank { "application/octet-stream" }, item.fileName)
                    ?: return@withContext false
                context.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                }
                downloadDao.update(item.copy(safUri = targetDoc.uri.toString(), updatedAt = System.currentTimeMillis()))
                true
            }.getOrDefault(false)
            result
        }

    fun getContentUriForItem(item: DownloadItemEntity): Uri? {
        item.galleryUri?.let { return Uri.parse(it) }
        item.safUri?.let { return Uri.parse(it) }
        val path = item.localPath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    private suspend fun failItem(id: Long, title: String, code: String, redactedHost: String, message: String) {
        downloadDao.updateStatus(id, DownloadStatus.FAILED.name, message)
        runCatching {
            errorLogDao.insert(
                ErrorLogEntity(
                    errorCode = code,
                    category = "DOWNLOAD",
                    redactedHost = redactedHost,
                    summary = message.take(200)
                )
            )
        }
        DownloadNotifications.postCompletionNotification(context, id, title, false, message)
    }

    private fun guessMimeFromExt(ext: String): String = when (ext.lowercase()) {
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "wav" -> "audio/wav"
        "ogg" -> "audio/ogg"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "application/octet-stream"
    }

    // Touch RandomAccessFile import cleanly removed if unused — helper for tests
    fun getLocalFile(item: DownloadItemEntity): File? =
        item.localPath?.let { File(it) }?.takeIf { it.exists() }
}
