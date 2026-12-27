package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiMessageRole
import com.example.data.ai.AiZeroMessage
import com.example.data.ai.CommitStyle
import com.example.data.ai.InApkLlamaState
import com.example.data.ai.LlamaCppEngine
import com.example.data.ai.LlamaCppModel
import com.example.data.ai.LlamaServerStatus
import com.example.data.ai.LocalGgufFile
import com.example.data.ai.LocalLlamaServer
import com.example.data.files.BreadcrumbItem
import com.example.data.files.DeviceStorageAnalysis
import com.example.data.files.FilePreviewResult
import com.example.data.files.FileSortOption
import com.example.data.files.IgnoreRules
import com.example.data.files.LocalFileNode
import com.example.data.files.LocalStorageManager
import com.example.data.files.QuickStorageFolder
import com.example.data.files.SafFileManager
import com.example.data.files.SafNode
import com.example.data.files.StagedFile
import com.example.data.files.StorageAnalysisScope
import com.example.data.files.StorageStats
import com.example.data.local.AppDatabase
import com.example.data.local.PushFileLogEntity
import com.example.data.local.PushHistoryEntity
import com.example.data.local.SavedFolderEntity
import com.example.data.local.SecureTokenStore
import com.example.data.local.ShareHistoryEntity
import com.example.data.share.LocalWebShareServer
import com.example.data.share.SharePackageHelper
import com.example.data.share.ShareQueueItem
import com.example.data.share.WebShareServerState
import com.example.data.share.WifiDirectBand
import com.example.data.share.WifiDirectItemProgress
import com.example.data.share.WifiDirectPeer
import com.example.data.share.WifiDirectSimState
import com.example.data.share.WifiDirectTransferPhase
import androidx.core.content.FileProvider
import com.example.data.remote.ArtifactDownloadResult
import com.example.data.remote.DownloadedArtifactFile
import com.example.data.remote.GitHubArtifact
import com.example.data.remote.GitHubArtifactDownloader
import com.example.data.remote.GitHubClient
import com.example.data.remote.GitHubCommitListItem
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubWorkflowRun
import com.example.ui.screens.ActionsBuildAlert
import com.example.ui.screens.ArtifactDownloadProgress
import com.example.utils.GitHubActionsNotifier
import com.example.data.repository.AuthenticatedAccount
import com.example.data.repository.GitHubPushRepository
import com.example.data.repository.PushLogEntry
import com.example.data.repository.PushLogLevel
import com.example.data.repository.PushProgressSnapshot
import com.example.data.repository.PushRequestConfig
import com.example.data.repository.PushStage
import com.example.data.repository.PushSuccessResult
import com.example.data.repository.RepoStatisticsResult
import com.example.data.simulator.CodeSimulatorEngine
import com.example.data.simulator.FolderSimulationSummary
import com.example.data.simulator.SimLanguage
import com.example.data.simulator.SimRunResult
import com.example.data.simulator.SimulatedProjectFile
import com.example.data.termux.TermuxEngine
import com.example.data.termux.TermuxFileItem
import com.example.data.termux.TermuxLineStyle
import com.example.data.termux.TermuxOutputLine
import com.example.data.termux.TermuxUiState
import com.example.data.termux.TermuxWorkspaceMode
import com.example.ui.screens.TermuxExtraKey
import com.example.utils.ApkInstallCallbackEvent
import com.example.utils.ApkInstallEventBus
import com.example.utils.ApkInstallSession
import com.example.utils.ApkInstallSessionManager
import com.example.utils.ApkInstallStage
import com.example.utils.ApkInstallerHelper
import com.example.utils.FormatUtils
import com.example.utils.LogExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab(val label: String) {
    FILES("Fail"),
    TERMUX("Termux"),
    AI_ZERO("Ai zer0"),
    PUSH("Push"),
    SIMULATOR("Simulasi"),
    SHARE("Kongsi"),
    HISTORY("Log"),
    ACCOUNT("Tetapan")
}

enum class BrowserSource {
    LOCAL_STORAGE,
    SAF_TREE
}

data class PreviewTarget(
    val name: String,
    val sizeBytes: Long,
    val mimeType: String
)

