package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.Formatters
import com.example.core.UrlSecurityValidator
import com.example.data.AuthorizedSamples
import com.example.data.DownloadItemEntity
import com.example.data.DownloadStatus
import com.example.data.MediaKind
import com.example.ui.components.CdDiscAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.BrandYellowDeep
import com.example.ui.theme.HairlineGrey
import com.example.ui.theme.IconGrey
import com.example.ui.theme.LocalAjmeriColors
import com.example.ui.theme.TextDark
import java.io.File

private enum class DownloadsFilter(val label: String) {
    ALL("सभी"),
    QUEUE_ACTIVE("क्यू / सक्रिय"),
    VIDEO("वीडियो"),
    AUDIO("ऑडियो"),
    IMAGE("छवि"),
    FAILED("विफल")
}

/**
 * Clean "डाउनलोड किया गया" screen matching the uploaded reference screenshot:
 * - Bold header "डाउनलोड किया गया" with 3 right-side outline icons (Filter, Delete, Search).
 * - Rounded-square thumbnails for Video/Image and circular black CD/Vinyl disc for Audio.
 * - Full 2-line title, small outline type icon + type label | exact file size, and 3-dot overflow menu.
 * - Seamless inline progress + pause/resume/reorder controls when downloading or queued.
 */
@Composable
fun DownloadsScreen(
    queuedItems: List<DownloadItemEntity>,
    activeItems: List<DownloadItemEntity>,
    completedItems: List<DownloadItemEntity>,
    failedItems: List<DownloadItemEntity>,
    allItems: List<DownloadItemEntity>,
    isQueueRunning: Boolean,
    sequentialMode: Boolean,
    onToggleQueueRunning: () -> Unit,
    onAddBatchUrls: (String) -> Unit,
    onClearQueued: () -> Unit,
    onMoveQueueItem: (Long, Boolean) -> Unit,
    onStartItemNow: (Long) -> Unit,
    onPauseItem: (Long) -> Unit,
    onResumeItem: (Long) -> Unit,
    onRetryItem: (Long) -> Unit,
    onCancelItem: (Long) -> Unit,
    onTrashItem: (Long) -> Unit,
    onLockInVault: (Long) -> Unit,
    onSaveToGallery: (DownloadItemEntity) -> Unit,
    onPlayItem: (DownloadItemEntity) -> Unit,
    onExportToSaf: (DownloadItemEntity, Uri) -> Unit,
    getContentUri: (DownloadItemEntity) -> Uri?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalAjmeriColors.current

    var activeFilter by rememberSaveable { mutableStateOf(DownloadsFilter.ALL) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showBatchDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingSafExportItem by remember { mutableStateOf<DownloadItemEntity?>(null) }

    val safExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val item = pendingSafExportItem
        pendingSafExportItem = null
        if (treeUri != null && item != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onExportToSaf(item, treeUri)
        }
    }

    val displayedItems = remember(activeFilter, searchQuery, allItems, queuedItems, activeItems, completedItems, failedItems) {
        val base = when (activeFilter) {
            DownloadsFilter.ALL -> {
                // Active + Queued first, then Completed, then Failed
                val activeAndPaused = allItems.filter {
                    it.statusEnum == DownloadStatus.ACTIVE || it.statusEnum == DownloadStatus.PAUSED
                }
                activeAndPaused + queuedItems + completedItems + failedItems
            }
            DownloadsFilter.QUEUE_ACTIVE -> {
                val activeAndPaused = allItems.filter {
                    it.statusEnum == DownloadStatus.ACTIVE || it.statusEnum == DownloadStatus.PAUSED
                }
                activeAndPaused + queuedItems
            }
            DownloadsFilter.VIDEO -> allItems.filter { it.mediaKindEnum == MediaKind.VIDEO }
            DownloadsFilter.AUDIO -> allItems.filter { it.mediaKindEnum == MediaKind.AUDIO }
            DownloadsFilter.IMAGE -> allItems.filter { it.mediaKindEnum == MediaKind.IMAGE }
            DownloadsFilter.FAILED -> failedItems
        }.distinctBy { it.id }

        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base else base.filter {
            it.title.lowercase().contains(q) ||
                it.sourcePlatform.lowercase().contains(q) ||
                it.fileName.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Exact Screenshot Header: "डाउनलोड किया गया" + [Filter] [Delete] [Search]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "डाउनलोड किया गया",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            Box {
                IconButton(
                    onClick = { showFilterMenu = true },
                    modifier = Modifier.testTag("downloads_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterAlt,
                        contentDescription = "फ़िल्टर",
                        tint = if (activeFilter != DownloadsFilter.ALL) BrandYellowDeep else MaterialTheme.colorScheme.onBackground
                    )
                }
                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false }
                ) {
                    DownloadsFilter.entries.forEach { f ->
                        DropdownMenuItem(
                            text = { Text(f.label) },
                            trailingIcon = {
                                if (activeFilter == f) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = BrandYellowDeep, modifier = Modifier.size(18.dp))
                                }
                            },
                            onClick = {
                                activeFilter = f
                                showFilterMenu = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("बैच लिंक जोड़ें (+)") },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = BrandYellowDeep) },
                        onClick = {
                            showFilterMenu = false
                            showBatchDialog = true
                        }
                    )
                }
            }

            IconButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier.testTag("downloads_clear_icon_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "हटाएँ",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) searchQuery = ""
                },
                modifier = Modifier.testTag("downloads_search_toggle_button")
            ) {
                Icon(
                    imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Outlined.Search,
                    contentDescription = "खोजें",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Expandable search bar
        AnimatedVisibility(visible = showSearchBar) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("डाउनलोड की गई फ़ाइल खोजें…") },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("downloads_search_input")
            )
        }

        // Subtle queue control bar only when queued/active items exist
        AnimatedVisibility(visible = queuedItems.isNotEmpty() || activeItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BrandYellow.copy(alpha = 0.16f),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isQueueRunning) {
                            "डाउनलोड चालू (${activeItems.size} सक्रिय · ${queuedItems.size} क्यू में)"
                        } else {
                            "${queuedItems.size} लिंक क्यू में · ${if (sequentialMode) "क्रम से" else "एक साथ"}"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onToggleQueueRunning,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isQueueRunning) extras.warning else BrandYellow,
                        contentColor = TextDark
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("toggle_queue_running_button")
                ) {
                    Icon(
                        imageVector = if (isQueueRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isQueueRunning) "रोकें" else "शुरू", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (activeFilter != DownloadsFilter.ALL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill("फ़िल्टर: ${activeFilter.label}", BrandYellow)
                TextButton(onClick = { activeFilter = DownloadsFilter.ALL }) {
                    Text("सभी दिखाएँ", fontSize = 12.sp, color = BrandYellowDeep)
                }
            }
        }

        if (displayedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_vault),
                        contentDescription = "कोई फ़ाइल नहीं",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 180.dp, height = 132.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Text(
                        text = "अभी कोई डाउनलोड फ़ाइल नहीं है",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "कोई सीधा मीडिया लिंक कॉपी करें या बैच क्यू से जोड़ें — डाउनलोड पूरा होने पर फ़ाइल यहीं और मोबाइल गैलरी में दिखेगी।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showBatchDialog = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("open_batch_add_dialog_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("बैच लिंक जोड़ें")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp)
            ) {
                itemsIndexed(displayedItems, key = { _, item -> item.id }) { _, item ->
                    val queueIndex = queuedItems.indexOfFirst { it.id == item.id }
                    ReferenceDownloadRow(
                        item = item,
                        canMoveUp = queueIndex > 0,
                        canMoveDown = queueIndex in 0 until queuedItems.lastIndex,
                        onMoveUp = { onMoveQueueItem(item.id, true) },
                        onMoveDown = { onMoveQueueItem(item.id, false) },
                        onStartNow = { onStartItemNow(item.id) },
                        onPause = { onPauseItem(item.id) },
                        onResume = { onResumeItem(item.id) },
                        onRetry = { onRetryItem(item.id) },
                        onCancel = { onCancelItem(item.id) },
                        onTrash = { onTrashItem(item.id) },
                        onLockVault = { onLockInVault(item.id) },
                        onSaveGallery = { onSaveToGallery(item) },
                        onPlay = { onPlayItem(item) },
                        onSaveSaf = {
                            pendingSafExportItem = item
                            safExportLauncher.launch(null)
                        },
                        onShare = {
                            val uri = getContentUri(item)
                            if (uri != null) {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = item.mimeType.ifBlank { "*/*" }
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "शेयर करें: ${item.title}"))
                            }
                        }
                    )
                }
            }
        }
    }

    if (showBatchDialog) {
        BatchAddDialog(
            onDismiss = { showBatchDialog = false },
            onAdd = { text ->
                onAddBatchUrls(text)
                showBatchDialog = false
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("पेंडिंग क्यू साफ़ करें?") },
            text = { Text("केवल लंबित (Queue) लिंक हटाए जाएँगे। आपकी पूरी हुई डाउनलोड फ़ाइलें सुरक्षित रहेंगी।") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearQueued()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("साफ़ करें") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun ReferenceDownloadRow(
    item: DownloadItemEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onStartNow: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onTrash: () -> Unit,
    onLockVault: () -> Unit,
    onSaveGallery: () -> Unit,
    onPlay: () -> Unit,
    onSaveSaf: () -> Unit,
    onShare: () -> Unit
) {
    val extras = LocalAjmeriColors.current
    val status = item.statusEnum
    val kind = item.mediaKindEnum
    var menuExpanded by remember { mutableStateOf(false) }

    val thumbModel: Any? = remember(item.localPath, item.thumbnailUrl, item.galleryUri) {
        when {
            kind == MediaKind.IMAGE && !item.localPath.isNullOrBlank() && File(item.localPath).exists() -> File(item.localPath)
            !item.thumbnailUrl.isNullOrBlank() -> item.thumbnailUrl
            kind == MediaKind.IMAGE && !item.galleryUri.isNullOrBlank() -> Uri.parse(item.galleryUri)
            else -> null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (status == DownloadStatus.COMPLETED) onPlay()
            }
            .padding(start = 18.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
            .testTag("download_item_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left thumbnail: Circular Vinyl CD for AUDIO, Rounded-square thumbnail for VIDEO / IMAGE
            if (kind == MediaKind.AUDIO) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CdDiscAvatar(
                        mediaType = item.mediaType,
                        isSpinning = status == DownloadStatus.ACTIVE,
                        size = 66.dp
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 80.dp, height = 66.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbModel != null) {
                        AsyncImage(
                            model = thumbModel,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CdDiscAvatar(
                            mediaType = item.mediaType,
                            isSpinning = status == DownloadStatus.ACTIVE,
                            size = 46.dp
                        )
                    }
                }
            }

            // Middle: Full 2-line title + type icon/label | exact size + inline active progress
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when (kind) {
                            MediaKind.IMAGE -> Icons.Outlined.Image
                            MediaKind.AUDIO -> Icons.Outlined.MusicNote
                            MediaKind.VIDEO -> Icons.Outlined.SmartDisplay
                        },
                        contentDescription = null,
                        tint = IconGrey,
                        modifier = Modifier.size(16.dp)
                    )
                    val typeLabel = when {
                        status == DownloadStatus.ACTIVE -> "${item.progressPercent}%"
                        status == DownloadStatus.PAUSED -> "रुका हुआ"
                        status == DownloadStatus.QUEUED -> "क्यू में"
                        status == DownloadStatus.FAILED -> "विफल"
                        status == DownloadStatus.CANCELLED -> "रद्द"
                        kind == MediaKind.IMAGE -> "छवि"
                        kind == MediaKind.AUDIO -> "ऑडियो"
                        else -> "वीडियो"
                    }
                    Text(
                        text = "$typeLabel  |  ${
                            if (status == DownloadStatus.COMPLETED) {
                                Formatters.formatBytes(item.downloadedBytes.coerceAtLeast(item.totalBytes))
                            } else if (item.totalBytes > 0L) {
                                "${Formatters.formatBytes(item.downloadedBytes)} / ${Formatters.formatBytes(item.totalBytes)}"
                            } else {
                                Formatters.formatBytes(item.downloadedBytes)
                            }
                        }",
                        fontSize = 13.sp,
                        color = if (status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else IconGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (status == DownloadStatus.ACTIVE || status == DownloadStatus.PAUSED) {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        color = if (status == DownloadStatus.PAUSED) extras.warning else BrandYellow,
                        trackColor = HairlineGrey,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            // Right: 3-dot overflow menu (exact screenshot placement)
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("download_menu_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "विकल्प",
                        tint = IconGrey
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    when (status) {
                        DownloadStatus.COMPLETED -> {
                            DropdownMenuItem(
                                text = { Text("चलाएँ / देखें") },
                                leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onPlay()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("गैलरी में सेव करें") },
                                leadingIcon = { Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = BrandYellowDeep) },
                                onClick = {
                                    menuExpanded = false
                                    onSaveGallery()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("शेयर करें") },
                                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onShare()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("फ़ोल्डर में कॉपी करें") },
                                leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onSaveSaf()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("प्राइवेट वॉल्ट में लॉक करें") },
                                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onLockVault()
                                }
                            )
                        }

                        DownloadStatus.QUEUED -> {
                            DropdownMenuItem(
                                text = { Text("अभी शुरू करें") },
                                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = BrandYellowDeep) },
                                onClick = { menuExpanded = false; onStartNow() }
                            )
                            if (canMoveUp) {
                                DropdownMenuItem(
                                    text = { Text("ऊपर ले जाएँ") },
                                    leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
                                    onClick = { menuExpanded = false; onMoveUp() }
                                )
                            }
                            if (canMoveDown) {
                                DropdownMenuItem(
                                    text = { Text("नीचे ले जाएँ") },
                                    leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                                    onClick = { menuExpanded = false; onMoveDown() }
                                )
                            }
                        }

                        DownloadStatus.ACTIVE -> {
                            DropdownMenuItem(
                                text = { Text("रोकें (Pause)") },
                                leadingIcon = { Icon(Icons.Rounded.Pause, contentDescription = null) },
                                onClick = { menuExpanded = false; onPause() }
                            )
                            DropdownMenuItem(
                                text = { Text("रद्द करें") },
                                leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                                onClick = { menuExpanded = false; onCancel() }
                            )
                        }

                        DownloadStatus.PAUSED -> {
                            DropdownMenuItem(
                                text = { Text("दोबारा शुरू करें") },
                                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = BrandYellowDeep) },
                                onClick = { menuExpanded = false; onResume() }
                            )
                        }

                        DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                            DropdownMenuItem(
                                text = { Text("पुनः प्रयास करें") },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = BrandYellowDeep) },
                                onClick = { menuExpanded = false; onRetry() }
                            )
                        }
                    }

                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("ट्रैश में भेजें", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            menuExpanded = false
                            onTrash()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchAddDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var batchText by remember { mutableStateOf("") }
    val validCount = remember(batchText) { UrlSecurityValidator.extractValidUrlsFromText(batchText).size }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("बैच डाउनलोड क्यू जोड़ें") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "कई सीधे अधिकृत मीडिया लिंक पेस्ट करें (प्रति लाइन एक)। लिंक क्रम से डाउनलोड होकर मोबाइल गैलरी में सेव होंगे।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = batchText,
                    onValueChange = { batchText = it },
                    placeholder = { Text("https://example.com/video1.mp4\nhttps://example.com/audio.mp3") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_urls_textarea")
                )
                TextButton(
                    onClick = {
                        batchText = AuthorizedSamples.links
                            .filter { it.mediaType != "YOUTUBE" }
                            .joinToString("\n") { it.url }
                    },
                    modifier = Modifier.testTag("fill_sample_batch_button")
                ) {
                    Text("3 पब्लिक सैंपल लिंक भरें", color = BrandYellowDeep)
                }
                Text(
                    text = "सही लिंक मिले: $validCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandYellowDeep
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(batchText) },
                enabled = validCount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                modifier = Modifier.testTag("confirm_batch_add_button")
            ) {
                Text("$validCount जोड़ें", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
