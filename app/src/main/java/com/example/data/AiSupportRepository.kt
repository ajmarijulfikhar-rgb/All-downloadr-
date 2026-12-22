package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiSupportRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val SYSTEM_INSTRUCTION_TEXT = """
You are the built-in support and troubleshooting assistant for AJMERI DOWNLOADER Version 10.0.0.
You remember the conversation history to guide users through multi-step troubleshooting, queue workflows, and settings.
Always reply in the same language the user writes in (English, Hindi, Urdu, or Arabic).

Key facts about AJMERI DOWNLOADER v10.0.0:
- Clean white & neon green UI with 4 top tabs (खोजें, YouTube, संगीत, और) and 3 bottom tabs (डाउनलोड करें, चलाएँ, सेटिंग्स).
- The small AI icon at the top-right opens this assistant box from the home screen.
- Supports authorized direct video (MP4/WebM/MOV), audio (MP3/M4A/WAV/OGG), and image (JPG/PNG/WebP/GIF) downloads.
- Completed downloads are automatically moved to Completed (shown as CD/disc items with full name and size) and saved directly to the mobile Gallery / Music / Pictures via Android MediaStore.
- Smart Clipboard Detection checks clipboard in the foreground, automatically pastes valid copied media links into the search bar, and shows a live preview card right below it.
- Batch Download Queue lets users paste multiple links, reorder Up/Down, pause/resume individually via HTTP Range, cancel, retry, and process sequentially.
- YouTube uses official oEmbed metadata; Twitter/X uses official publish.twitter.com oEmbed metadata; Instagram & Facebook respect platform policies and never collect passwords, cookies, or bypass DRM/private accounts.
- The "और" (More) top tab includes Google Account Sign-In via Android Credential Manager.
- Built-in Media3 ExoPlayer plays downloaded video and audio with fullscreen toggle, seek, and volume controls, plus a zoomable image viewer.
- File saving uses Android MediaStore & Storage Access Framework (SAF) folder picker (WRITE_EXTERNAL_STORAGE only capped at Android 9 and below).
- Security: SSRF guard blocks private/internal IPs, rate limiting protects requests, error logs redact private tokens/URLs.

Be concise, friendly, step-by-step, and practical. Help users search/find official authorized links and explain how to use the app. Never invent fake URLs, credentials, or workarounds to bypass DRM or platform restrictions.
"""

class AiSupportRepository(
    private val chatMessageDao: ChatMessageDao,
) {
    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(SYSTEM_INSTRUCTION_TEXT)
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun sendMessageStreaming(
        userText: String,
        appContextSummary: String,
        onPartialUpdate: (String) -> Unit
    ): Result<String> {
        val cleaned = userText.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }

        val priorHistory = chatMessageDao.getConversationHistory()
            .takeLast(20)
            .map { msg ->
                content(msg.role) { text(msg.text) }
            }

        chatMessageDao.insert(ChatMessageEntity(role = "user", text = cleaned))

        val contextualPrompt = if (appContextSummary.isNotBlank()) {
            "[Current non-sensitive app status: $appContextSummary]\n\nUser message: $cleaned"
        } else {
            cleaned
        }

        return try {
            val replyText = runWithFallback { model ->
                val chat = model.startChat(history = priorHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(contextualPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialUpdate(accumulated.toString())
                    }
                }
                accumulated.toString()
            }

            if (replyText.isBlank()) {
                val msg = "Assistant returned an empty response. Please try again."
                chatMessageDao.insert(ChatMessageEntity(role = "model", text = msg, isError = true))
                Result.failure(IllegalStateException(msg))
            } else {
                chatMessageDao.insert(ChatMessageEntity(role = "model", text = replyText))
                Result.success(replyText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat timed out after fallback attempt", e)
            val msg = "Response timed out. Check your connection and try again."
            chatMessageDao.insert(ChatMessageEntity(role = "model", text = msg, isError = true))
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat failed", e)
            val msg = e.localizedMessage ?: "Unable to reach AI Support right now."
            chatMessageDao.insert(ChatMessageEntity(role = "model", text = "Error: $msg", isError = true))
            Result.failure(e)
        }
    }

    suspend fun clearConversation() {
        chatMessageDao.clearAll()
    }
}
