package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.PushHistoryEntity
import com.example.ui.components.FileZBrandMark
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AiZeroScreen
import com.example.ui.screens.ApkInstallerDialog
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PushScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.screens.TermuxScreen
import com.example.utils.ApkInstallStage
import com.example.utils.LogExporter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileZApp(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedFolders by viewModel.savedFolders.collectAsStateWithLifecycle()
    val pushHistory by viewModel.pushHistory.collectAsStateWithLifecycle()
    val shareHistory by viewModel.shareHistory.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingExportEntry by remember { mutableStateOf<PushHistoryEntity?>(null) }
    var showMoreMenuSheet by remember { mutableStateOf(false) }

    val secondaryMenuTabs = remember {
        listOf(AppTab.SIMULATOR, AppTab.SHARE, AppTab.HISTORY, AppTab.ACCOUNT)
    }

    BackHandler(enabled = uiState.activeTab != AppTab.FILES && !showMoreMenuSheet) {
        viewModel.selectTab(AppTab.FILES)
    }

    // Automatically re-check storage/notification/APK permissions and check GitHub Actions builds on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshStoragePermissionState()
                viewModel.refreshNotificationPermissionState()
                viewModel.refreshApkInstallPermission()
                viewModel.checkApkInstallOutcome()
                viewModel.checkAllReposForSuccessfulBuilds(forceImmediate = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Detect completed APK install/update immediately via system package broadcast
    DisposableEffect(
        uiState.apkInstallSession?.stage,
        uiState.apkInstallSession?.packageName
    ) {
        val session = uiState.apkInstallSession
        if (session?.stage == ApkInstallStage.INSTALLING) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val pkg = intent?.data?.schemeSpecificPart
                    viewModel.checkApkInstallOutcome(installedPackageName = pkg)
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        } else {
            onDispose { }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.shareIntentEvents.collect { chooserIntent ->
            runCatching {
                context.startActivity(chooserIntent)
            }.onFailure {
                snackbarHostState.showSnackbar("Tiada aplikasi penerima ditemui untuk berkongsi item ini.")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.apkConfirmIntentEvents.collect { confirmIntent ->
            runCatching {
                context.startActivity(confirmIntent)
            }.onFailure {
                runCatching {
                    context.startActivity(Intent(confirmIntent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure { err ->
                    viewModel.onApkInstallLaunchFailed(
                        err.localizedMessage ?: "Gagal membuka dialog pengesahan pemasangan Android."
                    )
                }
            }
        }
    }

    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onFolderPicked(uri)
        }
    }

    val openFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onStandaloneFilesPicked(uris)
        }
    }

    val sharePickFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addPickedFilesToShare(uris)
        }
    }

    val sharePickFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.addPickedFolderToShare(uri)
        }
    }

    val exportLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportLogsToUri(uri, pendingExportEntry)
        }
        pendingExportEntry = null
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshStoragePermissionState()
    }

    val allFilesSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshStoragePermissionState()
    }

    val apkUnknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshApkInstallPermission()
    }

    val apkSystemInstallerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onApkInstallActivityResult(resultOk = result.resultCode == Activity.RESULT_OK)
    }

    val launchApkSystemInstaller: () -> Unit = {
        val intent = viewModel.prepareApkInstallIntent(forResult = true)
        if (intent != null) {
            viewModel.markApkInstallLaunched()
            runCatching {
                apkSystemInstallerLauncher.launch(intent)
            }.onFailure { err ->
                viewModel.onApkInstallLaunchFailed(err.localizedMessage)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshNotificationPermissionState()
        if (granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Notifikasi build GitHub Actions dibenarkan.")
            }
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshNotificationPermissionState()
        }
    }

    val requestStorageAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                allFilesSettingsLauncher.launch(viewModel.buildManageAllFilesIntent())
            }.onFailure {
                runCatching {
                    allFilesSettingsLauncher.launch(viewModel.buildFallbackManageAllFilesIntent())
                }.onFailure {
                    scope.launch {
                        snackbarHostState.showSnackbar("Sila aktifkan Akses Semua Fail dalam Tetapan aplikasi.")
                    }
                }
            }
        } else {
            legacyStoragePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    val openExternalUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Tidak dapat membuka pautan.") }
        }
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("File Z Text", text))
        scope.launch { snackbarHostState.showSnackbar("Disalin ke papan keratan.") }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    val primaryCompactTabs = listOf(
                        AppTab.FILES,
                        AppTab.TERMUX,
                        AppTab.AI_ZERO,
                        AppTab.PUSH
                    )
                    val isMenuSelected = uiState.activeTab in secondaryMenuTabs

                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp
                    ) {
                        primaryCompactTabs.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        stagedCount = uiState.stagedFiles.size,
                                        shareCount = uiState.shareQueue.size
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                        NavigationBarItem(
                            selected = isMenuSelected,
                            onClick = { showMoreMenuSheet = true },
                            icon = {
                                val icon = if (isMenuSelected) Icons.Rounded.Apps else Icons.Outlined.Apps
                                if (uiState.shareQueue.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ) {
                                                Text(uiState.shareQueue.size.toString())
                                            }
                                        }
                                    ) {
                                        Icon(icon, contentDescription = "Menu")
                                    }
                                } else {
                                    Icon(icon, contentDescription = "Menu")
                                }
                            },
                            label = {
                                Text(
                                    text = if (isMenuSelected) uiState.activeTab.label else "Menu",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("nav_menu")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        header = {
                            FileZBrandMark(
                                size = 38.dp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0))
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = uiState.activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            stagedCount = uiState.stagedFiles.size,
                                            shareCount = uiState.shareQueue.size
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Crossfade(
                        targetState = uiState.activeTab,
                        label = "tab_crossfade",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 820.dp)
                    ) { tab ->
                        when (tab) {
                            AppTab.FILES -> FilesScreen(
                                uiState = uiState,
                                savedFolders = savedFolders,
                                onRequestStoragePermission = requestStorageAccess,
                                onSwitchToLocalStorage = viewModel::switchToLocalStorage,
                                onPickFolder = { openFolderLauncher.launch(null) },
                                onPickStandaloneFiles = { openFilesLauncher.launch(arrayOf("*/*")) },
                                onOpenSavedFolder = viewModel::openSavedFolder,
                                onRemoveSavedFolder = viewModel::removeSavedFolder,
                                onRemoveStandaloneFile = viewModel::removeStagedFile,
                                onLocalNodeClick = viewModel::onLocalNodeClick,
                                onToggleSelectLocalNode = viewModel::toggleLocalNodeSelection,
                                onLocalBreadcrumbClick = viewModel::navigateToLocalBreadcrumb,
                                onSafNodeClick = viewModel::navigateIntoSafFolder,
                                onToggleSelectSafNode = viewModel::toggleSafNodeSelection,
                                onSafBreadcrumbClick = viewModel::navigateToSafBreadcrumb,
                                onSelectAll = viewModel::selectAllVisibleNodes,
                                onClearSelection = viewModel::clearCurrentSelection,
                                onNavigateUp = viewModel::navigateUpDirectory,
                                onRefresh = viewModel::refreshCurrentDirectory,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSortChange = viewModel::updateSortOption,
                                onToggleHidden = viewModel::toggleShowHiddenInBrowser,
                                onCreateFolder = viewModel::createNewFolder,
                                onCreateFile = viewModel::createNewFile,
                                onRenameLocalNode = viewModel::renameLocalNode,
                                onDeleteLocalNode = viewModel::deleteLocalNode,
                                onRenameSafNode = viewModel::renameSafNode,
                                onDeleteSafNode = viewModel::deleteSafNode,
                                onPreviewLocalNode = viewModel::openLocalPreview,
                                onPreviewSafNode = viewModel::openSafPreview,
                                onSimulateLocalNode = { node ->
                                    if (node.isDirectory) viewModel.simulateLocalFolder(node.file)
                                    else viewModel.openLocalFileInSimulator(node)
                                },
                                onSimulateSafNode = { node ->
                                    if (node.isDirectory) viewModel.simulateSafFolderNode(node)
                                    else viewModel.openSafFileInSimulator(node)
                                },
                                onSimulateCurrentFolder = viewModel::simulateCurrentBrowserFolder,
                                onClosePreview = viewModel::closePreview,
                                onStageAndPush = viewModel::stageAndGoToPush,
                                onStageAndShare = viewModel::stageSelectionToShare,
                                onShareLocalNode = viewModel::addLocalNodeToShare,
                                onShareSafNode = viewModel::addSafNodeToShare,
                                onSelectStorageScope = viewModel::setStorageAnalysisScope,
                                onRefreshStorageAnalysis = { viewModel.refreshStorageAnalysis() },
                                onToggleDarkMode = viewModel::toggleDarkMode
                            )

                            AppTab.TERMUX -> TermuxScreen(
                                termuxState = uiState.termuxState,
                                onCommandInputChange = viewModel::updateTermuxCommandInput,
                                onExecuteCommand = viewModel::executeTermuxCommand,
                                onExtraKey = viewModel::handleTermuxExtraKey,
                                onModeChange = viewModel::setTermuxMode,
                                onClearTerminal = viewModel::clearTermuxTerminal,
                                onSelectWorkspaceFile = viewModel::selectTermuxWorkspaceFile,
                                onCreateWorkspaceFile = viewModel::createTermuxWorkspaceFile,
                                onEditorCodeChange = viewModel::updateTermuxEditorCode,
                                onSaveAndRunEditorCode = viewModel::saveAndRunTermuxEditorCode,
                                onPushActiveFile = viewModel::pushActiveTermuxFile,
                                onWebConsoleLog = viewModel::appendTermuxWebConsoleLog
                            )

                            AppTab.AI_ZERO -> AiZeroScreen(
                                uiState = uiState,
                                catalogModels = viewModel.llamaCppEngine.catalogModels,
                                selectedModel = viewModel.activeLlamaModel(),
                                onSelectModel = viewModel::selectLlamaModel,
                                onDownloadModel = viewModel::downloadLlamaModel,
                                onLoadLocalGguf = { file -> viewModel.loadLocalGgufIntoInApkServer(file.path) },
                                onDeleteLocalGguf = viewModel::deleteLocalGguf,
                                onScanLocalGguf = viewModel::scanLocalGgufFiles,
                                onEndpointChange = viewModel::updateLlamaEndpoint,
                                onToggleInApkServer = viewModel::toggleInApkLlamaServer,
                                onCheckServerHealth = viewModel::checkLlamaServerHealth,
                                onUnloadModel = viewModel::unloadInApkLlamaModel,
                                onUpdateInApkConfig = viewModel::updateInApkLlamaConfig,
                                onSetIdleAutoSleep = viewModel::setIdleAutoSleep,
                                onCommitStyleChange = viewModel::updateAiCommitStyle,
                                onCommitContextNoteChange = viewModel::updateAiCommitContextNote,
                                onGenerateConciseCommit = { viewModel.generateConciseCommitWithAiZero(false) },
                                onApplyCommitToPush = viewModel::applyGeneratedCommitToPush,
                                onSendCopilotPrompt = viewModel::sendAiZeroCopilotPrompt,
                                onClearChat = viewModel::clearAiZeroChat,
                                onCopyText = copyToClipboard
                            )

                            AppTab.SIMULATOR -> SimulatorScreen(
                                uiState = uiState,
                                onSetFolderMode = viewModel::setSimFolderMode,
                                onSelectLanguageSample = viewModel::selectSimLanguageSample,
                                onCodeChange = viewModel::updateSimCode,
                                onRunSimulation = viewModel::runCurrentSimCode,
                                onScanCurrentFolder = viewModel::simulateCurrentBrowserFolder,
                                onPickProjectFile = viewModel::selectProjectFileForSimulation,
                                onLiveConsoleLog = viewModel::appendSimLiveConsoleLog
                            )

                            AppTab.SHARE -> ShareScreen(
                                uiState = uiState,
                                shareHistory = shareHistory,
                                onPickFilesToShare = { sharePickFilesLauncher.launch(arrayOf("*/*")) },
                                onPickFolderToShare = { sharePickFolderLauncher.launch(null) },
                                onGoToStorageBrowser = { viewModel.selectTab(AppTab.FILES) },
                                onImportStagedToShare = viewModel::importStagedFilesToShare,
                                onRemoveShareItem = viewModel::removeShareQueueItem,
                                onClearShareQueue = viewModel::clearShareQueue,
                                onShareSingleItem = viewModel::shareSingleItem,
                                onShareAllQueue = viewModel::shareAllQueue,
                                onToggleWebShare = viewModel::toggleWebShareServer,
                                onEnsureQrWebShare = viewModel::ensureQrWebShareStarted,
                                onCopyUrl = copyToClipboard,
                                onOpenUrl = openExternalUrl,
                                onReshareHistory = viewModel::reshareFromHistory,
                                onDeleteShareHistory = viewModel::deleteShareHistory,
                                onClearShareHistory = viewModel::clearShareHistory,
                                onSetWifiDirectBand = viewModel::setWifiDirectBand,
                                onSetWifiDirectCloseRange = viewModel::setWifiDirectCloseRange,
                                onScanWifiDirectPeers = viewModel::scanWifiDirectPeers,
                                onSelectWifiDirectPeer = viewModel::selectWifiDirectPeer,
                                onStartWifiDirectSim = viewModel::startWifiDirectSimulation,
                                onTogglePauseWifiDirectSim = viewModel::togglePauseWifiDirectSimulation,
                                onResetWifiDirectSim = viewModel::resetWifiDirectSimulation
                            )

                            AppTab.PUSH -> PushScreen(
                                uiState = uiState,
                                onGoToAccount = { viewModel.selectTab(AppTab.ACCOUNT) },
                                onGoToFiles = { viewModel.selectTab(AppTab.FILES) },
                                onPickFolder = { openFolderLauncher.launch(null) },
                                onPickStandaloneFiles = { openFilesLauncher.launch(arrayOf("*/*")) },
                                onSetCreateNewMode = viewModel::setCreateNewRepoMode,
                                onNewRepoNameChange = viewModel::updateNewRepoName,
                                onNewRepoDescChange = viewModel::updateNewRepoDescription,
                                onIsPrivateChange = viewModel::updateIsPrivateRepo,
                                onSelectExistingRepo = viewModel::selectExistingRepo,
                                onRefreshRepos = viewModel::refreshRepos,
                                onBranchChange = viewModel::updateBranchName,
                                onRemotePrefixChange = viewModel::updateRemotePrefix,
                                onOpenPushFolderPicker = viewModel::openPushFolderPicker,
                                onClosePushFolderPicker = viewModel::closePushFolderPicker,
                                onNavigatePushFolderPicker = viewModel::navigatePushFolderPicker,
                                onNavigatePushFolderPickerUp = viewModel::navigatePushFolderPickerUp,
                                onSelectPushFolderPickerBranch = viewModel::selectPushFolderPickerBranch,
                                onCreateFolderInPushPicker = viewModel::createFolderInPushPicker,
                                onConfirmPushFolderLocation = viewModel::confirmPushFolderLocation,
                                onCommitMessageChange = viewModel::updateCommitMessage,
                                onToggleExcludeGit = viewModel::updateExcludeGit,
                                onToggleExcludeBuild = viewModel::updateExcludeBuild,
                                onToggleExcludeNodeModules = viewModel::updateExcludeNodeModules,
                                onToggleIncludeHidden = viewModel::updateIncludeHidden,
                                onStartPush = viewModel::startOneProcessPush,
                                onCancelPush = viewModel::cancelPush,
                                onRemoveStagedFile = viewModel::removeStagedFile,
                                onClearStagedFiles = viewModel::clearStagedFiles,
                                onOpenUrl = openExternalUrl,
                                onCopyUrl = copyToClipboard,
                                onSetPushSubTab = viewModel::setPushSubTab,
                                onRepoSearchChange = viewModel::updateRepoSearchQuery,
                                onOpenRemoteRepo = viewModel::openRemoteRepo,
                                onCloseRemoteRepo = viewModel::closeRemoteRepo,
                                onSelectRemoteBranch = viewModel::selectRemoteBranch,
                                onNavigateRemoteIntoDir = viewModel::navigateRemoteIntoDir,
                                onNavigateRemoteToPath = viewModel::navigateRemoteToPath,
                                onNavigateRemoteUp = viewModel::navigateRemoteUp,
                                onRefreshRemoteDir = viewModel::refreshRemoteDirectory,
                                onOpenRemoteFilePreview = { item -> viewModel.openRemoteFilePreview(item, startInEditMode = false) },
                                onEditRemoteFile = { item -> viewModel.openRemoteFilePreview(item, startInEditMode = true) },
                                onCloseRemoteFilePreview = viewModel::closeRemoteFilePreview,
                                onToggleRemotePreviewEditMode = viewModel::setRemotePreviewEditMode,
                                onUploadToRemoteLocation = viewModel::prepareUploadToCurrentRemoteLocation,
                                onCreateRemoteFolder = viewModel::createRemoteFolder,
                                onCreateRemoteFile = viewModel::createRemoteFile,
                                onUpdateRemoteFile = viewModel::updateRemoteFileContent,
                                onDeleteRemoteFile = viewModel::deleteRemoteFileItem,
                                onDeleteRemoteFolder = viewModel::deleteRemoteFolderItem,
                                onDeleteRemoteRepo = viewModel::deleteRemoteRepo,
                                onOpenRepoCommits = viewModel::openRepoCommitHistory,
                                onOpenFileCommits = viewModel::openFileCommitHistory,
                                onCloseCommits = viewModel::closeCommitHistory,
                                onRefreshCommits = viewModel::refreshCommitHistory,
                                onOpenRepoStats = viewModel::openRepoStats,
                                onCloseRepoStats = viewModel::closeRepoStats,
                                onRefreshRepoStats = viewModel::refreshRepoStats,
                                onOpenRepoActions = viewModel::openGitHubActions,
                                onOpenRepoActionsByFullName = viewModel::openGitHubActionsByFullName,
                                onCloseRepoActions = viewModel::closeGitHubActions,
                                onRefreshRepoActions = { viewModel.refreshGitHubActions() },
                                onCheckActionsBuildsNow = { viewModel.checkAllReposForSuccessfulBuilds(forceImmediate = true) },
                                onDismissActionsAlert = viewModel::dismissActionsAlert,
                                onToggleActionsNotifications = viewModel::toggleActionsNotifications,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onToggleActionsAutoExtract = viewModel::toggleActionsAutoExtract,
                                onToggleExpandActionsRun = viewModel::toggleExpandWorkflowRun,
                                onDownloadArtifact = viewModel::downloadGitHubArtifact,
                                onOpenDownloadedArtifactFile = viewModel::openDownloadedArtifactFile,
                                onShareDownloadedArtifactFile = viewModel::shareDownloadedArtifactFile,
                                onBrowseArtifactFolder = viewModel::openArtifactFolderInFilesTab,
                                onDirectRepoNameChange = viewModel::updateDirectRepoName,
                                onDirectRepoDescChange = viewModel::updateDirectRepoDescription,
                                onDirectRepoPrivateChange = viewModel::updateDirectRepoPrivate,
                                onDirectRepoAutoInitChange = viewModel::updateDirectRepoAutoInit,
                                onDirectRepoGitignoreChange = viewModel::updateDirectRepoGitignore,
                                onCreateRepoDirectly = viewModel::createGitHubRepoDirectly,
                                onGenerateAiCommit = { viewModel.generateConciseCommitWithAiZero(applyDirectlyToPush = true) },
                                onOpenAiZero = { viewModel.selectTab(AppTab.AI_ZERO) }
                            )

                            AppTab.HISTORY -> HistoryScreen(
                                history = pushHistory,
                                selectedHistory = uiState.selectedHistoryForLogs,
                                selectedFileLogs = uiState.selectedHistoryFileLogs,
                                isLoadingFileLogs = uiState.isLoadingFileLogs,
                                onInspectHistory = viewModel::openHistoryFileLogs,
                                onCloseInspect = viewModel::closeHistoryFileLogs,
                                onOpenUrl = openExternalUrl,
                                onCopyUrl = copyToClipboard,
                                onExportAllLogs = {
                                    pendingExportEntry = null
                                    exportLogLauncher.launch(LogExporter.defaultExportFileName())
                                },
                                onExportEntryLogs = { entry ->
                                    pendingExportEntry = entry
                                    val prefix = "FileZ_${entry.repoFullName.replace('/', '_')}"
                                    exportLogLauncher.launch(LogExporter.defaultExportFileName(prefix))
                                },
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearAllHistory
                            )

                            AppTab.ACCOUNT -> AccountScreen(
                                uiState = uiState,
                                onTokenInputChange = viewModel::updateTokenInput,
                                onVerifyToken = { viewModel.verifyAndSaveToken() },
                                onDisconnectToken = viewModel::disconnectToken,
                                onUpdateDefaultBranch = viewModel::updateDefaultBranch,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onToggleExcludeGit = viewModel::updateExcludeGit,
                                onToggleExcludeBuild = viewModel::updateExcludeBuild,
                                onToggleExcludeNodeModules = viewModel::updateExcludeNodeModules,
                                onToggleIncludeHidden = viewModel::updateIncludeHidden,
                                onDirectRepoNameChange = viewModel::updateDirectRepoName,
                                onDirectRepoDescChange = viewModel::updateDirectRepoDescription,
                                onDirectRepoPrivateChange = viewModel::updateDirectRepoPrivate,
                                onDirectRepoAutoInitChange = viewModel::updateDirectRepoAutoInit,
                                onDirectRepoGitignoreChange = viewModel::updateDirectRepoGitignore,
                                onCreateRepoDirectly = viewModel::createGitHubRepoDirectly,
                                onOpenCreatedRepo = viewModel::openDirectCreatedRepo,
                                onCopyUrl = copyToClipboard,
                                onOpenUrl = openExternalUrl
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMoreMenuSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMoreMenuSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Modul Lain File Z Manager",
                    style = MaterialTheme.typography.titleMedium
                )
                secondaryMenuTabs.forEach { tab ->
                    val selected = uiState.activeTab == tab
                    Surface(
                        onClick = {
                            viewModel.selectTab(tab)
                            showMoreMenuSheet = false
                        },
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("menu_item_${tab.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            TabIconWithBadge(
                                tab = tab,
                                selected = selected,
                                stagedCount = uiState.stagedFiles.size,
                                shareCount = uiState.shareQueue.size
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = tab.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = when (tab) {
                                        AppTab.SIMULATOR -> "Analisis folder & jalankan simulasi 7 bahasa"
                                        AppTab.SHARE -> "ShareMe QR, WebShare & Wi-Fi Direct"
                                        AppTab.HISTORY -> "Log aktiviti muat naik, padam & eksport teks"
                                        AppTab.ACCOUNT -> "Token GitHub, cipta repo & tema gelap/cerah"
                                        else -> ""
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    val activeApkSession = uiState.apkInstallSession
    if (activeApkSession != null) {
        val canLaunch = remember(activeApkSession.packageName, activeApkSession.stage) {
            activeApkSession.packageName.isNotBlank() &&
                viewModel.canLaunchInstalledApk(activeApkSession.packageName)
        }
        ApkInstallerDialog(
            session = activeApkSession,
            canLaunchInstalledApp = canLaunch,
            onInstallClick = launchApkSystemInstaller,
            onUseSessionInstaller = viewModel::startApkSessionInstall,
            onUseSystemInstaller = launchApkSystemInstaller,
            onGrantPermissionClick = {
                runCatching {
                    apkUnknownSourcesLauncher.launch(viewModel.buildApkUnknownSourcesIntent())
                }.onFailure {
                    scope.launch {
                        snackbarHostState.showSnackbar("Sila benarkan 'Pasang aplikasi tidak diketahui' dalam Tetapan.")
                    }
                }
            },
            onCheckInstallStatus = {
                viewModel.checkApkInstallOutcome(showPendingToast = true)
            },
            onMarkInstalledManually = viewModel::markApkInstalledManually,
            onDeleteApkYes = viewModel::confirmDeleteInstalledApk,
            onKeepApkNo = viewModel::keepInstalledApk,
            onLaunchInstalledApp = viewModel::launchInstalledApkApp,
            onRetry = launchApkSystemInstaller,
            onDismiss = viewModel::closeApkInstaller
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    stagedCount: Int,
    shareCount: Int
) {
    val icon = when (tab) {
        AppTab.FILES -> if (selected) Icons.Rounded.FolderOpen else Icons.Outlined.FolderOpen
        AppTab.TERMUX -> if (selected) Icons.Rounded.Terminal else Icons.Outlined.Terminal
        AppTab.AI_ZERO -> if (selected) Icons.Rounded.SmartToy else Icons.Outlined.SmartToy
        AppTab.PUSH -> if (selected) Icons.Rounded.CloudUpload else Icons.Outlined.CloudUpload
        AppTab.SIMULATOR -> if (selected) Icons.Rounded.Code else Icons.Outlined.Code
        AppTab.SHARE -> if (selected) Icons.Rounded.Share else Icons.Outlined.Share
        AppTab.HISTORY -> if (selected) Icons.Rounded.History else Icons.Outlined.History
        AppTab.ACCOUNT -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }
    val badgeCount = when (tab) {
        AppTab.PUSH -> stagedCount
        AppTab.SHARE -> shareCount
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
