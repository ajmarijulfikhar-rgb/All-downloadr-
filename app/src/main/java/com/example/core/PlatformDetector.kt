package com.example.core

import java.net.URI
import java.util.Locale

enum class SourcePlatform(
    val displayName: String,
    val badge: String,
    val supportsDirectDownloadByDefault: Boolean,
    val policySummary: String,
    val officialUrl: String = ""
) {
    DIRECT_VIDEO(
        displayName = "Direct Video",
        badge = "MP4/WEBM",
        supportsDirectDownloadByDefault = true,
        policySummary = "Direct downloadable video stream. Authorized download supported and saved to Gallery."
    ),
    DIRECT_AUDIO(
        displayName = "Direct Audio",
        badge = "MP3/M4A",
        supportsDirectDownloadByDefault = true,
        policySummary = "Direct downloadable audio file. Authorized download supported and saved to Music."
    ),
    DIRECT_IMAGE(
        displayName = "Direct Image",
        badge = "IMG",
        supportsDirectDownloadByDefault = true,
        policySummary = "Direct downloadable image file. Authorized download supported and saved to Gallery."
    ),
    YOUTUBE(
        displayName = "YouTube",
        badge = "YT",
        supportsDirectDownloadByDefault = false,
        policySummary = "Metadata via official YouTube oEmbed API. Direct downloading is not authorized through YouTube's public API; open in YouTube or use an authorized direct media URL.",
        officialUrl = "https://www.youtube.com"
    ),
    WHATSAPP_STATUS(
        displayName = "WhatsApp Status",
        badge = "WA",
        supportsDirectDownloadByDefault = false,
        policySummary = "Save photos and videos from your device using the WhatsApp Status Saver in Settings (uses Android's safe folder picker — no broad permissions).",
        officialUrl = "https://web.whatsapp.com"
    ),
    INSTAGRAM(
        displayName = "Instagram",
        badge = "IG",
        supportsDirectDownloadByDefault = false,
        policySummary = "Direct downloads from Instagram require content-owner authorization or official Graph API access. Private accounts and logins are never accessed.",
        officialUrl = "https://www.instagram.com"
    ),
    PINTEREST(
        displayName = "Pinterest",
        badge = "PIN",
        supportsDirectDownloadByDefault = false,
        policySummary = "Open the public Pin in Pinterest or paste a direct authorized image/video URL (JPG/PNG/MP4) to save it to your Gallery.",
        officialUrl = "https://www.pinterest.com"
    ),
    TIKTOK(
        displayName = "TikTok",
        badge = "TT",
        supportsDirectDownloadByDefault = false,
        policySummary = "Metadata via official TikTok oEmbed API where available. Direct downloads require owner-authorized direct media URLs; no watermark/DRM bypass.",
        officialUrl = "https://www.tiktok.com"
    ),
    FACEBOOK(
        displayName = "Facebook",
        badge = "FB",
        supportsDirectDownloadByDefault = false,
        policySummary = "Direct downloads from Facebook require authorized Graph API endpoints or direct owner-provided URLs. No login scraping is performed.",
        officialUrl = "https://www.facebook.com"
    ),
    TWITTER(
        displayName = "Twitter/X",
        badge = "X",
        supportsDirectDownloadByDefault = false,
        policySummary = "Post metadata via official publish.twitter.com oEmbed API. Direct downloading requires authorized media URLs or official X API access.",
        officialUrl = "https://x.com"
    ),
    KWAI(
        displayName = "Kwai",
        badge = "KW",
        supportsDirectDownloadByDefault = false,
        policySummary = "Direct downloading from Kwai requires owner-authorized media URLs. Open the link in Kwai or paste a direct MP4 URL.",
        officialUrl = "https://www.kwai.com"
    ),
    THREADS(
        displayName = "Threads",
        badge = "TH",
        supportsDirectDownloadByDefault = false,
        policySummary = "Direct downloads from Threads require authorized media links or official API access. Private posts and logins are never accessed.",
        officialUrl = "https://www.threads.net"
    ),
    SNAPCHAT(
        displayName = "SnapChat",
        badge = "SC",
        supportsDirectDownloadByDefault = false,
        policySummary = "Direct downloads from Snapchat require content-owner permission. Public links open directly in Snapchat.",
        officialUrl = "https://www.snapchat.com"
    ),
    DAILYMOTION(
        displayName = "DailyMotion",
        badge = "DM",
        supportsDirectDownloadByDefault = false,
        policySummary = "Metadata via official Dailymotion oEmbed API. Direct downloads require an authorized MP4 URL from the publisher.",
        officialUrl = "https://www.dailymotion.com"
    ),
    SOUNDCLOUD(
        displayName = "SoundCloud",
        badge = "SC+",
        supportsDirectDownloadByDefault = false,
        policySummary = "Track metadata via official SoundCloud oEmbed API. Direct MP3 downloads require creator-enabled download links.",
        officialUrl = "https://soundcloud.com"
    ),
    BLUESKY(
        displayName = "BlueSky",
        badge = "BSKY",
        supportsDirectDownloadByDefault = false,
        policySummary = "Post metadata via official Bluesky oEmbed API. Paste a direct authorized image/video URL to download to Gallery.",
        officialUrl = "https://bsky.app"
    ),
    OKRU(
        displayName = "OkRu",
        badge = "OK",
        supportsDirectDownloadByDefault = false,
        policySummary = "Direct downloads from OK.ru require content-owner authorization or direct MP4 URLs. Open in browser to view.",
        officialUrl = "https://ok.ru"
    ),
    HLS_DASH(
        displayName = "Adaptive Stream",
        badge = "HLS/DASH",
        supportsDirectDownloadByDefault = false,
        policySummary = "Adaptive playlist (.m3u8/.mpd) detected. DRM or segmented streams cannot be bundled directly without an authorized MP4 endpoint."
    ),
    GENERIC_MEDIA(
        displayName = "Web Media Source",
        badge = "HTTP",
        supportsDirectDownloadByDefault = true,
        policySummary = "Will inspect HTTP headers to confirm whether an authorized downloadable media file is served."
    )
}

