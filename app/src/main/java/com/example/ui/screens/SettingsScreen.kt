package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ModeNight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.AppPreferences
import com.example.data.AuthUiState
import com.example.data.DownloadItemEntity
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.IconGrey

/**
 * Clean flat white Settings screen matching the two uploaded reference screenshots EXACTLY:
 * - सामान्य: डाउनलोड सेटिंग्स, सूचना सेटिंग्स, थीम
 * - डाउनलोड टूल्स: हटाई गई फ़ाइलें पुनर्प्राप्त करें, WhatsApp स्टेटस सेवर, प्राइवेट वॉल्ट
 * - फ़ोन साफ़ करें: जंक साफ़ करें, बूस्ट, बैटरी सेवर, बड़ी फ़ाइलों की सफ़ाई, ट्रैश साफ़ करें, WhatsApp साफ़ करें, फ़ोटो साफ़ करें, ऐप अनइंस्टॉलर
 * - जानकारी: खाता (साइन इन करें), भाषा, फ़ीडबैक, Ajmeri Downloader शेयर करें, परिचय (नया संस्करण)
 */
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    allDownloads: List<DownloadItemEntity>,
    trashedDownloads: List<DownloadItemEntity>,
    vaultDownloads: List<DownloadItemEntity>,
    authState: AuthUiState,
    openStatusSaverInitially: Boolean = false,
    onStatusSaverOpened: () -> Unit = {},
    onSetTheme: (AppThemeMode) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetQuality: (String) -> Unit,
    onSetSafLocation: (String?, String) -> Unit,
    onSetClipboardDetection: (Boolean) -> Unit,
    onSetSequentialQueue: (Boolean) -> Unit,
    onSetAutoStartQueue: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onRestoreItem: (Long) -> Unit,
    onDeletePermanent: (Long) -> Unit,
    onMoveToTrash: (Long) -> Unit,
    onEmptyTrash: () -> Unit,
    onUnlockVaultItem: (Long) -> Unit,
    onSetVaultPin: (String) -> Unit,
    onPlayItem: (DownloadItemEntity) -> Unit,
    onCleanCache: ((Long) -> Unit) -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeSheet by remember { mutableStateOf(SettingsSheet.NONE) }

    LaunchedEffect(openStatusSaverInitially) {
        if (openStatusSaverInitially) {
            activeSheet = SettingsSheet.WHATSAPP_STATUS
            onStatusSaverOpened()
        }
    }

    var notifGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    var storageGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { storageGranted = it }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    val accountRightLabel = when (authState) {
        is AuthUiState.SignedIn -> authState.account.displayName
        else -> "साइन इन करें"
    }
    val languageRightLabel = LANG_CHOICES.firstOrNull { it.first == preferences.languageCode }?.second ?: "हिन्दी"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            Text(
                text = "सेटिंग्स",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
        }

        // Section 1: सामान्य
        item { SettingsSectionHeader("सामान्य") }
        item {
            SettingsListRow(Icons.Outlined.Download, "डाउनलोड सेटिंग्स", testTag = "settings_download") {
                activeSheet = SettingsSheet.DOWNLOAD_SETTINGS
            }
        }
        item {
            SettingsListRow(Icons.Outlined.Notifications, "सूचना सेटिंग्स", testTag = "settings_notifications") {
                activeSheet = SettingsSheet.NOTIFICATIONS
            }
        }
        item {
            SettingsListRow(Icons.Outlined.ModeNight, "थीम", testTag = "settings_theme") {
                activeSheet = SettingsSheet.THEME
            }
        }

        // Section 2: डाउनलोड टूल्स
        item { SettingsSectionHeader("डाउनलोड टूल्स") }
        item {
            SettingsListRow(Icons.Outlined.RestoreFromTrash, "हटाई गई फ़ाइलें पुनर्प्राप्त करें", testTag = "settings_recover_deleted") {
                activeSheet = SettingsSheet.RECOVER_DELETED
            }
        }
        item {
            SettingsListRow(Icons.Outlined.ChatBubbleOutline, "WhatsApp स्टेटस सेवर", testTag = "settings_whatsapp_status") {
                activeSheet = SettingsSheet.WHATSAPP_STATUS
            }
        }
        item {
            SettingsListRow(Icons.Outlined.Lock, "प्राइवेट वॉल्ट", testTag = "settings_private_vault") {
                activeSheet = SettingsSheet.PRIVATE_VAULT
            }
        }

        // Section 3: फ़ोन साफ़ करें
        item { SettingsSectionHeader("फ़ोन साफ़ करें") }
        item {
            SettingsListRow(Icons.Outlined.CleaningServices, "जंक साफ़ करें", testTag = "settings_junk_clean") {
                activeSheet = SettingsSheet.JUNK_CLEAN
            }
        }
        item {
            SettingsListRow(Icons.Outlined.RocketLaunch, "बूस्ट", testTag = "settings_boost") {
                activeSheet = SettingsSheet.STORAGE_BOOST
            }
        }
        item {
            SettingsListRow(Icons.Outlined.BatteryChargingFull, "बैटरी सेवर", testTag = "settings_battery_saver") {
                activeSheet = SettingsSheet.BATTERY_SAVER
            }
        }
        item {
            SettingsListRow(Icons.Outlined.Folder, "बड़ी फ़ाइलों की सफ़ाई", testTag = "settings_large_files") {
                activeSheet = SettingsSheet.LARGE_FILES
            }
        }
        item {
            SettingsListRow(Icons.Outlined.DeleteOutline, "ट्रैश साफ़ करें", testTag = "settings_empty_trash") {
                activeSheet = SettingsSheet.EMPTY_TRASH
            }
        }
        item {
            SettingsListRow(Icons.Outlined.ChatBubbleOutline, "WhatsApp साफ़ करें", testTag = "settings_whatsapp_clean") {
                activeSheet = SettingsSheet.WHATSAPP_CLEAN
            }
        }
        item {
            SettingsListRow(Icons.Outlined.Image, "फ़ोटो साफ़ करें", testTag = "settings_photo_clean") {
                activeSheet = SettingsSheet.PHOTO_CLEAN
            }
        }
        item {
            SettingsListRow(Icons.Outlined.Android, "ऐप अनइंस्टॉलर", testTag = "settings_app_uninstaller") {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))
                }
            }
        }

        // Section 4: जानकारी
        item { SettingsSectionHeader("जानकारी") }
        item {
            SettingsListRow(
                icon = Icons.Outlined.AccountCircle,
                title = "खाता",
                valueText = accountRightLabel,
                testTag = "settings_account"
            ) {
                activeSheet = SettingsSheet.ACCOUNT
            }
        }
        item {
            SettingsListRow(
                icon = Icons.Outlined.Language,
                title = "भाषा",
                valueText = languageRightLabel,
                testTag = "settings_language"
            ) {
                activeSheet = SettingsSheet.LANGUAGE
            }
        }
        item {
            SettingsListRow(
                icon = Icons.Outlined.QuestionAnswer,
                title = "फ़ीडबैक",
                testTag = "settings_open_assistant_card"
            ) {
                onOpenAssistant()
            }
        }
        item {
            SettingsListRow(
                icon = Icons.Outlined.Share,
                title = "Ajmeri Downloader शेयर करें",
                testTag = "settings_share_app"
            ) {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Ajmeri Downloader v10.0.0 — तेज़, साफ़ और सुरक्षित मीडिया डाउनलोडर।"
                    )
                }
                context.startActivity(Intent.createChooser(share, "Ajmeri Downloader शेयर करें"))
            }
        }
        item {
            SettingsListRow(
                icon = Icons.Outlined.Info,
                title = "परिचय",
                valueText = "नया संस्करण",
                testTag = "settings_about"
            ) {
                activeSheet = SettingsSheet.ABOUT
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    ActiveSettingsSheetHost(
        activeSheet = activeSheet,
        preferences = preferences,
        allDownloads = allDownloads,
        trashedDownloads = trashedDownloads,
        vaultDownloads = vaultDownloads,
        authState = authState,
        storageGranted = storageGranted,
        notifGranted = notifGranted,
        onRequestStorage = { storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) },
        onRequestNotif = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onSetTheme = onSetTheme,
        onSetLanguage = onSetLanguage,
        onSetQuality = onSetQuality,
        onSetSafLocation = onSetSafLocation,
        onSetClipboardDetection = onSetClipboardDetection,
        onSetSequentialQueue = onSetSequentialQueue,
        onSetAutoStartQueue = onSetAutoStartQueue,
        onClearHistory = onClearHistory,
        onRestoreItem = onRestoreItem,
        onDeletePermanent = onDeletePermanent,
        onMoveToTrash = onMoveToTrash,
        onEmptyTrash = onEmptyTrash,
        onUnlockVaultItem = onUnlockVaultItem,
        onSetVaultPin = onSetVaultPin,
        onPlayItem = onPlayItem,
        onCleanCache = onCleanCache,
        onSignInClick = onSignInClick,
        onSignOutClick = onSignOutClick,
        onOpenDownloads = onOpenDownloads,
        onOpenAdminConsole = onOpenAdminConsole,
        onDismiss = { activeSheet = SettingsSheet.NONE }
    )
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        color = IconGrey,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsListRow(
    icon: ImageVector,
    title: String,
    valueText: String? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = IconGrey,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (!valueText.isNullOrBlank()) {
            Text(
                text = valueText,
                fontSize = 14.sp,
                color = IconGrey
            )
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = IconGrey,
            modifier = Modifier.size(20.dp)
        )
    }
}
