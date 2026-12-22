package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ajmeriDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ajmeri_downloader_prefs"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val SAF_TREE_URI = stringPreferencesKey("saf_tree_uri")
        val SAF_FOLDER_LABEL = stringPreferencesKey("saf_folder_label")
        val CLIPBOARD_DETECTION = booleanPreferencesKey("clipboard_detection")
        val SEQUENTIAL_QUEUE = booleanPreferencesKey("sequential_queue")
        val AUTO_START_QUEUE = booleanPreferencesKey("auto_start_queue")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val RATE_LIMIT_PER_MIN = intPreferencesKey("rate_limit_per_min")
        val TIMEOUT_SECONDS = intPreferencesKey("timeout_seconds")
        val MAX_FILE_SIZE_MB = intPreferencesKey("max_file_size_mb")
        val AUTHORIZED_BACKEND_URL = stringPreferencesKey("authorized_backend_url")
        val VAULT_PIN = stringPreferencesKey("vault_pin")
    }

    val preferencesFlow: Flow<AppPreferences> = context.ajmeriDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "hi",
            defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: "Best Available",
            safTreeUri = prefs[Keys.SAF_TREE_URI],
            safFolderLabel = prefs[Keys.SAF_FOLDER_LABEL] ?: "App Vault (Private Downloads)",
            clipboardDetectionEnabled = prefs[Keys.CLIPBOARD_DETECTION] ?: true,
            sequentialQueueMode = prefs[Keys.SEQUENTIAL_QUEUE] ?: true,
            autoStartQueue = prefs[Keys.AUTO_START_QUEUE] ?: true,
            maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 1).coerceIn(1, 3),
            rateLimitPerMinute = (prefs[Keys.RATE_LIMIT_PER_MIN] ?: 30).coerceIn(5, 120),
            timeoutSeconds = (prefs[Keys.TIMEOUT_SECONDS] ?: 25).coerceIn(10, 90),
            maxFileSizeMb = (prefs[Keys.MAX_FILE_SIZE_MB] ?: 512).coerceIn(10, 4096),
            authorizedBackendUrl = prefs[Keys.AUTHORIZED_BACKEND_URL].orEmpty(),
            vaultPin = prefs[Keys.VAULT_PIN].orEmpty(),
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.ajmeriDataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setLanguageCode(code: String) {
        context.ajmeriDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.ajmeriDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality }
    }

    suspend fun setSafLocation(uriString: String?, label: String) {
        context.ajmeriDataStore.edit {
            if (uriString == null) {
                it.remove(Keys.SAF_TREE_URI)
            } else {
                it[Keys.SAF_TREE_URI] = uriString
            }
            it[Keys.SAF_FOLDER_LABEL] = label
        }
    }

    suspend fun setClipboardDetection(enabled: Boolean) {
        context.ajmeriDataStore.edit { it[Keys.CLIPBOARD_DETECTION] = enabled }
    }

    suspend fun setSequentialQueueMode(enabled: Boolean) {
        context.ajmeriDataStore.edit { it[Keys.SEQUENTIAL_QUEUE] = enabled }
    }

    suspend fun setAutoStartQueue(enabled: Boolean) {
        context.ajmeriDataStore.edit { it[Keys.AUTO_START_QUEUE] = enabled }
    }

    suspend fun setMaxConcurrent(count: Int) {
        context.ajmeriDataStore.edit { it[Keys.MAX_CONCURRENT] = count.coerceIn(1, 3) }
    }

    suspend fun setRateLimit(perMin: Int) {
        context.ajmeriDataStore.edit { it[Keys.RATE_LIMIT_PER_MIN] = perMin.coerceIn(5, 120) }
    }

    suspend fun setTimeoutSeconds(seconds: Int) {
        context.ajmeriDataStore.edit { it[Keys.TIMEOUT_SECONDS] = seconds.coerceIn(10, 90) }
    }

    suspend fun setMaxFileSizeMb(mb: Int) {
        context.ajmeriDataStore.edit { it[Keys.MAX_FILE_SIZE_MB] = mb.coerceIn(10, 4096) }
    }

    suspend fun setAuthorizedBackendUrl(url: String) {
        context.ajmeriDataStore.edit { it[Keys.AUTHORIZED_BACKEND_URL] = url.trim() }
    }

    suspend fun setVaultPin(pin: String) {
        context.ajmeriDataStore.edit { it[Keys.VAULT_PIN] = pin.trim() }
    }
}
