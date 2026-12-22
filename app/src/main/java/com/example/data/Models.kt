package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.SourcePlatform
import com.example.ui.theme.AppThemeMode

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    ACTIVE("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class MediaKind(val label: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGE("Image")
}

@Entity(tableName = "downloads")
data class DownloadItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val title: String,
    val fileName: String,
    val mimeType: String,
    val mediaType: String, // VIDEO | AUDIO | IMAGE
    val sourcePlatform: String,
    val qualityLabel: String = "Original",
    val thumbnailUrl: String? = null,
    val status: String = DownloadStatus.QUEUED.name,
    val queueOrder: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val supportsRange: Boolean = false,
    val localPath: String? = null,
    val safUri: String? = null,
    val galleryUri: String? = null,
    val errorMessage: String? = null,
    val isTrashed: Boolean = false,
    val isVaultLocked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val statusEnum: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED)

    val mediaKindEnum: MediaKind
        get() = runCatching { MediaKind.valueOf(mediaType) }.getOrDefault(MediaKind.VIDEO)

    val progressFraction: Float
        get() = when {
            statusEnum == DownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

@Entity(tableName = "error_logs")
data class ErrorLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val errorCode: String,
    val category: String,
    val redactedHost: String,
    val summary: String,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String, // "user" or "model"
    val text: String,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

data class MediaQualityOption(
    val id: String,
    val label: String,
    val mimeType: String,
    val estimatedBytes: Long,
    val downloadUrl: String,
)

data class AnalyzedMedia(
    val url: String,
    val officialViewUrl: String,
    val platform: SourcePlatform,
    val title: String,
    val author: String? = null,
    val thumbnailUrl: String? = null,
    val durationLabel: String? = null,
    val mimeType: String,
    val mediaKind: MediaKind,
    val fileSizeBytes: Long,
    val supportsRange: Boolean,
    val suggestedFileName: String,
    val isDirectDownloadAuthorized: Boolean,
    val policyMessage: String,
    val qualityOptions: List<MediaQualityOption> = emptyList(),
)

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val languageCode: String = "en",
    val defaultQuality: String = "Best Available",
    val safTreeUri: String? = null,
    val safFolderLabel: String = "App Vault (Private Downloads)",
    val clipboardDetectionEnabled: Boolean = true,
    val sequentialQueueMode: Boolean = true,
    val autoStartQueue: Boolean = true,
    val maxConcurrentDownloads: Int = 1,
    val rateLimitPerMinute: Int = 30,
    val timeoutSeconds: Int = 25,
    val maxFileSizeMb: Int = 512,
    val authorizedBackendUrl: String = "",
    val vaultPin: String = "",
)

data class ServiceHealthReport(
    val checkedAtMs: Long = System.currentTimeMillis(),
    val isOnline: Boolean = false,
    val networkTransport: String = "Unknown",
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val dnsCheckPassed: Boolean = false,
    val dnsLatencyMs: Long = -1L,
    val tlsReady: Boolean = true,
    val ssrfGuardActive: Boolean = true,
    val rateLimitRemaining: Int = 30,
    val rateLimitMax: Int = 30,
    val activeConnections: Int = 0,
    val summary: String = "Tap Run Health Check to probe DNS, TLS, and network reachability."
)

data class SampleAuthorizedLink(
    val label: String,
    val mediaType: String,
    val url: String,
    val sourceNote: String,
)

object AuthorizedSamples {
    val links = listOf(
        SampleAuthorizedLink(
            label = "Sample MP4",
            mediaType = "VIDEO",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            sourceNote = "Public Google Cloud sample video"
        ),
        SampleAuthorizedLink(
            label = "Sample Audio",
            mediaType = "AUDIO",
            url = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            sourceNote = "Public SoundHelix MP3 sample"
        ),
        SampleAuthorizedLink(
            label = "Sample Image",
            mediaType = "IMAGE",
            url = "https://upload.wikimedia.org/wikipedia/commons/thumb/3/3f/Fronalpstock_big.jpg/800px-Fronalpstock_big.jpg",
            sourceNote = "Wikimedia Commons CC-BY image"
        ),
        SampleAuthorizedLink(
            label = "YouTube oEmbed",
            mediaType = "YOUTUBE",
            url = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
            sourceNote = "Official oEmbed metadata check (Big Buck Bunny)"
        ),
    )
}
