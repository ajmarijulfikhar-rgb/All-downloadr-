package com.example.data

import com.example.core.Formatters
import com.example.core.PlatformDetector
import com.example.core.SlidingWindowRateLimiter
import com.example.core.SourcePlatform
import com.example.core.UrlSecurityValidator
import com.example.core.UrlValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface AnalyzeResult {
    data class Success(val media: AnalyzedMedia) : AnalyzeResult
    data class Error(val code: String, val message: String, val redactedHost: String) : AnalyzeResult
}

class MediaAnalyzer(
    val rateLimiter: SlidingWindowRateLimiter,
    private val errorLogDao: ErrorLogDao,
) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(UrlSecurityValidator.safeDns)
        .addNetworkInterceptor(UrlSecurityValidator.redirectSafetyInterceptor)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun analyze(rawUrl: String, timeoutSeconds: Int = 25): AnalyzeResult =
        withContext(Dispatchers.IO) {
            val validation = UrlSecurityValidator.validate(rawUrl)
            if (validation is UrlValidationResult.Invalid) {
                return@withContext AnalyzeResult.Error(
                    code = "INVALID_URL",
                    message = validation.reason,
                    redactedHost = "[blocked]"
                )
            }
            val valid = validation as UrlValidationResult.Valid
            val redacted = UrlSecurityValidator.redactForLogs(valid.normalizedUrl)

            if (!rateLimiter.tryAcquire()) {
                logError("RATE_LIMIT", "SECURITY", redacted, "Analyzer request exceeded per-minute limit.")
                return@withContext AnalyzeResult.Error(
                    code = "RATE_LIMIT",
                    message = "Rate limit reached. Please wait a few seconds before analyzing another link.",
                    redactedHost = redacted
                )
            }

            val platform = PlatformDetector.detect(valid.normalizedUrl)
            val client = if (timeoutSeconds != 25) {
                httpClient.newBuilder()
                    .connectTimeout(timeoutSeconds.toLong().coerceIn(5, 60), TimeUnit.SECONDS)
                    .readTimeout(timeoutSeconds.toLong().coerceIn(5, 60), TimeUnit.SECONDS)
                    .build()
            } else {
                httpClient
            }

            return@withContext when (platform) {
                SourcePlatform.YOUTUBE -> analyzeYouTubeOEmbed(valid.normalizedUrl, redacted, client)
                SourcePlatform.TWITTER -> analyzeTwitterOEmbed(valid.normalizedUrl, redacted, client)
                SourcePlatform.TIKTOK -> analyzeGenericOEmbed(
                    url = valid.normalizedUrl,
                    platform = SourcePlatform.TIKTOK,
                    oembedEndpoint = "https://www.tiktok.com/oembed?url=",
                    mediaKind = MediaKind.VIDEO,
                    ext = "mp4",
                    redacted = redacted,
                    client = client
                )
                SourcePlatform.DAILYMOTION -> analyzeGenericOEmbed(
                    url = valid.normalizedUrl,
                    platform = SourcePlatform.DAILYMOTION,
                    oembedEndpoint = "https://www.dailymotion.com/services/oembed?format=json&url=",
                    mediaKind = MediaKind.VIDEO,
                    ext = "mp4",
                    redacted = redacted,
                    client = client
                )
                SourcePlatform.SOUNDCLOUD -> analyzeGenericOEmbed(
                    url = valid.normalizedUrl,
                    platform = SourcePlatform.SOUNDCLOUD,
                    oembedEndpoint = "https://soundcloud.com/oembed?format=json&url=",
                    mediaKind = MediaKind.AUDIO,
                    ext = "mp3",
                    redacted = redacted,
                    client = client
                )
                SourcePlatform.BLUESKY -> analyzeGenericOEmbed(
                    url = valid.normalizedUrl,
                    platform = SourcePlatform.BLUESKY,
                    oembedEndpoint = "https://embed.bsky.app/oembed?url=",
                    mediaKind = MediaKind.VIDEO,
                    ext = "mp4",
                    redacted = redacted,
                    client = client
                )
                SourcePlatform.INSTAGRAM,
                SourcePlatform.FACEBOOK,
                SourcePlatform.PINTEREST,
                SourcePlatform.KWAI,
                SourcePlatform.THREADS,
                SourcePlatform.SNAPCHAT,
                SourcePlatform.OKRU,
                SourcePlatform.WHATSAPP_STATUS -> AnalyzeResult.Success(
                    AnalyzedMedia(
                        url = valid.normalizedUrl,
                        officialViewUrl = valid.normalizedUrl,
                        platform = platform,
                        title = "${platform.displayName} Media Post",
                        author = valid.host,
                        thumbnailUrl = null,
                        durationLabel = null,
                        mimeType = "text/html",
                        mediaKind = if (platform == SourcePlatform.PINTEREST) MediaKind.IMAGE else MediaKind.VIDEO,
                        fileSizeBytes = -1L,
                        supportsRange = false,
                        suggestedFileName = "external_link.txt",
                        isDirectDownloadAuthorized = false,
                        policyMessage = platform.policySummary,
                        qualityOptions = emptyList()
                    )
                )
                SourcePlatform.HLS_DASH -> AnalyzeResult.Success(
                    AnalyzedMedia(
                        url = valid.normalizedUrl,
                        officialViewUrl = valid.normalizedUrl,
                        platform = platform,
                        title = valid.normalizedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Adaptive Stream" },
                        author = valid.host,
                        thumbnailUrl = null,
                        durationLabel = null,
                        mimeType = if (valid.normalizedUrl.contains(".mpd")) "application/dash+xml" else "application/vnd.apple.mpegurl",
                        mediaKind = MediaKind.VIDEO,
                        fileSizeBytes = -1L,
                        supportsRange = false,
                        suggestedFileName = "stream_manifest.m3u8",
                        isDirectDownloadAuthorized = false,
                        policyMessage = platform.policySummary,
                        qualityOptions = emptyList()
                    )
                )
                else -> probeDirectMediaUrl(valid.normalizedUrl, platform, valid.host, redacted, client)
            }
        }

    private suspend fun analyzeYouTubeOEmbed(
        url: String,
        redacted: String,
        client: OkHttpClient
    ): AnalyzeResult {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val oembedUrl = "https://www.youtube.com/oembed?url=$encoded&format=json"
        val request = Request.Builder()
            .url(oembedUrl)
            .header("User-Agent", "AjmeriDownloader/10.0.0 (Android)")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val code = "YT_OEMBED_${response.code}"
                    logError(code, "PLATFORM_API", redacted, "YouTube oEmbed returned HTTP ${response.code}.")
                    AnalyzeResult.Success(
                        AnalyzedMedia(
                            url = url,
                            officialViewUrl = url,
                            platform = SourcePlatform.YOUTUBE,
                            title = "YouTube Video",
                            author = null,
                            thumbnailUrl = null,
                            durationLabel = null,
                            mimeType = "text/html",
                            mediaKind = MediaKind.VIDEO,
                            fileSizeBytes = -1L,
                            supportsRange = false,
                            suggestedFileName = "youtube_video.mp4",
                            isDirectDownloadAuthorized = false,
                            policyMessage = SourcePlatform.YOUTUBE.policySummary +
                                " (Public metadata lookup returned HTTP ${response.code}.)",
                            qualityOptions = emptyList()
                        )
                    )
                } else {
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val title = json.optString("title", "YouTube Video")
                    val author = json.optString("author_name", "YouTube Creator")
                    val thumb = json.optString("thumbnail_url").takeIf { it.startsWith("https://") }
                    AnalyzeResult.Success(
                        AnalyzedMedia(
                            url = url,
                            officialViewUrl = url,
                            platform = SourcePlatform.YOUTUBE,
                            title = title,
                            author = author,
                            thumbnailUrl = thumb,
                            durationLabel = null,
                            mimeType = "text/html",
                            mediaKind = MediaKind.VIDEO,
                            fileSizeBytes = -1L,
                            supportsRange = false,
                            suggestedFileName = UrlSecurityValidator.sanitizeFileName(title, "mp4"),
                            isDirectDownloadAuthorized = false,
                            policyMessage = SourcePlatform.YOUTUBE.policySummary,
                            qualityOptions = emptyList()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            logError("YT_NET", "NETWORK", redacted, "Unable to query YouTube oEmbed: ${e.javaClass.simpleName}")
            AnalyzeResult.Error(
                code = "NETWORK_ERROR",
                message = "Could not reach YouTube oEmbed API. Check your internet connection.",
                redactedHost = redacted
            )
        }
    }

    private suspend fun analyzeTwitterOEmbed(
        url: String,
        redacted: String,
        client: OkHttpClient
    ): AnalyzeResult {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val oembedUrl = "https://publish.twitter.com/oembed?url=$encoded&omit_script=true"
        val request = Request.Builder()
            .url(oembedUrl)
            .header("User-Agent", "AjmeriDownloader/10.0.0 (Android)")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val author = if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string().orEmpty())
                    json.optString("author_name", "X Creator")
                } else {
                    "X / Twitter"
                }
                AnalyzeResult.Success(
                    AnalyzedMedia(
                        url = url,
                        officialViewUrl = url,
                        platform = SourcePlatform.TWITTER,
                        title = "Post by $author",
                        author = author,
                        thumbnailUrl = null,
                        durationLabel = null,
                        mimeType = "text/html",
                        mediaKind = MediaKind.VIDEO,
                        fileSizeBytes = -1L,
                        supportsRange = false,
                        suggestedFileName = UrlSecurityValidator.sanitizeFileName("x_post_$author", "mp4"),
                        isDirectDownloadAuthorized = false,
                        policyMessage = SourcePlatform.TWITTER.policySummary,
                        qualityOptions = emptyList()
                    )
                )
            }
        } catch (e: Exception) {
            logError("X_NET", "NETWORK", redacted, "Unable to query Twitter oEmbed: ${e.javaClass.simpleName}")
            AnalyzeResult.Success(
                AnalyzedMedia(
                    url = url,
                    officialViewUrl = url,
                    platform = SourcePlatform.TWITTER,
                    title = "Twitter / X Post",
                    author = "x.com",
                    thumbnailUrl = null,
                    durationLabel = null,
                    mimeType = "text/html",
                    mediaKind = MediaKind.VIDEO,
                    fileSizeBytes = -1L,
                    supportsRange = false,
                    suggestedFileName = "x_post.mp4",
                    isDirectDownloadAuthorized = false,
                    policyMessage = SourcePlatform.TWITTER.policySummary,
                    qualityOptions = emptyList()
                )
            )
        }
    }

    private suspend fun analyzeGenericOEmbed(
        url: String,
        platform: SourcePlatform,
        oembedEndpoint: String,
        mediaKind: MediaKind,
        ext: String,
        redacted: String,
        client: OkHttpClient
    ): AnalyzeResult {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val request = Request.Builder()
            .url("$oembedEndpoint$encoded")
            .header("User-Agent", "AjmeriDownloader/10.0.0 (Android)")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string().orEmpty())
                    val title = json.optString("title", "${platform.displayName} Media")
                        .ifBlank { "${platform.displayName} Media" }
                    val author = json.optString("author_name", platform.displayName)
                        .ifBlank { platform.displayName }
                    val thumb = json.optString("thumbnail_url").takeIf { it.startsWith("https://") }
                    AnalyzeResult.Success(
                        AnalyzedMedia(
                            url = url,
                            officialViewUrl = url,
                            platform = platform,
                            title = title,
                            author = author,
                            thumbnailUrl = thumb,
                            durationLabel = null,
                            mimeType = "text/html",
                            mediaKind = mediaKind,
                            fileSizeBytes = -1L,
                            supportsRange = false,
                            suggestedFileName = UrlSecurityValidator.sanitizeFileName(title, ext),
                            isDirectDownloadAuthorized = false,
                            policyMessage = platform.policySummary,
                            qualityOptions = emptyList()
                        )
                    )
                } else {
                    AnalyzeResult.Success(
                        AnalyzedMedia(
                            url = url,
                            officialViewUrl = url,
                            platform = platform,
                            title = "${platform.displayName} Media Post",
                            author = platform.displayName,
                            thumbnailUrl = null,
                            durationLabel = null,
                            mimeType = "text/html",
                            mediaKind = mediaKind,
                            fileSizeBytes = -1L,
                            supportsRange = false,
                            suggestedFileName = "external_link.$ext",
                            isDirectDownloadAuthorized = false,
                            policyMessage = platform.policySummary,
                            qualityOptions = emptyList()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            logError("${platform.badge}_NET", "NETWORK", redacted, "Unable to query ${platform.displayName} oEmbed: ${e.javaClass.simpleName}")
            AnalyzeResult.Success(
                AnalyzedMedia(
                    url = url,
                    officialViewUrl = url,
                    platform = platform,
                    title = "${platform.displayName} Media Post",
                    author = platform.displayName,
                    thumbnailUrl = null,
                    durationLabel = null,
                    mimeType = "text/html",
                    mediaKind = mediaKind,
                    fileSizeBytes = -1L,
                    supportsRange = false,
                    suggestedFileName = "external_link.$ext",
                    isDirectDownloadAuthorized = false,
                    policyMessage = platform.policySummary,
                    qualityOptions = emptyList()
                )
            )
        }
    }

    private suspend fun probeDirectMediaUrl(
        url: String,
        platform: SourcePlatform,
        host: String,
        redacted: String,
        client: OkHttpClient
    ): AnalyzeResult {
        return try {
            val headReq = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "AjmeriDownloader/10.0.0 (Android)")
                .build()

            var contentType: String? = null
            var contentLength = -1L
            var acceptRanges = false
            var disposition: String? = null
            var statusCode = 0

            client.newCall(headReq).execute().use { resp ->
                statusCode = resp.code
                if (resp.isSuccessful) {
                    contentType = resp.header("Content-Type")
                    contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    acceptRanges = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                    disposition = resp.header("Content-Disposition")
                }
            }

            // Fallback to ranged GET (0-0) if HEAD is rejected (405/403/501) or missing Content-Type
            if (statusCode in listOf(403, 405, 501) || contentType == null) {
                val probeReq = Request.Builder()
                    .url(url)
                    .get()
                    .header("Range", "bytes=0-0")
                    .header("User-Agent", "AjmeriDownloader/10.0.0 (Android)")
                    .build()
                client.newCall(probeReq).execute().use { resp ->
                    statusCode = resp.code
                    if (resp.isSuccessful || resp.code == 206) {
                        contentType = resp.header("Content-Type")
                        disposition = resp.header("Content-Disposition")
                        acceptRanges = resp.code == 206 ||
                            resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                        val contentRange = resp.header("Content-Range")
                        contentLength = contentRange
                            ?.substringAfterLast('/')
                            ?.toLongOrNull()
                            ?: resp.header("Content-Length")?.toLongOrNull()
                            ?: -1L
                    }
                }
            }

            if (statusCode >= 400) {
                val code = "HTTP_$statusCode"
                logError(code, "NETWORK", redacted, "Server returned HTTP $statusCode during analysis.")
                return AnalyzeResult.Error(
                    code = code,
                    message = "Source server returned HTTP $statusCode. Verify the link is public and authorized.",
                    redactedHost = redacted
                )
            }

            val cleanMime = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
                ?: "application/octet-stream"
            val ext = Formatters.guessExtension(cleanMime, url)
            val isHtml = cleanMime.contains("text/html") || cleanMime.contains("application/xhtml")
            val isPlaylist = cleanMime.contains("mpegurl") || cleanMime.contains("dash+xml")
            val mediaKind = when (Formatters.guessMediaType(cleanMime, ext)) {
                "AUDIO" -> MediaKind.AUDIO
                "IMAGE" -> MediaKind.IMAGE
                else -> MediaKind.VIDEO
            }
            val fileNameFromDisposition = disposition
                ?.let { Regex("""filename\*?=(?:UTF-8'')?"?([^";]+)"?""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1) }
            val rawName = fileNameFromDisposition
                ?: url.substringBefore('?').substringBefore('#').substringAfterLast('/').ifBlank { "ajmeri_media" }
            val safeFileName = UrlSecurityValidator.sanitizeFileName(rawName, ext)
            val title = safeFileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').ifBlank { "Authorized Media" }

            val authorized = !isHtml && !isPlaylist
            val policyMsg = when {
                isHtml -> "This URL returned a web page (text/html), not a direct media file. Provide a direct authorized media link or open in browser."
                isPlaylist -> SourcePlatform.HLS_DASH.policySummary
                else -> "Direct ${mediaKind.label.lowercase(Locale.ROOT)} file verified ($cleanMime). Ready for authorized download${if (acceptRanges) " with pause/resume support." else "."}"
            }

            val options = if (authorized) {
                listOf(
                    MediaQualityOption(
                        id = "original",
                        label = "Original ($ext · ${if (contentLength > 0) Formatters.formatBytes(contentLength) else "Unknown size"})",
                        mimeType = cleanMime,
                        estimatedBytes = contentLength,
                        downloadUrl = url
                    )
                )
            } else emptyList()

            AnalyzeResult.Success(
                AnalyzedMedia(
                    url = url,
                    officialViewUrl = url,
                    platform = when {
                        isPlaylist -> SourcePlatform.HLS_DASH
                        authorized && mediaKind == MediaKind.VIDEO -> SourcePlatform.DIRECT_VIDEO
                        authorized && mediaKind == MediaKind.AUDIO -> SourcePlatform.DIRECT_AUDIO
                        authorized && mediaKind == MediaKind.IMAGE -> SourcePlatform.DIRECT_IMAGE
                        else -> platform
                    },
                    title = title,
                    author = host,
                    thumbnailUrl = if (mediaKind == MediaKind.IMAGE && authorized) url else null,
                    durationLabel = null,
                    mimeType = cleanMime,
                    mediaKind = mediaKind,
                    fileSizeBytes = contentLength,
                    supportsRange = acceptRanges,
                    suggestedFileName = safeFileName,
                    isDirectDownloadAuthorized = authorized,
                    policyMessage = policyMsg,
                    qualityOptions = options
                )
            )
        } catch (e: Exception) {
            logError("ANALYZE_IO", "NETWORK", redacted, "Analysis failed: ${e.javaClass.simpleName}")
            AnalyzeResult.Error(
                code = "NETWORK_ERROR",
                message = "Could not inspect this URL: ${e.localizedMessage ?: "Network error"}",
                redactedHost = redacted
            )
        }
    }

    private suspend fun logError(code: String, category: String, redactedHost: String, summary: String) {
        runCatching {
            errorLogDao.insert(
                ErrorLogEntity(
                    errorCode = code,
                    category = category,
                    redactedHost = redactedHost,
                    summary = summary
                )
            )
        }
    }
}
