package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.Formatters
import com.example.core.UrlSecurityValidator
import com.example.data.AnalyzedMedia
import com.example.data.AuthUiState
import com.example.ui.AnalyzerUiState
import com.example.ui.components.CdDiscAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.BrandYellowDeep
import com.example.ui.theme.BrandYellowSoft
import com.example.ui.theme.DecoBlue
import com.example.ui.theme.DecoCyan
import com.example.ui.theme.DecoGreen
import com.example.ui.theme.DecoOrange
import com.example.ui.theme.DecoPink
import com.example.ui.theme.DecoPurple
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.IconGrey
import com.example.ui.theme.LocalAjmeriColors
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextDark
import java.net.URLEncoder

/**
 * Clean Pure-White Home Screen with vibrant NEON GREEN accents:
 * - Subtle top decorative watermark only.
 * - Four top tabs (खोजें, YouTube, संगीत, और) — tapping "और" opens Google Account Sign-In sheet!
 * - Small Neon Green AI logo icon at top-right to open the Gemini AI Chat Box.
 * - Centered Neon Green AJMERI DOWNLOADER title.
 * - Single pill search bar with grey download/paste arrow, "Paste link here", and Neon Green circular search button.
 * - Auto-pasted copied links show a crisp live preview card RIGHT BELOW the search bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    urlInput: String,
    analyzerState: AnalyzerUiState,
    authState: AuthUiState,
    onUrlChange: (String) -> Unit,
    onClearUrl: () -> Unit,
    onDismissPreview: () -> Unit,
    onAnalyzeClick: () -> Unit,
    onBatchQueueClick: (String) -> Unit,
    onDownloadAnalyzed: (AnalyzedMedia, String) -> Unit,
    onAddAnalyzedToQueue: (AnalyzedMedia, String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenStatusSaver: () -> Unit = {},
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = LocalAjmeriColors.current.isDark
    val bgColor = MaterialTheme.colorScheme.background
    val topTabs = listOf(
        stringResource(R.string.top_tab_discover),
        stringResource(R.string.top_tab_youtube),
        stringResource(R.string.top_tab_music),
        stringResource(R.string.top_tab_more)
    )
    var selectedTopTab by rememberSaveable { mutableIntStateOf(0) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var pendingSearchQuery by remember { mutableStateOf<String?>(null) }

    fun submitQuery() {
        val raw = urlInput.trim()
        if (raw.isEmpty()) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = runCatching {
                cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
            }.getOrNull()
            if (!clipText.isNullOrEmpty()) {
                onUrlChange(clipText)
            }
            return
        }
        val validUrls = UrlSecurityValidator.extractValidUrlsFromText(raw)
        if (validUrls.size >= 2) {
            onBatchQueueClick(raw)
            onOpenDownloads()
        } else if (validUrls.size == 1 || raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
            pendingSearchQuery = null
            onAnalyzeClick()
        } else {
            pendingSearchQuery = raw
            showSearchSheet = true
        }
    }

    if (selectedTopTab == 3) {
        BackHandler { selectedTopTab = 0 }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (!isDark && selectedTopTab != 3) {
            SubtleTopMediaWatermark(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .align(Alignment.TopCenter)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))

            // Top row: 4 evenly spaced tabs + small Neon Green AI logo icon on the far right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top
                ) {
                    topTabs.forEachIndexed { index, label ->
                        val isSelected = selectedTopTab == index
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    selectedTopTab = index
                                }
                                .padding(vertical = 8.dp)
                                .testTag("top_tab_$index")
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onBackground else IconGrey,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSelected) BrandYellow else Color.Transparent)
                            )
                        }
                    }
                }

                // Small Neon Green AI logo icon button (taps open AI Chat Box)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(BrandYellow)
                        .clickable(onClick = onOpenAssistant)
                        .testTag("home_ai_logo_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Open AI Assistant",
                        tint = TextDark,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (selectedTopTab == 3) {
                MorePlatformsDirectory(
                    onPasteAndAnalyze = { pasted ->
                        selectedTopTab = 0
                        onUrlChange(pasted)
                        onAnalyzeClick()
                    },
                    onOpenSettingsStatusSaver = onOpenStatusSaver,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
            Spacer(Modifier.weight(0.22f))

            // Centered bold NEON GREEN brand title
            Text(
                text = stringResource(R.string.brand_wordmark),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                letterSpacing = (-0.5).sp,
                color = BrandYellow,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("brand_title_text")
            )

            Spacer(Modifier.height(30.dp))

            // Single rounded white pill search bar with NEON GREEN circular search button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .height(60.dp)
                    .testTag("main_search_bar_container"),
                shape = RoundedCornerShape(50),
                color = if (isDark) MaterialTheme.colorScheme.surface else PureWhite,
                border = BorderStroke(
                    1.2.dp,
                    if (isDark) MaterialTheme.colorScheme.outline else BorderGrey
                ),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left small grey download arrow (taps paste from clipboard & preview)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = runCatching {
                                    cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                }.getOrNull()
                                if (!clipText.isNullOrEmpty()) {
                                    onUrlChange(clipText)
                                    val validUrls = UrlSecurityValidator.extractValidUrlsFromText(clipText)
                                    if (validUrls.size == 1) onAnalyzeClick()
                                }
                            }
                            .testTag("paste_url_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = "Paste link",
                            tint = IconGrey,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (urlInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                color = IconGrey,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = urlInput,
                            onValueChange = onUrlChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(BrandYellow),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submitQuery() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_input_field")
                        )
                    }

                    if (urlInput.isNotEmpty()) {
                        IconButton(onClick = onDismissPreview) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = IconGrey, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Right NEON GREEN circular search button with crisp black magnifying glass
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(BrandYellow)
                            .clickable { submitQuery() }
                            .testTag("analyze_link_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search or analyze link",
                            tint = TextDark,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Inline LIVE PREVIEW directly below search bar (only visible when a copied/submitted link is being analyzed)
            AnimatedVisibility(
                visible = analyzerState !is AnalyzerUiState.Idle,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
            ) {
                InlineMediaPreviewCard(
                    analyzerState = analyzerState,
                    onDownload = { media ->
                        onDownloadAnalyzed(media, "Original")
                        onOpenDownloads()
                    },
                    onQueue = { media ->
                        onAddAnalyzedToQueue(media, "Original")
                        onOpenDownloads()
                    },
                    onOpenOfficial = { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    onDismiss = onDismissPreview
                )
            }

            Spacer(Modifier.weight(0.78f))
            }
        }
    }

    // Account Sign-In Sheet when tapping "और" (More) tab
    if (showAccountSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showAccountSheet = false
                selectedTopTab = 0
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Account & More",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                when (authState) {
                    is AuthUiState.SignedIn -> {
                        val acc = authState.account
                        if (!acc.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = acc.photoUrl,
                                contentDescription = acc.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = BrandYellowDeep,
                                modifier = Modifier.size(64.dp)
                            )
                        }
                        Text(acc.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(acc.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                    is AuthUiState.Loading -> {
                        CircularProgressIndicator(color = BrandYellow)
                        Text("Connecting Google Account…", style = MaterialTheme.typography.bodyMedium)
                    }
                    else -> {
                        Icon(
                            Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = BrandYellowDeep,
                            modifier = Modifier.size(60.dp)
                        )
                        Text(
                            text = "Sign in with your Google account to personalize Ajmeri Downloader. Social media passwords are never collected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (authState is AuthUiState.Error) {
                            Text(
                                text = authState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                        Button(
                            onClick = onSignInClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandYellow,
                                contentColor = TextDark
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("account_sign_in_button")
                        ) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Plain-text search helper sheet
    if (showSearchSheet && pendingSearchQuery != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val query = pendingSearchQuery.orEmpty()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val targetLabel = when (selectedTopTab) {
            1 -> "YouTube"
            2 -> "YouTube Music"
            else -> "Web Search"
        }
        val targetUrl = when (selectedTopTab) {
            1 -> "https://www.youtube.com/results?search_query=$encoded"
            2 -> "https://music.youtube.com/search?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
        ModalBottomSheet(
            onDismissRequest = { showSearchSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Search \"$query\"", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Paste a direct authorized media link (MP4, MP3, JPG, PNG) to download directly to your mobile Gallery, or open this search in $targetLabel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showSearchSheet = false
                            onClearUrl()
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) { Text("Clear") }
                    Button(
                        onClick = {
                            showSearchSheet = false
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open $targetLabel", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineMediaPreviewCard(
    analyzerState: AnalyzerUiState,
    onDownload: (AnalyzedMedia) -> Unit,
    onQueue: (AnalyzedMedia) -> Unit,
    onOpenOfficial: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalAjmeriColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, BrandYellow),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inline_link_preview_card")
    ) {
        when (analyzerState) {
            is AnalyzerUiState.Loading -> {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = BrandYellow, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text("Loading media preview…", style = MaterialTheme.typography.bodyMedium)
                }
            }

            is AnalyzerUiState.Error -> {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unsupported (${analyzerState.code})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        Text(analyzerState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                    }
                }
            }

            is AnalyzerUiState.Success -> {
                val media = analyzerState.media
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!media.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = media.thumbnailUrl,
                                contentDescription = media.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 76.dp, height = 56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            CdDiscAvatar(mediaType = media.mediaKind.name, isSpinning = false, size = 50.dp)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(media.platform.badge, BrandYellow)
                                StatusPill(media.mediaKind.label.uppercase(), extras.success)
                            }
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    media.author?.let { append("$it · ") }
                                    if (media.fileSizeBytes > 0L) append(Formatters.formatBytes(media.fileSizeBytes))
                                    else append(media.mimeType)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss preview", modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BrandYellowSoft.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (media.isDirectDownloadAuthorized) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (media.isDirectDownloadAuthorized) BrandYellowDeep else extras.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = media.policyMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextDark
                        )
                    }

                    if (media.isDirectDownloadAuthorized) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onQueue(media) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f).testTag("add_to_queue_button")
                            ) {
                                Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Queue")
                            }
                            Button(
                                onClick = { onDownload(media) },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1.25f).testTag("download_now_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Download", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Button(
                            onClick = { onOpenOfficial(media.officialViewUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = TextDark),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().testTag("open_official_link_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open on ${media.platform.displayName}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun SubtleTopMediaWatermark(modifier: Modifier = Modifier) {
    val tiles: List<Pair<ImageVector, Color>> = remember {
        listOf(
            Icons.Rounded.Videocam to DecoBlue,
            Icons.Rounded.MusicNote to DecoPink,
            Icons.Rounded.ChatBubbleOutline to DecoGreen,
            Icons.Rounded.PlayArrow to DecoOrange,
            Icons.Rounded.Image to DecoPurple,
            Icons.Rounded.GraphicEq to DecoCyan,
            Icons.Rounded.Share to DecoBlue,
            Icons.Rounded.Link to DecoPink,
            Icons.Rounded.Download to DecoGreen,
        )
    }
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .rotate(-12f)
                .alpha(0.11f),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            for (row in 0..2) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.padding(start = if (row % 2 == 0) 0.dp else 44.dp)
                ) {
                    for (col in 0..4) {
                        val (icon, tint) = tiles[(row * 5 + col) % tiles.size]
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(tint.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to PureWhite.copy(alpha = 0.10f),
                        0.60f to PureWhite.copy(alpha = 0.65f),
                        1.0f to PureWhite
                    )
                )
        )
    }
}
