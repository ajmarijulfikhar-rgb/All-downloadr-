package com.example.ui.screens

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import coil.compose.AsyncImage
import com.example.core.Formatters
import com.example.data.AppPreferences
import com.example.data.AuthUiState
import com.example.data.DownloadItemEntity
import com.example.data.MediaKind
import com.example.data.MediaStoreGallerySaver
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.BrandYellowDeep
import com.example.ui.theme.IconGrey
import com.example.ui.theme.TextDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal enum class SettingsSheet {
    NONE,
    DOWNLOAD_SETTINGS,
    NOTIFICATIONS,
    THEME,
    RECOVER_DELETED,
    WHATSAPP_STATUS,
    PRIVATE_VAULT,
    JUNK_CLEAN,
    STORAGE_BOOST,
    BATTERY_SAVER,
    LARGE_FILES,
    EMPTY_TRASH,
    WHATSAPP_CLEAN,
    PHOTO_CLEAN,
    ACCOUNT,
    LANGUAGE,
    ABOUT
}

private val QUALITY_CHOICES = listOf("Best Available", "1080p", "720p", "480p", "Audio Only")
internal val LANG_CHOICES = listOf(
    "hi" to "हिन्दी",
    "en" to "English",
    "ur" to "اردو",
    "ar" to "العربية"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActiveSettingsSheetHost(
    activeSheet: SettingsSheet,
    preferences: AppPreferences,
    allDownloads: List<DownloadItemEntity>,
    trashedDownloads: List<DownloadItemEntity>,
    vaultDownloads: List<DownloadItemEntity>,
    authState: AuthUiState,
    storageGranted: Boolean,
    notifGranted: Boolean,
    onRequestStorage: () -> Unit,
    onRequestNotif: () -> Unit,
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
    onOpenAdminConsole: () -> Unit,
    onDismiss: () -> Unit
) {
    if (activeSheet == SettingsSheet.NONE) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val label = DocumentFile.fromTreeUri(context, treeUri)?.name ?: "Selected Folder"
            onSetSafLocation(treeUri.toString(), label)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 8.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSheet) {
                SettingsSheet.DOWNLOAD_SETTINGS -> {
                    Text("डाउनलोड सेटिंग्स", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                            "गैलरी में ऑटो-सेव (Movies / Music / Pictures) · ${preferences.safFolderLabel}"
                        else preferences.safFolderLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = IconGrey
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!storageGranted && Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                            Button(
                                onClick = onRequestStorage,
                                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                                modifier = Modifier.weight(1f)
                            ) { Text("स्टोरेज अनुमति दें") }
                        }
                        OutlinedButton(onClick = { safFolderLauncher.launch(null) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("फ़ोल्डर चुनें")
                        }
                    }
                    Text("डिफ़ॉल्ट क्वालिटी", style = MaterialTheme.typography.titleSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QUALITY_CHOICES.forEach { q ->
                            FilterChip(selected = preferences.defaultQuality == q, onClick = { onSetQuality(q) }, label = { Text(q) })
                        }
                    }
                    SimpleToggleRow("क्लिपबोर्ड ऑटो-पेस्ट और प्रीव्यू", preferences.clipboardDetectionEnabled, onSetClipboardDetection)
                    SimpleToggleRow("क्रम से बैच डाउनलोड (Sequential)", preferences.sequentialQueueMode, onSetSequentialQueue)
                    SimpleToggleRow("नया लिंक जोड़ते ही शुरू करें", preferences.autoStartQueue, onSetAutoStartQueue)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onDismiss(); onOpenDownloads() }, modifier = Modifier.weight(1f)) {
                            Text("डाउनलोड सूची")
                        }
                        OutlinedButton(
                            onClick = { onClearHistory(); onDismiss() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f)
                        ) { Text("इतिहास हटाएँ") }
                    }
                }

                SettingsSheet.NOTIFICATIONS -> {
                    Text("सूचना सेटिंग्स", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (notifGranted) "सूचना अनुमति चालू है — डाउनलोड पूरा होने पर आपको अलर्ट मिलेगा।"
                        else "डाउनलोड प्रगति और पूर्ण होने की सूचना पाने के लिए अनुमति दें।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IconGrey
                    )
                    if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = onRequestNotif,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("अनुमति चालू करें", fontWeight = FontWeight.Bold) }
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("सिस्टम सूचना सेटिंग्स खोलें")
                    }
                }

                SettingsSheet.THEME -> {
                    Text("थीम चुनें", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    AppThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            AppThemeMode.LIGHT -> "लाइट (साफ़ सफ़ेद + नियोन हरा)"
                            AppThemeMode.DARK -> "डार्क मोड"
                            AppThemeMode.SYSTEM -> "सिस्टम अनुसार"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetTheme(mode); onDismiss() }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            if (preferences.themeMode == mode) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = BrandYellowDeep)
                            }
                        }
                    }
                }

                SettingsSheet.RECOVER_DELETED -> {
                    Text("हटाई गई फ़ाइलें पुनर्प्राप्त करें", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (trashedDownloads.isEmpty()) {
                        Text("ट्रैश खाली है। कोई हटाई गई फ़ाइल नहीं मिली।", color = IconGrey)
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(trashedDownloads, key = { it.id }) { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                        Text(Formatters.formatBytes(item.downloadedBytes), style = MaterialTheme.typography.labelSmall, color = IconGrey)
                                    }
                                    IconButton(onClick = { onRestoreItem(item.id) }) {
                                        Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "पुनर्प्राप्त करें", tint = BrandYellowDeep)
                                    }
                                    IconButton(onClick = { onDeletePermanent(item.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "स्थायी हटाएँ", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSheet.WHATSAPP_STATUS, SettingsSheet.WHATSAPP_CLEAN -> {
                    val isCleaner = activeSheet == SettingsSheet.WHATSAPP_CLEAN
                    var pickedFiles by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
                    var statusMsg by remember { mutableStateOf<String?>(null) }

                    val waFolderLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocumentTree()
                    ) { treeUri ->
                        if (treeUri != null) {
                            val doc = DocumentFile.fromTreeUri(context, treeUri)
                            pickedFiles = doc?.listFiles()
                                ?.filter { it.isFile && (it.type?.startsWith("image/") == true || it.type?.startsWith("video/") == true) }
                                ?.sortedByDescending { it.lastModified() }
                                .orEmpty()
                            statusMsg = if (pickedFiles.isEmpty()) "इस फ़ोल्डर में कोई फ़ोटो या वीडियो नहीं मिला।" else "${pickedFiles.size} मीडिया फ़ाइलें मिलीं।"
                        }
                    }

                    Text(if (isCleaner) "WhatsApp साफ़ करें" else "WhatsApp स्टेटस सेवर", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Android की सुरक्षा नीति के अनुसार अपना WhatsApp Status/Media फ़ोल्डर सुरक्षित पिकर से चुनें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = IconGrey
                    )
                    Button(
                        onClick = { waFolderLauncher.launch(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("फ़ोल्डर चुनें", fontWeight = FontWeight.Bold)
                    }
                    statusMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BrandYellowDeep) }
                    if (pickedFiles.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pickedFiles, key = { it.uri.toString() }) { docFile ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = docFile.uri,
                                        contentDescription = docFile.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(docFile.name ?: "Media", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(Formatters.formatBytes(docFile.length()), style = MaterialTheme.typography.labelSmall, color = IconGrey)
                                    }
                                    if (isCleaner) {
                                        IconButton(onClick = {
                                            if (docFile.delete()) {
                                                pickedFiles = pickedFiles.filterNot { it.uri == docFile.uri }
                                                statusMsg = "फ़ाइल हटाई गई।"
                                            }
                                        }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "हटाएँ", tint = MaterialTheme.colorScheme.error)
                                        }
                                    } else {
                                        IconButton(onClick = {
                                            scope.launch {
                                                val ok = withContext(Dispatchers.IO) {
                                                    val tmp = File(context.cacheDir, docFile.name ?: "status_media.jpg")
                                                    context.contentResolver.openInputStream(docFile.uri)?.use { inp ->
                                                        tmp.outputStream().use { out -> inp.copyTo(out) }
                                                    }
                                                    val kind = if (docFile.type?.startsWith("video/") == true) MediaKind.VIDEO else MediaKind.IMAGE
                                                    val saved = MediaStoreGallerySaver.saveToDeviceGallery(
                                                        context, tmp, docFile.name ?: "status_media", docFile.type ?: "image/jpeg", kind
                                                    )
                                                    tmp.delete()
                                                    saved != null
                                                }
                                                statusMsg = if (ok) "गैलरी में सेव हो गया!" else "सेव नहीं हो सका।"
                                            }
                                        }) {
                                            Icon(Icons.Rounded.SaveAlt, contentDescription = "गैलरी में सेव", tint = BrandYellowDeep)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSheet.PRIVATE_VAULT -> {
                    var pinInput by remember { mutableStateOf("") }
                    var unlocked by remember { mutableStateOf(preferences.vaultPin.isEmpty()) }
                    var pinError by remember { mutableStateOf<String?>(null) }

                    Text("प्राइवेट वॉल्ट", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (!unlocked) {
                        Text("लॉक की गई फ़ाइलें देखने के लिए अपना PIN दर्ज करें।", style = MaterialTheme.typography.bodySmall, color = IconGrey)
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6) pinInput = it; pinError = null },
                            label = { Text("वॉल्ट PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        pinError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        Button(
                            onClick = {
                                if (pinInput == preferences.vaultPin) { unlocked = true; pinInput = "" }
                                else pinError = "गलत PIN, फिर प्रयास करें।"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("अनलॉक करें", fontWeight = FontWeight.Bold) }
                    } else {
                        if (preferences.vaultPin.isEmpty()) {
                            Text("सुरक्षा के लिए 4-अंकों का PIN सेट करें (वैकल्पिक)।", style = MaterialTheme.typography.bodySmall, color = IconGrey)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = pinInput,
                                    onValueChange = { if (it.length <= 6) pinInput = it },
                                    label = { Text("नया PIN") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { if (pinInput.length >= 4) { onSetVaultPin(pinInput); pinInput = "" } },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark)
                                ) { Text("सेट करें") }
                            }
                        } else {
                            TextButton(onClick = { onSetVaultPin("") }) {
                                Text("PIN हटाएँ", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (vaultDownloads.isEmpty()) {
                            Text("वॉल्ट में कोई फ़ाइल लॉक नहीं है। 'चलाएँ' के 3-डॉट मेन्यू से किसी भी फ़ाइल को लॉक करें।", color = IconGrey, style = MaterialTheme.typography.bodySmall)
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(vaultDownloads, key = { it.id }) { item ->
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                            Text(Formatters.formatBytes(item.downloadedBytes), style = MaterialTheme.typography.labelSmall, color = IconGrey)
                                        }
                                        IconButton(onClick = { onDismiss(); onPlayItem(item) }) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "चलाएँ", tint = BrandYellowDeep)
                                        }
                                        IconButton(onClick = { onUnlockVaultItem(item.id) }) {
                                            Icon(Icons.Outlined.LockOpen, contentDescription = "वॉल्ट से निकालें")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSheet.JUNK_CLEAN -> {
                    var resultText by remember { mutableStateOf<String?>(null) }
                    Text("जंक साफ़ करें", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("ऐप कैश और अधूरी अस्थायी (.part) डाउनलोड फ़ाइलें हटाकर स्टोरेज खाली करें। आपकी गैलरी और पूरी डाउनलोड फ़ाइलें सुरक्षित रहेंगी।", style = MaterialTheme.typography.bodySmall, color = IconGrey)
                    resultText?.let { Text(it, color = BrandYellowDeep, fontWeight = FontWeight.SemiBold) }
                    Button(
                        onClick = { onCleanCache { freed -> resultText = "साफ़ किया गया: ${Formatters.formatBytes(freed)}" } },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("अभी साफ़ करें", fontWeight = FontWeight.Bold) }
                }

                SettingsSheet.STORAGE_BOOST -> {
                    val stat = remember { runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull() }
                    val free = stat?.availableBytes ?: 0L
                    val total = stat?.totalBytes ?: 0L
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
                    Text("स्टोरेज और मेमोरी स्थिति", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("फ़ोन स्टोरेज खाली: ${Formatters.formatBytes(free)} / ${Formatters.formatBytes(total)}", style = MaterialTheme.typography.bodyMedium)
                    Text("उपलब्ध RAM: ${Formatters.formatBytes(mem.availMem)} / ${Formatters.formatBytes(mem.totalMem)}", style = MaterialTheme.typography.bodyMedium)
                    Text("ऐप में कुल डाउनलोड: ${allDownloads.size} फ़ाइलें", style = MaterialTheme.typography.bodySmall, color = IconGrey)
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("सिस्टम स्टोरेज खोलें")
                    }
                }

                SettingsSheet.BATTERY_SAVER -> {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    val saving = pm?.isPowerSaveMode == true
                    Text("बैटरी सेवर", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(if (saving) "बैटरी सेवर अभी चालू है।" else "बैटरी सेवर अभी बंद है।", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) } },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("बैटरी सेवर सेटिंग्स खोलें", fontWeight = FontWeight.Bold) }
                }

                SettingsSheet.LARGE_FILES, SettingsSheet.PHOTO_CLEAN -> {
                    val isPhoto = activeSheet == SettingsSheet.PHOTO_CLEAN
                    val itemsList = remember(allDownloads, isPhoto) {
                        if (isPhoto) allDownloads.filter { it.mediaKindEnum == MediaKind.IMAGE }
                        else allDownloads.sortedByDescending { it.downloadedBytes }
                    }
                    Text(if (isPhoto) "फ़ोटो साफ़ करें" else "बड़ी फ़ाइलों की सफ़ाई", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (itemsList.isEmpty()) {
                        Text(if (isPhoto) "कोई डाउनलोड फ़ोटो नहीं मिली।" else "कोई बड़ी फ़ाइल नहीं मिली।", color = IconGrey)
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(itemsList, key = { it.id }) { item ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                        Text(Formatters.formatBytes(item.downloadedBytes), style = MaterialTheme.typography.labelSmall, color = IconGrey)
                                    }
                                    IconButton(onClick = { onMoveToTrash(item.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "ट्रैश में भेजें", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSheet.EMPTY_TRASH -> {
                    val totalTrashBytes = trashedDownloads.sumOf { it.downloadedBytes }
                    Text("ट्रैश साफ़ करें", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("ट्रैश में ${trashedDownloads.size} फ़ाइलें (${Formatters.formatBytes(totalTrashBytes)}) हैं।", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = { onEmptyTrash(); onDismiss() },
                        enabled = trashedDownloads.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ट्रैश पूरी तरह खाली करें", fontWeight = FontWeight.Bold)
                    }
                }

                SettingsSheet.ACCOUNT -> {
                    Text("खाता (Google Sign-In)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (authState) {
                            is AuthUiState.SignedIn -> {
                                val acc = authState.account
                                if (!acc.photoUrl.isNullOrBlank()) {
                                    AsyncImage(model = acc.photoUrl, contentDescription = acc.displayName, contentScale = ContentScale.Crop, modifier = Modifier.size(68.dp).clip(CircleShape))
                                } else {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = BrandYellowDeep, modifier = Modifier.size(64.dp))
                                }
                                Text(acc.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(acc.email, style = MaterialTheme.typography.bodySmall, color = IconGrey)
                                OutlinedButton(onClick = onSignOutClick, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("साइन आउट करें")
                                }
                            }
                            is AuthUiState.Loading -> CircularProgressIndicator(color = BrandYellow)
                            else -> {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = BrandYellowDeep, modifier = Modifier.size(60.dp))
                                Text("अपने Google खाते से साइन इन करें। सोशल मीडिया पासवर्ड कभी नहीं माँगे जाते।", style = MaterialTheme.typography.bodySmall, color = IconGrey, textAlign = TextAlign.Center)
                                if (authState is AuthUiState.Error) {
                                    Text(authState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                                }
                                Button(
                                    onClick = onSignInClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_google_signin_button")
                                ) {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Google से साइन इन करें", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                SettingsSheet.LANGUAGE -> {
                    Text("भाषा चुनें", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    LANG_CHOICES.forEach { (code, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetLanguage(code); onDismiss() }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            if (preferences.languageCode == code) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = BrandYellowDeep)
                            }
                        }
                    }
                }

                SettingsSheet.ABOUT -> {
                    Text("Ajmeri Downloader", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("संस्करण 10.0.0 · सुरक्षित और अधिकृत मीडिया डाउनलोडर", style = MaterialTheme.typography.bodyMedium, color = BrandYellowDeep)
                    Text(
                        "यह ऐप केवल अधिकृत डायरेक्ट मीडिया लिंक डाउनलोड करता है, कोई DRM या प्राइवेट लॉग-इन रोक बायपास नहीं करता और गैलरी/म्यूज़िक/पिक्चर्स में सुरक्षित तरीके से सेव करता है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = IconGrey
                    )
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = { onDismiss(); onOpenAdminConsole() },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_admin_console_card")
                    ) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("एडमिन और सर्विस हेल्थ कंसोल")
                    }
                }

                SettingsSheet.NONE -> Unit
            }
        }
    }
}

@Composable
private fun SimpleToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
