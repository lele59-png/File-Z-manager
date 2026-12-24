package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
    onCloseRemoteFilePreview: () -> Unit,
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
                onCloseFilePreview = onCloseRemoteFilePreview,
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
                            label = { Text("Subfolder (pilihan)") },
                            placeholder = { Text("cth. app") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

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
