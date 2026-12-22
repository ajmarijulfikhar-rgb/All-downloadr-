package com.example

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.AppContainer
import com.example.ui.AjmeriViewModel
import com.example.ui.components.ClipboardPromptBanner
import com.example.ui.screens.AdminHealthScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AjmeriDownloaderTheme
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.HairlineGrey
import com.example.ui.theme.IconGrey
import java.util.Locale

enum class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DOWNLOAD("download", R.string.nav_download, Icons.Rounded.Search, Icons.Rounded.Search),
    PLAY("play", R.string.nav_play, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

enum class SecondaryOverlay {
    NONE,
    PLAYER,
    ASSISTANT,
    ADMIN
}

class MainActivity : ComponentActivity() {
    private lateinit var appContainer: AppContainer
    private var incomingSharedUrl = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        appContainer = AppContainer(applicationContext)
        extractSharedUrl(intent)

        setContent {
            val vm: AjmeriViewModel = viewModel(factory = AjmeriViewModel.Factory(appContainer))
            val prefs by vm.preferences.collectAsStateWithLifecycle()

            val useDark = when (prefs.themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !useDark
                    controller.isAppearanceLightNavigationBars = !useDark
                }
            }

            // Live localized Context wrapper (supports en, hi, ur, ar)
            val baseContext = LocalContext.current
            val localizedContext = remember(baseContext, prefs.languageCode) {
                val locale = Locale.forLanguageTag(prefs.languageCode)
                Locale.setDefault(locale)
                val config = Configuration(baseContext.resources.configuration)
                config.setLocale(locale)
                config.setLayoutDirection(locale)
                baseContext.createConfigurationContext(config)
            }
            val layoutDir = if (prefs.languageCode in setOf("ur", "ar")) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides layoutDir
            ) {
                AjmeriDownloaderTheme(themeMode = prefs.themeMode) {
                    AjmeriAppShell(
                        viewModel = vm,
                        sharedUrl = incomingSharedUrl.value,
                        onSharedUrlConsumed = { incomingSharedUrl.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedUrl(intent)
    }

    private fun extractSharedUrl(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                incomingSharedUrl.value = sharedText.trim()
            }
        }
    }
}

@Composable
private fun AjmeriAppShell(
    viewModel: AjmeriViewModel,
    sharedUrl: String?,
    onSharedUrlConsumed: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val analyzerState by viewModel.analyzerState.collectAsStateWithLifecycle()
    val allDownloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val queuedDownloads by viewModel.queuedDownloads.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val failedDownloads by viewModel.failedDownloads.collectAsStateWithLifecycle()
    val isQueueRunning by viewModel.isQueueRunning.collectAsStateWithLifecycle()
    val clipboardCandidate by viewModel.clipboardCandidate.collectAsStateWithLifecycle()
    val selectedPlayerItem by viewModel.selectedPlayerItem.collectAsStateWithLifecycle()
    val healthReport by viewModel.healthReport.collectAsStateWithLifecycle()
    val isHealthChecking by viewModel.isHealthChecking.collectAsStateWithLifecycle()
    val errorLogs by viewModel.errorLogs.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreamingText by viewModel.chatStreamingText.collectAsStateWithLifecycle()
    val isChatLoading by viewModel.isChatLoading.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val trashedDownloads by viewModel.trashedDownloads.collectAsStateWithLifecycle()
    val vaultDownloads by viewModel.vaultDownloads.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(BottomNavTab.DOWNLOAD) }
    var openStatusSaverOnSettings by rememberSaveable { mutableStateOf(false) }
    var overlay by rememberSaveable { mutableStateOf(SecondaryOverlay.NONE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(sharedUrl) {
        if (!sharedUrl.isNullOrBlank()) {
            currentTab = BottomNavTab.DOWNLOAD
            overlay = SecondaryOverlay.NONE
            viewModel.analyzeUrl(sharedUrl)
            onSharedUrlConsumed()
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeToast()
    }

    // Smart Clipboard Detection (foreground-only)
    DisposableEffect(lifecycleOwner, prefs.clipboardDetectionEnabled) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        fun inspectClipboard() {
            if (!prefs.clipboardDetectionEnabled) return
            val clipText = runCatching {
                clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
            }.getOrNull()
            viewModel.onClipboardTextObserved(clipText)
        }
        val clipListener = ClipboardManager.OnPrimaryClipChangedListener { inspectClipboard() }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                inspectClipboard()
            }
        }
        if (prefs.clipboardDetectionEnabled) {
            clipboard?.addPrimaryClipChangedListener(clipListener)
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
            inspectClipboard()
        }
        onDispose {
            clipboard?.removePrimaryClipChangedListener(clipListener)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    val pendingBadgeCount = queuedDownloads.size + activeDownloads.size

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (overlay == SecondaryOverlay.NONE) {
                MinimalThreeTabBottomBar(
                    currentTab = currentTab,
                    badgeCount = pendingBadgeCount,
                    onSelectTab = { currentTab = it }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (overlay) {
                SecondaryOverlay.ADMIN -> AdminHealthScreen(
                    preferences = prefs,
                    healthReport = healthReport,
                    isChecking = isHealthChecking,
                    errorLogs = errorLogs,
                    onRunHealthCheck = viewModel::runHealthCheck,
                    onSetRateLimit = viewModel::setRateLimit,
                    onSetTimeoutSeconds = viewModel::setTimeoutSeconds,
                    onSetMaxConcurrent = viewModel::setMaxConcurrent,
                    onSetMaxFileSizeMb = viewModel::setMaxFileSizeMb,
                    onSaveBackendUrl = viewModel::setAuthorizedBackendUrl,
                    onClearErrorLogs = viewModel::clearErrorLogs,
                    exportLogsJson = viewModel::exportSanitizedLogsJson,
                    onBack = { overlay = SecondaryOverlay.NONE }
                )

                SecondaryOverlay.PLAYER -> Column(modifier = Modifier.fillMaxSize()) {
                    androidx.activity.compose.BackHandler { overlay = SecondaryOverlay.NONE }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.IconButton(onClick = { overlay = SecondaryOverlay.NONE }) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "वापस"
                            )
                        }
                        Text("मीडिया प्लेयर", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    PlayerScreen(
                        selectedItem = selectedPlayerItem,
                        completedItems = completedDownloads,
                        onSelectItem = viewModel::openInPlayer,
                        modifier = Modifier.weight(1f)
                    )
                }

                SecondaryOverlay.ASSISTANT -> AssistantScreen(
                    messages = chatMessages,
                    streamingText = chatStreamingText,
                    isLoading = isChatLoading,
                    onSendMessage = viewModel::sendChatMessage,
                    onClearChat = viewModel::clearChatConversation,
                    onBack = { overlay = SecondaryOverlay.NONE }
                )

                SecondaryOverlay.NONE -> when (currentTab) {
                    BottomNavTab.DOWNLOAD -> HomeScreen(
                        urlInput = urlInput,
                        analyzerState = analyzerState,
                        authState = authState,
                        onUrlChange = viewModel::onUrlInputChange,
                        onClearUrl = viewModel::clearUrlInput,
                        onDismissPreview = viewModel::dismissPreview,
                        onAnalyzeClick = viewModel::analyzeCurrentUrl,
                        onBatchQueueClick = { raw -> viewModel.addBatchUrlsToQueue(raw) },
                        onDownloadAnalyzed = viewModel::downloadAnalyzed,
                        onAddAnalyzedToQueue = viewModel::addAnalyzedToQueue,
                        onOpenDownloads = {
                            currentTab = BottomNavTab.PLAY
                        },
                        onOpenAssistant = { overlay = SecondaryOverlay.ASSISTANT },
                        onOpenStatusSaver = {
                            openStatusSaverOnSettings = true
                            currentTab = BottomNavTab.SETTINGS
                        },
                        onSignInClick = { viewModel.signInWithGoogle(context) },
                        onSignOutClick = { viewModel.signOut() }
                    )

                    BottomNavTab.PLAY -> DownloadsScreen(
                        queuedItems = queuedDownloads,
                        activeItems = activeDownloads,
                        completedItems = completedDownloads,
                        failedItems = failedDownloads,
                        allItems = allDownloads,
                        isQueueRunning = isQueueRunning,
                        sequentialMode = prefs.sequentialQueueMode,
                        onToggleQueueRunning = viewModel::toggleQueueRunning,
                        onAddBatchUrls = viewModel::addBatchUrlsToQueue,
                        onClearQueued = viewModel::clearQueued,
                        onMoveQueueItem = viewModel::moveQueueItem,
                        onStartItemNow = viewModel::startItemNow,
                        onPauseItem = viewModel::pauseItem,
                        onResumeItem = viewModel::resumeItem,
                        onRetryItem = viewModel::retryItem,
                        onCancelItem = viewModel::cancelItem,
                        onTrashItem = { id -> viewModel.moveToTrash(id) },
                        onLockInVault = { id -> viewModel.setVaultLocked(id, true) },
                        onSaveToGallery = { item -> viewModel.saveItemToGallery(item) },
                        onPlayItem = { item ->
                            viewModel.openInPlayer(item)
                            overlay = SecondaryOverlay.PLAYER
                        },
                        onExportToSaf = viewModel::exportItemToSaf,
                        getContentUri = viewModel::getContentUri
                    )

                    BottomNavTab.SETTINGS -> SettingsScreen(
                        preferences = prefs,
                        allDownloads = allDownloads,
                        trashedDownloads = trashedDownloads,
                        vaultDownloads = vaultDownloads,
                        authState = authState,
                        openStatusSaverInitially = openStatusSaverOnSettings,
                        onStatusSaverOpened = { openStatusSaverOnSettings = false },
                        onSetTheme = viewModel::setThemeMode,
                        onSetLanguage = viewModel::setLanguageCode,
                        onSetQuality = viewModel::setDefaultQuality,
                        onSetSafLocation = viewModel::setSafLocation,
                        onSetClipboardDetection = viewModel::setClipboardDetection,
                        onSetSequentialQueue = viewModel::setSequentialQueueMode,
                        onSetAutoStartQueue = viewModel::setAutoStartQueue,
                        onClearHistory = viewModel::clearHistory,
                        onRestoreItem = viewModel::restoreFromTrash,
                        onDeletePermanent = { id -> viewModel.deleteItem(id, true) },
                        onMoveToTrash = viewModel::moveToTrash,
                        onEmptyTrash = viewModel::emptyTrash,
                        onUnlockVaultItem = { id -> viewModel.setVaultLocked(id, false) },
                        onSetVaultPin = viewModel::setVaultPin,
                        onPlayItem = { item ->
                            viewModel.openInPlayer(item)
                            overlay = SecondaryOverlay.PLAYER
                        },
                        onCleanCache = { onDone -> viewModel.cleanAppCache(onDone) },
                        onSignInClick = { viewModel.signInWithGoogle(context) },
                        onSignOutClick = { viewModel.signOut() },
                        onOpenDownloads = {
                            currentTab = BottomNavTab.PLAY
                        },
                        onOpenAssistant = { overlay = SecondaryOverlay.ASSISTANT },
                        onOpenAdminConsole = {
                            viewModel.runHealthCheck()
                            overlay = SecondaryOverlay.ADMIN
                        }
                    )
                }
            }

            // Floating clipboard prompt only appears after a valid media link is copied
            ClipboardPromptBanner(
                candidateUrl = clipboardCandidate,
                onAnalyze = {
                    currentTab = BottomNavTab.DOWNLOAD
                    overlay = SecondaryOverlay.NONE
                    viewModel.acceptClipboardCandidateAndAnalyze()
                },
                onQueue = {
                    viewModel.acceptClipboardCandidateToQueue()
                    currentTab = BottomNavTab.PLAY
                    overlay = SecondaryOverlay.NONE
                },
                onDismiss = viewModel::dismissClipboardCandidate,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/**
 * Clean white 3-tab bottom bar matching the reference screenshot:
 * 1. डाउनलोड करें (Search icon)
 * 2. चलाएँ (Video play stack outline icon)
 * 3. सेटिंग्स (Settings gear outline icon)
 */
@Composable
private fun MinimalThreeTabBottomBar(
    currentTab: BottomNavTab,
    badgeCount: Int,
    onSelectTab: (BottomNavTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 0.75.dp, color = HairlineGrey)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val tint = if (selected) MaterialTheme.colorScheme.onSurface else IconGrey
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(tab) }
                            .padding(vertical = 6.dp)
                            .testTag("nav_tab_${tab.route}")
                    ) {
                        if (tab == BottomNavTab.PLAY && badgeCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(containerColor = BrandYellow, contentColor = MaterialTheme.colorScheme.onPrimary) {
                                        Text("$badgeCount")
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                    tint = tint,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = tint,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