data class FileZUiState(
    val activeTab: AppTab = AppTab.FILES,
    val isDarkMode: Boolean = true,

    // Auth & Token (ghp_...)
    val tokenInput: String = "",
    val hasSavedToken: Boolean = false,
    val isVerifyingToken: Boolean = false,
    val tokenError: String? = null,
    val account: AuthenticatedAccount? = null,
    val userRepos: List<GitHubRepo> = emptyList(),
    val isLoadingRepos: Boolean = false,

    // Browser Source
    val browserSource: BrowserSource = BrowserSource.LOCAL_STORAGE,

    // Direct Phone Storage Explorer (/storage/emulated/0)
    val hasStoragePermission: Boolean = false,
    val storageStats: StorageStats = StorageStats(0L, 0L),
    val storageAnalysis: DeviceStorageAnalysis? = null,
    val storageAnalysisScope: StorageAnalysisScope = StorageAnalysisScope.DEVICE,
    val isAnalyzingStorage: Boolean = false,
    val quickFolders: List<QuickStorageFolder> = emptyList(),
    val localCurrentDirPath: String = "",
    val localBreadcrumbs: List<BreadcrumbItem> = emptyList(),
    val localNodes: List<LocalFileNode> = emptyList(),
    val selectedLocalPaths: Set<String> = emptySet(),
    val showHiddenInBrowser: Boolean = true,

    // SAF Tree Explorer (optional alternative)
    val currentTreeUri: Uri? = null,
    val currentTreeName: String = "",
    val breadcrumbs: List<BreadcrumbItem> = emptyList(),
    val currentNodes: List<SafNode> = emptyList(),
    val selectedNodeIds: Set<String> = emptySet(),

    // Shared Explorer State
    val isLoadingDir: Boolean = false,
    val searchQuery: String = "",
    val sortOption: FileSortOption = FileSortOption.NAME,
    val standaloneFiles: List<StagedFile> = emptyList(),
    val stagedFiles: List<StagedFile> = emptyList(),
    val stagedSourceLabel: String = "",
    val isStagingFiles: Boolean = false,
    val stagedScanStatus: String = "",

    // Ignore rules
    val ignoreRules: IgnoreRules = IgnoreRules(),

    // Unified Preview Modal
    val previewTarget: PreviewTarget? = null,
    val previewResult: FilePreviewResult? = null,
    val isLoadingPreview: Boolean = false,

    // Push config (one-process repo create + push)
    val createNewRepo: Boolean = true,
    val newRepoName: String = "",
    val newRepoDescription: String = "",
    val isPrivateRepo: Boolean = false,
    val selectedExistingRepo: GitHubRepo? = null,
    val branchName: String = "main",
    val defaultBranch: String = "main",
    val remotePrefix: String = "",
    val commitMessage: String = "Initial commit via File Z Manager",
    val showPushFolderPicker: Boolean = false,
    val pushFolderPickerPath: String = "",
    val pushFolderPickerItems: List<GitHubContentItem> = emptyList(),
    val pushFolderPickerBranches: List<String> = emptyList(),
    val isLoadingPushFolderPicker: Boolean = false,
    val isCreatingInPushFolderPicker: Boolean = false,
    val pushFolderPickerError: String? = null,

    // Direct Repo Creator Module (Account / Repo Explorer)
    val directRepoName: String = "",
    val directRepoDescription: String = "",
    val directRepoPrivate: Boolean = false,
    val directRepoAutoInit: Boolean = true,
    val directRepoGitignore: String? = null,
    val isCreatingDirectRepo: Boolean = false,
    val directRepoError: String? = null,
    val lastCreatedDirectRepo: GitHubRepo? = null,

    // Push execution state
    val isPushing: Boolean = false,
    val pushProgress: PushProgressSnapshot = PushProgressSnapshot(PushStage.IDLE, 0f, 0, 0, ""),
    val pushLogs: List<PushLogEntry> = emptyList(),
    val lastPushSuccess: PushSuccessResult? = null,
    val lastPushError: String? = null,

    // Existing GitHub Repo Explorer & Delete
    val pushSubTab: Int = 0, // 0 = Upload / Push, 1 = Repo GitHub
    val repoSearchQuery: String = "",
    val browsingRepo: GitHubRepo? = null,
    val browsingBranch: String = "main",
    val browsingBranches: List<String> = emptyList(),
    val browsingPath: String = "",
    val remoteItems: List<GitHubContentItem> = emptyList(),
    val isLoadingRemote: Boolean = false,
    val isMutatingRemote: Boolean = false,
    val remoteError: String? = null,
    val remotePreviewItem: GitHubContentItem? = null,
    val remotePreviewContent: String? = null,
    val remotePreviewIsEditable: Boolean = false,
    val remotePreviewEditMode: Boolean = false,
    val remotePreviewEditError: String? = null,
    val isLoadingRemotePreview: Boolean = false,

    // GitHub Commit History Viewer (Repo or File)
    val commitHistoryRepo: GitHubRepo? = null,
    val commitHistoryBranch: String = "main",
    val commitHistoryPath: String? = null,
    val commitHistoryItems: List<GitHubCommitListItem> = emptyList(),
    val isLoadingCommitHistory: Boolean = false,
    val commitHistoryError: String? = null,

    // GitHub Repository Statistics
    val statsRepo: GitHubRepo? = null,
    val statsBranch: String = "main",
    val repoStatsResult: RepoStatisticsResult? = null,
    val isLoadingRepoStats: Boolean = false,
    val repoStatsError: String? = null,

    // GitHub Actions Build Notifications & Artifact Downloads
    val actionsRepo: GitHubRepo? = null,
    val actionsRuns: List<GitHubWorkflowRun> = emptyList(),
    val actionsRepoArtifacts: List<GitHubArtifact> = emptyList(),
    val actionsRunArtifactsMap: Map<Long, List<GitHubArtifact>> = emptyMap(),
    val actionsLoadingRunArtifactsIds: Set<Long> = emptySet(),
    val actionsExpandedRunId: Long? = null,
    val isLoadingActions: Boolean = false,
    val actionsError: String? = null,
    val actionsNotificationsEnabled: Boolean = true,
    val hasNotificationPermission: Boolean = true,
    val actionsAutoExtractZip: Boolean = true,
    val actionsActiveDownload: ArtifactDownloadProgress? = null,
    val actionsDownloadedResults: Map<Long, ArtifactDownloadResult> = emptyMap(),
    val actionsBuildAlerts: List<ActionsBuildAlert> = emptyList(),
    val isCheckingActionsBackground: Boolean = false,

    // Activity Log per-file inspection
    val selectedHistoryForLogs: PushHistoryEntity? = null,
    val selectedHistoryFileLogs: List<PushFileLogEntity> = emptyList(),
    val isLoadingFileLogs: Boolean = false,

    // Multi-language Code & Folder Simulator
    val simFolderMode: Boolean = false,
    val simLanguage: SimLanguage = SimLanguage.KOTLIN,
    val simSourceName: String = CodeSimulatorEngine.sampleFileName(SimLanguage.KOTLIN),
    val simCode: String = CodeSimulatorEngine.sampleCode(SimLanguage.KOTLIN),
    val simSiblingAssets: Map<String, String> = emptyMap(),
    val simRunResult: SimRunResult? = null,
    val simFolderSummary: FolderSimulationSummary? = null,
    val simIsScanningFolder: Boolean = false,
    val simLiveConsoleLogs: List<String> = emptyList(),

    // ShareMe-style Reshare Queue, QR WebShare & Wi-Fi Direct Simulation
    val shareQueue: List<ShareQueueItem> = emptyList(),
    val isPreparingShare: Boolean = false,
    val shareProgressMessage: String = "",
    val webShareState: WebShareServerState = WebShareServerState(),
    val wifiDirectSim: WifiDirectSimState = WifiDirectSimState(),

    // Ai zer0 (llama.cpp Copilot Replacement + Concise Commit Generator)
    val selectedLlamaModelId: String = "qwen25-coder-0.5b",
    val localGgufFiles: List<LocalGgufFile> = emptyList(),
    val isScanningGguf: Boolean = false,
    val downloadingGgufModelId: String? = null,
    val downloadingGgufProgress: Float = 0f,
    val llamaEndpointInput: String = LlamaServerStatus.DEFAULT_LLAMA_ENDPOINT,
    val llamaServerStatus: LlamaServerStatus = LlamaServerStatus(),
    val inApkLlamaState: InApkLlamaState = InApkLlamaState(),
    val isCheckingLlamaHealth: Boolean = false,
    val aiCommitStyle: CommitStyle = CommitStyle.CONVENTIONAL,
    val aiCommitContextNote: String = "",
    val isGeneratingCommit: Boolean = false,
    val lastGeneratedCommit: String = "",
    val lastGeneratedCommitSource: String = "",
    val aiZeroMessages: List<AiZeroMessage> = listOf(
        AiZeroMessage(
            id = "ai_welcome",
            role = AiMessageRole.SYSTEM,
            content = "Ai zer0 berjalan terus dengan pelayan llama.cpp terbina di dalam APK (127.0.0.1:8080) tanpa perlu sambung ke Termux luar. Muat turun atau muatkan fail .gguf di tab Model untuk Copilot & penjana commit.",
            modelTag = "llama.cpp APK"
        )
    ),
    val isAiThinking: Boolean = false,

    // Authentic Termux Terminal + Live Coding & Output Workspace
    val termuxState: TermuxUiState = TermuxUiState(),

    // Built-in Red-Black-Green APK Installer
    val apkInstallSession: ApkInstallSession? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val tokenStore = SecureTokenStore(application)
    private val safManager = SafFileManager(application)
    private val localStorageManager = LocalStorageManager(application)
    private val db = AppDatabase.getInstance(application)
    private val dao = db.dao()

    private val apiService = GitHubClient.createService { tokenStore.getToken() }
    private val repository = GitHubPushRepository(apiService, safManager, dao)
    private val artifactDownloader = GitHubArtifactDownloader(
        context = application,
        tokenProvider = { tokenStore.getToken() }
    )
    private val sharePackageHelper = SharePackageHelper(application, safManager)
    val llamaCppEngine = LlamaCppEngine(application)
    private val termuxEngine = TermuxEngine(application, llamaCppEngine)
    private val webShareServer = LocalWebShareServer(
        context = application,
        packageHelper = sharePackageHelper,
        itemsProvider = { _uiState.value.shareQueue },
        onTransferLogged = { log ->
            _uiState.update { state ->
                val updated = (listOf(log) + state.webShareState.transferLogs).take(50)
                state.copy(webShareState = state.webShareState.copy(transferLogs = updated))
            }
        }
    )

    private val _uiState = MutableStateFlow(
        FileZUiState(
            isDarkMode = tokenStore.isDarkMode(defaultValue = true),
            ignoreRules = IgnoreRules(
                excludeGit = tokenStore.shouldExcludeGit(),
                excludeBuild = tokenStore.shouldExcludeBuild(),
                excludeNodeModules = tokenStore.shouldExcludeNodeModules(),
                includeHidden = tokenStore.shouldIncludeHiddenFiles()
            ),
            showHiddenInBrowser = tokenStore.shouldIncludeHiddenFiles(),
            defaultBranch = tokenStore.getDefaultBranch(),
            branchName = tokenStore.getDefaultBranch(),
            actionsNotificationsEnabled = tokenStore.isActionsNotificationsEnabled(),
            hasNotificationPermission = GitHubActionsNotifier.hasNotificationPermission(application)
        )
    )
    val uiState: StateFlow<FileZUiState> = _uiState.asStateFlow()

    val localLlamaServer: LocalLlamaServer = LocalLlamaServer { st ->
        _uiState.update { cur ->
            val updatedStatus = if (!st.isServerRunning) {
                LlamaServerStatus(
                    endpoint = st.endpointUrl,
                    isOnline = false,
                    isInApkServer = true,
                    isModelLoaded = false,
                    loadedModelId = "",
                    latencyMs = 0L,
                    statusDetail = st.lastAutoSleepMessage
                        ?: "Mod standby jimat RAM (berjalan automatik bila diperlukan)"
                )
            } else {
                cur.llamaServerStatus
            }
            cur.copy(
                inApkLlamaState = st,
                llamaServerStatus = updatedStatus,
                llamaEndpointInput = if (st.isServerRunning) st.endpointUrl else cur.llamaEndpointInput
            )
        }
    }

    val savedFolders: StateFlow<List<SavedFolderEntity>> = dao.observeSavedFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pushHistory: StateFlow<List<PushHistoryEntity>> = dao.observePushHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shareHistory: StateFlow<List<ShareHistoryEntity>> = dao.observeShareHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _toastEvents = MutableSharedFlow<String>()
    val toastEvents = _toastEvents.asSharedFlow()

    private val _shareIntentEvents = MutableSharedFlow<Intent>()
    val shareIntentEvents = _shareIntentEvents.asSharedFlow()

    private val _apkConfirmIntentEvents = MutableSharedFlow<Intent>(extraBufferCapacity = 8)
    val apkConfirmIntentEvents = _apkConfirmIntentEvents.asSharedFlow()

    private var pushJob: Job? = null
    private var stagingJob: Job? = null
    private var wifiDirectSimJob: Job? = null
    private var storageAnalysisJob: Job? = null
    private var ggufDownloadJob: Job? = null
    private var actionsMonitorJob: Job? = null
    private var actionsDownloadJob: Job? = null
    private var pendingDeepLinkActionsRepo: String? = null
    private var pendingDeepLinkActionsRunId: Long? = null

    init {
        GitHubActionsNotifier.ensureChannel(application)
        val existingToken = tokenStore.getToken()
        if (!existingToken.isNullOrBlank()) {
            _uiState.update { it.copy(tokenInput = existingToken, hasSavedToken = true) }
            verifyAndSaveToken(existingToken, silent = true)
        }
        refreshStoragePermissionState()
        initAiZeroAndTermux()
        observeApkInstallEvents()
    }

    fun selectTab(tab: AppTab) {
        val prevTab = _uiState.value.activeTab
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.PUSH && _uiState.value.account != null && _uiState.value.userRepos.isEmpty()) {
            refreshRepos()
        }
        val st = localLlamaServer.currentState
        if (st.isServerRunning && st.isIdleAutoSleepEnabled) {
            if (prevTab == AppTab.AI_ZERO && tab != AppTab.AI_ZERO &&
                !_uiState.value.isAiThinking && !_uiState.value.isGeneratingCommit
            ) {
                localLlamaServer.scheduleIdleSleep(15_000L)
            } else if (tab == AppTab.AI_ZERO) {
                localLlamaServer.scheduleIdleSleep(st.idleTimeoutSeconds * 1000L)
            }
        }
    }

    fun toggleDarkMode() {
        val next = !_uiState.value.isDarkMode
        tokenStore.saveDarkModePreference(next)
        _uiState.update { it.copy(isDarkMode = next) }
    }

    // ---- Direct Phone Storage Permission & Browsing ----

    fun buildManageAllFilesIntent(): Intent = localStorageManager.buildManageAllFilesIntent()

    fun buildFallbackManageAllFilesIntent(): Intent = localStorageManager.buildFallbackManageAllFilesIntent()

    fun refreshStoragePermissionState() {
        val granted = localStorageManager.hasAllFilesAccess()
        val wasGranted = _uiState.value.hasStoragePermission
        val stats = localStorageManager.getStorageStats()
        val shortcuts = if (granted) localStorageManager.getQuickFolders() else emptyList()
        val rootPath = localStorageManager.getStorageRoot().absolutePath

        _uiState.update { state ->
            val currentPath = if (state.localCurrentDirPath.isBlank()) rootPath else state.localCurrentDirPath
            state.copy(
                hasStoragePermission = granted,
                storageStats = stats,
                quickFolders = shortcuts,
                localCurrentDirPath = currentPath
            )
        }

        if (granted && (!wasGranted || _uiState.value.localNodes.isEmpty())) {
            val dir = File(_uiState.value.localCurrentDirPath.ifBlank { rootPath })
            loadLocalDirectory(if (dir.exists() && dir.isDirectory) dir else File(rootPath))
        }
        if (granted && _uiState.value.storageAnalysis == null) {
            refreshStorageAnalysis()
        }
    }

    fun setStorageAnalysisScope(scope: StorageAnalysisScope) {
        _uiState.update { it.copy(storageAnalysisScope = scope) }
        refreshStorageAnalysis(scope)
    }

    fun refreshStorageAnalysis(scope: StorageAnalysisScope = _uiState.value.storageAnalysisScope) {
        storageAnalysisJob?.cancel()
        storageAnalysisJob = viewModelScope.launch {
            val state = _uiState.value
            val stats = localStorageManager.getStorageStats()
            _uiState.update { it.copy(isAnalyzingStorage = true, storageStats = stats) }

            val result: DeviceStorageAnalysis = when {
                state.browserSource == BrowserSource.SAF_TREE && state.currentTreeUri != null -> {
                    val items = state.currentNodes.filterNot { it.isDirectory }.map {
                        Triple(it.name, it.sizeBytes, it.mimeType)
                    }
                    val dirCount = state.currentNodes.count { it.isDirectory }
                    LocalStorageManager.buildAnalysisFromItems(
                        scope = StorageAnalysisScope.CURRENT_FOLDER,
                        scopeLabel = state.currentTreeName.ifBlank { "Folder SAF" },
                        totalCapacityBytes = stats.totalBytes,
                        freeBytes = stats.freeBytes,
                        items = items,
                        folderCount = dirCount
                    )
                }
                !state.hasStoragePermission -> {
                    val items = state.stagedFiles.map { Triple(it.name, it.sizeBytes, it.mimeType) }
                    LocalStorageManager.buildAnalysisFromItems(
                        scope = scope,
                        scopeLabel = "Storan Peranti",
                        totalCapacityBytes = stats.totalBytes,
                        freeBytes = stats.freeBytes,
                        items = items,
                        folderCount = 0
                    )
                }
                scope == StorageAnalysisScope.CURRENT_FOLDER -> {
                    val currentDir = File(
                        state.localCurrentDirPath.ifBlank { localStorageManager.getStorageRoot().absolutePath }
                    )
                    localStorageManager.analyzeStorage(
                        rootDir = currentDir,
                        scope = StorageAnalysisScope.CURRENT_FOLDER,
                        scopeLabel = currentDir.name.ifBlank { "Folder Semasa" },
                        maxFiles = 12_000,
                        maxDurationMs = 1_800L
                    )
                }
                else -> {
                    localStorageManager.analyzeStorage(
                        rootDir = localStorageManager.getStorageRoot(),
                        scope = StorageAnalysisScope.DEVICE,
                        scopeLabel = "Storan Peranti Android",
                        maxFiles = 20_000,
                        maxDurationMs = 2_500L
                    )
                }
            }

            _uiState.update {
                it.copy(
                    isAnalyzingStorage = false,
                    storageAnalysis = result,
                    storageStats = stats
                )
            }
        }
    }

    fun switchToLocalStorage(targetPath: String? = null) {
        _uiState.update { it.copy(browserSource = BrowserSource.LOCAL_STORAGE, searchQuery = "") }
        if (!_uiState.value.hasStoragePermission) {
            refreshStoragePermissionState()
            return
        }
        val path = targetPath ?: _uiState.value.localCurrentDirPath.ifBlank {
            localStorageManager.getStorageRoot().absolutePath
        }
        val targetDir = File(path)
        if (targetDir.exists() && targetDir.isDirectory) {
            loadLocalDirectory(targetDir)
        } else {
            loadLocalDirectory(localStorageManager.getStorageRoot())
        }
    }

    fun onLocalNodeClick(node: LocalFileNode) {
        if (node.isDirectory) {
            _uiState.update { it.copy(searchQuery = "") }
            loadLocalDirectory(node.file)
        } else if (ApkInstallerHelper.isApkFileName(node.name)) {
            openApkInstallerForFile(node.file)
        } else {
            openLocalPreview(node)
        }
    }

    fun navigateToLocalBreadcrumb(index: Int) {
        val crumbs = _uiState.value.localBreadcrumbs
        if (index < 0 || index >= crumbs.size) return
        val dir = File(crumbs[index].documentId)
        _uiState.update { it.copy(searchQuery = "") }
        loadLocalDirectory(dir)
    }

    fun toggleLocalNodeSelection(node: LocalFileNode) {
        _uiState.update { state ->
            val updated = state.selectedLocalPaths.toMutableSet()
            if (!updated.add(node.path)) {
                updated.remove(node.path)
            }
            val suggestedName = if (updated.size == 1) {
                FormatUtils.sanitizeRepoName(File(updated.first()).nameWithoutExtension.ifBlank { File(updated.first()).name })
            } else {
                state.newRepoName
            }
            state.copy(
                selectedLocalPaths = updated,
                newRepoName = if (state.newRepoName.isBlank()) suggestedName else state.newRepoName
            )
        }
    }

    fun toggleShowHiddenInBrowser() {
        val next = !_uiState.value.showHiddenInBrowser
        _uiState.update { it.copy(showHiddenInBrowser = next) }
        refreshCurrentDirectory()
    }

    private fun loadLocalDirectory(directory: File) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDir = true,
                    localCurrentDirPath = directory.absolutePath,
                    localBreadcrumbs = localStorageManager.buildBreadcrumbs(directory),
                    storageStats = localStorageManager.getStorageStats()
                )
            }
            val nodes = localStorageManager.listDirectory(
                directory = directory,
                sortOption = _uiState.value.sortOption,
                showHidden = _uiState.value.showHiddenInBrowser
            )
            _uiState.update {
                it.copy(
                    isLoadingDir = false,
                    localNodes = nodes
                )
            }
            if (_uiState.value.storageAnalysisScope == StorageAnalysisScope.CURRENT_FOLDER || _uiState.value.storageAnalysis == null) {
                refreshStorageAnalysis()
            }
        }
    }

    // ---- Token & GitHub Auth ----

    fun updateTokenInput(value: String) {
        _uiState.update { it.copy(tokenInput = value, tokenError = null) }
    }

    fun verifyAndSaveToken(rawToken: String = _uiState.value.tokenInput, silent: Boolean = false) {
        val trimmed = rawToken.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(tokenError = "Sila masukkan token GitHub (ghp_...).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingToken = true, tokenError = null) }
            val previousToken = tokenStore.getToken()
            tokenStore.saveToken(trimmed)
            val result = repository.verifyToken(trimmed)
            result.onSuccess { account ->
                _uiState.update {
                    it.copy(
                        isVerifyingToken = false,
                        hasSavedToken = true,
                        account = account,
                        tokenInput = trimmed,
                        tokenError = null
                    )
                }
                if (!silent) {
                    emitToast("Berjaya disambung sebagai @${account.user.login}")
                }
                refreshRepos()
            }.onFailure { err ->
                if (!silent) {
                    if (previousToken != null && previousToken != trimmed) {
                        tokenStore.saveToken(previousToken)
                    } else if (previousToken == null) {
                        tokenStore.clearToken()
                    }
                }
                _uiState.update {
                    it.copy(
                        isVerifyingToken = false,
                        tokenError = err.localizedMessage ?: "Gagal mengesahkan token."
                    )
                }
            }
        }
    }

    fun disconnectToken() {
        tokenStore.clearToken()
        _uiState.update {
            it.copy(
                tokenInput = "",
                hasSavedToken = false,
                account = null,
                userRepos = emptyList(),
                selectedExistingRepo = null,
                tokenError = null,
                browsingRepo = null,
                browsingBranches = emptyList(),
                browsingPath = "",
                remoteItems = emptyList(),
                remoteError = null,
                remotePreviewItem = null,
                remotePreviewContent = null,
                commitHistoryRepo = null,
                commitHistoryPath = null,
                commitHistoryItems = emptyList(),
                commitHistoryError = null,
                statsRepo = null,
                repoStatsResult = null,
                repoStatsError = null,
                actionsRepo = null,
                actionsRuns = emptyList(),
                actionsRepoArtifacts = emptyList(),
                actionsRunArtifactsMap = emptyMap(),
                actionsBuildAlerts = emptyList(),
                actionsActiveDownload = null
            )
        }
        actionsMonitorJob?.cancel()
        actionsDownloadJob?.cancel()
        emitToast("Token diputuskan dari peranti.")
    }

    fun refreshRepos() {
        if (_uiState.value.account == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRepos = true) }
            repository.fetchRepos().onSuccess { repos ->
                _uiState.update { state ->
                    val keptSelection = state.selectedExistingRepo?.let { sel ->
                        repos.firstOrNull { it.id == sel.id }
                    } ?: repos.firstOrNull()
                    val keptBrowsing = state.browsingRepo?.let { cur ->
                        repos.firstOrNull { it.id == cur.id }
                    }
                    state.copy(
                        isLoadingRepos = false,
                        userRepos = repos,
                        selectedExistingRepo = keptSelection,
                        browsingRepo = keptBrowsing
                    )
                }
                val deepLinkRepo = pendingDeepLinkActionsRepo
                if (deepLinkRepo != null) {
                    val matched = repos.firstOrNull { it.fullName.equals(deepLinkRepo, ignoreCase = true) }
                    if (matched != null) {
                        val runId = pendingDeepLinkActionsRunId
                        pendingDeepLinkActionsRepo = null
                        pendingDeepLinkActionsRunId = null
                        openGitHubActions(matched, autoExpandRunId = runId)
                    }
                }
                startActionsBuildMonitor()
                checkAllReposForSuccessfulBuilds(forceImmediate = false)
            }.onFailure { err ->
                _uiState.update { it.copy(isLoadingRepos = false) }
                emitToast(err.localizedMessage ?: "Gagal memuat repositori.")
            }
        }
    }

    // ---- Direct GitHub Repository Creation (Public / Private) ----

    fun updateDirectRepoName(value: String) {
        _uiState.update { it.copy(directRepoName = value, directRepoError = null) }
    }

    fun updateDirectRepoDescription(value: String) {
        _uiState.update { it.copy(directRepoDescription = value) }
    }

    fun updateDirectRepoPrivate(isPrivate: Boolean) {
        _uiState.update { it.copy(directRepoPrivate = isPrivate) }
    }

    fun updateDirectRepoAutoInit(autoInit: Boolean) {
        _uiState.update { it.copy(directRepoAutoInit = autoInit) }
    }

    fun updateDirectRepoGitignore(template: String?) {
        _uiState.update { it.copy(directRepoGitignore = template) }
    }

    fun clearDirectRepoBanner() {
        _uiState.update { it.copy(lastCreatedDirectRepo = null, directRepoError = null) }
    }

    fun createGitHubRepoDirectly() {
        val state = _uiState.value
        if (state.account == null) {
            _uiState.update { it.copy(directRepoError = "Sila sahkan token GitHub anda terlebih dahulu.") }
            return
        }
        val cleanName = FormatUtils.sanitizeRepoName(state.directRepoName)
        if (!FormatUtils.isValidRepoName(cleanName)) {
            _uiState.update {
                it.copy(directRepoError = "Nama repositori tidak sah. Gunakan huruf, nombor, '-', '_' atau '.'.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCreatingDirectRepo = true,
                    directRepoError = null,
                    lastCreatedDirectRepo = null
                )
            }
            repository.createRepositoryDirectly(
                rawName = state.directRepoName,
                description = state.directRepoDescription,
                isPrivate = state.directRepoPrivate,
                autoInit = state.directRepoAutoInit,
                gitignoreTemplate = state.directRepoGitignore
            ).onSuccess { created ->
                _uiState.update { cur ->
                    val merged = (listOf(created) + cur.userRepos).distinctBy { it.id }
                    cur.copy(
                        isCreatingDirectRepo = false,
                        userRepos = merged,
                        selectedExistingRepo = created,
                        directRepoName = "",
                        directRepoDescription = "",
                        directRepoError = null,
                        lastCreatedDirectRepo = created
                    )
                }
                val vis = if (created.private) "Peribadi" else "Awam"
                emitToast("Repositori $vis '${created.name}' berjaya dicipta!")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCreatingDirectRepo = false,
                        directRepoError = err.localizedMessage ?: "Gagal mencipta repositori."
                    )
                }
            }
        }
    }

    fun openDirectCreatedRepo(repo: GitHubRepo) {
        _uiState.update {
            it.copy(
                activeTab = AppTab.PUSH,
                pushSubTab = 1
            )
        }
        openRemoteRepo(repo)
    }

    // ---- SAF Folder & File Manager ----

    fun onFolderPicked(uri: Uri) {
        safManager.takePersistablePermission(uri)
        val displayName = safManager.getTreeDisplayName(uri)
        val rootId = runCatching { safManager.getRootDocumentId(uri) }.getOrNull()
        if (rootId == null) {
            emitToast("Folder tidak sah atau tidak dapat diakses.")
            return
        }
        viewModelScope.launch {
            dao.upsertFolder(
                SavedFolderEntity(
                    treeUri = uri.toString(),
                    displayName = displayName,
                    lastOpenedAt = System.currentTimeMillis()
                )
            )
        }
        val suggestedRepoName = FormatUtils.sanitizeRepoName(displayName).ifEmpty { "projek-saya" }
        _uiState.update { state ->
            state.copy(
                browserSource = BrowserSource.SAF_TREE,
                currentTreeUri = uri,
                currentTreeName = displayName,
                breadcrumbs = listOf(BreadcrumbItem(rootId, displayName)),
                selectedNodeIds = emptySet(),
                newRepoName = if (state.newRepoName.isBlank()) suggestedRepoName else state.newRepoName,
                searchQuery = ""
            )
        }
        loadSafDirectory(uri, rootId, "")
        stageEntireCurrentSafFolder()
    }

    fun openSavedFolder(saved: SavedFolderEntity) {
        onFolderPicked(Uri.parse(saved.treeUri))
    }

    fun removeSavedFolder(treeUri: String) {
        viewModelScope.launch {
            dao.removeFolder(treeUri)
            if (_uiState.value.currentTreeUri?.toString() == treeUri) {
                _uiState.update {
                    it.copy(
                        browserSource = BrowserSource.LOCAL_STORAGE,
                        currentTreeUri = null,
                        currentTreeName = "",
                        breadcrumbs = emptyList(),
                        currentNodes = emptyList(),
                        selectedNodeIds = emptySet()
                    )
                }
            }
        }
    }

    fun onStandaloneFilesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val inspected = uris.mapNotNull { safManager.inspectStandaloneUri(it) }
            if (inspected.isEmpty()) {
                emitToast("Gagal membaca fail yang dipilih.")
                return@launch
            }
            _uiState.update { state ->
                val merged = (state.standaloneFiles + inspected)
                    .distinctBy { it.uri.toString() }
                val combinedStaged = (state.stagedFiles.filterNot { it.isStandalone } + merged)
                state.copy(
                    standaloneFiles = merged,
                    stagedFiles = combinedStaged,
                    stagedSourceLabel = state.stagedSourceLabel.ifBlank { "${combinedStaged.size} fail pilihan" }
                )
            }
            emitToast("${inspected.size} fail ditambah ke senarai push.")
        }
    }

    fun removeStagedFile(staged: StagedFile) {
        _uiState.update { state ->
            state.copy(
                stagedFiles = state.stagedFiles.filterNot { it.uri == staged.uri },
                standaloneFiles = state.standaloneFiles.filterNot { it.uri == staged.uri }
            )
        }
    }

    fun clearStagedFiles() {
        _uiState.update {
            it.copy(
                stagedFiles = emptyList(),
                standaloneFiles = emptyList(),
                selectedLocalPaths = emptySet(),
                selectedNodeIds = emptySet(),
                stagedSourceLabel = ""
            )
        }
    }

    fun navigateIntoSafFolder(node: SafNode) {
        val treeUri = _uiState.value.currentTreeUri ?: return
        if (!node.isDirectory) {
            openSafPreview(node)
            return
        }
        val newCrumbs = _uiState.value.breadcrumbs + BreadcrumbItem(node.documentId, node.name)
        _uiState.update { it.copy(breadcrumbs = newCrumbs, searchQuery = "") }
        loadSafDirectory(treeUri, node.documentId, node.relativePath)
    }

    fun navigateToSafBreadcrumb(index: Int) {
        val treeUri = _uiState.value.currentTreeUri ?: return
        val crumbs = _uiState.value.breadcrumbs
        if (index < 0 || index >= crumbs.size) return
        val trimmed = crumbs.take(index + 1)
        val relPath = trimmed.drop(1).joinToString("/") { it.name }
        _uiState.update { it.copy(breadcrumbs = trimmed, searchQuery = "") }
        loadSafDirectory(treeUri, trimmed.last().documentId, relPath)
    }

    fun navigateUpDirectory(): Boolean {
        val state = _uiState.value
        return when (state.browserSource) {
            BrowserSource.LOCAL_STORAGE -> {
                if (state.localBreadcrumbs.size <= 1) return false
                navigateToLocalBreadcrumb(state.localBreadcrumbs.size - 2)
                true
            }
            BrowserSource.SAF_TREE -> {
                if (state.breadcrumbs.size <= 1) return false
                navigateToSafBreadcrumb(state.breadcrumbs.size - 2)
                true
            }
        }
    }

    fun refreshCurrentDirectory() {
        val state = _uiState.value
        when (state.browserSource) {
            BrowserSource.LOCAL_STORAGE -> {
                if (!state.hasStoragePermission) {
                    refreshStoragePermissionState()
                    return
                }
                val dir = File(state.localCurrentDirPath.ifBlank { localStorageManager.getStorageRoot().absolutePath })
                if (dir.exists() && dir.isDirectory) {
                    loadLocalDirectory(dir)
                } else {
                    loadLocalDirectory(localStorageManager.getStorageRoot())
                }
            }
            BrowserSource.SAF_TREE -> {
                val treeUri = state.currentTreeUri ?: return
                val current = state.breadcrumbs.lastOrNull() ?: return
                val relPath = state.breadcrumbs.drop(1).joinToString("/") { it.name }
                loadSafDirectory(treeUri, current.documentId, relPath)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateSortOption(option: FileSortOption) {
        _uiState.update { it.copy(sortOption = option) }
        refreshCurrentDirectory()
    }

    fun toggleSafNodeSelection(node: SafNode) {
        _uiState.update { state ->
            val updated = state.selectedNodeIds.toMutableSet()
            if (!updated.add(node.documentId)) {
                updated.remove(node.documentId)
            }
            state.copy(selectedNodeIds = updated)
        }
    }

    fun selectAllVisibleNodes() {
        val state = _uiState.value
        val q = state.searchQuery.trim()
        when (state.browserSource) {
            BrowserSource.LOCAL_STORAGE -> {
                val visible = if (q.isEmpty()) state.localNodes else state.localNodes.filter { it.name.contains(q, ignoreCase = true) }
                val allSelected = visible.isNotEmpty() && visible.all { it.path in state.selectedLocalPaths }
                val next = if (allSelected) {
                    state.selectedLocalPaths - visible.map { it.path }.toSet()
                } else {
                    state.selectedLocalPaths + visible.map { it.path }.toSet()
                }
                _uiState.update { it.copy(selectedLocalPaths = next) }
            }
            BrowserSource.SAF_TREE -> {
                val visible = if (q.isEmpty()) state.currentNodes else state.currentNodes.filter { it.name.contains(q, ignoreCase = true) }
                val allSelected = visible.isNotEmpty() && visible.all { it.documentId in state.selectedNodeIds }
                val next = if (allSelected) {
                    state.selectedNodeIds - visible.map { it.documentId }.toSet()
                } else {
                    state.selectedNodeIds + visible.map { it.documentId }.toSet()
                }
                _uiState.update { it.copy(selectedNodeIds = next) }
            }
        }
    }

    fun clearCurrentSelection() {
        _uiState.update {
            if (it.browserSource == BrowserSource.LOCAL_STORAGE) {
                it.copy(selectedLocalPaths = emptySet())
            } else {
                it.copy(selectedNodeIds = emptySet())
            }
        }
    }

    fun stageAndGoToPush() {
        val state = _uiState.value
        when (state.browserSource) {
            BrowserSource.LOCAL_STORAGE -> {
                if (!state.hasStoragePermission) {
                    if (state.standaloneFiles.isNotEmpty()) {
                        _uiState.update { it.copy(stagedFiles = it.standaloneFiles, activeTab = AppTab.PUSH, pushSubTab = 0) }
                    } else {
                        emitToast("Sila beri akses storan telefon atau pilih fail.")
                    }
                    return
                }
                val baseDir = File(state.localCurrentDirPath.ifBlank { localStorageManager.getStorageRoot().absolutePath })
                val selectedPaths = state.selectedLocalPaths
                val sourceLabel = when {
                    selectedPaths.size == 1 -> File(selectedPaths.first()).name
                    selectedPaths.isNotEmpty() -> "${selectedPaths.size} item dari ${baseDir.name}"
                    else -> baseDir.name.ifBlank { "Storan" }
                }
                val suggestedRepoName = FormatUtils.sanitizeRepoName(
                    if (selectedPaths.size == 1) File(selectedPaths.first()).nameWithoutExtension.ifBlank { File(selectedPaths.first()).name }
                    else baseDir.name
                )

                stagingJob?.cancel()
                stagingJob = viewModelScope.launch {
                    _uiState.update { it.copy(isStagingFiles = true, stagedScanStatus = "Mengimbas storan telefon...") }
                    val files = localStorageManager.collectFilesRecursively(
                        selectedPaths = selectedPaths,
                        baseDirectory = baseDir,
                        rules = _uiState.value.ignoreRules
                    ) { count, relPath ->
                        if (count % 5 == 0 || count <= 10) {
                            _uiState.update { it.copy(stagedScanStatus = "$count fail · $relPath") }
                        }
                    }
                    val merged = (files + _uiState.value.standaloneFiles)
                        .distinctBy { it.uri.toString() }
                    _uiState.update {
                        it.copy(
                            isStagingFiles = false,
                            stagedScanStatus = "",
                            stagedFiles = merged,
                            stagedSourceLabel = sourceLabel,
                            newRepoName = if (it.newRepoName.isBlank() && suggestedRepoName.isNotBlank()) suggestedRepoName else it.newRepoName,
                            activeTab = AppTab.PUSH,
                            pushSubTab = 0
                        )
                    }
                    emitToast("${merged.size} fail sedia untuk di-push.")
                }
            }
            BrowserSource.SAF_TREE -> {
                stageSelectedSafNodesAndGoToPush()
            }
        }
    }

    private fun stageSelectedSafNodesAndGoToPush() {
        val state = _uiState.value
        val treeUri = state.currentTreeUri ?: return
        val selectedNodes = state.currentNodes.filter { it.documentId in state.selectedNodeIds }
        if (selectedNodes.isEmpty()) {
            stageEntireCurrentSafFolder(openPushTab = true)
            return
        }
        stagingJob?.cancel()
        stagingJob = viewModelScope.launch {
            _uiState.update { it.copy(isStagingFiles = true, stagedScanStatus = "Mengimbas item dipilih...") }
            val collected = mutableListOf<StagedFile>()
            for (node in selectedNodes) {
                collected += safManager.collectNodeRecursively(
                    treeUri = treeUri,
                    node = node,
                    rules = _uiState.value.ignoreRules
                ) { count, path ->
                    _uiState.update { it.copy(stagedScanStatus = "${collected.size + count} fail · $path") }
                }
            }
            val merged = (collected + _uiState.value.standaloneFiles)
                .distinctBy { it.uri.toString() }
            _uiState.update {
                it.copy(
                    isStagingFiles = false,
                    stagedScanStatus = "",
                    stagedFiles = merged,
                    stagedSourceLabel = "${selectedNodes.size} item dari ${state.currentTreeName}",
                    activeTab = AppTab.PUSH,
                    pushSubTab = 0
                )
            }
            emitToast("${merged.size} fail sedia untuk di-push.")
        }
    }

    private fun stageEntireCurrentSafFolder(openPushTab: Boolean = false) {
        val treeUri = _uiState.value.currentTreeUri ?: return
        stagingJob?.cancel()
        stagingJob = viewModelScope.launch {
            _uiState.update { it.copy(isStagingFiles = true, stagedScanStatus = "Mengimbas folder...") }
            val files = safManager.collectAllFilesRecursively(
                treeUri = treeUri,
                rules = _uiState.value.ignoreRules
            ) { count, path ->
                if (count % 5 == 0 || count <= 10) {
                    _uiState.update { it.copy(stagedScanStatus = "$count fail · $path") }
                }
            }
            val merged = (files + _uiState.value.standaloneFiles)
                .distinctBy { it.uri.toString() }
            _uiState.update {
                it.copy(
                    isStagingFiles = false,
                    stagedScanStatus = "",
                    stagedFiles = merged,
                    stagedSourceLabel = it.currentTreeName,
                    activeTab = if (openPushTab) AppTab.PUSH else it.activeTab,
                    pushSubTab = if (openPushTab) 0 else it.pushSubTab
                )
            }
        }
    }

    // ---- File CRUD (Works for both Local Storage & SAF!) ----

    fun createNewFolder(name: String) {
        if (name.isBlank()) return
        val state = _uiState.value
        viewModelScope.launch {
            val result = when (state.browserSource) {
                BrowserSource.LOCAL_STORAGE -> {
                    localStorageManager.createFolder(File(state.localCurrentDirPath), name)
                }
                BrowserSource.SAF_TREE -> {
                    val treeUri = state.currentTreeUri ?: return@launch
                    val parentDocId = state.breadcrumbs.lastOrNull()?.documentId ?: return@launch
                    safManager.createFolder(treeUri, parentDocId, name)
                }
            }
            result.onSuccess {
                emitToast("Folder '$name' dicipta.")
                refreshCurrentDirectory()
            }.onFailure { emitToast(it.localizedMessage ?: "Gagal mencipta folder.") }
        }
    }

    fun createNewFile(name: String, content: String) {
        if (name.isBlank()) return
        val state = _uiState.value
        viewModelScope.launch {
            val result = when (state.browserSource) {
                BrowserSource.LOCAL_STORAGE -> {
                    localStorageManager.createFile(File(state.localCurrentDirPath), name, content)
                }
                BrowserSource.SAF_TREE -> {
                    val treeUri = state.currentTreeUri ?: return@launch
                    val parentDocId = state.breadcrumbs.lastOrNull()?.documentId ?: return@launch
                    safManager.createFile(treeUri, parentDocId, name, content)
                }
            }
            result.onSuccess {
                emitToast("Fail '$name' dicipta.")
                refreshCurrentDirectory()
            }.onFailure { emitToast(it.localizedMessage ?: "Gagal mencipta fail.") }
        }
    }

    fun renameLocalNode(node: LocalFileNode, newName: String) {
        if (newName.isBlank() || newName == node.name) return
        viewModelScope.launch {
            localStorageManager.renameFile(node.file, newName)
                .onSuccess {
                    emitToast("Nama ditukar kepada '$newName'.")
                    _uiState.update { it.copy(selectedLocalPaths = it.selectedLocalPaths - node.path) }
                    refreshCurrentDirectory()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Gagal menukar nama.") }
        }
    }

    fun deleteLocalNode(node: LocalFileNode) {
        viewModelScope.launch {
            localStorageManager.deleteFileOrDir(node.file)
                .onSuccess {
                    val historyId = dao.insertPushHistory(
                        PushHistoryEntity(
                            repoFullName = "Storan Telefon",
                            repoUrl = "",
                            branch = if (node.isDirectory) "Folder" else "Fail",
                            commitSha = "",
                            commitMessage = "Padam ${if (node.isDirectory) "folder" else "fail"} tempatan '${node.name}'",
                            isNewRepo = false,
                            isPrivate = false,
                            fileCount = 1,
                            totalBytes = node.sizeBytes,
                            skippedCount = 0,
                            sourceFolderName = node.path,
                            status = "SUCCESS",
                            actionType = PushHistoryEntity.ACTION_DELETE_LOCAL
                        )
                    )
                    dao.insertPushFileLogs(
                        listOf(
                            PushFileLogEntity(
                                historyId = historyId,
                                relativePath = node.path,
                                sizeBytes = node.sizeBytes,
                                status = "SUCCESS",
                                detailMessage = "Dipadam daripada storan telefon"
                            )
                        )
                    )
                    emitToast("'${node.name}' dipadam.")
                    _uiState.update { it.copy(selectedLocalPaths = it.selectedLocalPaths - node.path) }
                    refreshCurrentDirectory()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Gagal memadam item.") }
        }
    }

    fun renameSafNode(node: SafNode, newName: String) {
        val treeUri = _uiState.value.currentTreeUri ?: return
        if (newName.isBlank() || newName == node.name) return
        viewModelScope.launch {
            safManager.renameNode(treeUri, node, newName)
                .onSuccess {
                    emitToast("Nama ditukar kepada '$newName'.")
                    refreshCurrentDirectory()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Gagal menukar nama.") }
        }
    }

    fun deleteSafNode(node: SafNode) {
        viewModelScope.launch {
            safManager.deleteNode(node)
                .onSuccess {
                    val historyId = dao.insertPushHistory(
                        PushHistoryEntity(
                            repoFullName = _uiState.value.currentTreeName.ifBlank { "Folder SAF" },
                            repoUrl = "",
                            branch = if (node.isDirectory) "Folder" else "Fail",
                            commitSha = "",
                            commitMessage = "Padam ${if (node.isDirectory) "folder" else "fail"} SAF '${node.name}'",
                            isNewRepo = false,
                            isPrivate = false,
                            fileCount = 1,
                            totalBytes = node.sizeBytes,
                            skippedCount = 0,
                            sourceFolderName = node.relativePath,
                            status = "SUCCESS",
                            actionType = PushHistoryEntity.ACTION_DELETE_LOCAL
                        )
                    )
                    dao.insertPushFileLogs(
                        listOf(
                            PushFileLogEntity(
                                historyId = historyId,
                                relativePath = node.relativePath,
                                sizeBytes = node.sizeBytes,
                                status = "SUCCESS",
                                detailMessage = "Dipadam melalui File Z Manager"
                            )
                        )
                    )
                    emitToast("'${node.name}' dipadam.")
                    _uiState.update { it.copy(selectedNodeIds = it.selectedNodeIds - node.documentId) }
                    refreshCurrentDirectory()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Gagal memadam item.") }
        }
    }

    fun openLocalPreview(node: LocalFileNode) {
        _uiState.update {
            it.copy(
                previewTarget = PreviewTarget(node.name, node.sizeBytes, node.mimeType),
                previewResult = null,
                isLoadingPreview = true
            )
        }
        viewModelScope.launch {
            val result = localStorageManager.readPreview(node)
            _uiState.update { it.copy(previewResult = result, isLoadingPreview = false) }
        }
    }

    fun openSafPreview(node: SafNode) {
        _uiState.update {
            it.copy(
                previewTarget = PreviewTarget(node.name, node.sizeBytes, node.mimeType),
                previewResult = null,
                isLoadingPreview = true
            )
        }
        viewModelScope.launch {
            val result = safManager.readPreview(node)
            _uiState.update { it.copy(previewResult = result, isLoadingPreview = false) }
        }
    }

    fun closePreview() {
        _uiState.update { it.copy(previewTarget = null, previewResult = null, isLoadingPreview = false) }
    }

    // ---- Ignore Rules ----

    fun updateExcludeGit(exclude: Boolean) {
        tokenStore.saveExcludeGit(exclude)
        _uiState.update { it.copy(ignoreRules = it.ignoreRules.copy(excludeGit = exclude)) }
    }

    fun updateExcludeBuild(exclude: Boolean) {
        tokenStore.saveExcludeBuild(exclude)
        _uiState.update { it.copy(ignoreRules = it.ignoreRules.copy(excludeBuild = exclude)) }
    }

    fun updateExcludeNodeModules(exclude: Boolean) {
        tokenStore.saveExcludeNodeModules(exclude)
        _uiState.update { it.copy(ignoreRules = it.ignoreRules.copy(excludeNodeModules = exclude)) }
    }

    fun updateIncludeHidden(include: Boolean) {
        tokenStore.saveIncludeHiddenFiles(include)
        _uiState.update {
            it.copy(
                ignoreRules = it.ignoreRules.copy(includeHidden = include),
                showHiddenInBrowser = include
            )
        }
        refreshCurrentDirectory()
    }

    // ---- Push Form ----

    fun setCreateNewRepoMode(createNew: Boolean) {
        _uiState.update { it.copy(createNewRepo = createNew, lastPushError = null) }
        if (!createNew && _uiState.value.userRepos.isEmpty()) {
            refreshRepos()
        }
    }

    fun updateNewRepoName(name: String) {
        _uiState.update { it.copy(newRepoName = name, lastPushError = null) }
    }

    fun updateNewRepoDescription(desc: String) {
        _uiState.update { it.copy(newRepoDescription = desc) }
    }

    fun updateIsPrivateRepo(isPrivate: Boolean) {
        _uiState.update { it.copy(isPrivateRepo = isPrivate) }
    }

    fun selectExistingRepo(repo: GitHubRepo) {
        _uiState.update { state ->
            val changedRepo = state.selectedExistingRepo?.id != repo.id
            state.copy(
                selectedExistingRepo = repo,
                branchName = repo.defaultBranch.ifBlank { "main" },
                remotePrefix = if (changedRepo) "" else state.remotePrefix,
                lastPushError = null
            )
        }
    }

    fun updateBranchName(branch: String) {
        _uiState.update { it.copy(branchName = branch) }
    }

    fun updateDefaultBranch(branch: String) {
        val cleaned = branch.trim().ifEmpty { "main" }
        tokenStore.saveDefaultBranch(cleaned)
        _uiState.update { it.copy(defaultBranch = cleaned, branchName = cleaned) }
        emitToast("Cawangan lalai ditetapkan kepada '$cleaned'.")
    }

    fun openHistoryFileLogs(entry: PushHistoryEntity) {
        _uiState.update {
            it.copy(
                selectedHistoryForLogs = entry,
                selectedHistoryFileLogs = emptyList(),
                isLoadingFileLogs = true
            )
        }
        viewModelScope.launch {
            val logs = dao.getFileLogsForHistory(entry.id)
            _uiState.update {
                it.copy(
                    selectedHistoryFileLogs = logs,
                    isLoadingFileLogs = false
                )
            }
        }
    }

    fun closeHistoryFileLogs() {
        _uiState.update {
            it.copy(
                selectedHistoryForLogs = null,
                selectedHistoryFileLogs = emptyList(),
                isLoadingFileLogs = false
            )
        }
    }

    fun updateRemotePrefix(prefix: String) {
        _uiState.update { it.copy(remotePrefix = prefix) }
    }

    fun openPushFolderPicker() {
        val state = _uiState.value
        val repo = state.selectedExistingRepo
        if (repo == null) {
            emitToast("Sila pilih repositori sedia ada terlebih dahulu.")
            return
        }
        val activeBranch = state.branchName.trim().ifEmpty { repo.defaultBranch.ifBlank { "main" } }
        val initialPath = FormatUtils.sanitizeRemotePrefix(state.remotePrefix)
        _uiState.update {
            it.copy(
                showPushFolderPicker = true,
                pushFolderPickerPath = initialPath,
                pushFolderPickerItems = emptyList(),
                pushFolderPickerBranches = listOf(activeBranch),
                isLoadingPushFolderPicker = true,
                pushFolderPickerError = null
            )
        }
        loadPushFolderPickerDirectory(repo, activeBranch, initialPath)
        viewModelScope.launch {
            repository.fetchRepoBranches(repo.owner.login, repo.name)
                .onSuccess { branches ->
                    if (branches.isNotEmpty() && _uiState.value.showPushFolderPicker) {
                        val merged = (listOf(activeBranch) + branches).distinct()
                        _uiState.update { it.copy(pushFolderPickerBranches = merged) }
                    }
                }
        }
    }

    fun closePushFolderPicker() {
        _uiState.update {
            it.copy(
                showPushFolderPicker = false,
                isLoadingPushFolderPicker = false,
                isCreatingInPushFolderPicker = false,
                pushFolderPickerError = null
            )
        }
    }

    fun navigatePushFolderPicker(path: String) {
        val state = _uiState.value
        val repo = state.selectedExistingRepo ?: return
        val branch = state.branchName.trim().ifEmpty { repo.defaultBranch.ifBlank { "main" } }
        val cleanPath = FormatUtils.sanitizeRemotePrefix(path)
        _uiState.update {
            it.copy(
                pushFolderPickerPath = cleanPath,
                isLoadingPushFolderPicker = true,
                pushFolderPickerError = null
            )
        }
        loadPushFolderPickerDirectory(repo, branch, cleanPath)
    }

    fun navigatePushFolderPickerUp(): Boolean {
        val current = _uiState.value.pushFolderPickerPath.trim('/')
        if (current.isEmpty()) return false
        val parent = current.substringBeforeLast('/', missingDelimiterValue = "")
        navigatePushFolderPicker(parent)
        return true
    }

    fun selectPushFolderPickerBranch(branch: String) {
        val state = _uiState.value
        val repo = state.selectedExistingRepo ?: return
        val cleanBranch = branch.trim().ifEmpty { return }
        _uiState.update {
            it.copy(
                branchName = cleanBranch,
                pushFolderPickerError = null,
                isLoadingPushFolderPicker = true
            )
        }
        loadPushFolderPickerDirectory(repo, cleanBranch, state.pushFolderPickerPath)
    }

    fun createFolderInPushPicker(folderName: String) {
        val state = _uiState.value
        val repo = state.selectedExistingRepo ?: return
        val branch = state.branchName.trim().ifEmpty { repo.defaultBranch.ifBlank { "main" } }
        if (folderName.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingInPushFolderPicker = true, pushFolderPickerError = null) }
            repository.createRemoteFolder(
                owner = repo.owner.login,
                repo = repo.name,
                currentPath = state.pushFolderPickerPath,
                rawFolderName = folderName,
                rawInitFileName = ".gitkeep",
                initContent = "",
                branch = branch,
                repoUrl = repo.htmlUrl,
                isPrivate = repo.private
            )
                .onSuccess { createdPath ->
                    _uiState.update {
                        it.copy(
                            isCreatingInPushFolderPicker = false,
                            pushFolderPickerPath = createdPath,
                            isLoadingPushFolderPicker = true
                        )
                    }
                    emitToast("Folder '$createdPath' dicipta & dipilih.")
                    loadPushFolderPickerDirectory(repo, branch, createdPath)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal mencipta folder di GitHub."
                    _uiState.update {
                        it.copy(
                            isCreatingInPushFolderPicker = false,
                            pushFolderPickerError = msg
                        )
                    }
                }
        }
    }

    fun confirmPushFolderLocation(path: String = _uiState.value.pushFolderPickerPath) {
        val cleanPath = FormatUtils.sanitizeRemotePrefix(path)
        val repoName = _uiState.value.selectedExistingRepo?.name.orEmpty()
        _uiState.update {
            it.copy(
                remotePrefix = cleanPath,
                showPushFolderPicker = false,
                pushFolderPickerError = null
            )
        }
        val label = if (cleanPath.isEmpty()) "/ (Root)" else "/$cleanPath/"
        val prefix = if (repoName.isNotEmpty()) "$repoName: " else ""
        emitToast("Lokasi push ditetapkan ke $prefix$label")
    }

    private fun loadPushFolderPickerDirectory(repo: GitHubRepo, branch: String, path: String) {
        viewModelScope.launch {
            repository.fetchRepoContents(repo.owner.login, repo.name, path, branch)
                .onSuccess { items ->
                    if (_uiState.value.showPushFolderPicker &&
                        _uiState.value.selectedExistingRepo?.id == repo.id &&
                        _uiState.value.pushFolderPickerPath == path
                    ) {
                        _uiState.update {
                            it.copy(
                                isLoadingPushFolderPicker = false,
                                pushFolderPickerItems = items,
                                pushFolderPickerError = null
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.showPushFolderPicker) {
                        val msg = err.localizedMessage ?: "Gagal memuat senarai folder."
                        // If a typed path doesn't exist yet on GitHub, show a helpful note and allow falling back to root
                        _uiState.update {
                            it.copy(
                                isLoadingPushFolderPicker = false,
                                pushFolderPickerItems = emptyList(),
                                pushFolderPickerError = msg
                            )
                        }
                    }
                }
        }
    }

    fun updateCommitMessage(msg: String) {
        _uiState.update { it.copy(commitMessage = msg) }
    }

    // ---- One-Process Repo Creation & Push ----

    fun startOneProcessPush() {
        val state = _uiState.value
        if (state.isPushing) return
        if (state.account == null) {
            _uiState.update { it.copy(activeTab = AppTab.ACCOUNT) }
            emitToast("Sila sambungkan token GitHub (ghp_...) di tab Tetapan.")
            return
        }
        val filesToPush = state.stagedFiles.ifEmpty { state.standaloneFiles }
        if (filesToPush.isEmpty()) {
            emitToast("Sila pilih folder atau fail terlebih dahulu di tab Fail.")
            return
        }
        if (state.createNewRepo) {
            val sanitized = FormatUtils.sanitizeRepoName(state.newRepoName)
            if (!FormatUtils.isValidRepoName(sanitized)) {
                _uiState.update { it.copy(lastPushError = "Masukkan nama repositori yang sah.") }
                return
            }
        } else if (state.selectedExistingRepo == null) {
            _uiState.update { it.copy(lastPushError = "Sila pilih repositori sedia ada.") }
            return
        }

        val sourceLabel = state.stagedSourceLabel.ifBlank {
            state.currentTreeName.ifBlank { "${filesToPush.size} fail pilihan" }
        }

        val config = PushRequestConfig(
            createNewRepo = state.createNewRepo,
            newRepoName = state.newRepoName,
            newRepoDescription = state.newRepoDescription,
            isPrivate = state.isPrivateRepo,
            existingRepo = state.selectedExistingRepo,
            branch = state.branchName,
            remotePrefix = state.remotePrefix,
            commitMessage = state.commitMessage,
            sourceFolderName = sourceLabel,
            files = filesToPush
        )

        pushJob?.cancel()
        pushJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isPushing = true,
                    lastPushError = null,
                    lastPushSuccess = null,
                    pushLogs = listOf(
                        PushLogEntry(
                            level = PushLogLevel.INFO,
                            message = "Memulakan proses push ${filesToPush.size} fail (${FormatUtils.formatBytes(filesToPush.sumOf { f -> f.sizeBytes })})..."
                        )
                    ),
                    pushProgress = PushProgressSnapshot(PushStage.PREPARING_REPO, 0.02f, 0, filesToPush.size, "")
                )
            }

            try {
                val result = repository.executeOneProcessPush(
                    config = config,
                    onProgress = { snapshot ->
                        _uiState.update { it.copy(pushProgress = snapshot) }
                    },
                    onLog = { entry ->
                        _uiState.update {
                            val nextLogs = (it.pushLogs + entry).takeLast(200)
                            it.copy(pushLogs = nextLogs)
                        }
                    }
                )
                result.onSuccess { success ->
                    _uiState.update {
                        it.copy(
                            isPushing = false,
                            lastPushSuccess = success,
                            lastPushError = null
                        )
                    }
                    emitToast("Berjaya push ${success.fileCount} fail ke ${success.repoFullName}!")
                    refreshRepos()
                    if (_uiState.value.browsingRepo?.fullName == success.repoFullName) {
                        refreshRemoteDirectory()
                    }
                    viewModelScope.launch {
                        delay(15_000L)
                        checkAllReposForSuccessfulBuilds(forceImmediate = true, priorityRepoFullName = success.repoFullName)
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    _uiState.update {
                        it.copy(
                            isPushing = false,
                            lastPushError = err.localizedMessage ?: "Gagal melaksanakan push."
                        )
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isPushing = false,
                        pushLogs = it.pushLogs + PushLogEntry(
                            level = PushLogLevel.WARN,
                            message = "[DIBATALKAN] Proses push dihentikan oleh pengguna."
                        )
                    )
                }
                emitToast("Proses push dibatalkan.")
            }
        }
    }

    fun cancelPush() {
        pushJob?.cancel()
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { dao.deletePushHistory(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearPushHistory()
            emitToast("Sejarah push dikosongkan.")
        }
    }

    // ---- Existing GitHub Repo Explorer & Delete ----

    fun setPushSubTab(index: Int) {
        _uiState.update { it.copy(pushSubTab = index.coerceIn(0, 1)) }
        if (index == 1 && _uiState.value.account != null && _uiState.value.userRepos.isEmpty()) {
            refreshRepos()
        }
    }

    fun updateRepoSearchQuery(query: String) {
        _uiState.update { it.copy(repoSearchQuery = query) }
    }

    fun openRemoteRepo(repo: GitHubRepo) {
        val initialBranch = repo.defaultBranch.ifBlank { "main" }
        _uiState.update {
            it.copy(
                pushSubTab = 1,
                browsingRepo = repo,
                browsingBranch = initialBranch,
                browsingBranches = listOf(initialBranch),
                browsingPath = "",
                remoteItems = emptyList(),
                remoteError = null,
                remotePreviewItem = null,
                remotePreviewContent = null
            )
        }
        loadRemoteDirectory(repo, initialBranch, "")
        viewModelScope.launch {
            repository.fetchRepoBranches(repo.owner.login, repo.name)
                .onSuccess { branches ->
                    if (branches.isNotEmpty() && _uiState.value.browsingRepo?.id == repo.id) {
                        _uiState.update { state ->
                            val resolved = if (state.browsingBranch in branches) state.browsingBranch else branches.first()
                            state.copy(browsingBranches = branches, browsingBranch = resolved)
                        }
                    }
                }
        }
    }

    fun closeRemoteRepo() {
        _uiState.update {
            it.copy(
                browsingRepo = null,
                browsingBranches = emptyList(),
                browsingPath = "",
                remoteItems = emptyList(),
                remoteError = null,
                remotePreviewItem = null,
                remotePreviewContent = null
            )
        }
    }

    fun selectRemoteBranch(branch: String) {
        val repo = _uiState.value.browsingRepo ?: return
        if (branch.isBlank() || branch == _uiState.value.browsingBranch) return
        _uiState.update { it.copy(browsingBranch = branch, remoteError = null) }
        loadRemoteDirectory(repo, branch, _uiState.value.browsingPath)
    }

    fun navigateRemoteIntoDir(item: GitHubContentItem) {
        val repo = _uiState.value.browsingRepo ?: return
        if (item.type != "dir") {
            openRemoteFilePreview(item)
            return
        }
        val branch = _uiState.value.browsingBranch
        _uiState.update { it.copy(browsingPath = item.path, remoteError = null) }
        loadRemoteDirectory(repo, branch, item.path)
    }

    fun navigateRemoteToPath(path: String) {
        val repo = _uiState.value.browsingRepo ?: return
        val clean = path.trim('/')
        _uiState.update { it.copy(browsingPath = clean, remoteError = null) }
        loadRemoteDirectory(repo, _uiState.value.browsingBranch, clean)
    }

    fun navigateRemoteUp(): Boolean {
        val state = _uiState.value
        val repo = state.browsingRepo ?: return false
        if (state.browsingPath.isBlank()) {
            closeRemoteRepo()
            return true
        }
        val parent = state.browsingPath.trim('/').substringBeforeLast('/', missingDelimiterValue = "")
        _uiState.update { it.copy(browsingPath = parent, remoteError = null) }
        loadRemoteDirectory(repo, state.browsingBranch, parent)
        return true
    }

    fun refreshRemoteDirectory() {
        val state = _uiState.value
        val repo = state.browsingRepo ?: return
        loadRemoteDirectory(repo, state.browsingBranch, state.browsingPath)
    }

    private fun loadRemoteDirectory(repo: GitHubRepo, branch: String, path: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRemote = true, remoteError = null) }
            repository.fetchRepoContents(repo.owner.login, repo.name, path, branch)
                .onSuccess { items ->
                    if (_uiState.value.browsingRepo?.id == repo.id && _uiState.value.browsingPath == path && _uiState.value.browsingBranch == branch) {
                        _uiState.update {
                            it.copy(
                                isLoadingRemote = false,
                                remoteItems = items,
                                remoteError = null
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.browsingRepo?.id == repo.id) {
                        _uiState.update {
                            it.copy(
                                isLoadingRemote = false,
                                remoteError = err.localizedMessage ?: "Gagal memuat kandungan repositori."
                            )
                        }
                    }
                }
        }
    }

    fun openRemoteFilePreview(item: GitHubContentItem, startInEditMode: Boolean = false) {
        val repo = _uiState.value.browsingRepo ?: return
        val branch = _uiState.value.browsingBranch
        _uiState.update {
            it.copy(
                remotePreviewItem = item,
                remotePreviewContent = null,
                remotePreviewIsEditable = false,
                remotePreviewEditMode = false,
                remotePreviewEditError = null,
                isLoadingRemotePreview = true
            )
        }
        viewModelScope.launch {
            repository.fetchRemoteFileTextPreview(repo.owner.login, repo.name, item.path, branch)
                .onSuccess { fileData ->
                    _uiState.update { state ->
                        if (state.remotePreviewItem?.path != item.path) return@update state
                        state.copy(
                            remotePreviewItem = item.copy(sha = fileData.sha, size = fileData.size),
                            remotePreviewContent = fileData.text,
                            remotePreviewIsEditable = true,
                            remotePreviewEditMode = startInEditMode,
                            remotePreviewEditError = null,
                            isLoadingRemotePreview = false
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { state ->
                        if (state.remotePreviewItem?.path != item.path) return@update state
                        state.copy(
                            remotePreviewContent = err.localizedMessage ?: "Tidak dapat memaparkan pratonton fail ini.",
                            remotePreviewIsEditable = false,
                            remotePreviewEditMode = false,
                            remotePreviewEditError = null,
                            isLoadingRemotePreview = false
                        )
                    }
                }
        }
    }

    fun setRemotePreviewEditMode(editing: Boolean) {
        _uiState.update {
            it.copy(
                remotePreviewEditMode = editing && it.remotePreviewIsEditable,
                remotePreviewEditError = null
            )
        }
    }

    fun closeRemoteFilePreview() {
        _uiState.update {
            it.copy(
                remotePreviewItem = null,
                remotePreviewContent = null,
                remotePreviewIsEditable = false,
                remotePreviewEditMode = false,
                remotePreviewEditError = null,
                isLoadingRemotePreview = false
            )
        }
    }

    fun prepareUploadToCurrentRemoteLocation(repo: GitHubRepo, branch: String, path: String) {
        val cleanPath = path.trim('/')
        _uiState.update {
            it.copy(
                createNewRepo = false,
                selectedExistingRepo = repo,
                branchName = branch.ifBlank { repo.defaultBranch.ifBlank { "main" } },
                remotePrefix = cleanPath,
                lastPushError = null,
                pushSubTab = 0
            )
        }
        val targetDesc = if (cleanPath.isEmpty()) repo.fullName else "${repo.fullName}/$cleanPath"
        emitToast("Sedia upload ke $targetDesc ($branch)")
    }

    fun deleteRemoteFileItem(item: GitHubContentItem) {
        val state = _uiState.value
        val repo = state.browsingRepo ?: return
        val branch = state.browsingBranch
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingRemote = true, remoteError = null) }
            repository.deleteRemoteFile(
                owner = repo.owner.login,
                repo = repo.name,
                item = item,
                branch = branch,
                repoUrl = repo.htmlUrl,
                isPrivate = repo.private
            )
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isMutatingRemote = false,
                            remotePreviewItem = if (it.remotePreviewItem?.path == item.path) null else it.remotePreviewItem,
                            remotePreviewContent = if (it.remotePreviewItem?.path == item.path) null else it.remotePreviewContent
                        )
                    }
                    emitToast("Fail '${item.name}' dipadam dari ${repo.name}.")
                    refreshRemoteDirectory()
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal memadam fail."
                    _uiState.update { it.copy(isMutatingRemote = false, remoteError = msg) }
                    emitToast(msg)
                }
        }
    }

    fun deleteRemoteFolderItem(item: GitHubContentItem) {
        val state = _uiState.value
        val repo = state.browsingRepo ?: return
        val branch = state.browsingBranch
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingRemote = true, remoteError = null) }
            repository.deleteRemoteFolderAtomic(
                owner = repo.owner.login,
                repo = repo.name,
                folderPath = item.path,
                branch = branch,
                repoUrl = repo.htmlUrl,
                isPrivate = repo.private
            )
                .onSuccess { count ->
                    _uiState.update { it.copy(isMutatingRemote = false) }
                    emitToast("Folder '${item.name}' ($count fail) berjaya dipadam.")
                    refreshRemoteDirectory()
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal memadam folder."
                    _uiState.update { it.copy(isMutatingRemote = false, remoteError = msg) }
                    emitToast(msg)
                }
        }
    }

    fun createRemoteFolder(
        folderName: String,
        initFileName: String = ".gitkeep",
        initContent: String = "",
        commitMessage: String = ""
    ) {
        val state = _uiState.value
        val repo = state.browsingRepo ?: return
        val branch = state.browsingBranch.ifBlank { repo.defaultBranch.ifBlank { "main" } }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingRemote = true, remoteError = null) }
            repository.createRemoteFolder(
                owner = repo.owner.login,
                repo = repo.name,
                currentPath = state.browsingPath,
                rawFolderName = folderName,
                rawInitFileName = initFileName,
                initContent = initContent,
                branch = branch,
                commitMessage = commitMessage,
                repoUrl = repo.htmlUrl,
                isPrivate = repo.private
            )
                .onSuccess { createdPath ->
                    _uiState.update { it.copy(isMutatingRemote = false) }
                    emitToast("Folder '$createdPath' dicipta di GitHub!")
                    refreshRemoteDirectory()
                    if (state.browsingBranches.size <= 1) {
                        repository.fetchRepoBranches(repo.owner.login, repo.name).onSuccess { branches ->
                            if (branches.isNotEmpty() && _uiState.value.browsingRepo?.id == repo.id) {
                                _uiState.update { it.copy(browsingBranches = branches) }
                            }
                        }
                    }
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal mencipta folder di GitHub."
                    _uiState.update { it.copy(isMutatingRemote = false, remoteError = msg) }
                    emitToast(msg)
                }
        }
    }

    fun createRemoteFile(
        fileName: String,
        content: String,
        commitMessage: String = ""
    ) {
        val state = _uiState.value
        val repo = state.browsingRepo ?: return
        val branch = state.browsingBranch.ifBlank { repo.defaultBranch.ifBlank { "main" } }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingRemote = true, remoteError = null) }
            repository.createOrUpdateRemoteFile(
                owner = repo.owner.login,
                repo = repo.name,
                currentPath = state.browsingPath,
                rawFilePath = fileName,
                content = content,
                branch = branch,
                commitMessage = commitMessage,
                existingSha = null,
                repoUrl = repo.htmlUrl,
                isPrivate = repo.private
            )
                .onSuccess { createdPath ->
                    _uiState.update { it.copy(isMutatingRemote = false) }
                    emitToast("Fail '$createdPath' dicipta di GitHub!")
                    refreshRemoteDirectory()
                    if (state.browsingBranches.size <= 1) {
                        repository.fetchRepoBranches(repo.owner.login, repo.name).onSuccess { branches ->
                            if (branches.isNotEmpty() && _uiState.value.browsingRepo?.id == repo.id) {
                                _uiState.update { it.copy(browsingBranches = branches) }
                            }
                        }
                    }
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal mencipta fail di GitHub."
                    _uiState.update { it.copy(isMutatingRemote = false, remoteError = msg) }
                    emitToast(msg)
                }
        }
    }

    fun updateRemoteFileContent(
        item: GitHubContentItem,
        newContent: String,
        commitMessage: String = ""
    ) {
        val state = _uiState.value
        val repo = state.browsingRepo ?: return
        val branch = state.browsingBranch.ifBlank { repo.defaultBranch.ifBlank { "main" } }
        val latestSha = state.remotePreviewItem?.takeIf { it.path == item.path }?.sha ?: item.sha
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isMutatingRemote = true,
                    remoteError = null,
                    remotePreviewEditError = null
                )
            }
            repository.saveRemoteFileEdit(
                owner = repo.owner.login,
                repo = repo.name,
                filePath = item.path,
                content = newContent,
                branch = branch,
                commitMessage = commitMessage,
                existingSha = latestSha,
                repoUrl = repo.htmlUrl,
                isPrivate = repo.private
            )
                .onSuccess { editSuccess ->
                    _uiState.update { current ->
                        val updatedItem = if (current.remotePreviewItem?.path == item.path) {
                            current.remotePreviewItem.copy(
                                sha = editSuccess.updatedSha ?: current.remotePreviewItem.sha,
                                size = editSuccess.updatedSize ?: current.remotePreviewItem.size
                            )
                        } else {
                            current.remotePreviewItem
                        }
                        current.copy(
                            isMutatingRemote = false,
                            remotePreviewItem = updatedItem,
                            remotePreviewContent = newContent,
                            remotePreviewEditMode = false,
                            remotePreviewEditError = null
                        )
                    }
                    emitToast("Kod '${item.name}' berjaya dikemas kini di GitHub!")
                    refreshRemoteDirectory()
                    if (editSuccess.updatedSha == null) {
                        repository.fetchRepoContents(repo.owner.login, repo.name, state.browsingPath, branch)
                            .onSuccess { items ->
                                val updated = items.firstOrNull { it.path == item.path }
                                if (updated != null && _uiState.value.remotePreviewItem?.path == item.path) {
                                    _uiState.update { it.copy(remotePreviewItem = updated) }
                                }
                            }
                    }
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal mengemas kini fail di GitHub."
                    _uiState.update {
                        it.copy(
                            isMutatingRemote = false,
                            remoteError = msg,
                            remotePreviewEditMode = true,
                            remotePreviewEditError = msg
                        )
                    }
                    emitToast(msg)
                }
        }
    }

    fun deleteRemoteRepo(repo: GitHubRepo) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingRemote = true, remoteError = null) }
            repository.deleteRemoteRepository(repo)
                .onSuccess {
                    _uiState.update { state ->
                        val remaining = state.userRepos.filterNot { it.id == repo.id }
                        state.copy(
                            isMutatingRemote = false,
                            userRepos = remaining,
                            selectedExistingRepo = if (state.selectedExistingRepo?.id == repo.id) remaining.firstOrNull() else state.selectedExistingRepo,
                            browsingRepo = if (state.browsingRepo?.id == repo.id) null else state.browsingRepo,
                            browsingPath = if (state.browsingRepo?.id == repo.id) "" else state.browsingPath,
                            remoteItems = if (state.browsingRepo?.id == repo.id) emptyList() else state.remoteItems,
                            remotePreviewItem = null,
                            remotePreviewContent = null
                        )
                    }
                    emitToast("Repositori '${repo.fullName}' berjaya dipadam.")
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal memadam repositori."
                    _uiState.update { it.copy(isMutatingRemote = false, remoteError = msg) }
                    emitToast(msg)
                }
        }
    }

    fun exportLogsToUri(uri: Uri, singleEntry: PushHistoryEntity? = null) {
        viewModelScope.launch {
            val writeResult = withContext(Dispatchers.IO) {
                runCatching {
                    val reportText = if (singleEntry != null) {
                        val fileLogs = dao.getFileLogsForHistory(singleEntry.id)
                        LogExporter.buildSingleEntryReport(singleEntry, fileLogs)
                    } else {
                        val allHistory = pushHistory.value
                        val groupedLogs = dao.getAllFileLogs().groupBy { it.historyId }
                        LogExporter.buildFullReport(allHistory, groupedLogs)
                    }
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Tidak dapat menulis fail teks pada lokasi dipilih.")
                    stream.use { out ->
                        out.write(reportText.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
            }
            writeResult.onSuccess {
                emitToast("Log aktiviti berjaya dieksport sebagai fail .txt!")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Gagal mengeksport log aktiviti.")
            }
        }
    }

    fun openRepoStats(repo: GitHubRepo, branch: String = repo.defaultBranch.ifBlank { "main" }) {
        loadRepoStats(repo, branch.ifBlank { "main" })
    }

    fun closeRepoStats() {
        _uiState.update {
            it.copy(
                statsRepo = null,
                repoStatsResult = null,
                isLoadingRepoStats = false,
                repoStatsError = null
            )
        }
    }

    fun refreshRepoStats() {
        val state = _uiState.value
        val repo = state.statsRepo ?: return
        loadRepoStats(repo, state.statsBranch)
    }

    private fun loadRepoStats(repo: GitHubRepo, branch: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    statsRepo = repo,
                    statsBranch = branch,
                    repoStatsResult = null,
                    isLoadingRepoStats = true,
                    repoStatsError = null
                )
            }
            repository.fetchRepoStatistics(repo, branch)
                .onSuccess { stats ->
                    if (_uiState.value.statsRepo?.id == repo.id) {
                        _uiState.update {
                            it.copy(
                                isLoadingRepoStats = false,
                                repoStatsResult = stats,
                                repoStatsError = null
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.statsRepo?.id == repo.id) {
                        _uiState.update {
                            it.copy(
                                isLoadingRepoStats = false,
                                repoStatsError = err.localizedMessage ?: "Gagal memuatkan statistik repositori."
                            )
                        }
                    }
                }
        }
    }

    fun openRepoCommitHistory(repo: GitHubRepo, branch: String = repo.defaultBranch.ifBlank { "main" }) {
        loadCommitHistory(repo, branch.ifBlank { "main" }, null)
    }

    fun openFileCommitHistory(repo: GitHubRepo, branch: String, filePath: String) {
        loadCommitHistory(repo, branch.ifBlank { "main" }, filePath.trim('/'))
    }

    fun closeCommitHistory() {
        _uiState.update {
            it.copy(
                commitHistoryRepo = null,
                commitHistoryPath = null,
                commitHistoryItems = emptyList(),
                isLoadingCommitHistory = false,
                commitHistoryError = null
            )
        }
    }

    fun refreshCommitHistory() {
        val state = _uiState.value
        val repo = state.commitHistoryRepo ?: return
        loadCommitHistory(repo, state.commitHistoryBranch, state.commitHistoryPath)
    }

    private fun loadCommitHistory(repo: GitHubRepo, branch: String, path: String?) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    commitHistoryRepo = repo,
                    commitHistoryBranch = branch,
                    commitHistoryPath = path,
                    commitHistoryItems = emptyList(),
                    isLoadingCommitHistory = true,
                    commitHistoryError = null
                )
            }
            repository.fetchCommits(repo.owner.login, repo.name, branch, path)
                .onSuccess { commits ->
                    if (_uiState.value.commitHistoryRepo?.id == repo.id && _uiState.value.commitHistoryPath == path) {
                        _uiState.update {
                            it.copy(
                                isLoadingCommitHistory = false,
                                commitHistoryItems = commits,
                                commitHistoryError = null
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.commitHistoryRepo?.id == repo.id) {
                        _uiState.update {
                            it.copy(
                                isLoadingCommitHistory = false,
                                commitHistoryError = err.localizedMessage ?: "Gagal memuatkan sejarah commit."
                            )
                        }
                    }
                }
        }
    }

    // ---- Multi-Language Simulator (C#, Python, Rust, Kotlin, HTML, JS, Java) ----

    fun setSimFolderMode(folderMode: Boolean) {
        _uiState.update { it.copy(simFolderMode = folderMode) }
    }

    fun selectSimLanguageSample(language: SimLanguage) {
        val name = CodeSimulatorEngine.sampleFileName(language)
        val code = CodeSimulatorEngine.sampleCode(language)
        val result = CodeSimulatorEngine.simulateSingleCode(language, name, code)
        _uiState.update {
            it.copy(
                simFolderMode = false,
                simLanguage = language,
                simSourceName = name,
                simCode = code,
                simSiblingAssets = emptyMap(),
                simRunResult = result,
                simLiveConsoleLogs = emptyList()
            )
        }
    }

    fun updateSimCode(newCode: String) {
        _uiState.update { it.copy(simCode = newCode) }
    }

    fun runCurrentSimCode() {
        val state = _uiState.value
        val result = CodeSimulatorEngine.simulateSingleCode(
            language = state.simLanguage,
            sourceName = state.simSourceName,
            code = state.simCode,
            siblingAssets = state.simSiblingAssets
        )
        _uiState.update { it.copy(simRunResult = result, simLiveConsoleLogs = emptyList()) }
    }

    fun appendSimLiveConsoleLog(line: String) {
        _uiState.update { state ->
            state.copy(simLiveConsoleLogs = (state.simLiveConsoleLogs + line).takeLast(100))
        }
    }

    fun openLocalFileInSimulator(node: LocalFileNode) {
        val lang = SimLanguage.fromFileName(node.name) ?: run {
            emitToast("Format '${node.name}' tidak disokong simulator. Disokong: C#, Python, Rust, Kotlin, HTML, JS, Java.")
            return
        }
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { node.file.readText(Charsets.UTF_8) }.getOrNull()
            } ?: run {
                emitToast("Gagal membaca fail '${node.name}'.")
                return@launch
            }
            val siblings = if (lang == SimLanguage.HTML) {
                collectLocalSiblingWebAssets(node.file.parentFile)
            } else {
                emptyMap()
            }
            val result = CodeSimulatorEngine.simulateSingleCode(lang, node.name, content, siblings)
            _uiState.update {
                it.copy(
                    activeTab = AppTab.SIMULATOR,
                    simFolderMode = false,
                    simLanguage = lang,
                    simSourceName = node.name,
                    simCode = content,
                    simSiblingAssets = siblings,
                    simRunResult = result,
                    simLiveConsoleLogs = emptyList()
                )
            }
        }
    }

    fun openSafFileInSimulator(node: SafNode) {
        val lang = SimLanguage.fromFileName(node.name) ?: run {
            emitToast("Format '${node.name}' tidak disokong simulator. Disokong: C#, Python, Rust, Kotlin, HTML, JS, Java.")
            return
        }
        viewModelScope.launch {
            val bytes = runCatching {
                safManager.readAllBytesWithLimit(node.uri, 512 * 1024L)
            }.getOrNull()
            if (bytes == null) {
                emitToast("Fail terlalu besar atau gagal dibaca.")
                return@launch
            }
            val content = String(bytes, Charsets.UTF_8)
            val result = CodeSimulatorEngine.simulateSingleCode(lang, node.name, content)
            _uiState.update {
                it.copy(
                    activeTab = AppTab.SIMULATOR,
                    simFolderMode = false,
                    simLanguage = lang,
                    simSourceName = node.name,
                    simCode = content,
                    simSiblingAssets = emptyMap(),
                    simRunResult = result,
                    simLiveConsoleLogs = emptyList()
                )
            }
        }
    }

    fun simulateLocalFolder(folder: File) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTab = AppTab.SIMULATOR,
                    simFolderMode = true,
                    simIsScanningFolder = true
                )
            }
            val summary = withContext(Dispatchers.IO) {
                CodeSimulatorEngine.analyzeLocalFolder(folder, _uiState.value.ignoreRules.excludeGit)
            }
            val entryResult = summary.primaryEntryFile?.let { entry ->
                val siblings = if (entry.language == SimLanguage.HTML) {
                    collectLocalSiblingWebAssets(File(entry.pathOrUri).parentFile)
                } else {
                    emptyMap()
                }
                CodeSimulatorEngine.simulateSingleCode(entry.language, entry.relativePath, entry.content, siblings)
            }
            _uiState.update {
                it.copy(
                    simIsScanningFolder = false,
                    simFolderSummary = summary,
                    simRunResult = entryResult ?: it.simRunResult,
                    simLiveConsoleLogs = emptyList()
                )
            }
            emitToast("Ditemui ${summary.supportedFiles.size} fail kod dalam '${summary.folderName}'.")
        }
    }

    fun simulateCurrentBrowserFolder() {
        val state = _uiState.value
        when (state.browserSource) {
            BrowserSource.LOCAL_STORAGE -> {
                if (!state.hasStoragePermission) {
                    emitToast("Sila beri akses storan telefon atau pilih contoh bahasa.")
                    return
                }
                val dir = File(state.localCurrentDirPath.ifBlank { localStorageManager.getStorageRoot().absolutePath })
                if (dir.exists() && dir.isDirectory) {
                    simulateLocalFolder(dir)
                }
            }
            BrowserSource.SAF_TREE -> {
                val treeUri = state.currentTreeUri ?: return
                simulateSafTree(treeUri, state.currentTreeName)
            }
        }
    }

    fun simulateSafFolderNode(node: SafNode) {
        val treeUri = _uiState.value.currentTreeUri ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTab = AppTab.SIMULATOR,
                    simFolderMode = true,
                    simIsScanningFolder = true
                )
            }
            val files = safManager.collectNodeRecursively(treeUri, node, _uiState.value.ignoreRules)
            val triples = withContext(Dispatchers.IO) {
                files.filter { CodeSimulatorEngine.isSupportedFile(it.name) && it.sizeBytes <= 256 * 1024L }
                    .take(120)
                    .mapNotNull { sf ->
                        val bytes = runCatching { safManager.readAllBytesWithLimit(sf.uri, 256 * 1024L) }.getOrNull() ?: return@mapNotNull null
                        Triple(sf.relativePath, sf.uri, String(bytes, Charsets.UTF_8))
                    }
            }
            val summary = CodeSimulatorEngine.buildSummaryFromFiles(node.name, files.size, triples)
            _uiState.update {
                it.copy(
                    simIsScanningFolder = false,
                    simFolderSummary = summary,
                    simRunResult = summary.primaryEntryFile?.let { e ->
                        CodeSimulatorEngine.simulateSingleCode(e.language, e.relativePath, e.content)
                    },
                    simLiveConsoleLogs = emptyList()
                )
            }
        }
    }

    private fun simulateSafTree(treeUri: Uri, folderName: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTab = AppTab.SIMULATOR,
                    simFolderMode = true,
                    simIsScanningFolder = true
                )
            }
            val files = safManager.collectAllFilesRecursively(treeUri, _uiState.value.ignoreRules)
            val triples = withContext(Dispatchers.IO) {
                files.filter { CodeSimulatorEngine.isSupportedFile(it.name) && it.sizeBytes <= 256 * 1024L }
                    .take(120)
                    .mapNotNull { sf ->
                        val bytes = runCatching { safManager.readAllBytesWithLimit(sf.uri, 256 * 1024L) }.getOrNull() ?: return@mapNotNull null
                        Triple(sf.relativePath, sf.uri, String(bytes, Charsets.UTF_8))
                    }
            }
            val summary = CodeSimulatorEngine.buildSummaryFromFiles(folderName.ifBlank { "Folder" }, files.size, triples)
            _uiState.update {
                it.copy(
                    simIsScanningFolder = false,
                    simFolderSummary = summary,
                    simRunResult = summary.primaryEntryFile?.let { e ->
                        CodeSimulatorEngine.simulateSingleCode(e.language, e.relativePath, e.content)
                    },
                    simLiveConsoleLogs = emptyList()
                )
            }
        }
    }

    fun selectProjectFileForSimulation(projectFile: SimulatedProjectFile) {
        viewModelScope.launch {
            val siblings = if (projectFile.isLocalFile && projectFile.language == SimLanguage.HTML) {
                collectLocalSiblingWebAssets(File(projectFile.pathOrUri).parentFile)
            } else {
                emptyMap()
            }
            val result = CodeSimulatorEngine.simulateSingleCode(
                language = projectFile.language,
                sourceName = projectFile.relativePath,
                code = projectFile.content,
                siblingAssets = siblings
            )
            _uiState.update {
                it.copy(
                    simFolderMode = false,
                    simLanguage = projectFile.language,
                    simSourceName = projectFile.relativePath,
                    simCode = projectFile.content,
                    simSiblingAssets = siblings,
                    simRunResult = result,
                    simLiveConsoleLogs = emptyList()
                )
            }
        }
    }

    private suspend fun collectLocalSiblingWebAssets(parentDir: File?): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (parentDir == null || !parentDir.exists()) return@withContext emptyMap()
            val map = mutableMapOf<String, String>()
            val children = runCatching { parentDir.listFiles() }.getOrNull().orEmpty()
            for (child in children) {
                if (child.isFile && child.length() <= 128 * 1024L) {
                    val ext = FormatUtils.fileExtension(child.name)
                    if (ext == "css" || ext == "js") {
                        runCatching { child.readText(Charsets.UTF_8) }.getOrNull()?.let {
                            map[child.name] = it
                        }
                    }
                }
            }
            map
        }

    private fun loadSafDirectory(treeUri: Uri, parentDocId: String, parentRelPath: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDir = true) }
            val nodes = safManager.listChildren(
                treeUri = treeUri,
                parentDocumentId = parentDocId,
                parentRelativePath = parentRelPath,
                sortOption = _uiState.value.sortOption
            )
            _uiState.update { it.copy(isLoadingDir = false, currentNodes = nodes) }
            refreshStorageAnalysis(StorageAnalysisScope.CURRENT_FOLDER)
        }
    }

    // ---- ShareMe-style Reshare & Local WebShare ----

    fun addPickedFilesToShare(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val inspected = withContext(Dispatchers.IO) {
                uris.mapNotNull { safManager.inspectStandaloneUri(it) }
            }
            if (inspected.isEmpty()) {
                emitToast("Gagal membaca fail yang dipilih.")
                return@launch
            }
            val newItems = inspected.map { sf ->
                ShareQueueItem(
                    id = sf.uri.toString(),
                    name = sf.name,
                    pathOrUri = sf.uri.toString(),
                    isDirectory = false,
                    isSaf = true,
                    safTreeUri = null,
                    sizeBytes = sf.sizeBytes,
                    itemCount = 1,
                    mimeType = sf.mimeType
                )
            }
            mergeItemsIntoShareQueue(newItems)
            emitToast("${newItems.size} fail ditambah ke senarai kongsi.")
        }
    }

    fun addPickedFolderToShare(treeUri: Uri) {
        safManager.takePersistablePermission(treeUri)
        viewModelScope.launch {
            val name = safManager.getTreeDisplayName(treeUri)
            val rootDocId = runCatching { safManager.getRootDocumentId(treeUri) }.getOrNull()
            if (rootDocId == null) {
                emitToast("Folder tidak sah atau tidak dapat diakses.")
                return@launch
            }
            val children = safManager.listChildren(treeUri, rootDocId, "", FileSortOption.NAME)
            val rootDocUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val item = ShareQueueItem(
                id = treeUri.toString(),
                name = name,
                pathOrUri = rootDocUri.toString(),
                isDirectory = true,
                isSaf = true,
                safTreeUri = treeUri.toString(),
                sizeBytes = children.filterNot { it.isDirectory }.sumOf { it.sizeBytes },
                itemCount = children.size,
                mimeType = android.provider.DocumentsContract.Document.MIME_TYPE_DIR
            )
            mergeItemsIntoShareQueue(listOf(item))
            emitToast("Folder '$name' ditambah ke senarai kongsi.")
        }
    }

    fun addLocalNodeToShare(node: LocalFileNode) {
        val item = ShareQueueItem(
            id = node.path,
            name = node.name,
            pathOrUri = node.path,
            isDirectory = node.isDirectory,
            isSaf = false,
            safTreeUri = null,
            sizeBytes = node.sizeBytes,
            itemCount = if (node.isDirectory) node.childCount else 1,
            mimeType = ShareQueueItem.guessMimeType(node.name, node.isDirectory)
        )
        mergeItemsIntoShareQueue(listOf(item), openShareTab = true)
        emitToast("'${node.name}' sedia dikongsi.")
    }

    fun addSafNodeToShare(node: SafNode) {
        val treeUriStr = _uiState.value.currentTreeUri?.toString()
        val item = ShareQueueItem(
            id = node.uri.toString(),
            name = node.name,
            pathOrUri = node.uri.toString(),
            isDirectory = node.isDirectory,
            isSaf = true,
            safTreeUri = treeUriStr,
            sizeBytes = node.sizeBytes,
            itemCount = 1,
            mimeType = if (node.isDirectory) {
                android.provider.DocumentsContract.Document.MIME_TYPE_DIR
            } else {
                node.mimeType.ifBlank { ShareQueueItem.guessMimeType(node.name, false) }
            }
        )
        mergeItemsIntoShareQueue(listOf(item), openShareTab = true)
        emitToast("'${node.name}' sedia dikongsi.")
    }

    fun stageSelectionToShare() {
        val state = _uiState.value
        val added = mutableListOf<ShareQueueItem>()
        when (state.browserSource) {
            BrowserSource.LOCAL_STORAGE -> {
                val selected = state.localNodes.filter { it.path in state.selectedLocalPaths }
                if (selected.isNotEmpty()) {
                    selected.forEach { node ->
                        added += ShareQueueItem(
                            id = node.path,
                            name = node.name,
                            pathOrUri = node.path,
                            isDirectory = node.isDirectory,
                            isSaf = false,
                            safTreeUri = null,
                            sizeBytes = node.sizeBytes,
                            itemCount = if (node.isDirectory) node.childCount else 1,
                            mimeType = ShareQueueItem.guessMimeType(node.name, node.isDirectory)
                        )
                    }
                } else {
                    val dir = File(state.localCurrentDirPath.ifBlank { localStorageManager.getStorageRoot().absolutePath })
                    if (dir.exists() && dir.isDirectory) {
                        added += ShareQueueItem(
                            id = dir.absolutePath,
                            name = dir.name.ifBlank { "Storan" },
                            pathOrUri = dir.absolutePath,
                            isDirectory = true,
                            isSaf = false,
                            safTreeUri = null,
                            sizeBytes = 0L,
                            itemCount = state.localNodes.size,
                            mimeType = "inode/directory"
                        )
                    }
                }
            }
            BrowserSource.SAF_TREE -> {
                val treeUriStr = state.currentTreeUri?.toString()
                val selected = state.currentNodes.filter { it.documentId in state.selectedNodeIds }
                if (selected.isNotEmpty()) {
                    selected.forEach { node ->
                        added += ShareQueueItem(
                            id = node.uri.toString(),
                            name = node.name,
                            pathOrUri = node.uri.toString(),
                            isDirectory = node.isDirectory,
                            isSaf = true,
                            safTreeUri = treeUriStr,
                            sizeBytes = node.sizeBytes,
                            itemCount = 1,
                            mimeType = node.mimeType.ifBlank { ShareQueueItem.guessMimeType(node.name, node.isDirectory) }
                        )
                    }
                } else if (state.currentTreeUri != null) {
                    val name = state.currentTreeName.ifBlank { "Folder" }
                    added += ShareQueueItem(
                        id = state.currentTreeUri.toString(),
                        name = name,
                        pathOrUri = state.currentTreeUri.toString(),
                        isDirectory = true,
                        isSaf = true,
                        safTreeUri = state.currentTreeUri.toString(),
                        sizeBytes = 0L,
                        itemCount = state.currentNodes.size,
                        mimeType = "inode/directory"
                    )
                }
            }
        }
        if (added.isEmpty() && state.standaloneFiles.isNotEmpty()) {
            added += state.standaloneFiles.map { sf ->
                ShareQueueItem(
                    id = sf.uri.toString(),
                    name = sf.name,
                    pathOrUri = sf.uri.toString(),
                    isDirectory = false,
                    isSaf = true,
                    safTreeUri = null,
                    sizeBytes = sf.sizeBytes,
                    itemCount = 1,
                    mimeType = sf.mimeType
                )
            }
        }
        if (added.isEmpty()) {
            _uiState.update { it.copy(activeTab = AppTab.SHARE) }
            emitToast("Pilih fail atau folder untuk dikongsi.")
            return
        }
        mergeItemsIntoShareQueue(added, openShareTab = true)
        emitToast("${added.size} item dimasukkan ke halaman Kongsi.")
    }

    fun importStagedFilesToShare() {
        val staged = _uiState.value.stagedFiles
        if (staged.isEmpty()) return
        val items = staged.map { sf ->
            ShareQueueItem(
                id = sf.uri.toString(),
                name = sf.name,
                pathOrUri = sf.uri.toString(),
                isDirectory = false,
                isSaf = sf.uri.scheme != "file",
                safTreeUri = null,
                sizeBytes = sf.sizeBytes,
                itemCount = 1,
                mimeType = sf.mimeType
            )
        }
        mergeItemsIntoShareQueue(items)
        emitToast("${items.size} fail dari senarai Push ditambah.")
    }

    private fun mergeItemsIntoShareQueue(
        newItems: List<ShareQueueItem>,
        openShareTab: Boolean = false
    ) {
        _uiState.update { state ->
            val merged = (state.shareQueue + newItems).distinctBy { it.id }
            state.copy(
                shareQueue = merged,
                activeTab = if (openShareTab) AppTab.SHARE else state.activeTab
            )
        }
    }

    fun removeShareQueueItem(item: ShareQueueItem) {
        _uiState.update { state ->
            state.copy(shareQueue = state.shareQueue.filterNot { it.id == item.id })
        }
    }

    fun clearShareQueue() {
        _uiState.update { it.copy(shareQueue = emptyList()) }
    }

    fun shareSingleItem(item: ShareQueueItem) {
        launchShareItems(listOf(item), forceZip = item.isDirectory)
    }

    fun shareAllQueue(forceZip: Boolean) {
        val items = _uiState.value.shareQueue
        if (items.isEmpty()) {
            emitToast("Tiada fail atau folder dalam giliran kongsi.")
            return
        }
        launchShareItems(items, forceZip = forceZip)
    }

    fun reshareFromHistory(entry: ShareHistoryEntity, forceZip: Boolean) {
        val restored = SharePackageHelper.deserializeQueue(entry.serializedItems)
        if (restored.isEmpty()) {
            emitToast("Rekod kongsi ini tidak mempunyai item yang boleh dipulihkan.")
            return
        }
        mergeItemsIntoShareQueue(restored, openShareTab = true)
        launchShareItems(restored, forceZip = forceZip)
    }

    private fun launchShareItems(items: List<ShareQueueItem>, forceZip: Boolean) {
        if (_uiState.value.isPreparingShare) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isPreparingShare = true,
                    shareProgressMessage = "Menyediakan fail & folder untuk dikongsi..."
                )
            }
            val result = sharePackageHelper.buildShareIntent(
                items = items,
                forceZipAll = forceZip,
                onProgress = { msg ->
                    _uiState.update { it.copy(shareProgressMessage = msg) }
                }
            )
            result.onSuccess { chooserIntent ->
                val method = if (forceZip || items.any { it.isDirectory }) "ZIP_SHARE" else "SHARESHEET"
                recordShareHistory(items, method)
                _uiState.update { it.copy(isPreparingShare = false, shareProgressMessage = "") }
                _shareIntentEvents.emit(chooserIntent)
            }.onFailure { err ->
                _uiState.update { it.copy(isPreparingShare = false, shareProgressMessage = "") }
                emitToast(err.localizedMessage ?: "Gagal menyediakan pakej kongsi.")
            }
        }
    }

    fun toggleWebShareServer() {
        val current = _uiState.value.webShareState
        if (current.isRunning) {
            webShareServer.stop()
            _uiState.update {
                it.copy(
                    webShareState = current.copy(
                        isRunning = false,
                        url = "",
                        allUrls = emptyList(),
                        port = 0,
                        error = null
                    )
                )
            }
            emitToast("Pelayan WebShare dihentikan.")
            return
        }
        val items = _uiState.value.shareQueue
        if (items.isEmpty()) {
            emitToast("Tambah sekurang-kurangnya satu fail atau folder terlebih dahulu.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            webShareServer.start()
                .onSuccess { (port, urls) ->
                    recordShareHistory(items, "WEBSHARE")
                    _uiState.update { state ->
                        state.copy(
                            webShareState = state.webShareState.copy(
                                isRunning = true,
                                url = urls.firstOrNull().orEmpty(),
                                allUrls = urls,
                                port = port,
                                error = null
                            )
                        )
                    }
                    emitToast("WebShare aktif pada ${urls.firstOrNull().orEmpty()}")
                }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            webShareState = state.webShareState.copy(
                                isRunning = false,
                                error = err.localizedMessage ?: "Gagal memulakan pelayan WebShare."
                            )
                        )
                    }
                }
        }
    }

    private suspend fun recordShareHistory(items: List<ShareQueueItem>, method: String) {
        if (items.isEmpty()) return
        val folderCount = items.count { it.isDirectory }
        val totalBytes = items.sumOf { it.sizeBytes }
        val title = when {
            items.size == 1 -> items.first().name
            else -> "${items.first().name} + ${items.size - 1} lagi"
        }
        dao.insertShareHistory(
            ShareHistoryEntity(
                title = title,
                method = method,
                itemCount = items.size,
                folderCount = folderCount,
                totalBytes = totalBytes,
                serializedItems = SharePackageHelper.serializeQueue(items)
            )
        )
    }

    fun deleteShareHistory(id: Long) {
        viewModelScope.launch { dao.deleteShareHistory(id) }
    }

    fun clearShareHistory() {
        viewModelScope.launch {
            dao.clearShareHistory()
            emitToast("Sejarah kongsi dikosongkan.")
        }
    }

    fun ensureQrWebShareStarted() {
        val current = _uiState.value.webShareState
        if (current.isRunning) return
        if (_uiState.value.shareQueue.isEmpty()) {
            emitToast("Tambah sekurang-kurangnya satu fail atau folder untuk menjana Kod QR.")
            return
        }
        toggleWebShareServer()
    }

    // ---- Wi-Fi Direct High-Speed Short-Range Simulation ----

    fun setWifiDirectBand(band: WifiDirectBand) {
        _uiState.update { state ->
            state.copy(wifiDirectSim = state.wifiDirectSim.copy(band = band))
        }
    }

    fun setWifiDirectCloseRange(closeRange: Boolean) {
        _uiState.update { state ->
            state.copy(wifiDirectSim = state.wifiDirectSim.copy(closeRangeMode = closeRange))
        }
    }

    fun scanWifiDirectPeers() {
        wifiDirectSimJob?.cancel()
        wifiDirectSimJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    wifiDirectSim = state.wifiDirectSim.copy(
                        phase = WifiDirectTransferPhase.SCANNING,
                        peers = emptyList(),
                        selectedPeer = null,
                        currentSpeedMBps = 0f
                    )
                )
            }
            kotlinx.coroutines.delay(950L)
            val discovered = listOf(
                WifiDirectPeer("p1", "Pixel 9 Pro (ShareMe)", "Android 15 · 5 GHz", 0.9f, -34, true),
                WifiDirectPeer("p2", "Galaxy S25 Ultra", "Wi-Fi 6 P2P", 1.4f, -41, true),
                WifiDirectPeer("p3", "Redmi Note 13 Pro", "Wi-Fi Direct 5G", 2.8f, -53, true)
            )
            _uiState.update { state ->
                state.copy(
                    wifiDirectSim = state.wifiDirectSim.copy(
                        phase = WifiDirectTransferPhase.IDLE,
                        peers = discovered,
                        selectedPeer = discovered.first()
                    )
                )
            }
            emitToast("Simulasi: ${discovered.size} peranti Wi-Fi Direct jarak dekat ditemui.")
        }
    }

    fun selectWifiDirectPeer(peer: WifiDirectPeer) {
        _uiState.update { state ->
            state.copy(wifiDirectSim = state.wifiDirectSim.copy(selectedPeer = peer))
        }
    }

    fun startWifiDirectSimulation() {
        val state = _uiState.value
        val queue = state.shareQueue
        if (queue.isEmpty()) {
            emitToast("Tambah fail atau folder ke senarai Giliran terlebih dahulu.")
            return
        }
        val peer = state.wifiDirectSim.selectedPeer ?: WifiDirectPeer(
            "p1",
            "Pixel 9 Pro (ShareMe)",
            "Android 15 · 5 GHz",
            0.9f,
            -34,
            true
        )

        val simItems = queue.map { item ->
            val effectiveBytes = if (item.sizeBytes > 0L) {
                item.sizeBytes
            } else if (item.isDirectory) {
                (item.itemCount.coerceAtLeast(1)) * 18L * 1024L * 1024L
            } else {
                12L * 1024L * 1024L
            }
            WifiDirectItemProgress(
                itemId = item.id,
                name = item.name,
                isDirectory = item.isDirectory,
                totalBytes = effectiveBytes,
                transferredBytes = 0L,
                status = "MENUNGGU"
            )
        }
        val totalBytes = simItems.sumOf { it.totalBytes }.coerceAtLeast(1L)

        wifiDirectSimJob?.cancel()
        wifiDirectSimJob = viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    wifiDirectSim = s.wifiDirectSim.copy(
                        phase = WifiDirectTransferPhase.CONNECTING,
                        selectedPeer = peer,
                        peers = if (s.wifiDirectSim.peers.isEmpty()) listOf(peer) else s.wifiDirectSim.peers,
                        totalBytes = totalBytes,
                        transferredBytes = 0L,
                        currentSpeedMBps = 0f,
                        peakSpeedMBps = 0f,
                        speedHistory = emptyList(),
                        etaSeconds = 0,
                        elapsedMillis = 0L,
                        itemProgress = simItems
                    )
                )
            }
            kotlinx.coroutines.delay(750L)
            runWifiDirectTransferLoop()
        }
    }

    fun togglePauseWifiDirectSimulation() {
        val currentPhase = _uiState.value.wifiDirectSim.phase
        when (currentPhase) {
            WifiDirectTransferPhase.TRANSFERRING -> {
                wifiDirectSimJob?.cancel()
                _uiState.update { s ->
                    s.copy(
                        wifiDirectSim = s.wifiDirectSim.copy(
                            phase = WifiDirectTransferPhase.PAUSED,
                            currentSpeedMBps = 0f
                        )
                    )
                }
            }
            WifiDirectTransferPhase.PAUSED -> {
                wifiDirectSimJob?.cancel()
                wifiDirectSimJob = viewModelScope.launch {
                    runWifiDirectTransferLoop()
                }
            }
            else -> Unit
        }
    }

    fun resetWifiDirectSimulation() {
        wifiDirectSimJob?.cancel()
        _uiState.update { s ->
            s.copy(
                wifiDirectSim = WifiDirectSimState(
                    band = s.wifiDirectSim.band,
                    closeRangeMode = s.wifiDirectSim.closeRangeMode,
                    peers = s.wifiDirectSim.peers,
                    selectedPeer = s.wifiDirectSim.selectedPeer
                )
            )
        }
    }

    private suspend fun runWifiDirectTransferLoop() {
        _uiState.update { s ->
            s.copy(wifiDirectSim = s.wifiDirectSim.copy(phase = WifiDirectTransferPhase.TRANSFERRING))
        }

        val tickMs = 150L
        var currentIndex = _uiState.value.wifiDirectSim.itemProgress.indexOfFirst { it.status != "SELESAI" }
        if (currentIndex < 0) currentIndex = 0

        while (true) {
            val sim = _uiState.value.wifiDirectSim
            if (sim.phase != WifiDirectTransferPhase.TRANSFERRING) break
            val list = sim.itemProgress.toMutableList()
            if (currentIndex >= list.size) break

            val baseMin = sim.band.minMBps.toFloat()
            val baseMax = sim.band.maxMBps.toFloat()
            val rangeFactor = if (sim.closeRangeMode) 1.0f else 0.62f
            val jitter = kotlin.random.Random.nextFloat() * (baseMax - baseMin)
            val speedMBps = ((baseMin + jitter) * rangeFactor)

            // Scale simulated chunk so even huge or tiny files give smooth visual progress (~3-7s per session)
            val minVisualChunk = (sim.totalBytes / 24L).coerceAtLeast(180_000L)
            val speedChunk = ((speedMBps * 1024f * 1024f) * (tickMs / 1000f)).toLong()
            val stepBytes = maxOf(speedChunk, minVisualChunk)

            val active = list[currentIndex]
            val nextTransferred = (active.transferredBytes + stepBytes).coerceAtMost(active.totalBytes)
            val done = nextTransferred >= active.totalBytes
            list[currentIndex] = active.copy(
                transferredBytes = nextTransferred,
                status = if (done) "SELESAI" else "MENGHANTAR"
            )
            if (done) {
                currentIndex++
            }

            val totalSent = list.sumOf { it.transferredBytes }
            val remaining = (sim.totalBytes - totalSent).coerceAtLeast(0L)
            val bytesPerSec = (speedMBps * 1024f * 1024f).coerceAtLeast(1f)
            val eta = kotlin.math.ceil((remaining / bytesPerSec).toDouble()).toInt()
            val allDone = list.all { it.status == "SELESAI" }

            _uiState.update { s ->
                val cur = s.wifiDirectSim
                s.copy(
                    wifiDirectSim = cur.copy(
                        phase = if (allDone) WifiDirectTransferPhase.COMPLETED else WifiDirectTransferPhase.TRANSFERRING,
                        transferredBytes = totalSent,
                        currentSpeedMBps = if (allDone) 0f else speedMBps,
                        peakSpeedMBps = maxOf(cur.peakSpeedMBps, speedMBps),
                        speedHistory = (cur.speedHistory + speedMBps).takeLast(28),
                        etaSeconds = if (allDone) 0 else eta,
                        elapsedMillis = cur.elapsedMillis + tickMs,
                        itemProgress = list
                    )
                )
            }

            if (allDone) {
                recordShareHistory(_uiState.value.shareQueue, "WIFI_DIRECT_SIM")
                emitToast("Simulasi pemindahan Wi-Fi Direct selesai!")
                break
            }
            kotlinx.coroutines.delay(tickMs)
        }
    }

    // ---- Ai zer0 (llama.cpp) & Termux Workspace ----

    private fun initAiZeroAndTermux() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                localLlamaServer.initializeCapabilityInfo()
            }

            termuxEngine.ensureStarterWorkspace()
            val home = termuxEngine.getHomeDir()
            val files = termuxEngine.listWorkspaceFiles(home)
            val starter = File(home, "main.py").takeIf { it.exists() }
                ?: files.firstOrNull { !it.isDirectory }?.let { File(it.path) }
            val (lang, code) = if (starter != null) {
                termuxEngine.readFileForEditor(starter)
            } else {
                SimLanguage.PYTHON to CodeSimulatorEngine.sampleCode(SimLanguage.PYTHON)
            }
            val initialRun = CodeSimulatorEngine.simulateSingleCode(lang, starter?.name ?: "main.py", code)

            val ggufFiles = llamaCppEngine.scanLocalGgufFiles()
            val selectedId = _uiState.value.selectedLlamaModelId
            val preferred = ggufFiles.firstOrNull { it.matchedModelId == selectedId } ?: ggufFiles.firstOrNull()
            if (preferred != null) {
                localLlamaServer.setPreferredModelPath(preferred.path)
            }

            _uiState.update { state ->
                state.copy(
                    localGgufFiles = ggufFiles,
                    inApkLlamaState = localLlamaServer.currentState,
                    llamaServerStatus = LlamaServerStatus(
                        endpoint = localLlamaServer.currentState.endpointUrl,
                        isOnline = false,
                        isInApkServer = true,
                        isModelLoaded = false,
                        statusDetail = "Mod standby jimat RAM · Hidup automatik apabila Ai zer0 digunakan"
                    ),
                    termuxState = state.termuxState.copy(
                        currentDirPath = home.absolutePath,
                        promptPathLabel = termuxEngine.formatPromptPath(home, "ubuntu"),
                        activeDistro = "ubuntu",
                        installedDistros = setOf("ubuntu"),
                        lines = termuxEngine.initialBannerLines(),
                        workspaceFiles = files,
                        activeFileName = starter?.name ?: "main.py",
                        activeFilePath = starter?.absolutePath ?: File(home, "main.py").absolutePath,
                        activeLanguage = lang,
                        editorCode = code,
                        liveRunResult = initialRun
                    )
                )
            }
        }
    }

    fun activeLlamaModel(): LlamaCppModel {
        val id = _uiState.value.selectedLlamaModelId
        return llamaCppEngine.catalogModels.firstOrNull { it.id == id }
            ?: llamaCppEngine.catalogModels.first()
    }

    fun selectLlamaModel(model: LlamaCppModel) {
        _uiState.update { it.copy(selectedLlamaModelId = model.id) }
        val localMatch = _uiState.value.localGgufFiles.firstOrNull {
            it.matchedModelId == model.id || it.name.equals(model.ggufFileName, ignoreCase = true)
        }
        if (localMatch != null) {
            localLlamaServer.setPreferredModelPath(localMatch.path)
            if (localMatch.path != _uiState.value.inApkLlamaState.loadedModelPath) {
                loadLocalGgufIntoInApkServer(localMatch.path)
                return
            }
        }
        emitToast("Model Ai zer0 dipilih: ${model.displayName}")
    }

    fun scanLocalGgufFiles() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningGguf = true) }
            val files = llamaCppEngine.scanLocalGgufFiles()
            val selectedId = _uiState.value.selectedLlamaModelId
            val preferred = files.firstOrNull { it.matchedModelId == selectedId } ?: files.firstOrNull()
            if (preferred != null) {
                localLlamaServer.setPreferredModelPath(preferred.path)
            }
            _uiState.update { it.copy(isScanningGguf = false, localGgufFiles = files) }
        }
    }

    fun setIdleAutoSleep(enabled: Boolean, timeoutSeconds: Int) {
        localLlamaServer.configureIdleAutoSleep(enabled, timeoutSeconds)
        _uiState.update { it.copy(inApkLlamaState = localLlamaServer.currentState) }
        val msg = if (enabled) {
            "Mod Jimat RAM aktif: pelayan tidur selepas ${timeoutSeconds}s terbiar."
        } else {
            "Mod Jimat RAM dimatikan: pelayan kekal aktif."
        }
        emitToast(msg)
    }

    fun toggleInApkLlamaServer() {
        viewModelScope.launch {
            if (localLlamaServer.currentState.isServerRunning) {
                localLlamaServer.sleepForRamSavings("Dimatikan secara manual untuk menjimatkan RAM.")
                refreshLlamaHealthSilent()
                emitToast("Pelayan dimatikan & memori model dilepaskan (Jimat RAM).")
            } else {
                val res = ensureInApkServerReadyForUse(requireIfNoGguf = true)
                res.onSuccess { st ->
                    emitToast("Pelayan llama.cpp dalam APK berjalan di ${st.endpointUrl}")
                }.onFailure { err ->
                    emitToast(err.localizedMessage ?: "Gagal memulakan pelayan APK.")
                }
            }
        }
    }

    private fun resolvePreferredGgufPath(): String? {
        val state = _uiState.value
        val activeModel = activeLlamaModel()
        val matched = state.localGgufFiles.firstOrNull {
            it.matchedModelId == activeModel.id || it.name.equals(activeModel.ggufFileName, ignoreCase = true)
        }
        return matched?.path
            ?: localLlamaServer.currentState.preferredModelPath.takeIf { it.isNotBlank() && File(it).exists() }
            ?: state.localGgufFiles.firstOrNull()?.path
    }

    private suspend fun ensureInApkServerReadyForUse(
        preferredGgufPath: String? = null,
        requireIfNoGguf: Boolean = false
    ): Result<com.example.data.ai.InApkLlamaState> {
        val targetPath = preferredGgufPath ?: resolvePreferredGgufPath()
        if (targetPath == null && !requireIfNoGguf && !localLlamaServer.currentState.isServerRunning) {
            return Result.success(localLlamaServer.currentState)
        }
        val res = localLlamaServer.ensureRunningAndLoaded(
            preferredGgufPath = targetPath,
            preferredPort = 8080
        )
        refreshLlamaHealthSilent()
        return res
    }

    fun loadLocalGgufIntoInApkServer(ggufPath: String) {
        if (_uiState.value.inApkLlamaState.isLoadingModel) return
        viewModelScope.launch {
            loadLocalGgufInternal(ggufPath, showToast = true)
        }
    }

    private suspend fun loadLocalGgufInternal(ggufPath: String, showToast: Boolean) {
        if (!localLlamaServer.currentState.isServerRunning) {
            withContext(Dispatchers.IO) { localLlamaServer.startHttpServer(8080) }.onSuccess { st ->
                _uiState.update { it.copy(inApkLlamaState = st, llamaEndpointInput = st.endpointUrl) }
            }
        }
        val cfg = _uiState.value.inApkLlamaState
        _uiState.update { it.copy(inApkLlamaState = localLlamaServer.currentState.copy(isLoadingModel = true, lastError = null)) }

        val result = localLlamaServer.loadModelFile(
            ggufFile = File(ggufPath),
            contextSize = cfg.contextSize,
            threads = cfg.threads
        )
        result.onSuccess { st ->
            val matchedCatalog = llamaCppEngine.catalogModels.firstOrNull {
                it.ggufFileName.equals(st.loadedModelName, ignoreCase = true)
            }
            _uiState.update { cur ->
                cur.copy(
                    inApkLlamaState = st,
                    selectedLlamaModelId = matchedCatalog?.id ?: cur.selectedLlamaModelId
                )
            }
            refreshLlamaHealthSilent()
            if (showToast) {
                emitToast("Model '${st.loadedModelName}' dimuatkan terus dalam APK!")
            }
        }.onFailure { err ->
            _uiState.update { it.copy(inApkLlamaState = localLlamaServer.currentState) }
            refreshLlamaHealthSilent()
            if (showToast) {
                emitToast(err.localizedMessage ?: "Gagal memuatkan model GGUF ke dalam APK.")
            }
        }
    }

    fun unloadInApkLlamaModel() {
        viewModelScope.launch {
            localLlamaServer.unloadModel()
            _uiState.update { it.copy(inApkLlamaState = localLlamaServer.currentState) }
            refreshLlamaHealthSilent()
            emitToast("Model dilepaskan daripada memori APK.")
        }
    }

    fun updateInApkLlamaConfig(contextSize: Int, threads: Int) {
        val current = _uiState.value.inApkLlamaState
        val cleanCtx = contextSize.coerceIn(512, 8192)
        val cleanThreads = threads.coerceIn(1, 8)
        _uiState.update {
            it.copy(
                inApkLlamaState = it.inApkLlamaState.copy(
                    contextSize = cleanCtx,
                    threads = cleanThreads
                )
            )
        }
        if (current.loadedModelPath.isNotBlank()) {
            loadLocalGgufIntoInApkServer(current.loadedModelPath)
        } else {
            emitToast("Tetapan ditetapkan: $cleanThreads thread · $cleanCtx konteks.")
        }
    }

    private suspend fun refreshLlamaHealthSilent() {
        val status = llamaCppEngine.checkServerHealth(_uiState.value.llamaEndpointInput)
        _uiState.update {
            it.copy(
                llamaServerStatus = status,
                inApkLlamaState = localLlamaServer.currentState
            )
        }
    }

    fun downloadLlamaModel(model: LlamaCppModel) {
        if (_uiState.value.downloadingGgufModelId != null) {
            emitToast("Muat turun lain sedang berjalan.")
            return
        }
        ggufDownloadJob?.cancel()
        ggufDownloadJob = viewModelScope.launch {
            _uiState.update { it.copy(downloadingGgufModelId = model.id, downloadingGgufProgress = 0f) }
            llamaCppEngine.downloadModel(model) { downloaded, total ->
                val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                _uiState.update { it.copy(downloadingGgufProgress = frac) }
            }.onSuccess { file ->
                val files = llamaCppEngine.scanLocalGgufFiles()
                _uiState.update {
                    it.copy(
                        downloadingGgufModelId = null,
                        downloadingGgufProgress = 0f,
                        selectedLlamaModelId = model.id,
                        localGgufFiles = files
                    )
                }
                emitToast("GGUF dimuat turun: ${file.name}. Memuatkan ke pelayan APK...")
                loadLocalGgufInternal(file.absolutePath, showToast = true)
            }.onFailure { err ->
                _uiState.update { it.copy(downloadingGgufModelId = null, downloadingGgufProgress = 0f) }
                emitToast(err.localizedMessage ?: "Gagal memuat turun model GGUF.")
            }
        }
    }

    fun deleteLocalGguf(file: LocalGgufFile) {
        viewModelScope.launch {
            if (_uiState.value.inApkLlamaState.loadedModelPath == file.path) {
                localLlamaServer.unloadModel()
            }
            val ok = llamaCppEngine.deleteLocalGguf(file.path)
            if (ok) {
                _uiState.update { it.copy(inApkLlamaState = localLlamaServer.currentState) }
                refreshLlamaHealthSilent()
                emitToast("Fail GGUF '${file.name}' dipadam.")
                scanLocalGgufFiles()
            } else {
                emitToast("Tidak dapat memadam '${file.name}' (mungkin fail baca sahaja).")
            }
        }
    }

    fun updateLlamaEndpoint(endpoint: String) {
        _uiState.update { it.copy(llamaEndpointInput = endpoint) }
    }

    fun checkLlamaServerHealth() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingLlamaHealth = true) }
            val status = llamaCppEngine.checkServerHealth(_uiState.value.llamaEndpointInput)
            _uiState.update {
                it.copy(
                    isCheckingLlamaHealth = false,
                    llamaServerStatus = status,
                    inApkLlamaState = localLlamaServer.currentState
                )
            }
            val toast = when {
                status.isOnline && status.isModelLoaded -> "Pelayan APK aktif: ${status.loadedModelId}"
                status.isOnline -> "Pelayan APK berjalan di ${status.endpoint} (belum ada .gguf dimuat)"
                else -> "Pelayan tidak aktif pada ${status.endpoint}"
            }
            emitToast(toast)
        }
    }

    fun updateAiCommitStyle(style: CommitStyle) {
        _uiState.update { it.copy(aiCommitStyle = style) }
    }

    fun updateAiCommitContextNote(note: String) {
        _uiState.update { it.copy(aiCommitContextNote = note) }
    }

    fun generateConciseCommitWithAiZero(applyDirectlyToPush: Boolean = false) {
        if (_uiState.value.isGeneratingCommit) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingCommit = true) }
            ensureInApkServerReadyForUse(requireIfNoGguf = false)
            val state = _uiState.value
            val model = activeLlamaModel()
            val repoName = if (state.createNewRepo) {
                state.newRepoName
            } else {
                state.selectedExistingRepo?.name.orEmpty()
            }
            val result = llamaCppEngine.generateConciseCommit(
                baseUrl = state.llamaEndpointInput,
                model = model,
                stagedFiles = state.stagedFiles,
                repoName = repoName,
                userNote = state.aiCommitContextNote,
                style = state.aiCommitStyle
            )
            _uiState.update { s ->
                s.copy(
                    isGeneratingCommit = false,
                    inApkLlamaState = localLlamaServer.currentState,
                    lastGeneratedCommit = result.message,
                    lastGeneratedCommitSource = "${result.modelLabel} · ${result.latencyMs}ms",
                    commitMessage = if (applyDirectlyToPush) result.message else s.commitMessage
                )
            }
            if (state.activeTab != AppTab.AI_ZERO && localLlamaServer.currentState.isIdleAutoSleepEnabled) {
                localLlamaServer.scheduleIdleSleep(15_000L)
            }
            if (applyDirectlyToPush) {
                emitToast("Mesej commit ringkas dijana: ${result.message}")
            }
        }
    }

    fun applyGeneratedCommitToPush(commitMsg: String) {
        val clean = commitMsg.trim()
        if (clean.isBlank()) return
        _uiState.update {
            it.copy(
                commitMessage = clean,
                activeTab = AppTab.PUSH,
                pushSubTab = 0
            )
        }
        emitToast("Mesej commit ditetapkan ke skrin Push.")
    }

    fun sendAiZeroCopilotPrompt(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank() || _uiState.value.isAiThinking) return
        val model = activeLlamaModel()
        val userMsg = AiZeroMessage(
            id = "u_${System.currentTimeMillis()}",
            role = AiMessageRole.USER,
            content = cleanPrompt,
            modelTag = model.parameterSize
        )
        _uiState.update { s ->
            s.copy(
                aiZeroMessages = s.aiZeroMessages + userMsg,
                isAiThinking = true
            )
        }

        viewModelScope.launch {
            ensureInApkServerReadyForUse(requireIfNoGguf = true)
            val state = _uiState.value
            val response = llamaCppEngine.chatWithCopilot(
                baseUrl = state.llamaEndpointInput,
                model = model,
                history = state.aiZeroMessages,
                userPrompt = cleanPrompt,
                stagedFiles = state.stagedFiles,
                activeCodeContext = "// ${state.termuxState.activeFileName}\n${state.termuxState.editorCode}"
            )
            response.onSuccess { (reply, elapsed) ->
                val maybeCommit = if (cleanPrompt.contains("commit", ignoreCase = true)) {
                    reply.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.trim('"', '`')?.take(68)
                } else null
                val loadedLabel = localLlamaServer.currentState.loadedModelName.ifBlank { model.displayName }
                val aiMsg = AiZeroMessage(
                    id = "a_${System.currentTimeMillis()}",
                    role = AiMessageRole.ASSISTANT,
                    content = reply,
                    modelTag = loadedLabel,
                    suggestedCommit = maybeCommit,
                    latencyMs = elapsed
                )
                _uiState.update { s ->
                    s.copy(
                        isAiThinking = false,
                        inApkLlamaState = localLlamaServer.currentState,
                        aiZeroMessages = s.aiZeroMessages + aiMsg
                    )
                }
            }.onFailure { err ->
                val repoName = if (state.createNewRepo) state.newRepoName else state.selectedExistingRepo?.name.orEmpty()
                val commitSuggestion = llamaCppEngine.buildLocalCommitSuggestion(
                    stagedFiles = state.stagedFiles,
                    repoName = repoName,
                    userNote = cleanPrompt,
                    style = state.aiCommitStyle
                )
                val inApk = localLlamaServer.currentState
                val guidance = buildString {
                    when {
                        !inApk.isServerRunning -> {
                            appendLine("Pelayan llama.cpp dalam APK (${state.llamaEndpointInput}) belum dimulakan.")
                            appendLine("Buka tab 'Pelayan' dan tekan 'Mulakan Pelayan APK'.")
                        }
                        inApk.loadedModelPath.isBlank() -> {
                            appendLine("Pelayan llama.cpp dalam APK sedang berjalan di ${inApk.endpointUrl}, tetapi tiada fail .gguf dimuatkan lagi.")
                            appendLine("Buka tab 'Model' untuk muat turun atau muatkan fail .gguf terus ke dalam memori APK.")
                        }
                        else -> {
                            appendLine("Ralat inferens pada pelayan APK (${err.localizedMessage ?: "ralat"}).")
                        }
                    }
                    appendLine()
                    append("Cadangan mesej commit ringkas dari analisis fail staged: $commitSuggestion")
                }
                val sysMsg = AiZeroMessage(
                    id = "s_${System.currentTimeMillis()}",
                    role = AiMessageRole.SYSTEM,
                    content = guidance,
                    modelTag = "llama.cpp APK",
                    suggestedCommit = commitSuggestion
                )
                _uiState.update { s ->
                    s.copy(
                        isAiThinking = false,
                        inApkLlamaState = inApk,
                        aiZeroMessages = s.aiZeroMessages + sysMsg
                    )
                }
            }
        }
    }

    fun clearAiZeroChat() {
        val loaded = _uiState.value.inApkLlamaState.loadedModelName
        val label = loaded.ifBlank { activeLlamaModel().displayName }
        _uiState.update { s ->
            s.copy(
                aiZeroMessages = listOf(
                    AiZeroMessage(
                        id = "ai_welcome_${System.currentTimeMillis()}",
                        role = AiMessageRole.SYSTEM,
                        content = "Sembang dikosongkan. Pelayan APK aktif di ${s.llamaEndpointInput} · Model: $label.",
                        modelTag = "llama.cpp APK"
                    )
                )
            )
        }
    }

    fun updateTermuxCommandInput(value: String) {
        val current = _uiState.value.termuxState
        if (current.ctrlActive && value.length == current.commandInput.length + 1) {
            val ch = value.lastOrNull()?.lowercaseChar()
            if (ch == 'l') {
                clearTermuxTerminal()
                _uiState.update { s -> s.copy(termuxState = s.termuxState.copy(ctrlActive = false, commandInput = "")) }
                return
            } else if (ch == 'c') {
                _uiState.update { s ->
                    val appended = s.termuxState.lines + TermuxOutputLine(
                        id = "ctrlc_${System.currentTimeMillis()}",
                        text = "${s.termuxState.promptPathLabel} \$ ${s.termuxState.commandInput}^C",
                        style = TermuxLineStyle.PROMPT
                    )
                    s.copy(termuxState = s.termuxState.copy(ctrlActive = false, commandInput = "", lines = appended.takeLast(300)))
                }
                return
            }
        }
        _uiState.update { s ->
            s.copy(termuxState = s.termuxState.copy(commandInput = value))
        }
    }

    fun setTermuxMode(mode: TermuxWorkspaceMode) {
        _uiState.update { s -> s.copy(termuxState = s.termuxState.copy(mode = mode)) }
    }

    fun clearTermuxTerminal() {
        _uiState.update { s ->
            s.copy(termuxState = s.termuxState.copy(lines = emptyList()))
        }
    }

    fun handleTermuxExtraKey(key: TermuxExtraKey) {
        val tx = _uiState.value.termuxState
        when (key) {
            TermuxExtraKey.ESC -> _uiState.update { s ->
                s.copy(termuxState = tx.copy(commandInput = "", ctrlActive = false, altActive = false))
            }
            TermuxExtraKey.SLASH -> _uiState.update { s ->
                s.copy(termuxState = tx.copy(commandInput = tx.commandInput + "/"))
            }
            TermuxExtraKey.MINUS -> _uiState.update { s ->
                s.copy(termuxState = tx.copy(commandInput = tx.commandInput + "-"))
            }
            TermuxExtraKey.CTRL -> _uiState.update { s ->
                s.copy(termuxState = tx.copy(ctrlActive = !tx.ctrlActive))
            }
            TermuxExtraKey.ALT -> _uiState.update { s ->
                s.copy(termuxState = tx.copy(altActive = !tx.altActive))
            }
            TermuxExtraKey.UP -> {
                val prev = tx.commandHistory.lastOrNull()
                if (prev != null) {
                    _uiState.update { s -> s.copy(termuxState = tx.copy(commandInput = prev)) }
                }
            }
            TermuxExtraKey.DOWN -> _uiState.update { s ->
                s.copy(termuxState = tx.copy(commandInput = ""))
            }
            TermuxExtraKey.TAB -> {
                val token = tx.commandInput.substringAfterLast(' ')
                if (token.isNotBlank()) {
                    val match = tx.workspaceFiles.firstOrNull { it.name.startsWith(token, ignoreCase = true) }?.name
                    if (match != null) {
                        val prefix = tx.commandInput.substringBeforeLast(token)
                        _uiState.update { s -> s.copy(termuxState = tx.copy(commandInput = prefix + match)) }
                    }
                } else {
                    _uiState.update { s -> s.copy(termuxState = tx.copy(commandInput = tx.commandInput + "    ")) }
                }
            }
            TermuxExtraKey.HOME, TermuxExtraKey.END, TermuxExtraKey.LEFT, TermuxExtraKey.RIGHT,
            TermuxExtraKey.PGUP, TermuxExtraKey.PGDN -> Unit
        }
    }

    fun executeTermuxCommand(rawCommand: String) {
        val trimmed = rawCommand.trim()
        val currentState = _uiState.value
        _uiState.update { s ->
            val nextHist = if (trimmed.isNotBlank()) (s.termuxState.commandHistory + trimmed).takeLast(40) else s.termuxState.commandHistory
            s.copy(
                termuxState = s.termuxState.copy(
                    commandInput = "",
                    ctrlActive = false,
                    altActive = false,
                    commandHistory = nextHist,
                    isRunningCommand = true
                )
            )
        }
        viewModelScope.launch {
            if (trimmed.equals("llama-server start", ignoreCase = true) || trimmed.equals("llama-server --start", ignoreCase = true)) {
                ensureInApkServerReadyForUse(requireIfNoGguf = true)
            } else if (trimmed.equals("llama-server stop", ignoreCase = true) || trimmed.equals("llama-server sleep", ignoreCase = true)) {
                localLlamaServer.sleepForRamSavings("Dimatikan dari Termux untuk jimat RAM.")
            }
            val latestEndpoint = _uiState.value.llamaEndpointInput
            val outcome = termuxEngine.executeCommand(
                rawCommand = trimmed,
                currentState = _uiState.value.termuxState,
                llamaEndpoint = latestEndpoint,
                stagedFiles = currentState.stagedFiles
            )
            val targetDir = outcome.newDir ?: File(_uiState.value.termuxState.currentDirPath.ifBlank { termuxEngine.getHomeDir().absolutePath })
            val refreshedFiles = termuxEngine.listWorkspaceFiles(targetDir)
            val openedEditor = outcome.openEditorFile?.let { f ->
                val (lang, code) = termuxEngine.readFileForEditor(f)
                Triple(f, lang, code)
            }

             _uiState.update { s ->
                val cur = s.termuxState
                val baseLines = if (outcome.clearPrevious) emptyList() else cur.lines
                val updatedLines = (baseLines + outcome.appendedLines).takeLast(300)
                val newDistro = outcome.activeDistro ?: cur.activeDistro
                val newInstalledDistros = outcome.installedDistros ?: cur.installedDistros
                s.copy(
                    termuxState = cur.copy(
                        currentDirPath = targetDir.absolutePath,
                        promptPathLabel = termuxEngine.formatPromptPath(targetDir, newDistro),
                        activeDistro = newDistro,
                        installedDistros = newInstalledDistros,
                        lines = updatedLines,
                        installedPackages = outcome.installedPackages ?: cur.installedPackages,
                        workspaceFiles = refreshedFiles,
                        activeFileName = openedEditor?.first?.name ?: cur.activeFileName,
                        activeFilePath = openedEditor?.first?.absolutePath ?: cur.activeFilePath,
                        activeLanguage = openedEditor?.second ?: cur.activeLanguage,
                        editorCode = openedEditor?.third ?: cur.editorCode,
                        liveRunResult = outcome.runResult ?: cur.liveRunResult,
                        mode = outcome.switchMode ?: cur.mode,
                        isRunningCommand = false
                    )
                )
            }
        }
    }

    fun selectTermuxWorkspaceFile(item: TermuxFileItem) {
        if (item.isDirectory) {
            executeTermuxCommand("cd \"${item.name}\"")
            return
        }
        viewModelScope.launch {
            val file = File(item.path)
            val (lang, code) = termuxEngine.readFileForEditor(file)
            val run = CodeSimulatorEngine.simulateSingleCode(lang, file.name, code)
            _uiState.update { s ->
                s.copy(
                    termuxState = s.termuxState.copy(
                        activeFileName = file.name,
                        activeFilePath = file.absolutePath,
                        activeLanguage = lang,
                        editorCode = code,
                        liveRunResult = run
                    )
                )
            }
        }
    }

    fun createTermuxWorkspaceFile(fileName: String) {
        val clean = fileName.trim().replace("/", "")
        if (clean.isBlank()) return
        viewModelScope.launch {
            val dir = File(_uiState.value.termuxState.currentDirPath.ifBlank { termuxEngine.getHomeDir().absolutePath })
            val target = File(dir, clean)
            val lang = SimLanguage.fromFileName(clean) ?: SimLanguage.PYTHON
            val template = CodeSimulatorEngine.sampleCode(lang)
            termuxEngine.saveEditorCode(target.absolutePath, template)
            val refreshed = termuxEngine.listWorkspaceFiles(dir)
            val run = CodeSimulatorEngine.simulateSingleCode(lang, clean, template)
            _uiState.update { s ->
                s.copy(
                    termuxState = s.termuxState.copy(
                        workspaceFiles = refreshed,
                        activeFileName = clean,
                        activeFilePath = target.absolutePath,
                        activeLanguage = lang,
                        editorCode = template,
                        liveRunResult = run
                    )
                )
            }
            emitToast("Fail '$clean' dicipta dalam Termux.")
        }
    }

    fun updateTermuxEditorCode(code: String) {
        _uiState.update { s -> s.copy(termuxState = s.termuxState.copy(editorCode = code)) }
    }

    fun saveAndRunTermuxEditorCode() {
        val tx = _uiState.value.termuxState
        viewModelScope.launch {
            val filePath = tx.activeFilePath.ifBlank {
                File(termuxEngine.getHomeDir(), tx.activeFileName).absolutePath
            }
            termuxEngine.saveEditorCode(filePath, tx.editorCode)
            val lang = SimLanguage.fromFileName(tx.activeFileName) ?: tx.activeLanguage
            val result = CodeSimulatorEngine.simulateSingleCode(lang, tx.activeFileName, tx.editorCode)
            val consoleAppend = buildList {
                add(TermuxOutputLine("tx_run_${System.currentTimeMillis()}", "${tx.promptPathLabel} \$ run ${tx.activeFileName}", TermuxLineStyle.PROMPT))
                result.stdout.forEachIndexed { i, line ->
                    add(
                        TermuxOutputLine(
                            id = "tx_out_${System.currentTimeMillis()}_$i",
                            text = line.text,
                            style = when {
                                line.isError -> TermuxLineStyle.STDERR
                                line.isSystem -> TermuxLineStyle.SYSTEM
                                else -> TermuxLineStyle.STDOUT
                            }
                        )
                    )
                }
            }
            _uiState.update { s ->
                val cur = s.termuxState
                s.copy(
                    termuxState = cur.copy(
                        activeFilePath = filePath,
                        activeLanguage = lang,
                        liveRunResult = result,
                        lines = (cur.lines + consoleAppend).takeLast(300),
                        liveWebConsoleLogs = emptyList()
                    )
                )
            }
        }
    }

    fun pushActiveTermuxFile() {
        val tx = _uiState.value.termuxState
        viewModelScope.launch {
            val file = File(tx.activeFilePath.ifBlank { File(termuxEngine.getHomeDir(), tx.activeFileName).absolutePath })
            termuxEngine.saveEditorCode(file.absolutePath, tx.editorCode)
            val staged = StagedFile(
                uri = Uri.fromFile(file),
                relativePath = file.name,
                name = file.name,
                sizeBytes = file.length(),
                mimeType = "text/plain",
                isStandalone = true
            )
            _uiState.update { s ->
                val merged = (s.stagedFiles + staged).distinctBy { it.relativePath }
                s.copy(
                    standaloneFiles = (s.standaloneFiles + staged).distinctBy { it.relativePath },
                    stagedFiles = merged,
                    stagedSourceLabel = "Termux Workspace",
                    activeTab = AppTab.PUSH,
                    pushSubTab = 0
                )
            }
            emitToast("'${file.name}' ditambah ke senarai GitHub Push.")
        }
    }

    fun appendTermuxWebConsoleLog(log: String) {
        _uiState.update { s ->
            val updated = (s.termuxState.liveWebConsoleLogs + log).takeLast(25)
            s.copy(termuxState = s.termuxState.copy(liveWebConsoleLogs = updated))
        }
    }

    // ---- GitHub Actions Build Notifications & Artifact Download ----

    fun refreshNotificationPermissionState() {
        val granted = GitHubActionsNotifier.hasNotificationPermission(getApplication())
        _uiState.update { it.copy(hasNotificationPermission = granted) }
    }

    fun toggleActionsNotifications(enabled: Boolean) {
        tokenStore.saveActionsNotificationsEnabled(enabled)
        _uiState.update { it.copy(actionsNotificationsEnabled = enabled) }
        if (enabled) {
            startActionsBuildMonitor()
            checkAllReposForSuccessfulBuilds(forceImmediate = true)
            emitToast("Notifikasi build GitHub Actions diaktifkan.")
        } else {
            actionsMonitorJob?.cancel()
            emitToast("Notifikasi build GitHub Actions dimatikan.")
        }
    }

    fun toggleActionsAutoExtract(enabled: Boolean) {
        _uiState.update { it.copy(actionsAutoExtractZip = enabled) }
    }

    fun dismissActionsAlert(runId: Long) {
        _uiState.update { state ->
            state.copy(actionsBuildAlerts = state.actionsBuildAlerts.filterNot { it.runId == runId })
        }
    }

    fun handleActionsNotificationIntent(repoFullName: String?, runId: Long?) {
        if (repoFullName.isNullOrBlank()) return
        val cleanRunId = runId?.takeIf { it > 0L }
        val existingRepo = _uiState.value.userRepos.firstOrNull {
            it.fullName.equals(repoFullName, ignoreCase = true)
        }
        if (existingRepo != null) {
            _uiState.update { it.copy(activeTab = AppTab.PUSH, pushSubTab = 1) }
            openGitHubActions(existingRepo, autoExpandRunId = cleanRunId)
        } else {
            pendingDeepLinkActionsRepo = repoFullName
            pendingDeepLinkActionsRunId = cleanRunId
            _uiState.update { it.copy(activeTab = AppTab.PUSH, pushSubTab = 1) }
            if (_uiState.value.account != null) {
                refreshRepos()
            }
        }
    }

    fun openGitHubActions(repo: GitHubRepo, autoExpandRunId: Long? = null) {
        _uiState.update { state ->
            state.copy(
                actionsRepo = repo,
                actionsRuns = emptyList(),
                actionsRepoArtifacts = emptyList(),
                actionsRunArtifactsMap = emptyMap(),
                actionsLoadingRunArtifactsIds = emptySet(),
                actionsExpandedRunId = autoExpandRunId,
                isLoadingActions = true,
                actionsError = null,
                actionsBuildAlerts = state.actionsBuildAlerts.filterNot {
                    it.repoFullName.equals(repo.fullName, ignoreCase = true)
                }
            )
        }
        refreshGitHubActions(repo, autoExpandRunId)
    }

    fun openGitHubActionsByFullName(repoFullName: String, autoExpandRunId: Long? = null) {
        val repo = _uiState.value.userRepos.firstOrNull {
            it.fullName.equals(repoFullName, ignoreCase = true)
        } ?: return
        openGitHubActions(repo, autoExpandRunId)
    }

    fun closeGitHubActions() {
        _uiState.update {
            it.copy(
                actionsRepo = null,
                actionsExpandedRunId = null,
                actionsError = null,
                isLoadingActions = false
            )
        }
    }

    fun refreshGitHubActions(
        targetRepo: GitHubRepo? = _uiState.value.actionsRepo,
        autoExpandRunId: Long? = _uiState.value.actionsExpandedRunId
    ) {
        val repo = targetRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingActions = true, actionsError = null) }
            val runsRes = repository.fetchWorkflowRuns(repo.owner.login, repo.name, perPage = 25)
            val artifactsRes = repository.fetchRepoArtifacts(repo.owner.login, repo.name)

            if (_uiState.value.actionsRepo?.id != repo.id) return@launch

            val runs = runsRes.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isLoadingActions = false,
                        actionsError = err.localizedMessage ?: "Gagal memuatkan workflow GitHub Actions."
                    )
                }
                return@launch
            }
            val artifacts = artifactsRes.getOrDefault(emptyList())
            val newlySucceeded = runs.filter { it.isCompletedSuccess }.map { it.id }
            if (newlySucceeded.isNotEmpty()) {
                tokenStore.markWorkflowRunIdsNotified(newlySucceeded)
            }

            val expandTarget = autoExpandRunId?.takeIf { id -> runs.any { it.id == id } }
                ?: runs.firstOrNull { it.isCompletedSuccess }?.id

            _uiState.update {
                it.copy(
                    isLoadingActions = false,
                    actionsRuns = runs,
                    actionsRepoArtifacts = artifacts,
                    actionsExpandedRunId = expandTarget,
                    actionsError = if (artifactsRes.isFailure) {
                        "Workflow dimuat, tetapi gagal membaca artifact: ${artifactsRes.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    } else null
                )
            }

            if (expandTarget != null) {
                loadArtifactsForRun(repo, expandTarget)
            }
        }
    }

    fun toggleExpandWorkflowRun(runId: Long) {
        val state = _uiState.value
        val repo = state.actionsRepo ?: return
        if (state.actionsExpandedRunId == runId) {
            _uiState.update { it.copy(actionsExpandedRunId = null) }
        } else {
            _uiState.update { it.copy(actionsExpandedRunId = runId) }
            if (runId !in state.actionsRunArtifactsMap) {
                loadArtifactsForRun(repo, runId)
            }
        }
    }

    private fun loadArtifactsForRun(repo: GitHubRepo, runId: Long) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(actionsLoadingRunArtifactsIds = it.actionsLoadingRunArtifactsIds + runId)
            }
            repository.fetchRunArtifacts(repo.owner.login, repo.name, runId)
                .onSuccess { list ->
                    _uiState.update { state ->
                        if (state.actionsRepo?.id != repo.id) return@update state
                        state.copy(
                            actionsRunArtifactsMap = state.actionsRunArtifactsMap + (runId to list),
                            actionsLoadingRunArtifactsIds = state.actionsLoadingRunArtifactsIds - runId
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            actionsLoadingRunArtifactsIds = state.actionsLoadingRunArtifactsIds - runId
                        )
                    }
                    emitToast(err.localizedMessage ?: "Gagal memuatkan fail artifact.")
                }
        }
    }

    fun downloadGitHubArtifact(artifact: GitHubArtifact) {
        val state = _uiState.value
        val repo = state.actionsRepo ?: return
        if (state.actionsActiveDownload != null) {
            emitToast("Tunggu muat turun semasa selesai.")
            return
        }
        actionsDownloadJob?.cancel()
        actionsDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    actionsActiveDownload = ArtifactDownloadProgress(
                        artifactId = artifact.id,
                        downloadedBytes = 0L,
                        totalBytes = artifact.sizeInBytes,
                        statusText = "Menyediakan muat turun..."
                    )
                )
            }
            artifactDownloader.downloadArtifact(
                repoFullName = repo.fullName,
                artifact = artifact,
                autoExtractZip = _uiState.value.actionsAutoExtractZip
            ) { downloaded, total, statusText ->
                _uiState.update { cur ->
                    cur.copy(
                        actionsActiveDownload = ArtifactDownloadProgress(
                            artifactId = artifact.id,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            statusText = statusText
                        )
                    )
                }
            }.onSuccess { result ->
                _uiState.update { cur ->
                    cur.copy(
                        actionsActiveDownload = null,
                        actionsDownloadedResults = cur.actionsDownloadedResults + (artifact.id to result)
                    )
                }
                GitHubActionsNotifier.notifyArtifactDownloaded(
                    context = getApplication(),
                    repoFullName = repo.fullName,
                    artifactName = artifact.name,
                    extractedCount = result.extractedFiles.size
                )
                val msg = if (result.extractedFiles.isNotEmpty()) {
                    "'${artifact.name}' selesai (${result.extractedFiles.size} fail diekstrak ke Downloads)!"
                } else {
                    "'${result.zipFile.name}' selesai dimuat turun ke Downloads!"
                }
                emitToast(msg)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { cur -> cur.copy(actionsActiveDownload = null) }
                emitToast(err.localizedMessage ?: "Gagal memuat turun artifact.")
            }
        }
    }

    fun openDownloadedArtifactFile(file: DownloadedArtifactFile) {
        val target = File(file.absolutePath)
        if (!target.exists()) {
            emitToast("Fail tidak ditemui di peranti.")
            return
        }
        if (ApkInstallerHelper.isApkFileName(file.name)) {
            openApkInstallerForFile(
                file = target,
                displayName = file.name,
                mediaStoreUriString = file.mediaStoreUri
            )
            return
        }
        val app = getApplication<Application>()
        val uri = runCatching {
            FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", target)
        }.getOrElse {
            emitToast("Gagal membuka fail: ${it.localizedMessage}")
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, file.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            app.startActivity(Intent.createChooser(intent, "Buka ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            emitToast("Tiada aplikasi ditemui untuk membuka '${file.name}'. Fail telah disimpan di Downloads.")
        }
    }

    fun shareDownloadedArtifactFile(file: DownloadedArtifactFile) {
        val target = File(file.absolutePath)
        if (!target.exists()) {
            emitToast("Fail tidak ditemui di peranti.")
            return
        }
        val app = getApplication<Application>()
        val uri = runCatching {
            FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", target)
        }.getOrElse {
            emitToast("Gagal berkongsi fail: ${it.localizedMessage}")
            return
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = file.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        viewModelScope.launch {
            _shareIntentEvents.emit(Intent.createChooser(sendIntent, "Kongsi ${file.name}"))
        }
    }

    fun openArtifactFolderInFilesTab(folderPath: String) {
        val dir = File(folderPath)
        if (!dir.exists() || !dir.isDirectory) {
            emitToast("Folder muat turun tidak ditemui.")
            return
        }
        _uiState.update {
            it.copy(
                actionsRepo = null,
                activeTab = AppTab.FILES,
                browserSource = BrowserSource.LOCAL_STORAGE,
                localCurrentDirPath = dir.absolutePath
            )
        }
        loadLocalDirectory(dir)
    }

    fun startActionsBuildMonitor() {
        actionsMonitorJob?.cancel()
        if (_uiState.value.account == null || !_uiState.value.actionsNotificationsEnabled) return
        actionsMonitorJob = viewModelScope.launch {
            while (true) {
                delay(45_000L)
                if (_uiState.value.account != null && _uiState.value.actionsNotificationsEnabled) {
                    checkAllReposForSuccessfulBuilds(forceImmediate = false)
                }
            }
        }
    }

    fun checkAllReposForSuccessfulBuilds(
        forceImmediate: Boolean,
        priorityRepoFullName: String? = null
    ) {
        val state = _uiState.value
        if (state.account == null || state.userRepos.isEmpty()) return
        if (!state.actionsNotificationsEnabled && !forceImmediate) return
        if (state.isCheckingActionsBackground) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingActionsBackground = true) }
            try {
                val baseList = buildList {
                    if (!priorityRepoFullName.isNullOrBlank()) {
                        state.userRepos.firstOrNull {
                            it.fullName.equals(priorityRepoFullName, ignoreCase = true)
                        }?.let { add(it) }
                    }
                    state.browsingRepo?.let { add(it) }
                    addAll(state.userRepos)
                }.distinctBy { it.id }.take(6)

                val knownIds = tokenStore.getNotifiedWorkflowRunIds()
                val isFirstInit = !tokenStore.isActionsBaselineInitialized()
                val newlyFoundIds = mutableSetOf<Long>()
                val newAlerts = mutableListOf<ActionsBuildAlert>()

                for (repo in baseList) {
                    val runs = repository.fetchWorkflowRuns(repo.owner.login, repo.name, perPage = 10)
                        .getOrNull() ?: continue
                    val successfulRuns = runs.filter { it.isCompletedSuccess }
                    if (successfulRuns.isEmpty()) continue

                    if (isFirstInit && !forceImmediate) {
                        newlyFoundIds += successfulRuns.map { it.id }
                        continue
                    }

                    val freshRuns = successfulRuns.filter { it.id !in knownIds }
                    val candidateRuns = if (forceImmediate && freshRuns.isEmpty()) {
                        // On manual check, surface the latest run in-app if not already alerted
                        successfulRuns.take(1).filter { r ->
                            _uiState.value.actionsBuildAlerts.none { it.runId == r.id }
                        }
                    } else {
                        freshRuns.take(2)
                    }

                    for (run in candidateRuns) {
                        val artifactCount = repository.fetchRunArtifacts(repo.owner.login, repo.name, run.id)
                            .getOrNull()
                            ?.count { !it.expired }
                            ?: 0
                        newlyFoundIds += run.id
                        newAlerts += ActionsBuildAlert(
                            runId = run.id,
                            repoFullName = repo.fullName,
                            repoName = repo.name,
                            workflowLabel = run.label,
                            runNumber = run.runNumber,
                            branch = run.headBranch ?: repo.defaultBranch,
                            artifactCount = artifactCount,
                            timestampLabel = run.updatedAt.orEmpty().replace("T", " ").removeSuffix("Z").take(16)
                        )
                        if (run.id !in knownIds) {
                            GitHubActionsNotifier.notifySuccessfulBuild(
                                context = getApplication(),
                                repoFullName = repo.fullName,
                                run = run,
                                artifactCount = artifactCount
                            )
                        }
                    }
                }

                if (isFirstInit) {
                    tokenStore.setActionsBaselineInitialized(true)
                }
                if (newlyFoundIds.isNotEmpty()) {
                    tokenStore.markWorkflowRunIdsNotified(newlyFoundIds)
                }
                if (newAlerts.isNotEmpty()) {
                    _uiState.update { cur ->
                        val merged = (newAlerts + cur.actionsBuildAlerts)
                            .distinctBy { it.runId }
                            .take(10)
                        cur.copy(actionsBuildAlerts = merged)
                    }
                    val first = newAlerts.first()
                    val extra = if (first.artifactCount > 0) " (${first.artifactCount} fail sedia)" else ""
                    emitToast("Build berjaya · ${first.repoName}: ${first.workflowLabel} #${first.runNumber}$extra")
                } else if (forceImmediate) {
                    emitToast("Tiada build baharu yang berjaya dikesan buat masa ini.")
                }
            } finally {
                _uiState.update { it.copy(isCheckingActionsBackground = false) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        wifiDirectSimJob?.cancel()
        storageAnalysisJob?.cancel()
        ggufDownloadJob?.cancel()
        actionsMonitorJob?.cancel()
        actionsDownloadJob?.cancel()
        webShareServer.stop()
        localLlamaServer.destroy()
    }

    // ---- Built-in Red-Black-Green APK Installer ----

    fun openApkInstallerForFile(
        file: File,
        displayName: String = file.name,
        mediaStoreUriString: String? = null
    ) {
        if (!file.exists()) {
            emitToast("Fail APK '${displayName}' tidak ditemui.")
            return
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val session = withContext(Dispatchers.IO) {
                ApkInstallerHelper.inspectApkFile(
                    context = app,
                    apkFile = file,
                    displayName = displayName,
                    mediaStoreUriString = mediaStoreUriString,
                    isTemporaryCopy = false
                )
            }
            _uiState.update { it.copy(apkInstallSession = session) }
        }
    }

    fun openApkInstallerForUri(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val copied = withContext(Dispatchers.IO) {
                ApkInstallerHelper.copyApkUriToCache(app, uri)
            }
            if (copied == null) {
                emitToast("Gagal membaca fail APK yang dipilih.")
                return@launch
            }
            val (cacheFile, displayName) = copied
            val session = withContext(Dispatchers.IO) {
                ApkInstallerHelper.inspectApkFile(
                    context = app,
                    apkFile = cacheFile,
                    displayName = displayName,
                    sourceUriString = uri.toString(),
                    isTemporaryCopy = true
                )
            }
            _uiState.update { it.copy(apkInstallSession = session) }
        }
    }

    fun closeApkInstaller() {
        val current = _uiState.value.apkInstallSession
        _uiState.update { it.copy(apkInstallSession = null) }
        if (current != null && current.activeSessionId > 0) {
            ApkInstallSessionManager.abandonSessionQuietly(getApplication(), current.activeSessionId)
        }
        if (current != null && current.isTemporaryCopy && !current.filePath.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(current.filePath).delete() }
            }
        }
    }

    private fun observeApkInstallEvents() {
        viewModelScope.launch {
            ApkInstallEventBus.events.collect { event ->
                val current = _uiState.value.apkInstallSession ?: return@collect
                when (event) {
                    is ApkInstallCallbackEvent.ProgressChanged -> {
                        if (current.stage == ApkInstallStage.INSTALLING) {
                            _uiState.update {
                                val latest = it.apkInstallSession ?: return@update it
                                if (latest.stage != ApkInstallStage.INSTALLING) return@update it
                                it.copy(
                                    apkInstallSession = latest.copy(
                                        activeSessionId = if (event.sessionId > 0) event.sessionId else latest.activeSessionId,
                                        installProgress = event.progress.coerceIn(0f, 1f),
                                        statusDetail = event.statusText
                                    )
                                )
                            }
                        }
                    }

                    is ApkInstallCallbackEvent.PendingUserAction -> {
                        _uiState.update {
                            val latest = it.apkInstallSession ?: return@update it
                            it.copy(
                                apkInstallSession = latest.copy(
                                    activeSessionId = if (event.sessionId > 0) event.sessionId else latest.activeSessionId,
                                    installProgress = 0.94f,
                                    statusDetail = "Menunggu pengesahan keselamatan Android...",
                                    stage = ApkInstallStage.INSTALLING,
                                    errorMessage = null
                                )
                            )
                        }
                        _apkConfirmIntentEvents.emit(event.confirmIntent)
                    }

                    is ApkInstallCallbackEvent.Success -> {
                        _uiState.update {
                            val latest = it.apkInstallSession ?: return@update it
                            it.copy(
                                apkInstallSession = latest.copy(
                                    packageName = latest.packageName.ifBlank { event.packageName },
                                    stage = ApkInstallStage.INSTALLED_ASK_DELETE,
                                    activeSessionId = -1,
                                    installProgress = 1f,
                                    statusDetail = "",
                                    errorMessage = null
                                )
                            )
                        }
                    }

                    is ApkInstallCallbackEvent.Aborted -> {
                        _uiState.update {
                            val latest = it.apkInstallSession ?: return@update it
                            it.copy(
                                apkInstallSession = latest.copy(
                                    stage = ApkInstallStage.READY,
                                    activeSessionId = -1,
                                    installProgress = 0f,
                                    statusDetail = "",
                                    errorMessage = null
                                )
                            )
                        }
                        emitToast(event.message)
                    }

                    is ApkInstallCallbackEvent.Failure -> {
                        _uiState.update {
                            val latest = it.apkInstallSession ?: return@update it
                            it.copy(
                                apkInstallSession = latest.copy(
                                    stage = ApkInstallStage.FAILED,
                                    activeSessionId = -1,
                                    installProgress = 0f,
                                    statusDetail = "",
                                    errorMessage = event.message
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun startApkSessionInstall() {
        val current = _uiState.value.apkInstallSession ?: return
        val app = getApplication<Application>()
        if (!ApkInstallerHelper.canRequestPackageInstalls(app)) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        stage = ApkInstallStage.NEEDS_PERMISSION,
                        errorMessage = null
                    )
                )
            }
            return
        }
        val path = current.filePath
        val apkFile = if (!path.isNullOrBlank()) File(path) else null
        if (apkFile == null || !apkFile.exists()) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        stage = ApkInstallStage.FAILED,
                        errorMessage = "Fail APK tidak ditemui di '${current.fileName}'."
                    )
                )
            }
            return
        }
        if (apkFile.length() <= 0L) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        fileSizeBytes = 0L,
                        stage = ApkInstallStage.FAILED,
                        errorMessage = "Fail APK '${current.fileName}' kosong (0 B) atau rosak. Sila buka semula fail APK asal."
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                apkInstallSession = current.copy(
                    stage = ApkInstallStage.INSTALLING,
                    installProgress = 0.02f,
                    statusDetail = "Memulakan PackageInstaller ${ApkInstallerHelper.getAndroidVersionLabel()}...",
                    errorMessage = null
                )
            )
        }

        viewModelScope.launch {
            val result = ApkInstallSessionManager.startSessionInstall(
                context = app,
                apkFile = apkFile,
                packageName = current.packageName
            )
            result.onSuccess { sessionId ->
                _uiState.update { state ->
                    val latest = state.apkInstallSession ?: return@update state
                    if (latest.stage != ApkInstallStage.INSTALLING) return@update state
                    state.copy(
                        apkInstallSession = latest.copy(activeSessionId = sessionId)
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    val latest = state.apkInstallSession ?: return@update state
                    state.copy(
                        apkInstallSession = latest.copy(
                            stage = ApkInstallStage.FAILED,
                            activeSessionId = -1,
                            installProgress = 0f,
                            statusDetail = "",
                            errorMessage = err.localizedMessage
                                ?: "Sesi PackageInstaller gagal dimulakan. Anda boleh cuba 'Guna Pemasang Sistem'."
                        )
                    )
                }
            }
        }
    }

    fun buildApkUnknownSourcesIntent(): Intent {
        return ApkInstallerHelper.buildUnknownSourcesSettingsIntent(getApplication())
    }

    fun refreshApkInstallPermission() {
        val current = _uiState.value.apkInstallSession ?: return
        if (current.stage == ApkInstallStage.NEEDS_PERMISSION &&
            ApkInstallerHelper.canRequestPackageInstalls(getApplication())
        ) {
            _uiState.update {
                it.copy(apkInstallSession = current.copy(stage = ApkInstallStage.READY, errorMessage = null))
            }
        }
    }

    fun prepareApkInstallIntent(forResult: Boolean): Intent? {
        val current = _uiState.value.apkInstallSession ?: return null
        val app = getApplication<Application>()
        if (!ApkInstallerHelper.canRequestPackageInstalls(app)) {
            _uiState.update {
                it.copy(apkInstallSession = current.copy(stage = ApkInstallStage.NEEDS_PERMISSION, errorMessage = null))
            }
            return null
        }
        val path = current.filePath
        val apkFile = if (!path.isNullOrBlank()) File(path) else null
        if (apkFile == null || !apkFile.exists()) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        stage = ApkInstallStage.FAILED,
                        errorMessage = "Fail APK tidak ditemui di '${current.fileName}'."
                    )
                )
            }
            return null
        }
        if (apkFile.length() <= 0L) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        fileSizeBytes = 0L,
                        stage = ApkInstallStage.FAILED,
                        errorMessage = "Fail APK '${current.fileName}' kosong (0 B) atau rosak. Sila buka semula fail APK asal."
                    )
                )
            }
            return null
        }
        return runCatching {
            ApkInstallerHelper.buildInstallIntent(app, apkFile, forResult = forResult)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        stage = ApkInstallStage.FAILED,
                        errorMessage = err.localizedMessage ?: "Pemasang sistem Android tidak dapat dibuka."
                    )
                )
            }
        }.getOrNull()
    }

    fun markApkInstallLaunched() {
        val current = _uiState.value.apkInstallSession ?: return
        _uiState.update {
            it.copy(
                apkInstallSession = current.copy(
                    stage = ApkInstallStage.INSTALLING,
                    errorMessage = null
                )
            )
        }
    }

    fun onApkInstallLaunchFailed(message: String?) {
        val current = _uiState.value.apkInstallSession ?: return
        _uiState.update {
            it.copy(
                apkInstallSession = current.copy(
                    stage = ApkInstallStage.FAILED,
                    errorMessage = message ?: "Gagal membuka pemasang APK sistem."
                )
            )
        }
    }

    fun onApkInstallActivityResult(resultOk: Boolean) {
        val current = _uiState.value.apkInstallSession ?: return
        if (current.stage != ApkInstallStage.INSTALLING) return
        if (resultOk) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        stage = ApkInstallStage.INSTALLED_ASK_DELETE,
                        errorMessage = null
                    )
                )
            }
            return
        }
        val app = getApplication<Application>()
        val installedNow = !current.isUpdate &&
            current.packageName.isNotBlank() &&
            ApkInstallerHelper.isPackageInstalled(app, current.packageName)
        if (installedNow) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        stage = ApkInstallStage.INSTALLED_ASK_DELETE,
                        errorMessage = null
                    )
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        stage = ApkInstallStage.READY,
                        errorMessage = null
                    )
                )
            }
            emitToast("Pemasangan dibatalkan atau belum disahkan. Tekan PASANG APK untuk cuba lagi.")
        }
    }

    fun startApkInstallation() {
        val installIntent = prepareApkInstallIntent(forResult = false) ?: return
        val app = getApplication<Application>()
        runCatching {
            app.startActivity(installIntent)
        }.onSuccess {
            markApkInstallLaunched()
        }.onFailure { err ->
            onApkInstallLaunchFailed(err.localizedMessage)
        }
    }

    fun checkApkInstallOutcome(
        installedPackageName: String? = null,
        forceMarkInstalled: Boolean = false,
        showPendingToast: Boolean = false
    ) {
        val current = _uiState.value.apkInstallSession ?: return
        if (current.stage != ApkInstallStage.INSTALLING) return
        val app = getApplication<Application>()
        val matchedByBroadcast = !installedPackageName.isNullOrBlank() &&
            (current.packageName.isBlank() || current.packageName == installedPackageName)
        val matchedByQuery = !current.isUpdate &&
            current.packageName.isNotBlank() &&
            ApkInstallerHelper.isPackageInstalled(app, current.packageName)

        if (forceMarkInstalled || matchedByBroadcast || matchedByQuery) {
            _uiState.update {
                it.copy(
                    apkInstallSession = current.copy(
                        packageName = current.packageName.ifBlank { installedPackageName.orEmpty() },
                        stage = ApkInstallStage.INSTALLED_ASK_DELETE,
                        errorMessage = null
                    )
                )
            }
        } else if (showPendingToast) {
            emitToast("Pemasangan belum dikesan selesai. Tekan 'Sudah Siap Dipasang' jika selesai.")
        }
    }

    fun markApkInstalledManually() {
        checkApkInstallOutcome(forceMarkInstalled = true)
    }

    fun confirmDeleteInstalledApk() {
        val current = _uiState.value.apkInstallSession ?: return
        viewModelScope.launch {
            val app = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                ApkInstallerHelper.deleteApkFileAndReferences(app, current)
            }
            result.onSuccess { freedBytes ->
                _uiState.update {
                    it.copy(
                        apkInstallSession = current.copy(
                            fileSizeBytes = freedBytes,
                            stage = ApkInstallStage.DELETED,
                            errorMessage = null
                        )
                    )
                }
                if (_uiState.value.browserSource == BrowserSource.LOCAL_STORAGE) {
                    val dirPath = _uiState.value.localCurrentDirPath
                    if (dirPath.isNotBlank()) {
                        val dir = File(dirPath)
                        if (dir.exists() && dir.isDirectory) {
                            loadLocalDirectory(dir)
                        }
                    }
                }
                emitToast("Fail APK '${current.fileName}' dipadam (${FormatUtils.formatBytes(freedBytes)} dibebaskan).")
            }.onFailure { err ->
                val message = err.localizedMessage ?: "Gagal memadam fail APK '${current.fileName}'."
                _uiState.update {
                    it.copy(
                        apkInstallSession = current.copy(
                            stage = ApkInstallStage.FAILED,
                            errorMessage = message
                        )
                    )
                }
                emitToast(message)
            }
        }
    }

    fun keepInstalledApk() {
        val current = _uiState.value.apkInstallSession ?: return
        _uiState.update {
            it.copy(
                apkInstallSession = current.copy(
                    stage = ApkInstallStage.KEPT,
                    errorMessage = null
                )
            )
        }
        emitToast("Fail APK '${current.fileName}' disimpan.")
    }

    fun canLaunchInstalledApk(packageName: String): Boolean {
        return ApkInstallerHelper.buildLaunchAppIntent(getApplication(), packageName) != null
    }

    fun launchInstalledApkApp() {
        val pkg = _uiState.value.apkInstallSession?.packageName.orEmpty()
        val app = getApplication<Application>()
        val intent = ApkInstallerHelper.buildLaunchAppIntent(app, pkg)
        if (intent == null) {
            emitToast("Tiada skrin pelancaran ditemui untuk aplikasi ini.")
            return
        }
        runCatching {
            app.startActivity(intent)
        }.onFailure {
            emitToast("Gagal membuka aplikasi.")
        }
    }

    private fun emitToast(message: String) {
        viewModelScope.launch { _toastEvents.emit(message) }
    }
}
