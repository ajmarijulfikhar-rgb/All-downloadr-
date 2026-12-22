package com.example

import com.example.core.Formatters
import com.example.core.PlatformDetector
import com.example.core.SlidingWindowRateLimiter
import com.example.core.SourcePlatform
import com.example.core.UrlSecurityValidator
import com.example.core.UrlValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AjmeriCoreUnitTest {

    @Test
    fun `valid public https media URLs pass validation`() {
        val res = UrlSecurityValidator.validate("https://example.com/media/sample.mp4")
        assertTrue(res is UrlValidationResult.Valid)
    }

    @Test
    fun `SSRF guard blocks localhost private IPs metadata and non-http schemes`() {
        val blocked = listOf(
            "http://127.0.0.1/secret.mp4",
            "http://localhost:8080/video.mp4",
            "http://10.0.0.5/internal.mp4",
            "http://192.168.1.1/cam.mp4",
            "http://169.254.169.254/latest/meta-data/",
            "http://172.16.0.10/file.mp4",
            "http://[::1]/loop.mp4",
            "file:///etc/passwd",
            "javascript:alert(1)",
            "https://user:pass@example.com/file.mp4",
            "http://2130706433/obfuscated.mp4"
        )
        blocked.forEach { url ->
            val res = UrlSecurityValidator.validate(url)
            assertTrue("Expected blocked URL: $url", res is UrlValidationResult.Invalid)
        }
    }

    @Test
    fun `batch URL extractor returns distinct valid links and filters unsafe ones`() {
        val text = """
            Check these links:
            https://example.com/clip1.mp4
            http://127.0.0.1/bad.mp4
            https://example.com/clip2.mp3,
            https://example.com/clip1.mp4
            file:///sdcard/secret.jpg
        """.trimIndent()
        val extracted = UrlSecurityValidator.extractValidUrlsFromText(text)
        assertEquals(
            listOf("https://example.com/clip1.mp4", "https://example.com/clip2.mp3"),
            extracted
        )
    }

    @Test
    fun `platform detector identifies YouTube Instagram Facebook and direct media`() {
        assertEquals(SourcePlatform.YOUTUBE, PlatformDetector.detect("https://www.youtube.com/watch?v=aqz-KE-bpKQ"))
        assertEquals(SourcePlatform.YOUTUBE, PlatformDetector.detect("https://youtu.be/aqz-KE-bpKQ"))
        assertEquals(SourcePlatform.INSTAGRAM, PlatformDetector.detect("https://www.instagram.com/reel/abc123/"))
        assertEquals(SourcePlatform.TWITTER, PlatformDetector.detect("https://x.com/user/status/123456"))
        assertEquals(SourcePlatform.TWITTER, PlatformDetector.detect("https://twitter.com/user/status/123456"))
        assertEquals(SourcePlatform.FACEBOOK, PlatformDetector.detect("https://fb.watch/xyz/"))
        assertEquals(SourcePlatform.PINTEREST, PlatformDetector.detect("https://www.pinterest.com/pin/123456/"))
        assertEquals(SourcePlatform.TIKTOK, PlatformDetector.detect("https://www.tiktok.com/@user/video/123456"))
        assertEquals(SourcePlatform.KWAI, PlatformDetector.detect("https://www.kwai.com/@user/video/123456"))
        assertEquals(SourcePlatform.THREADS, PlatformDetector.detect("https://www.threads.net/@user/post/abc"))
        assertEquals(SourcePlatform.SNAPCHAT, PlatformDetector.detect("https://www.snapchat.com/spotlight/abc"))
        assertEquals(SourcePlatform.DAILYMOTION, PlatformDetector.detect("https://www.dailymotion.com/video/x8abc"))
        assertEquals(SourcePlatform.SOUNDCLOUD, PlatformDetector.detect("https://soundcloud.com/artist/track"))
        assertEquals(SourcePlatform.BLUESKY, PlatformDetector.detect("https://bsky.app/profile/user/post/123"))
        assertEquals(SourcePlatform.OKRU, PlatformDetector.detect("https://ok.ru/video/123456"))
        assertEquals(SourcePlatform.WHATSAPP_STATUS, PlatformDetector.detect("https://wa.me/1234567890"))
        assertEquals(14, PlatformDetector.directoryPlatforms.size)
        assertEquals(SourcePlatform.DIRECT_VIDEO, PlatformDetector.detect("https://cdn.example.com/demo.mp4"))
        assertEquals(SourcePlatform.DIRECT_AUDIO, PlatformDetector.detect("https://cdn.example.com/song.mp3"))
        assertEquals(SourcePlatform.DIRECT_IMAGE, PlatformDetector.detect("https://cdn.example.com/pic.webp"))
        assertEquals(SourcePlatform.HLS_DASH, PlatformDetector.detect("https://cdn.example.com/live/master.m3u8"))
    }

    @Test
    fun `log redactor strips query tokens and sanitizeFileName blocks traversal`() {
        val redacted = UrlSecurityValidator.redactForLogs("https://cdn.example.com/video.mp4?token=SECRET123&sig=abc")
        assertFalse(redacted.contains("SECRET123"))
        assertTrue(redacted.contains("cdn.example.com"))

        val cleanName = UrlSecurityValidator.sanitizeFileName("../../etc/evil:name?.mp4", "mp4")
        assertFalse(cleanName.contains(".."))
        assertFalse(cleanName.contains('/'))
    }

    @Test
    fun `rate limiter enforces sliding window quota`() {
        val limiter = SlidingWindowRateLimiter(maxRequestsPerMinute = 2)
        assertTrue(limiter.tryAcquire(nowMs = 1_000L))
        assertTrue(limiter.tryAcquire(nowMs = 2_000L))
        assertFalse(limiter.tryAcquire(nowMs = 3_000L))
        assertEquals(0, limiter.remaining(nowMs = 4_000L))
        // After 60 seconds, tokens refill
        assertTrue(limiter.tryAcquire(nowMs = 62_000L))
    }

    @Test
    fun `formatters output human-readable sizes durations and ETAs`() {
        assertEquals("0 B", Formatters.formatBytes(0))
        assertEquals("1.0 KB", Formatters.formatBytes(1024))
        assertEquals("2.0 MB", Formatters.formatBytes(2 * 1024 * 1024))
        assertEquals("01:05", Formatters.formatDurationMs(65_000L))
        assertEquals("10s", Formatters.formatEta(10_000L, 1_000L))
    }
}
