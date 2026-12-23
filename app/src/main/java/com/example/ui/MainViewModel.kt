package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.files.BreadcrumbItem
import com.example.data.files.FilePreviewResult
import com.example.data.files.FileSortOption
import com.example.data.files.IgnoreRules
import com.example.data.files.LocalFileNode
import com.example.data.files.LocalStorageManager
import com.example.data.files.QuickStorageFolder
import com.example.data.files.SafFileManager
import com.example.data.files.SafNode
import com.example.data.files.StagedFile
import com.example.data.files.StorageStats
import com.example.data.local.AppDatabase
import com.example.data.local.PushFileLogEntity
import com.example.data.local.PushHistoryEntity
import com.example.data.local.SavedFolderEntity
import com.example.data.local.SecureTokenStore
import com.example.data.remote.GitHubClient
import com.example.data.remote.GitHubCommitListItem
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.repository.AuthenticatedAccount
import com.example.data.repository.GitHubPushRepository
import com.example.data.repository.PushLogEntry
import com.example.data.repository.PushLogLevel
import com.example.data.repository.PushProgressSnapshot
import com.example.data.repository.PushRequestConfig
import com.example.data.repository.PushStage
import com.example.data.repository.PushSuccessResult
import com.example.data.simulator.CodeSimulatorEngine
import com.example.data.simulator.FolderSimulationSummary
import com.example.data.simulator.SimLanguage
import com.example.data.simulator.SimRunResult
import com.example.data.simulator.SimulatedProjectFile
import com.example.utils.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    SIMULATOR("Simulasi"),
    PUSH("Push"),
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
    val isLoadingRemotePreview: Boolean = false,

    // GitHub Commit History Viewer (Repo or File)
    val commitHistoryRepo: GitHubRepo? = null,
    val commitHistoryBranch: String = "main",
    val commitHistoryPath: String? = null,
    val commitHistoryItems: List<GitHubCommitListItem> = emptyList(),
    val isLoadingCommitHistory: Boolean = false,
    val commitHistoryError: String? = null,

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
    val simLiveConsoleLogs: List<String> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val tokenStore = SecureTokenStore(application)
    private val safManager = SafFileManager(application)
    private val localStorageManager = LocalStorageManager(application)
    private val db = AppDatabase.getInstance(application)
    private val dao = db.dao()

    private val apiService = GitHubClient.createService { tokenStore.getToken() }
    private val repository = GitHubPushRepository(apiService, safManager, dao)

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
            branchName = tokenStore.getDefaultBranch()
        )
    )
    val uiState: StateFlow<FileZUiState> = _uiState.asStateFlow()

    val savedFolders: StateFlow<List<SavedFolderEntity>> = dao.observeSavedFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pushHistory: StateFlow<List<PushHistoryEntity>> = dao.observePushHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _toastEvents = MutableSharedFlow<String>()
    val toastEvents = _toastEvents.asSharedFlow()

    private var pushJob: Job? = null
    private var stagingJob: Job? = null

    init {
        val existingToken = tokenStore.getToken()
        if (!existingToken.isNullOrBlank()) {
            _uiState.update { it.copy(tokenInput = existingToken, hasSavedToken = true) }
            verifyAndSaveToken(existingToken, silent = true)
        }
        refreshStoragePermissionState()
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.PUSH && _uiState.value.account != null && _uiState.value.userRepos.isEmpty()) {
            refreshRepos()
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
                commitHistoryError = null
            )
        }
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
            }.onFailure { err ->
                _uiState.update { it.copy(isLoadingRepos = false) }
                emitToast(err.localizedMessage ?: "Gagal memuat repositori.")
            }
        }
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
        _uiState.update {
            it.copy(
                selectedExistingRepo = repo,
                branchName = repo.defaultBranch.ifBlank { "main" },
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

    fun openRemoteFilePreview(item: GitHubContentItem) {
        val repo = _uiState.value.browsingRepo ?: return
        val branch = _uiState.value.browsingBranch
        _uiState.update {
            it.copy(
                remotePreviewItem = item,
                remotePreviewContent = null,
                isLoadingRemotePreview = true
            )
        }
        viewModelScope.launch {
            repository.fetchRemoteFileTextPreview(repo.owner.login, repo.name, item.path, branch)
                .onSuccess { text ->
                    _uiState.update {
                        it.copy(
                            remotePreviewContent = text,
                            isLoadingRemotePreview = false
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            remotePreviewContent = err.localizedMessage ?: "Tidak dapat memaparkan pratonton fail ini.",
                            isLoadingRemotePreview = false
                        )
                    }
                }
        }
    }

    fun closeRemoteFilePreview() {
        _uiState.update {
            it.copy(
                remotePreviewItem = null,
                remotePreviewContent = null,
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
            repository.deleteRemoteFile(repo.owner.login, repo.name, item, branch)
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
            repository.deleteRemoteFolderAtomic(repo.owner.login, repo.name, item.path, branch)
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

    fun deleteRemoteRepo(repo: GitHubRepo) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingRemote = true, remoteError = null) }
            repository.deleteRemoteRepository(repo.owner.login, repo.name)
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
        }
    }

    private fun emitToast(message: String) {
        viewModelScope.launch { _toastEvents.emit(message) }
    }
}
