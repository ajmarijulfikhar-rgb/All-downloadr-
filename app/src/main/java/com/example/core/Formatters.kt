package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        return if (index == 0) {
            "${value.toLong()} B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[index])
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "—"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return "00:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatEta(remainingBytes: Long, speedBytesPerSec: Long): String {
        if (remainingBytes <= 0L || speedBytesPerSec <= 0L) return "—"
        val seconds = remainingBytes / speedBytesPerSec
        return when {
            seconds < 60L -> "${seconds}s"
            seconds < 3600L -> "${seconds / 60L}m ${seconds % 60L}s"
            else -> "${seconds / 3600L}h ${(seconds % 3600L) / 60L}m"
        }
    }

    fun formatTimestamp(timestampMs: Long): String {
        val sdf = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US)
        return sdf.format(Date(timestampMs))
    }

    fun guessExtension(mimeType: String?, url: String): String {
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        val fromMime = when (cleanMime) {
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            "video/x-matroska" -> "mkv"
            "audio/mpeg" -> "mp3"
            "audio/mp4", "audio/x-m4a", "audio/aac" -> "m4a"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/ogg" -> "ogg"
            "audio/flac" -> "flac"
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/avif" -> "avif"
            else -> null
        }
        if (fromMime != null) return fromMime
        val urlPath = url.substringBefore('?').substringBefore('#')
        val ext = urlPath.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) ext else "bin"
    }

    fun guessMediaType(mimeType: String?, extension: String): String {
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return when {
            mime.startsWith("video/") -> "VIDEO"
            mime.startsWith("audio/") -> "AUDIO"
            mime.startsWith("image/") -> "IMAGE"
            extension in setOf("mp4", "webm", "mov", "mkv", "m4v", "3gp") -> "VIDEO"
            extension in setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus") -> "AUDIO"
            extension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif") -> "IMAGE"
            else -> "VIDEO"
        }
    }
}