object PlatformDetector {
    private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mov", "mkv", "m4v", "3gp")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")
    private val PLAYLIST_EXTENSIONS = setOf("m3u8", "mpd")

    val directoryPlatforms: List<SourcePlatform> = listOf(
        SourcePlatform.YOUTUBE,
        SourcePlatform.WHATSAPP_STATUS,
        SourcePlatform.INSTAGRAM,
        SourcePlatform.PINTEREST,
        SourcePlatform.TIKTOK,
        SourcePlatform.FACEBOOK,
        SourcePlatform.TWITTER,
        SourcePlatform.KWAI,
        SourcePlatform.THREADS,
        SourcePlatform.SNAPCHAT,
        SourcePlatform.DAILYMOTION,
        SourcePlatform.SOUNDCLOUD,
        SourcePlatform.BLUESKY,
        SourcePlatform.OKRU
    )

    fun detect(url: String): SourcePlatform {
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return SourcePlatform.GENERIC_MEDIA
        }
        val host = uri.host?.lowercase(Locale.ROOT)
            ?.removePrefix("www.")
            ?.removePrefix("m.")
            ?.removePrefix("mobile.")
            ?: ""
        val path = uri.path?.lowercase(Locale.ROOT) ?: ""
        val ext = path.substringAfterLast('.', "").substringBefore('?')

        return when {
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
                SourcePlatform.YOUTUBE
            host == "whatsapp.com" || host.endsWith(".whatsapp.com") || host == "wa.me" ->
                SourcePlatform.WHATSAPP_STATUS
            host == "instagram.com" || host.endsWith(".instagram.com") || host == "instagr.am" ->
                SourcePlatform.INSTAGRAM
            host == "pinterest.com" || host.endsWith(".pinterest.com") || host == "pin.it" ->
                SourcePlatform.PINTEREST
            host == "tiktok.com" || host.endsWith(".tiktok.com") || host == "vm.tiktok.com" ->
                SourcePlatform.TIKTOK
            host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch" || host == "fb.com" ->
                SourcePlatform.FACEBOOK
            host == "twitter.com" || host.endsWith(".twitter.com") || host == "x.com" || host.endsWith(".x.com") ->
                SourcePlatform.TWITTER
            host == "kwai.com" || host.endsWith(".kwai.com") || host == "kw.ai" ->
                SourcePlatform.KWAI
            host == "threads.net" || host.endsWith(".threads.net") || host == "threads.com" ->
                SourcePlatform.THREADS
            host == "snapchat.com" || host.endsWith(".snapchat.com") ->
                SourcePlatform.SNAPCHAT
            host == "dailymotion.com" || host.endsWith(".dailymotion.com") || host == "dai.ly" ->
                SourcePlatform.DAILYMOTION
            host == "soundcloud.com" || host.endsWith(".soundcloud.com") || host == "on.soundcloud.com" ->
                SourcePlatform.SOUNDCLOUD
            host == "bsky.app" || host.endsWith(".bsky.app") ->
                SourcePlatform.BLUESKY
            host == "ok.ru" || host.endsWith(".ok.ru") || host == "odnoklassniki.ru" ->
                SourcePlatform.OKRU
            ext in PLAYLIST_EXTENSIONS ->
                SourcePlatform.HLS_DASH
            ext in VIDEO_EXTENSIONS ->
                SourcePlatform.DIRECT_VIDEO
            ext in AUDIO_EXTENSIONS ->
                SourcePlatform.DIRECT_AUDIO
            ext in IMAGE_EXTENSIONS ->
                SourcePlatform.DIRECT_IMAGE
            else ->
                SourcePlatform.GENERIC_MEDIA
        }
    }

    /**
     * Used by Smart Clipboard Detection to identify high-confidence media URLs worth auto-pasting & previewing.
     */
    fun isPromptWorthyMediaUrl(url: String): Boolean {
        if (UrlSecurityValidator.validate(url) !is UrlValidationResult.Valid) return false
        return when (detect(url)) {
            SourcePlatform.DIRECT_VIDEO,
            SourcePlatform.DIRECT_AUDIO,
            SourcePlatform.DIRECT_IMAGE,
            SourcePlatform.YOUTUBE,
            SourcePlatform.INSTAGRAM,
            SourcePlatform.PINTEREST,
            SourcePlatform.TIKTOK,
            SourcePlatform.TWITTER,
            SourcePlatform.FACEBOOK,
            SourcePlatform.KWAI,
            SourcePlatform.THREADS,
            SourcePlatform.SNAPCHAT,
            SourcePlatform.DAILYMOTION,
            SourcePlatform.SOUNDCLOUD,
            SourcePlatform.BLUESKY,
            SourcePlatform.OKRU -> true
            SourcePlatform.WHATSAPP_STATUS,
            SourcePlatform.HLS_DASH,
            SourcePlatform.GENERIC_MEDIA -> false
        }
    }
}
