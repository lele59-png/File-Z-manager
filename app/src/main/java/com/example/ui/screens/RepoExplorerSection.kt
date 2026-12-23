package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.ui.FileZUiState
import com.example.ui.components.DirectRepoCreatorCard
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.MonoBadge
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoExplorerSection(
    uiState: FileZUiState,
    onGoToAccount: () -> Unit,
    onRepoSearchChange: (String) -> Unit,
    onRefreshRepos: () -> Unit,
    onOpenRepo: (GitHubRepo) -> Unit,
    onCloseRepo: () -> Unit,
    onSelectBranch: (String) -> Unit,
    onNavigateIntoDir: (GitHubContentItem) -> Unit,
    onNavigateToPath: (String) -> Unit,
    onNavigateUp: () -> Boolean,
    onRefreshDir: () -> Unit,
    onOpenFilePreview: (GitHubContentItem) -> Unit,
    onCloseFilePreview: () -> Unit,
    onUploadToLocation: (GitHubRepo, String, String) -> Unit,
    onDeleteFile: (GitHubContentItem) -> Unit,
    onDeleteFolder: (GitHubContentItem) -> Unit,
    onDeleteRepo: (GitHubRepo) -> Unit,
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
    onCopyText: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDeleteItem by remember { mutableStateOf<GitHubContentItem?>(null) }
    var pendingDeleteRepo by remember { mutableStateOf<GitHubRepo?>(null) }
    var deleteRepoConfirmText by remember { mutableStateOf("") }
    var showBranchMenu by remember { mutableStateOf(false) }
    var showCreateRepoSheet by remember { mutableStateOf(false) }

    val browsingRepo = uiState.browsingRepo

    if (browsingRepo != null) {
        BackHandler {
            onNavigateUp()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (uiState.account == null) {
            item {
                Surface(
                    onClick = onGoToAccount,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repo_explorer_connect_token")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Token GitHub diperlukan",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Sambungkan token ghp_ di tab Tetapan untuk senaraikan repo, fail/folder, muat naik & padam.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else if (browsingRepo == null) {
            // ---- REPO LIST MODE ----
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = uiState.repoSearchQuery,
                        onValueChange = onRepoSearchChange,
                        placeholder = { Text("Cari repositori...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.repoSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onRepoSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("repo_search_input")
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onRefreshRepos,
                            enabled = !uiState.isLoadingRepos,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("repo_list_refresh_button")
                        ) {
                            if (uiState.isLoadingRepos) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                            }
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        IconButton(
                            onClick = { showCreateRepoSheet = true },
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("repo_list_create_direct_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircleOutline,
                                contentDescription = "Cipta Repo Baharu",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (uiState.isMutatingRemote) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            if (!uiState.remoteError.isNullOrBlank()) {
                item {
                    RemoteErrorBanner(message = uiState.remoteError)
                }
            }

            val query = uiState.repoSearchQuery.trim()
            val filteredRepos = uiState.userRepos.filter { repo ->
                query.isEmpty() ||
                    repo.name.contains(query, ignoreCase = true) ||
                    repo.fullName.contains(query, ignoreCase = true) ||
                    repo.description.orEmpty().contains(query, ignoreCase = true)
            }

            if (query.isNotEmpty() && uiState.userRepos.isNotEmpty()) {
                item {
                    Text(
                        text = "Menapis ${filteredRepos.size} daripada ${uiState.userRepos.size} repositori",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (uiState.isLoadingRepos && uiState.userRepos.isEmpty()) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Memuatkan senarai repositori GitHub...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (filteredRepos.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountTree,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (query.isEmpty()) "Tiada repositori ditemui" else "Tiada padanan untuk '$query'",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tekan muat semula atau buat repo baharu di tab Upload / Push.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredRepos, key = { it.id }) { repo ->
                    Surface(
                        onClick = { onOpenRepo(repo) },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("remote_repo_card_${repo.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (repo.private) {
                                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = if (repo.private) Icons.Rounded.Lock else Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = if (repo.private) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = repo.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = repo.fullName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenRepoStats(repo, repo.defaultBranch) },
                                    modifier = Modifier.testTag("repo_stats_button_${repo.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BarChart,
                                        contentDescription = stringResource(R.string.cd_repo_stats),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenRepoCommits(repo, repo.defaultBranch) },
                                    modifier = Modifier.testTag("repo_commits_button_${repo.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = "Sejarah commit ${repo.name}",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenUrl(repo.htmlUrl) },
                                    modifier = Modifier.testTag("open_repo_url_${repo.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = stringResource(R.string.cd_open_github),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        deleteRepoConfirmText = ""
                                        pendingDeleteRepo = repo
                                    },
                                    modifier = Modifier.testTag("delete_repo_button_${repo.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Padam repositori ${repo.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (!repo.description.isNullOrBlank()) {
                                Text(
                                    text = repo.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MonoBadge(text = if (repo.private) "PRIVATE" else "PUBLIC")
                                MonoBadge(text = repo.defaultBranch.ifBlank { "main" })
                                if (repo.size > 0L) {
                                    MonoBadge(text = FormatUtils.formatBytes(repo.size * 1024L))
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenRepo(repo) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("browse_repo_button_${repo.name}")
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Teroka Fail")
                                }
                                Button(
                                    onClick = { onUploadToLocation(repo, repo.defaultBranch, "") },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("quick_upload_repo_${repo.name}")
                                ) {
                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // ---- BROWSING INSIDE REPO (FILES & FOLDERS) ----
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = onCloseRepo,
                                modifier = Modifier.testTag("repo_back_to_list_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = browsingRepo.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = browsingRepo.fullName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onOpenRepoStats(browsingRepo, uiState.browsingBranch) },
                                modifier = Modifier.testTag("browsing_repo_stats_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = stringResource(R.string.cd_repo_stats),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { onOpenRepoCommits(browsingRepo, uiState.browsingBranch) },
                                modifier = Modifier.testTag("browsing_repo_commits_button")
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = "Sejarah commit repositori")
                            }
                            IconButton(
                                onClick = onRefreshDir,
                                modifier = Modifier.testTag("remote_dir_refresh_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                            }
                            IconButton(onClick = { onOpenUrl(browsingRepo.htmlUrl) }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = stringResource(R.string.cd_open_github),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    deleteRepoConfirmText = ""
                                    pendingDeleteRepo = browsingRepo
                                },
                                modifier = Modifier.testTag("browsing_delete_repo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Padam repositori",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        // Branch selector + Upload here button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { showBranchMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("remote_branch_selector_button")
                                ) {
                                    Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = uiState.browsingBranch,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                DropdownMenu(
                                    expanded = showBranchMenu,
                                    onDismissRequest = { showBranchMenu = false }
                                ) {
                                    uiState.browsingBranches.forEach { branch ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = branch,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = if (branch == uiState.browsingBranch) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                showBranchMenu = false
                                                onSelectBranch(branch)
                                            }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { onUploadToLocation(browsingRepo, uiState.browsingBranch, uiState.browsingPath) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("upload_to_current_remote_folder_button")
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.browsingPath.isBlank()) "Upload ke Repo" else "Upload ke Sini",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Clickable Breadcrumbs
                        val segments = remember(uiState.browsingPath) {
                            uiState.browsingPath.trim('/').split('/').filter { it.isNotEmpty() }
                        }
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
                                    .testTag("remote_breadcrumb_root")
                            ) {
                                Text(
                                    text = "root",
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
                                val partialPath = segments.take(idx + 1).joinToString("/")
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
                                        .clickable { onNavigateToPath(partialPath) }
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
                    }
                }
            }

            if (uiState.isLoadingRemote || uiState.isMutatingRemote) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            if (!uiState.remoteError.isNullOrBlank()) {
                item {
                    RemoteErrorBanner(message = uiState.remoteError)
                }
            }

            if (!uiState.isLoadingRemote && uiState.remoteItems.isEmpty() && uiState.remoteError == null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Folder atau repositori ini kosong",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tekan 'Upload ke Repo' untuk memuat naik fail atau folder tempatan ke sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(uiState.remoteItems, key = { it.path }) { item ->
                    val isDir = item.type == "dir"
                    Surface(
                        onClick = {
                            if (isDir) onNavigateIntoDir(item) else onOpenFilePreview(item)
                        },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("remote_item_${item.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            FileTypeBadge(fileName = item.name, isDirectory = isDir)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isDir) {
                                        "Folder · ${item.sha.take(7)}"
                                    } else {
                                        "${FormatUtils.formatBytes(item.size)} · ${item.sha.take(7)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isDir) {
                                IconButton(
                                    onClick = { onUploadToLocation(browsingRepo, uiState.browsingBranch, item.path) },
                                    modifier = Modifier.testTag("upload_into_remote_dir_${item.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudUpload,
                                        contentDescription = "Upload ke folder ${item.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = { onOpenFileCommits(browsingRepo, uiState.browsingBranch, item.path) },
                                    modifier = Modifier.testTag("remote_file_commits_${item.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = "Sejarah commit ${item.name}",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { pendingDeleteItem = item },
                                modifier = Modifier.testTag("delete_remote_item_${item.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Padam ${item.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Remote Code Preview Full Screen Dialog (Syntax Highlighted) ----
    val previewItem = uiState.remotePreviewItem
    if (previewItem != null) {
        RemoteCodePreviewDialog(
            repo = uiState.browsingRepo,
            branch = uiState.browsingBranch,
            item = previewItem,
            content = uiState.remotePreviewContent,
            isLoading = uiState.isLoadingRemotePreview,
            onDismiss = onCloseFilePreview,
            onOpenCommitHistory = {
                uiState.browsingRepo?.let { repo ->
                    onOpenFileCommits(repo, uiState.browsingBranch, previewItem.path)
                }
            },
            onCopyCode = onCopyText,
            onOpenUrl = onOpenUrl,
            onRequestDelete = {
                onCloseFilePreview()
                pendingDeleteItem = previewItem
            }
        )
    }

    // ---- GitHub Commit History Dialog (Repo or File) ----
    val historyRepo = uiState.commitHistoryRepo
    if (historyRepo != null) {
        GitHubCommitHistoryDialog(
            repo = historyRepo,
            branch = uiState.commitHistoryBranch,
            filePath = uiState.commitHistoryPath,
            commits = uiState.commitHistoryItems,
            isLoading = uiState.isLoadingCommitHistory,
            errorMessage = uiState.commitHistoryError,
            onDismiss = onCloseCommits,
            onRefresh = onRefreshCommits,
            onOpenUrl = onOpenUrl,
            onCopySha = onCopyText
        )
    }

    // ---- GitHub Repository Statistics Dialog ----
    val statsRepo = uiState.statsRepo
    if (statsRepo != null) {
        RepoStatsDialog(
            repo = statsRepo,
            branch = uiState.statsBranch,
            stats = uiState.repoStatsResult,
            isLoading = uiState.isLoadingRepoStats,
            errorMessage = uiState.repoStatsError,
            onDismiss = onCloseRepoStats,
            onRefresh = onRefreshRepoStats
        )
    }

    // ---- Delete Remote File / Folder Confirmation Dialog ----
    pendingDeleteItem?.let { target ->
        val isDir = target.type == "dir"
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(if (isDir) "Padam Folder GitHub?" else "Padam Fail GitHub?") },
            text = {
                Text(
                    if (isDir) {
                        "Semua fail di dalam folder '${target.path}' pada branch '${uiState.browsingBranch}' akan dipadam dalam satu commit. Tindakan ini tidak boleh dibuat asal dengan mudah."
                    } else {
                        "Fail '${target.path}' pada branch '${uiState.browsingBranch}' akan dipadam dari repositori '${uiState.browsingRepo?.name}'."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteItem = null
                        if (isDir) onDeleteFolder(target) else onDeleteFile(target)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_remote_item_button")
                ) {
                    Text(if (isDir) "Padam Folder" else "Padam Fail")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // ---- Delete Entire Repository Confirmation Dialog (Type-to-confirm) ----
    pendingDeleteRepo?.let { repo ->
        val matches = deleteRepoConfirmText.trim() == repo.name
        val missingDeleteScope = uiState.account?.hasDeleteRepoScope == false
        AlertDialog(
            onDismissRequest = {
                pendingDeleteRepo = null
                deleteRepoConfirmText = ""
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Padam Repositori Kekal?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tindakan ini akan memadam '${repo.fullName}' bersama semua fail, branch, dan sejarah commit secara kekal.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (missingDeleteScope) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Amaran: Token ghp_ semasa tidak mengandungi skop 'delete_repo'. Sila jana semula token dengan skop 'repo' dan 'delete_repo' jika pemadaman ditolak (HTTP 403).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = deleteRepoConfirmText,
                        onValueChange = { deleteRepoConfirmText = it },
                        label = { Text("Taip '${repo.name}' untuk sahkan") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_delete_repo_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteRepo = null
                        deleteRepoConfirmText = ""
                        onDeleteRepo(repo)
                    },
                    enabled = matches,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_repo_button")
                ) {
                    Text("Padam Kekal")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingDeleteRepo = null
                        deleteRepoConfirmText = ""
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }

    if (showCreateRepoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateRepoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
            ) {
                DirectRepoCreatorCard(
                    uiState = uiState,
                    onRepoNameChange = onDirectRepoNameChange,
                    onRepoDescriptionChange = onDirectRepoDescChange,
                    onIsPrivateChange = onDirectRepoPrivateChange,
                    onAutoInitChange = onDirectRepoAutoInitChange,
                    onGitignoreChange = onDirectRepoGitignoreChange,
                    onCreateRepo = onCreateRepoDirectly,
                    onGoToTokenTab = {
                        showCreateRepoSheet = false
                        onGoToAccount()
                    },
                    onCopyUrl = onCopyText,
                    onOpenUrl = onOpenUrl,
                    onOpenCreatedRepo = { repo ->
                        showCreateRepoSheet = false
                        onOpenRepo(repo)
                    }
                )
            }
        }
    }
}

@Composable
private fun RemoteErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}
