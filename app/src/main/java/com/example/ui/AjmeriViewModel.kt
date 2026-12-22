package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.Formatters
import com.example.core.PlatformDetector
import com.example.core.UrlSecurityValidator
import android.content.Context
import com.example.data.AnalyzeResult
import com.example.data.AnalyzedMedia
import com.example.data.AppContainer
import com.example.data.AppPreferences
import com.example.data.AuthUiState
import com.example.data.ChatMessageEntity
import com.example.data.DownloadItemEntity
import com.example.data.EnqueueResult
import com.example.data.ErrorLogEntity
import com.example.data.ServiceHealthReport
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AnalyzerUiState {
    data object Idle : AnalyzerUiState
    data object Loading : AnalyzerUiState
    data class Success(val media: AnalyzedMedia) : AnalyzerUiState
    data class Error(val code: String, val message: String) : AnalyzerUiState
}

class AjmeriViewModel(private val container: AppContainer) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = container.preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    val allDownloads: StateFlow<List<DownloadItemEntity>> = container.database.downloadDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val queuedDownloads: StateFlow<List<DownloadItemEntity>> = container.database.downloadDao().observeQueued()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeDownloads: StateFlow<List<DownloadItemEntity>> = container.database.downloadDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedDownloads: StateFlow<List<DownloadItemEntity>> = container.database.downloadDao().observeCompleted()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val failedDownloads: StateFlow<List<DownloadItemEntity>> = container.database.downloadDao().observeFailed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedDownloads: StateFlow<List<DownloadItemEntity>> = container.database.downloadDao().observeTrashed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultDownloads: StateFlow<List<DownloadItemEntity>> = container.database.downloadDao().observeVaultLocked()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isQueueRunning: StateFlow<Boolean> = container.downloadEngine.isQueueRunning

    val errorLogs: StateFlow<List<ErrorLogEntity>> = container.database.errorLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = container.database.chatMessageDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val authState: StateFlow<AuthUiState> = container.googleAccountManager.authState

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _analyzerState = MutableStateFlow<AnalyzerUiState>(AnalyzerUiState.Idle)
    val analyzerState: StateFlow<AnalyzerUiState> = _analyzerState.asStateFlow()

    private val _clipboardCandidate = MutableStateFlow<String?>(null)
    val clipboardCandidate: StateFlow<String?> = _clipboardCandidate.asStateFlow()
    private val dismissedClipboardUrls = mutableSetOf<String>()

    private val _selectedPlayerItem = MutableStateFlow<DownloadItemEntity?>(null)
    val selectedPlayerItem: StateFlow<DownloadItemEntity?> = _selectedPlayerItem.asStateFlow()

    private val _healthReport = MutableStateFlow(ServiceHealthReport())
    val healthReport: StateFlow<ServiceHealthReport> = _healthReport.asStateFlow()

    private val _isHealthChecking = MutableStateFlow(false)
    val isHealthChecking: StateFlow<Boolean> = _isHealthChecking.asStateFlow()

    private val _chatStreamingText = MutableStateFlow<String?>(null)
    val chatStreamingText: StateFlow<String?> = _chatStreamingText.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                container.downloadEngine.updatePreferences(prefs)
            }
        }
        runHealthCheck()
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun onUrlInputChange(newText: String) {
        _urlInput.value = newText
        if (newText.isBlank() && _analyzerState.value !is AnalyzerUiState.Loading) {
            _analyzerState.value = AnalyzerUiState.Idle
        }
    }

    fun clearUrlInput() {
        _urlInput.value = ""
        _analyzerState.value = AnalyzerUiState.Idle
    }

    fun analyzeCurrentUrl() {
        val extracted = UrlSecurityValidator.extractValidUrlsFromText(_urlInput.value)
        val target = extracted.firstOrNull() ?: _urlInput.value.trim()
        analyzeUrl(target)
    }

    fun analyzeUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            _analyzerState.value = AnalyzerUiState.Error("EMPTY_URL", "Please paste a media URL first.")
            return
        }
        _urlInput.value = trimmed
        _analyzerState.value = AnalyzerUiState.Loading
        viewModelScope.launch {
            when (val result = container.mediaAnalyzer.analyze(trimmed, preferences.value.timeoutSeconds)) {
                is AnalyzeResult.Success -> _analyzerState.value = AnalyzerUiState.Success(result.media)
                is AnalyzeResult.Error -> _analyzerState.value = AnalyzerUiState.Error(result.code, result.message)
            }
        }
    }

    fun downloadAnalyzed(media: AnalyzedMedia, qualityLabel: String = "Original") {
        viewModelScope.launch {
            when (val res = container.downloadEngine.enqueueAnalyzed(media, qualityLabel, startImmediately = true)) {
                is EnqueueResult.Added -> showToast("Downloading: ${res.fileName}")
                is EnqueueResult.AlreadyQueued -> showToast("Already in queue or downloading.")
                is EnqueueResult.Rejected -> showToast(res.reason)
            }
        }
    }

    fun addAnalyzedToQueue(media: AnalyzedMedia, qualityLabel: String = "Original") {
        viewModelScope.launch {
            when (val res = container.downloadEngine.enqueueAnalyzed(media, qualityLabel, startImmediately = false)) {
                is EnqueueResult.Added -> showToast("Added to batch queue: ${res.fileName}")
                is EnqueueResult.AlreadyQueued -> showToast("Already queued.")
                is EnqueueResult.Rejected -> showToast(res.reason)
            }
        }
    }

    fun addBatchUrlsToQueue(rawText: String, startImmediately: Boolean = false) {
        val urls = UrlSecurityValidator.extractValidUrlsFromText(rawText)
        if (urls.isEmpty()) {
            showToast("No valid http/https links found in text.")
            return
        }
        viewModelScope.launch {
            var added = 0
            var skippedPolicy = 0
            var duplicate = 0
            for (u in urls) {
                when (container.downloadEngine.enqueueRawUrl(u)) {
                    is EnqueueResult.Added -> added++
                    is EnqueueResult.AlreadyQueued -> duplicate++
                    is EnqueueResult.Rejected -> skippedPolicy++
                }
            }
            if (added > 0 && (startImmediately || preferences.value.autoStartQueue)) {
                container.downloadEngine.startQueueProcessing()
            }
            val msg = buildString {
                append("Queued $added link${if (added == 1) "" else "s"}")
                if (duplicate > 0) append(" · $duplicate duplicate")
                if (skippedPolicy > 0) append(" · $skippedPolicy restricted/non-direct")
            }
            showToast(msg)
        }
    }

    // Smart Clipboard Detection: auto-paste copied valid link into search bar & show live preview below
    fun onClipboardTextObserved(text: String?) {
        if (!preferences.value.clipboardDetectionEnabled || text.isNullOrBlank()) return
        val candidate = UrlSecurityValidator.extractValidUrlsFromText(text)
            .firstOrNull { PlatformDetector.isPromptWorthyMediaUrl(it) }
            ?: return
        if (candidate in dismissedClipboardUrls) return
        if (candidate == _urlInput.value.trim() && _analyzerState.value !is AnalyzerUiState.Idle) return
        if (allDownloads.value.any { it.url == candidate && it.status == "COMPLETED" }) return
        dismissedClipboardUrls.add(candidate)
        _clipboardCandidate.value = null
        analyzeUrl(candidate)
    }

    fun dismissPreview() {
        val current = _urlInput.value.trim()
        if (current.isNotEmpty()) dismissedClipboardUrls.add(current)
        _urlInput.value = ""
        _analyzerState.value = AnalyzerUiState.Idle
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            container.googleAccountManager.signInWithGoogle(activityContext)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            container.googleAccountManager.signOut()
            showToast("Signed out.")
        }
    }

    fun dismissClipboardCandidate() {
        _clipboardCandidate.value?.let { dismissedClipboardUrls.add(it) }
        _clipboardCandidate.value = null
    }

    fun acceptClipboardCandidateAndAnalyze() {
        val url = _clipboardCandidate.value ?: return
        dismissedClipboardUrls.add(url)
        _clipboardCandidate.value = null
        analyzeUrl(url)
    }

    fun acceptClipboardCandidateToQueue() {
        val url = _clipboardCandidate.value ?: return
        dismissedClipboardUrls.add(url)
        _clipboardCandidate.value = null
        addBatchUrlsToQueue(url, startImmediately = false)
    }

    // Queue & Download Manager controls
    fun toggleQueueRunning() {
        if (isQueueRunning.value) {
            container.downloadEngine.pauseQueueProcessing()
            showToast("Batch queue paused.")
        } else {
            container.downloadEngine.startQueueProcessing()
            showToast("Processing batch queue sequentially…")
        }
    }

    fun moveQueueItem(id: Long, moveUp: Boolean) {
        viewModelScope.launch {
            container.downloadEngine.moveQueueItem(id, moveUp, queuedDownloads.value)
        }
    }

    fun startItemNow(id: Long) = container.downloadEngine.startItemNow(id)
    fun pauseItem(id: Long) = container.downloadEngine.pauseItem(id)
    fun resumeItem(id: Long) = container.downloadEngine.resumeItem(id)
    fun retryItem(id: Long) = container.downloadEngine.retryItem(id)
    fun cancelItem(id: Long) = container.downloadEngine.cancelItem(id)

    fun deleteItem(id: Long, deleteLocalFile: Boolean = true) {
        viewModelScope.launch {
            container.downloadEngine.deleteItem(id, deleteLocalFile)
            if (_selectedPlayerItem.value?.id == id) {
                _selectedPlayerItem.value = null
            }
            showToast("Item removed permanently.")
        }
    }

    fun moveToTrash(id: Long) {
        viewModelScope.launch {
            container.downloadEngine.moveToTrash(id)
            if (_selectedPlayerItem.value?.id == id) {
                _selectedPlayerItem.value = null
            }
            showToast("ट्रैश में भेजा गया — सेटिंग्स से पुनर्प्राप्त करें।")
        }
    }

    fun restoreFromTrash(id: Long) {
        viewModelScope.launch {
            container.downloadEngine.restoreFromTrash(id)
            showToast("फ़ाइल सफलतापूर्वक पुनर्प्राप्त हुई।")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val items = trashedDownloads.value
            items.forEach { container.downloadEngine.deleteItem(it.id, deleteLocalFile = true) }
            container.downloadEngine.emptyTrash()
            showToast("ट्रैश पूरी तरह साफ़ हो गया।")
        }
    }

    fun setVaultLocked(id: Long, locked: Boolean) {
        viewModelScope.launch {
            container.downloadEngine.setVaultLocked(id, locked)
            if (locked && _selectedPlayerItem.value?.id == id) {
                _selectedPlayerItem.value = null
            }
            showToast(if (locked) "प्राइवेट वॉल्ट में लॉक किया गया।" else "वॉल्ट से बाहर निकाला गया।")
        }
    }

    fun saveItemToGallery(item: DownloadItemEntity) {
        viewModelScope.launch {
            val uri = container.downloadEngine.saveItemToGallery(item)
            showToast(if (uri != null) "मोबाइल गैलरी में सेव हो गया!" else "गैलरी में सेव नहीं हो सका (लोकल फ़ाइल अनुपलब्ध)।")
        }
    }

    fun cleanAppCache(onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val freed = container.downloadEngine.cleanAppCacheAndTemp()
            onDone(freed)
            showToast("कैश और अस्थायी फ़ाइलें साफ़: ${Formatters.formatBytes(freed)}")
        }
    }

    fun setVaultPin(pin: String) {
        viewModelScope.launch {
            container.preferencesRepository.setVaultPin(pin)
            showToast(if (pin.isEmpty()) "वॉल्ट PIN हटाया गया।" else "प्राइवेट वॉल्ट PIN सुरक्षित हुआ।")
        }
    }

    fun clearQueued() {
        viewModelScope.launch {
            container.downloadEngine.clearQueued()
            showToast("Pending queue cleared.")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            container.downloadEngine.clearHistory()
            showToast("Download history cleared.")
        }
    }

    fun exportItemToSaf(item: DownloadItemEntity, treeUri: Uri) {
        viewModelScope.launch {
            val ok = container.downloadEngine.exportExistingToSaf(item, treeUri)
            showToast(if (ok) "Saved copy to selected folder." else "Could not write to selected folder.")
        }
    }

    fun getContentUri(item: DownloadItemEntity): Uri? = container.downloadEngine.getContentUriForItem(item)

    fun openInPlayer(item: DownloadItemEntity) {
        _selectedPlayerItem.value = item
    }

    // Settings
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { container.preferencesRepository.setThemeMode(mode) }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch { container.preferencesRepository.setLanguageCode(code) }
    }

    fun setDefaultQuality(quality: String) {
        viewModelScope.launch { container.preferencesRepository.setDefaultQuality(quality) }
    }

    fun setSafLocation(uriString: String?, label: String) {
        viewModelScope.launch {
            container.preferencesRepository.setSafLocation(uriString, label)
            showToast("Download location updated: $label")
        }
    }

    fun setClipboardDetection(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setClipboardDetection(enabled) }
    }

    fun setSequentialQueueMode(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setSequentialQueueMode(enabled) }
    }

    fun setAutoStartQueue(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setAutoStartQueue(enabled) }
    }

    fun setMaxConcurrent(count: Int) {
        viewModelScope.launch { container.preferencesRepository.setMaxConcurrent(count) }
    }

    fun setRateLimit(perMin: Int) {
        viewModelScope.launch {
            container.preferencesRepository.setRateLimit(perMin)
            runHealthCheck()
        }
    }

    fun setTimeoutSeconds(sec: Int) {
        viewModelScope.launch { container.preferencesRepository.setTimeoutSeconds(sec) }
    }

    fun setMaxFileSizeMb(mb: Int) {
        viewModelScope.launch { container.preferencesRepository.setMaxFileSizeMb(mb) }
    }

    fun setAuthorizedBackendUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch { container.preferencesRepository.setAuthorizedBackendUrl("") }
            showToast("Backend URL cleared (using on-device engine).")
            return true
        }
        val check = UrlSecurityValidator.validate(trimmed)
        if (check is com.example.core.UrlValidationResult.Invalid) {
            showToast("Invalid backend URL: ${check.reason}")
            return false
        }
        val valid = check as com.example.core.UrlValidationResult.Valid
        if (valid.scheme != "https") {
            showToast("Backend URL must use HTTPS for security.")
            return false
        }
        viewModelScope.launch { container.preferencesRepository.setAuthorizedBackendUrl(valid.normalizedUrl) }
        showToast("Authorized HTTPS backend URL saved.")
        return true
    }

    // Admin & Health Diagnostics
    fun runHealthCheck() {
        viewModelScope.launch {
            _isHealthChecking.value = true
            _healthReport.value = container.healthMonitor.runFullHealthCheck(activeDownloads.value.size)
            _isHealthChecking.value = false
        }
    }

    fun clearErrorLogs() {
        viewModelScope.launch {
            container.database.errorLogDao().clearAll()
            showToast("Sanitized error logs cleared.")
        }
    }

    fun exportSanitizedLogsJson(): String {
        val logs = errorLogs.value
        val arr = org.json.JSONArray()
        logs.forEach { log ->
            arr.put(
                org.json.JSONObject().apply {
                    put("code", log.errorCode)
                    put("category", log.category)
                    put("host", log.redactedHost)
                    put("summary", log.summary)
                    put("timestamp", Formatters.formatTimestamp(log.timestamp))
                }
            )
        }
        return org.json.JSONObject().apply {
            put("app", "Ajmeri Downloader")
            put("version", "10.0.0")
            put("exportedAt", Formatters.formatTimestamp(System.currentTimeMillis()))
            put("logs", arr)
        }.toString(2)
    }

    // Context-aware Gemini Support Chatbot
    fun sendChatMessage(text: String) {
        if (_isChatLoading.value || text.isBlank()) return
        _isChatLoading.value = true
        _chatStreamingText.value = ""
        viewModelScope.launch {
            val report = _healthReport.value
            val recentCodes = errorLogs.value.take(3).joinToString(", ") { "${it.errorCode} (${it.category})" }
            val appContext = "version=10.0.0, network=${report.networkTransport}(online=${report.isOnline}), " +
                "queued=${queuedDownloads.value.size}, active=${activeDownloads.value.size}, " +
                "completed=${completedDownloads.value.size}, failed=${failedDownloads.value.size}, " +
                "freeStorage=${Formatters.formatBytes(report.freeStorageBytes)}, " +
                "sequentialQueue=${preferences.value.sequentialQueueMode}, " +
                "clipboardDetection=${preferences.value.clipboardDetectionEnabled}, " +
                "recentErrors=[${recentCodes.ifBlank { "none" }}]"

            container.aiSupportRepository.sendMessageStreaming(
                userText = text,
                appContextSummary = appContext,
                onPartialUpdate = { partial ->
                    _chatStreamingText.value = partial
                }
            )
            _chatStreamingText.value = null
            _isChatLoading.value = false
        }
    }

    fun clearChatConversation() {
        viewModelScope.launch {
            container.aiSupportRepository.clearConversation()
            _chatStreamingText.value = null
            showToast("Conversation cleared.")
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AjmeriViewModel(container) as T
        }
    }
}
