package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.files.StagedFile
import com.example.data.remote.DownloadedArtifactFile
import com.example.data.remote.GitHubArtifact
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.repository.PushStage
import com.example.ui.FileZUiState
import com.example.ui.components.ConsoleLogCard
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.MonoBadge
import com.example.ui.components.PushPipelineSteps
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PushScreen(
    uiState: FileZUiState,
    onGoToAccount: () -> Unit,
    onGoToFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onPickStandaloneFiles: () -> Unit,
    onSetCreateNewMode: (Boolean) -> Unit,
    onNewRepoNameChange: (String) -> Unit,
    onNewRepoDescChange: (String) -> Unit,
    onIsPrivateChange: (Boolean) -> Unit,
    onSelectExistingRepo: (GitHubRepo) -> Unit,
    onRefreshRepos: () -> Unit,
    onBranchChange: (String) -> Unit,
    onRemotePrefixChange: (String) -> Unit,
    onOpenPushFolderPicker: () -> Unit,
    onClosePushFolderPicker: () -> Unit,
    onNavigatePushFolderPicker: (String) -> Unit,
    onNavigatePushFolderPickerUp: () -> Boolean,
    onSelectPushFolderPickerBranch: (String) -> Unit,
    onCreateFolderInPushPicker: (String) -> Unit,
    onConfirmPushFolderLocation: (String) -> Unit,
    onCommitMessageChange: (String) -> Unit,
    onToggleExcludeGit: (Boolean) -> Unit,
    onToggleExcludeBuild: (Boolean) -> Unit,
    onToggleExcludeNodeModules: (Boolean) -> Unit,
    onToggleIncludeHidden: (Boolean) -> Unit,
    onStartPush: () -> Unit,
    onCancelPush: () -> Unit,
    onRemoveStagedFile: (StagedFile) -> Unit,
    onClearStagedFiles: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onSetPushSubTab: (Int) -> Unit,
    onRepoSearchChange: (String) -> Unit,
    onOpenRemoteRepo: (GitHubRepo) -> Unit,
    onCloseRemoteRepo: () -> Unit,
    onSelectRemoteBranch: (String) -> Unit,
    onNavigateRemoteIntoDir: (GitHubContentItem) -> Unit,
    onNavigateRemoteToPath: (String) -> Unit,
    onNavigateRemoteUp: () -> Boolean,
    onRefreshRemoteDir: () -> Unit,
    onOpenRemoteFilePreview: (GitHubContentItem) -> Unit,
    onEditRemoteFile: (GitHubContentItem) -> Unit,
    onCloseRemoteFilePreview: () -> Unit,
    onToggleRemotePreviewEditMode: (Boolean) -> Unit,
    onUploadToRemoteLocation: (GitHubRepo, String, String) -> Unit,
    onCreateRemoteFolder: (folderName: String, initFileName: String, initContent: String, commitMessage: String) -> Unit,
    onCreateRemoteFile: (fileName: String, content: String, commitMessage: String) -> Unit,
    onUpdateRemoteFile: (item: GitHubContentItem, newContent: String, commitMessage: String) -> Unit,
    onDeleteRemoteFile: (GitHubContentItem) -> Unit,
    onDeleteRemoteFolder: (GitHubContentItem) -> Unit,
    onDeleteRemoteRepo: (GitHubRepo) -> Unit,
    onOpenRepoCommits: (GitHubRepo, String) -> Unit,
    onOpenFileCommits: (GitHubRepo, String, String) -> Unit,
    onCloseCommits: () -> Unit,
    onRefreshCommits: () -> Unit,
    onOpenRepoStats: (GitHubRepo, String) -> Unit,
    onCloseRepoStats: () -> Unit,
    onRefreshRepoStats: () -> Unit,
    onOpenRepoActions: (GitHubRepo, Long?) -> Unit,
    onOpenRepoActionsByFullName: (String, Long?) -> Unit,
    onCloseRepoActions: () -> Unit,
    onRefreshRepoActions: () -> Unit,
    onCheckActionsBuildsNow: () -> Unit,
    onDismissActionsAlert: (Long) -> Unit,
    onToggleActionsNotifications: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleActionsAutoExtract: (Boolean) -> Unit,
    onToggleExpandActionsRun: (Long) -> Unit,
    onDownloadArtifact: (GitHubArtifact) -> Unit,
    onOpenDownloadedArtifactFile: (DownloadedArtifactFile) -> Unit,
    onShareDownloadedArtifactFile: (DownloadedArtifactFile) -> Unit,
    onBrowseArtifactFolder: (String) -> Unit,
    onDirectRepoNameChange: (String) -> Unit,
    onDirectRepoDescChange: (String) -> Unit,
    onDirectRepoPrivateChange: (Boolean) -> Unit,
    onDirectRepoAutoInitChange: (Boolean) -> Unit,
    onDirectRepoGitignoreChange: (String?) -> Unit,
    onCreateRepoDirectly: () -> Unit,
    onGenerateAiCommit: () -> Unit,
    onOpenAiZero: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showRepoPicker by remember { mutableStateOf(false) }
    var showStagedInspector by remember { mutableStateOf(false) }

    val totalFiles = uiState.stagedFiles.size
    val totalBytes = remember(uiState.stagedFiles) {
        uiState.stagedFiles.sumOf { it.sizeBytes }
    }
    val sanitizedSlug = FormatUtils.sanitizeRepoName(uiState.newRepoName)

    Column(modifier = modifier.fillMaxSize()) {
        // Shared Header & Sub-tab Switcher (Upload / Push | Repo GitHub)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = if (uiState.pushSubTab == 0) "Upload & Push GitHub" else "Urus Repo GitHub",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = if (uiState.pushSubTab == 0) {
                        "Cipta repo baharu atau upload ke repo & folder sedia ada"
                    } else {
                        "Senarai repo, teroka fail/folder & padam terus dari APK"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ModeSelectorButton(
                    label = "Upload / Push",
                    icon = Icons.Rounded.CloudUpload,
                    selected = uiState.pushSubTab == 0,
                    onClick = { onSetPushSubTab(0) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("push_subtab_upload")
                )
                ModeSelectorButton(
                    label = if (uiState.userRepos.isNotEmpty()) {
                        "Repo GitHub (${uiState.userRepos.size})"
                    } else {
                        "Repo GitHub"
                    },
                    icon = Icons.Rounded.AccountTree,
                    selected = uiState.pushSubTab == 1,
                    onClick = { onSetPushSubTab(1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("push_subtab_repos")
                )
            }
        }

        if (uiState.pushSubTab == 1) {
            RepoExplorerSection(
                uiState = uiState,
                onGoToAccount = onGoToAccount,
                onRepoSearchChange = onRepoSearchChange,
                onRefreshRepos = onRefreshRepos,
                onOpenRepo = onOpenRemoteRepo,
                onCloseRepo = onCloseRemoteRepo,
                onSelectBranch = onSelectRemoteBranch,
                onNavigateIntoDir = onNavigateRemoteIntoDir,
                onNavigateToPath = onNavigateRemoteToPath,
                onNavigateUp = onNavigateRemoteUp,
                onRefreshDir = onRefreshRemoteDir,
                onOpenFilePreview = onOpenRemoteFilePreview,
                onEditFile = onEditRemoteFile,
                onCloseFilePreview = onCloseRemoteFilePreview,
                onToggleFilePreviewEditMode = onToggleRemotePreviewEditMode,
                onUploadToLocation = onUploadToRemoteLocation,
                onCreateRemoteFolder = onCreateRemoteFolder,
                onCreateRemoteFile = onCreateRemoteFile,
                onUpdateRemoteFile = onUpdateRemoteFile,
                onDeleteFile = onDeleteRemoteFile,
                onDeleteFolder = onDeleteRemoteFolder,
                onDeleteRepo = onDeleteRemoteRepo,
                onOpenRepoCommits = onOpenRepoCommits,
                onOpenFileCommits = onOpenFileCommits,
                onCloseCommits = onCloseCommits,
                onRefreshCommits = onRefreshCommits,
                onOpenRepoStats = onOpenRepoStats,
                onCloseRepoStats = onCloseRepoStats,
                onRefreshRepoStats = onRefreshRepoStats,
                onOpenRepoActions = onOpenRepoActions,
                onOpenRepoActionsByFullName = onOpenRepoActionsByFullName,
                onCloseRepoActions = onCloseRepoActions,
                onRefreshRepoActions = onRefreshRepoActions,
                onCheckActionsBuildsNow = onCheckActionsBuildsNow,
                onDismissActionsAlert = onDismissActionsAlert,
                onToggleActionsNotifications = onToggleActionsNotifications,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onToggleActionsAutoExtract = onToggleActionsAutoExtract,
                onToggleExpandActionsRun = onToggleExpandActionsRun,
                onDownloadArtifact = onDownloadArtifact,
                onOpenDownloadedArtifactFile = onOpenDownloadedArtifactFile,
                onShareDownloadedArtifactFile = onShareDownloadedArtifactFile,
                onBrowseArtifactFolder = onBrowseArtifactFolder,
                onDirectRepoNameChange = onDirectRepoNameChange,
                onDirectRepoDescChange = onDirectRepoDescChange,
                onDirectRepoPrivateChange = onDirectRepoPrivateChange,
                onDirectRepoAutoInitChange = onDirectRepoAutoInitChange,
                onDirectRepoGitignoreChange = onDirectRepoGitignoreChange,
                onCreateRepoDirectly = onCreateRepoDirectly,
                onCopyText = onCopyUrl,
                onOpenUrl = onOpenUrl,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {

        // GitHub Actions Successful Build Alert Banner (if any)
        if (uiState.actionsBuildAlerts.isNotEmpty()) {
            val latest = uiState.actionsBuildAlerts.first()
            item {
                Surface(
                    onClick = { onOpenRepoActionsByFullName(latest.repoFullName, latest.runId) },
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("push_actions_success_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Build Berjaya · ${latest.repoName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "${latest.workflowLabel} #${latest.runNumber} · Ketuk untuk muat turun fail",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        IconButton(onClick = { onDismissActionsAlert(latest.runId) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Token / Account Status Strip
        item {
            if (uiState.account == null) {
                Surface(
                    onClick = onGoToAccount,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("push_connect_token_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Token GitHub (ghp_) diperlukan",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Ketik sini untuk masukkan & sahkan token anda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        if (!uiState.account.user.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = uiState.account.user.avatarUrl,
                                contentDescription = uiState.account.user.login,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Text(
                                    text = uiState.account.user.login.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "@${uiState.account.user.login}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = uiState.account.tokenPrefixType,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        MonoBadge(
                            text = if (uiState.account.hasRepoScope) "REPO OK" else "SEMAK SKOP",
                            containerColor = if (uiState.account.hasRepoScope) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            },
                            contentColor = if (uiState.account.hasRepoScope) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }
                }
            }
        }

        // Staged Source Files Summary Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sumber Fail",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = when {
                                    uiState.stagedSourceLabel.isNotBlank() && totalFiles > 0 ->
                                        "${uiState.stagedSourceLabel} · $totalFiles fail · ${FormatUtils.formatBytes(totalBytes)}"
                                    uiState.currentTreeName.isNotBlank() && totalFiles > 0 ->
                                        "${uiState.currentTreeName} · $totalFiles fail · ${FormatUtils.formatBytes(totalBytes)}"
                                    totalFiles > 0 ->
                                        "$totalFiles fail pilihan · ${FormatUtils.formatBytes(totalBytes)}"
                                    else -> "Belum ada folder atau fail dipilih"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (totalFiles > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (totalFiles > 0) {
                            OutlinedButton(
                                onClick = { showStagedInspector = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("inspect_staged_files_button")
                            ) {
                                Text("Lihat ($totalFiles)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onGoToFiles,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("push_pick_from_storage_button")
                        ) {
                            Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Storan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onPickFolder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onPickStandaloneFiles,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Fail", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Penapis folder:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = uiState.ignoreRules.excludeGit,
                            onClick = { onToggleExcludeGit(!uiState.ignoreRules.excludeGit) },
                            label = { Text("Abaikan .git", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = uiState.ignoreRules.includeHidden,
                            onClick = { onToggleIncludeHidden(!uiState.ignoreRules.includeHidden) },
                            label = { Text("Dotfiles", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = uiState.ignoreRules.excludeBuild,
                            onClick = { onToggleExcludeBuild(!uiState.ignoreRules.excludeBuild) },
                            label = { Text("Abaikan build/", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = uiState.ignoreRules.excludeNodeModules,
                            onClick = { onToggleExcludeNodeModules(!uiState.ignoreRules.excludeNodeModules) },
                            label = { Text("node_modules", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // Repo Destination Config Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Destinasi GitHub", style = MaterialTheme.typography.titleSmall)

                    // Mode Toggle
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ModeSelectorButton(
                            label = "Repo Baharu",
                            icon = Icons.Rounded.AddCircleOutline,
                            selected = uiState.createNewRepo,
                            onClick = { onSetCreateNewMode(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_new_repo_button")
                        )
                        ModeSelectorButton(
                            label = "Repo Sedia Ada",
                            icon = Icons.Rounded.AccountTree,
                            selected = !uiState.createNewRepo,
                            onClick = { onSetCreateNewMode(false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_existing_repo_button")
                        )
                    }

                    if (uiState.createNewRepo) {
                        OutlinedTextField(
                            value = uiState.newRepoName,
                            onValueChange = onNewRepoNameChange,
                            label = { Text("Nama Repositori") },
                            placeholder = { Text("cth. aplikasi-saya") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            supportingText = {
                                if (uiState.newRepoName.isNotBlank()) {
                                    val owner = uiState.account?.user?.login ?: "anda"
                                    Text(
                                        text = "github.com/$owner/$sanitizedSlug",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_repo_name_input")
                        )

                        OutlinedTextField(
                            value = uiState.newRepoDescription,
                            onValueChange = onNewRepoDescChange,
                            label = { Text("Penerangan (pilihan)") },
                            placeholder = { Text("Projek dimuat naik dengan File Z Manager") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Public / Private selector
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ModeSelectorButton(
                                label = "Awam (Public)",
                                icon = Icons.Rounded.Public,
                                selected = !uiState.isPrivateRepo,
                                onClick = { onIsPrivateChange(false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("visibility_public_button")
                            )
                            ModeSelectorButton(
                                label = "Peribadi (Private)",
                                icon = Icons.Rounded.Lock,
                                selected = uiState.isPrivateRepo,
                                onClick = { onIsPrivateChange(true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("visibility_private_button")
                            )
                        }
                    } else {
                        Surface(
                            onClick = { showRepoPicker = true },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("select_existing_repo_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.selectedExistingRepo?.private == true) {
                                        Icons.Rounded.Lock
                                    } else {
                                        Icons.Rounded.AccountTree
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.selectedExistingRepo?.fullName ?: "Pilih repositori...",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    uiState.selectedExistingRepo?.let { repo ->
                                        Text(
                                            text = "Default branch: ${repo.defaultBranch}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = onRefreshRepos) {
                                    if (uiState.isLoadingRepos) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val selected = uiState.selectedExistingRepo
                                    if (selected != null) {
                                        onOpenRemoteRepo(selected)
                                    } else {
                                        onSetPushSubTab(1)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("browse_selected_repo_button")
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Teroka & Padam")
                            }
                            OutlinedButton(
                                onClick = { onSetPushSubTab(1) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("open_all_repos_button")
                            ) {
                                Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Semua Repo (${uiState.userRepos.size})")
                            }
                        }
                    }

                    // Quick Branch Preset Chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Branch:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf("main", "master", "develop").forEach { preset ->
                            FilterChip(
                                selected = uiState.branchName == preset,
                                onClick = { onBranchChange(preset) },
                                label = {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                                    )
                                },
                                modifier = Modifier.testTag("push_branch_chip_$preset")
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = uiState.branchName,
                            onValueChange = onBranchChange,
                            label = { Text("Branch") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("branch_input")
                        )
                        OutlinedTextField(
                            value = uiState.remotePrefix,
                            onValueChange = onRemotePrefixChange,
                            label = { Text("Laluan Folder (pilihan)") },
                            placeholder = { Text("cth. app/src") },
                            singleLine = true,
                            trailingIcon = {
                                if (uiState.remotePrefix.isNotEmpty()) {
                                    IconButton(onClick = { onRemotePrefixChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("push_remote_prefix_input")
                        )
                    }

                    // Visual Push Folder Picker (for Existing Repo) & Final Destination Preview
                    val cleanPrefix = FormatUtils.sanitizeRemotePrefix(uiState.remotePrefix)
                    if (!uiState.createNewRepo) {
                        Surface(
                            onClick = onOpenPushFolderPicker,
                            enabled = uiState.selectedExistingRepo != null,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.selectedExistingRepo != null) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("push_pick_remote_folder_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Lokasi Folder Push di GitHub",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (cleanPrefix.isEmpty()) "/ (Root Repositori)" else "/$cleanPrefix/",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                MonoBadge(
                                    text = "Pilih Folder",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    val previewRepoLabel = if (uiState.createNewRepo) {
                        val owner = uiState.account?.user?.login ?: "anda"
                        val slug = sanitizedSlug.ifBlank { "repo-baharu" }
                        "$owner/$slug"
                    } else {
                        uiState.selectedExistingRepo?.fullName ?: "pilih-repo"
                    }
                    val previewPathLabel = if (cleanPrefix.isEmpty()) "/ (Root)" else "/$cleanPrefix/"
                    val previewBranch = uiState.branchName.ifBlank { "main" }
                    Text(
                        text = "Destinasi: $previewRepoLabel ($previewBranch) → $previewPathLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("push_destination_preview_text")
                    )

                    OutlinedTextField(
                        value = uiState.commitMessage,
                        onValueChange = onCommitMessageChange,
                        label = { Text("Mesej Commit") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("commit_message_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onGenerateAiCommit,
                            enabled = !uiState.isGeneratingCommit,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("push_ai_generate_commit_button")
                        ) {
                            if (uiState.isGeneratingCommit) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Menjana...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Jana Commit (Ai zer0)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenAiZero,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("push_open_aizero_button")
                        ) {
                            Icon(Icons.Rounded.SmartToy, contentDescription = "Buka Ai zer0", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ai zer0")
                        }
                    }
                }
            }
        }

        // Error Banner
        if (!uiState.lastPushError.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = uiState.lastPushError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Primary One-Process Action CTA
        item {
            if (uiState.isPushing) {
                OutlinedButton(
                    onClick = onCancelPush,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("cancel_push_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Batalkan Proses Push", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = onStartPush,
                    enabled = totalFiles > 0 && !uiState.isStagingFiles,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("start_push_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (uiState.createNewRepo) {
                            "Buat Repo & Push ($totalFiles fail)"
                        } else {
                            "Push ke Repo ($totalFiles fail)"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Live Progress Card
        if (uiState.isPushing || uiState.pushProgress.stage != PushStage.IDLE) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = uiState.pushProgress.stage.label,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(uiState.pushProgress.fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        LinearProgressIndicator(
                            progress = { uiState.pushProgress.fraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        PushPipelineSteps(currentStage = uiState.pushProgress.stage)
                        if (uiState.pushProgress.currentFile.isNotBlank()) {
                            Text(
                                text = "${uiState.pushProgress.uploadedFiles}/${uiState.pushProgress.totalFiles} · ${uiState.pushProgress.currentFile}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Success Result Card
        uiState.lastPushSuccess?.let { success ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("push_success_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Berjaya Push ke GitHub!",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${success.repoFullName} (${success.branch})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MonoBadge(text = "${success.fileCount} fail")
                            MonoBadge(text = FormatUtils.formatBytes(success.totalBytes))
                            MonoBadge(text = success.commitSha.take(7))
                        }
                        if (success.skippedCount > 0) {
                            Text(
                                text = "${success.skippedCount} fail dilangkau (melebihi had saiz 35 MB atau gagal dibaca).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onOpenUrl(success.repoUrl) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buka GitHub")
                            }
                            OutlinedButton(
                                onClick = { onCopyUrl(success.repoUrl) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salin URL")
                            }
                        }
                    }
                }
            }
        }

        // Live Terminal Log Console
        if (uiState.pushLogs.isNotEmpty()) {
            item {
                ConsoleLogCard(logs = uiState.pushLogs)
            }
        }
            }
        }
    }

    // Repo Picker Modal Sheet
    if (showRepoPicker) {
        var pickerQuery by remember { mutableStateOf("") }
        val filteredPickerRepos = remember(uiState.userRepos, pickerQuery) {
            val q = pickerQuery.trim()
            if (q.isEmpty()) uiState.userRepos
            else uiState.userRepos.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.fullName.contains(q, ignoreCase = true)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showRepoPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text("Pilih Repositori GitHub", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = pickerQuery,
                    onValueChange = { pickerQuery = it },
                    placeholder = { Text("Cari nama repositori...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (pickerQuery.isNotEmpty()) {
                            IconButton(onClick = { pickerQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repo_picker_search_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (filteredPickerRepos.isEmpty()) {
                    Text(
                        text = if (uiState.userRepos.isEmpty()) {
                            "Tiada repositori ditemui. Tekan muat semula atau cipta repo baharu."
                        } else {
                            "Tiada repositori sepadan dengan '$pickerQuery'."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 380.dp)
                    ) {
                        items(filteredPickerRepos, key = { it.id }) { repo ->
                            Surface(
                                onClick = {
                                    onSelectExistingRepo(repo)
                                    showRepoPicker = false
                                },
                                color = if (uiState.selectedExistingRepo?.id == repo.id) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (repo.private) Icons.Rounded.Lock else Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = if (repo.private) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(repo.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "branch: ${repo.defaultBranch}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Staged Files Inspector Bottom Sheet
    if (showStagedInspector) {
        ModalBottomSheet(
            onDismissRequest = { showStagedInspector = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Senarai Fail (${uiState.stagedFiles.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Jumlah saiz: ${FormatUtils.formatBytes(totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onClearStagedFiles()
                            showStagedInspector = false
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Kosongkan", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 400.dp)
                ) {
                    items(uiState.stagedFiles, key = { it.uri.toString() }) { staged ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                FileTypeBadge(fileName = staged.name, isDirectory = false)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = staged.relativePath,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = FormatUtils.formatBytes(staged.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onRemoveStagedFile(staged) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_delete)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Push Destination Folder Picker Modal Sheet
    val selectedRepoForPicker = uiState.selectedExistingRepo
    if (uiState.showPushFolderPicker && selectedRepoForPicker != null) {
        PushFolderPickerBottomSheet(
            repo = selectedRepoForPicker,
            branch = uiState.branchName.ifBlank { selectedRepoForPicker.defaultBranch.ifBlank { "main" } },
            branches = uiState.pushFolderPickerBranches,
            currentPath = uiState.pushFolderPickerPath,
            items = uiState.pushFolderPickerItems,
            isLoading = uiState.isLoadingPushFolderPicker,
            isCreatingFolder = uiState.isCreatingInPushFolderPicker,
            errorMessage = uiState.pushFolderPickerError,
            onDismiss = onClosePushFolderPicker,
            onNavigateToPath = onNavigatePushFolderPicker,
            onNavigateUp = onNavigatePushFolderPickerUp,
            onSelectBranch = onSelectPushFolderPickerBranch,
            onCreateFolder = onCreateFolderInPushPicker,
            onConfirmLocation = onConfirmPushFolderLocation
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PushFolderPickerBottomSheet(
    repo: GitHubRepo,
    branch: String,
    branches: List<String>,
    currentPath: String,
    items: List<GitHubContentItem>,
    isLoading: Boolean,
    isCreatingFolder: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onNavigateToPath: (String) -> Unit,
    onNavigateUp: () -> Boolean,
    onSelectBranch: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onConfirmLocation: (String) -> Unit
) {
    var showBranchMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val folders = remember(items) { items.filter { it.type == "dir" } }
    val files = remember(items) { items.filter { it.type != "dir" } }
    val segments = remember(currentPath) {
        currentPath.trim('/').split('/').filter { it.isNotEmpty() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (currentPath.isNotEmpty()) {
                    IconButton(
                        onClick = { onNavigateUp() },
                        modifier = Modifier.testTag("push_picker_up_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pilih Lokasi Folder Push",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = repo.fullName,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    OutlinedButton(
                        onClick = { showBranchMenu = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("push_picker_branch_button")
                    ) {
                        Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = branch,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = showBranchMenu,
                        onDismissRequest = { showBranchMenu = false }
                    ) {
                        branches.forEach { b ->
                            DropdownMenuItem(
                                text = { Text(b, fontFamily = JetBrainsMonoFamily) },
                                onClick = {
                                    showBranchMenu = false
                                    onSelectBranch(b)
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = {
                        newFolderName = ""
                        showNewFolderDialog = true
                    },
                    enabled = !isCreatingFolder,
                    modifier = Modifier.testTag("push_picker_create_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = "Cipta Folder Kosong",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Clickable Breadcrumbs
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Surface(
                    color = if (segments.isEmpty()) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onNavigateToPath("") }
                        .testTag("push_picker_breadcrumb_root")
                ) {
                    Text(
                        text = "root (/)",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (segments.isEmpty()) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                segments.forEachIndexed { idx, seg ->
                    val partial = segments.take(idx + 1).joinToString("/")
                    val isCurrent = idx == segments.lastIndex
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Surface(
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onNavigateToPath(partial) }
                    ) {
                        Text(
                            text = seg,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (isLoading || isCreatingFolder) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        if (currentPath.isNotEmpty()) {
                            TextButton(
                                onClick = { onNavigateToPath("") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Buka Root (/)")
                            }
                        }
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 320.dp)
            ) {
                if (!isLoading && folders.isEmpty() && files.isEmpty() && errorMessage == null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Text(
                                    text = "Tiada subfolder di sini",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Anda boleh terus push ke lokasi ini atau cipta subfolder baharu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(folders, key = { it.path }) { dir ->
                    Surface(
                        onClick = { onNavigateToPath(dir.path) },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("push_picker_dir_${dir.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            FileTypeBadge(fileName = dir.name, isDirectory = true)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dir.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Ketik untuk buka · ${dir.path}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onConfirmLocation(dir.path) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("push_picker_select_dir_${dir.name}")
                            ) {
                                Text("Pilih")
                            }
                        }
                    }
                }

                if (files.isNotEmpty()) {
                    item {
                        Text(
                            text = "Fail sedia ada di lokasi ini (${files.size}):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(files.take(25), key = { it.path }) { file ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            FileTypeBadge(fileName = file.name, isDirectory = false)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = FormatUtils.formatBytes(file.size),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onConfirmLocation("") },
                    enabled = currentPath.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("push_picker_select_root_button")
                ) {
                    Text("Root (/)")
                }
                Button(
                    onClick = { onConfirmLocation(currentPath) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("confirm_push_folder_location_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (currentPath.isEmpty()) "Push ke Root (/)" else "Push ke /$currentPath/",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Cipta Folder Sasaran Baharu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val base = if (currentPath.isEmpty()) "/" else "/$currentPath/"
                    Text(
                        text = "${repo.fullName} ($branch) · $base",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("Nama atau Laluan Folder") },
                        placeholder = { Text("cth. app/release") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("push_picker_create_folder_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = newFolderName.trim()
                        showNewFolderDialog = false
                        if (cleaned.isNotEmpty()) onCreateFolder(cleaned)
                    },
                    enabled = newFolderName.trim().isNotEmpty(),
                    modifier = Modifier.testTag("push_picker_create_folder_confirm_button")
                ) {
                    Text("Cipta & Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun ModeSelectorButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
