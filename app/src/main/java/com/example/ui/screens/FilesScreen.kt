package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.files.BreadcrumbItem
import com.example.data.files.FilePreviewResult
import com.example.data.files.FileSortOption
import com.example.data.files.LocalFileNode
import com.example.data.files.SafNode
import com.example.data.files.StagedFile
import com.example.data.files.StorageAnalysisScope
import com.example.data.local.SavedFolderEntity
import com.example.data.simulator.CodeSimulatorEngine
import com.example.ui.BrowserSource
import com.example.ui.FileZUiState
import com.example.ui.PreviewTarget
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.FileZBrandMark
import com.example.ui.components.MonoBadge
import com.example.ui.components.StorageAnalysisCard
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

private sealed interface RenameTarget {
    data class Local(val node: LocalFileNode) : RenameTarget
    data class Saf(val node: SafNode) : RenameTarget
}

private sealed interface DeleteTarget {
    data class Local(val node: LocalFileNode) : DeleteTarget
    data class Saf(val node: SafNode) : DeleteTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    uiState: FileZUiState,
    savedFolders: List<SavedFolderEntity>,
    onRequestStoragePermission: () -> Unit,
    onSwitchToLocalStorage: (String?) -> Unit,
    onPickFolder: () -> Unit,
    onPickStandaloneFiles: () -> Unit,
    onOpenSavedFolder: (SavedFolderEntity) -> Unit,
    onRemoveSavedFolder: (String) -> Unit,
    onRemoveStandaloneFile: (StagedFile) -> Unit,
    onLocalNodeClick: (LocalFileNode) -> Unit,
    onToggleSelectLocalNode: (LocalFileNode) -> Unit,
    onLocalBreadcrumbClick: (Int) -> Unit,
    onSafNodeClick: (SafNode) -> Unit,
    onToggleSelectSafNode: (SafNode) -> Unit,
    onSafBreadcrumbClick: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onNavigateUp: () -> Boolean,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (FileSortOption) -> Unit,
    onToggleHidden: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFile: (String, String) -> Unit,
    onRenameLocalNode: (LocalFileNode, String) -> Unit,
    onDeleteLocalNode: (LocalFileNode) -> Unit,
    onRenameSafNode: (SafNode, String) -> Unit,
    onDeleteSafNode: (SafNode) -> Unit,
    onPreviewLocalNode: (LocalFileNode) -> Unit,
    onPreviewSafNode: (SafNode) -> Unit,
    onSimulateLocalNode: (LocalFileNode) -> Unit,
    onSimulateSafNode: (SafNode) -> Unit,
    onSimulateCurrentFolder: () -> Unit,
    onClosePreview: () -> Unit,
    onStageAndPush: () -> Unit,
    onStageAndShare: () -> Unit,
    onShareLocalNode: (LocalFileNode) -> Unit,
    onShareSafNode: (SafNode) -> Unit,
    onSelectStorageScope: (StorageAnalysisScope) -> Unit,
    onRefreshStorageAnalysis: () -> Unit,
    onToggleDarkMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<RenameTarget?>(null) }
    var deleteTarget by remember { mutableStateOf<DeleteTarget?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var showStorageChart by remember { mutableStateOf(true) }

    val isLocalMode = uiState.browserSource == BrowserSource.LOCAL_STORAGE
    val activeBreadcrumbs: List<BreadcrumbItem> = if (isLocalMode) uiState.localBreadcrumbs else uiState.breadcrumbs
    val canGoUp = activeBreadcrumbs.size > 1

    BackHandler(enabled = canGoUp) {
        onNavigateUp()
    }

    val visibleLocalNodes = remember(uiState.localNodes, uiState.searchQuery) {
        val q = uiState.searchQuery.trim()
        if (q.isEmpty()) uiState.localNodes
        else uiState.localNodes.filter { it.name.contains(q, ignoreCase = true) }
    }

    val visibleSafNodes = remember(uiState.currentNodes, uiState.searchQuery) {
        val q = uiState.searchQuery.trim()
        if (q.isEmpty()) uiState.currentNodes
        else uiState.currentNodes.filter { it.name.contains(q, ignoreCase = true) }
    }

    val showPermissionPrompt = isLocalMode && !uiState.hasStoragePermission
    val selectedCount = if (isLocalMode) uiState.selectedLocalPaths.size else uiState.selectedNodeIds.size

    Box(modifier = modifier.fillMaxSize()) {
        if (showPermissionPrompt) {
            StoragePermissionHome(
                uiState = uiState,
                isDarkMode = uiState.isDarkMode,
                savedFolders = savedFolders,
                standaloneFiles = uiState.standaloneFiles,
                onRequestStoragePermission = onRequestStoragePermission,
                onPickFolder = onPickFolder,
                onPickStandaloneFiles = onPickStandaloneFiles,
                onOpenSavedFolder = onOpenSavedFolder,
                onRemoveSavedFolder = onRemoveSavedFolder,
                onRemoveStandaloneFile = onRemoveStandaloneFile,
                onRefreshStorageAnalysis = onRefreshStorageAnalysis,
                onProceedToPush = onStageAndPush,
                onToggleDarkMode = onToggleDarkMode
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Explorer Header Surface
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FileZBrandMark(size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isLocalMode) "Storan Telefon" else uiState.currentTreeName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = when {
                                    uiState.isStagingFiles -> uiState.stagedScanStatus.ifBlank { "Mengimbas fail..." }
                                    isLocalMode && uiState.storageStats.totalBytes > 0L -> {
                                        val dirCount = visibleLocalNodes.count { it.isDirectory }
                                        val fileCount = visibleLocalNodes.count { !it.isDirectory }
                                        "$dirCount folder · $fileCount fail · Percuma ${FormatUtils.formatBytes(uiState.storageStats.freeBytes)}"
                                    }
                                    else -> "${visibleSafNodes.size} item · ${uiState.stagedFiles.size} fail sedia"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { showSearch = !showSearch },
                                modifier = Modifier.testTag("files_search_button")
                            ) {
                                Icon(
                                    imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.cd_search)
                                )
                            }
                            IconButton(
                                onClick = onSelectAll,
                                modifier = Modifier.testTag("files_select_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SelectAll,
                                    contentDescription = stringResource(R.string.cd_select_all)
                                )
                            }
                            IconButton(
                                onClick = { showStorageChart = !showStorageChart },
                                modifier = Modifier.testTag("files_storage_analysis_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DonutLarge,
                                    contentDescription = stringResource(R.string.cd_storage_analysis),
                                    tint = if (showStorageChart) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            IconButton(
                                onClick = onToggleDarkMode,
                                modifier = Modifier.testTag("files_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.isDarkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = stringResource(R.string.cd_toggle_theme),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("files_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh)
                                )
                            }
                        }

                        // Compact Storage Usage Bar (Local Storage Mode)
                        if (isLocalMode && uiState.storageStats.totalBytes > 0L) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { uiState.storageStats.usedFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }

                        // Quick Folder Shortcuts Strip
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.hasStoragePermission) {
                                items(uiState.quickFolders, key = { it.path }) { quick ->
                                    val isActive = isLocalMode && uiState.localCurrentDirPath == quick.path
                                    FilterChip(
                                        selected = isActive,
                                        onClick = { onSwitchToLocalStorage(quick.path) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (quick.label == "Storan") Icons.Rounded.PhoneAndroid else Icons.Rounded.FolderSpecial,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(quick.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            items(savedFolders, key = { it.treeUri }) { saved ->
                                val isActive = !isLocalMode && uiState.currentTreeUri?.toString() == saved.treeUri
                                FilterChip(
                                    selected = isActive,
                                    onClick = { onOpenSavedFolder(saved) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.FolderOpen,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(saved.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Breadcrumb Path Navigation
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            activeBreadcrumbs.forEachIndexed { index, crumb ->
                                val isLast = index == activeBreadcrumbs.lastIndex
                                Surface(
                                    onClick = {
                                        if (isLocalMode) onLocalBreadcrumbClick(index) else onSafBreadcrumbClick(index)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isLast) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier.heightIn(min = 34.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = crumb.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isLast) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (!isLast) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = showSearch) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = onSearchChange,
                                placeholder = { Text("Cari fail atau folder...") },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (uiState.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchChange("") }) {
                                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear))
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .testTag("files_search_input")
                            )
                        }

                        // Action Tools Row
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                CompactToolChip(
                                    label = "Simulasi",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = onSimulateCurrentFolder,
                                    testTag = "simulate_folder_chip"
                                )
                            }
                            item {
                                CompactToolChip(
                                    label = "Folder Kosong",
                                    icon = Icons.Rounded.CreateNewFolder,
                                    onClick = { showCreateFolderDialog = true },
                                    testTag = "create_folder_chip"
                                )
                            }
                            item {
                                CompactToolChip(
                                    label = "+ Fail",
                                    icon = Icons.Rounded.NoteAdd,
                                    onClick = { showCreateFileDialog = true },
                                    testTag = "create_file_chip"
                                )
                            }
                            item {
                                CompactToolChip(
                                    label = "SAF Folder",
                                    icon = Icons.Rounded.FolderOpen,
                                    onClick = onPickFolder,
                                    testTag = "change_folder_chip"
                                )
                            }
                            item {
                                CompactToolChip(
                                    label = "Pilih Fail",
                                    icon = Icons.Rounded.AttachFile,
                                    onClick = onPickStandaloneFiles,
                                    testTag = "add_standalone_files_chip"
                                )
                            }
                            if (isLocalMode) {
                                item {
                                    CompactToolChip(
                                        label = if (uiState.showHiddenInBrowser) "Dotfiles ON" else "Dotfiles OFF",
                                        icon = if (uiState.showHiddenInBrowser) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        onClick = onToggleHidden,
                                        testTag = "toggle_hidden_chip"
                                    )
                                }
                            }
                            items(FileSortOption.entries) { option ->
                                FilterChip(
                                    selected = uiState.sortOption == option,
                                    onClick = { onSortChange(option) },
                                    label = { Text(option.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        if (uiState.isStagingFiles) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }

                // File & Folder List
                val isEmpty = if (isLocalMode) visibleLocalNodes.isEmpty() else visibleSafNodes.isEmpty()
                if (uiState.isLoadingDir) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (isEmpty) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = if (uiState.searchQuery.isNotBlank()) "Tiada fail sepadan." else "Folder ini kosong.",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Ketik Folder Kosong atau + Fail untuk mencipta item baharu di sini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { showCreateFolderDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("empty_create_folder_button")
                                ) {
                                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Folder Kosong")
                                }
                                Button(
                                    onClick = { showCreateFileDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("empty_create_file_button")
                                ) {
                                    Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("+ Fail")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("storage_file_list")
                    ) {
                        if (showStorageChart) {
                            item(key = "storage_analysis_donut_card") {
                                StorageAnalysisCard(
                                    analysis = uiState.storageAnalysis,
                                    fallbackStats = uiState.storageStats,
                                    selectedScope = uiState.storageAnalysisScope,
                                    isAnalyzing = uiState.isAnalyzingStorage,
                                    allowScopeSwitch = isLocalMode && uiState.hasStoragePermission,
                                    onSelectScope = onSelectStorageScope,
                                    onRefresh = onRefreshStorageAnalysis,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }

                        if (isLocalMode) {
                            items(visibleLocalNodes, key = { it.path }) { node ->
                                FileNodeCard(
                                    name = node.name,
                                    isDirectory = node.isDirectory,
                                    subtitle = if (node.isDirectory) {
                                        "${node.childCount} item · ${FormatUtils.formatTimestamp(node.lastModified)}"
                                    } else {
                                        "${FormatUtils.formatBytes(node.sizeBytes)} · ${FormatUtils.formatTimestamp(node.lastModified)}"
                                    },
                                    isHidden = node.isHidden,
                                    isSelected = node.path in uiState.selectedLocalPaths,
                                    onClick = { onLocalNodeClick(node) },
                                    onToggleSelect = { onToggleSelectLocalNode(node) },
                                    onPreview = { onPreviewLocalNode(node) },
                                    onSimulate = if (node.isDirectory || CodeSimulatorEngine.isSupportedFile(node.name)) {
                                        { onSimulateLocalNode(node) }
                                    } else null,
                                    onShare = { onShareLocalNode(node) },
                                    onRename = { renameTarget = RenameTarget.Local(node) },
                                    onDelete = { deleteTarget = DeleteTarget.Local(node) }
                                )
                            }
                        } else {
                            items(visibleSafNodes, key = { it.documentId }) { node ->
                                FileNodeCard(
                                    name = node.name,
                                    isDirectory = node.isDirectory,
                                    subtitle = if (node.isDirectory) {
                                        "Folder · ${FormatUtils.formatTimestamp(node.lastModified)}"
                                    } else {
                                        "${FormatUtils.formatBytes(node.sizeBytes)} · ${FormatUtils.formatTimestamp(node.lastModified)}"
                                    },
                                    isHidden = node.name.startsWith("."),
                                    isSelected = node.documentId in uiState.selectedNodeIds,
                                    onClick = { onSafNodeClick(node) },
                                    onToggleSelect = { onToggleSelectSafNode(node) },
                                    onPreview = { onPreviewSafNode(node) },
                                    onSimulate = if (node.isDirectory || CodeSimulatorEngine.isSupportedFile(node.name)) {
                                        { onSimulateSafNode(node) }
                                    } else null,
                                    onShare = { onShareSafNode(node) },
                                    onRename = { renameTarget = RenameTarget.Saf(node) },
                                    onDelete = { deleteTarget = DeleteTarget.Saf(node) }
                                )
                            }
                        }
                    }
                }
            }

            // Floating bottom Staging & Push Bar
            val showPushBar = selectedCount > 0 || uiState.stagedFiles.isNotEmpty() || (isLocalMode && uiState.hasStoragePermission && visibleLocalNodes.isNotEmpty())
            AnimatedVisibility(
                visible = showPushBar,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        if (selectedCount > 0) {
                            IconButton(onClick = onClearSelection) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    selectedCount > 0 -> "$selectedCount item dipilih"
                                    uiState.stagedFiles.isNotEmpty() -> "${uiState.stagedFiles.size} fail sedia di-push"
                                    else -> "Pilih item atau push folder ini"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    selectedCount > 0 -> "Subfolder akan diimbas secara automatik"
                                    uiState.stagedFiles.isNotEmpty() -> "Jumlah: ${FormatUtils.formatBytes(uiState.stagedFiles.sumOf { it.sizeBytes })}"
                                    else -> activeBreadcrumbs.lastOrNull()?.name ?: "Storan"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = onStageAndShare,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stage_and_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.cd_share_item),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kongsi")
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = onStageAndPush,
                            enabled = !uiState.isStagingFiles,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stage_and_push_button")
                        ) {
                            Text(
                                text = if (selectedCount > 0) "Push" else "Push Folder"
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Preview Bottom Sheet
    uiState.previewTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = onClosePreview,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            FilePreviewSheet(
                target = target,
                isLoading = uiState.isLoadingPreview,
                result = uiState.previewResult,
                onClose = onClosePreview
            )
        }
    }

    if (showCreateFolderDialog) {
        SimpleNameDialog(
            title = "Cipta Folder Kosong",
            label = "Nama atau Laluan Folder",
            placeholder = "cth. folder-kosong atau src/utils",
            confirmText = "Cipta",
            inputTestTag = "create_folder_name_input",
            confirmTestTag = "create_folder_confirm_button",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                onCreateFolder(name)
            }
        )
    }

    if (showCreateFileDialog) {
        CreateFileDialog(
            onDismiss = { showCreateFileDialog = false },
            onConfirm = { name, content ->
                showCreateFileDialog = false
                onCreateFile(name, content)
            }
        )
    }

    renameTarget?.let { target ->
        val currentName = when (target) {
            is RenameTarget.Local -> target.node.name
            is RenameTarget.Saf -> target.node.name
        }
        SimpleNameDialog(
            title = "Tukar Nama",
            label = "Nama Baharu",
            initialValue = currentName,
            placeholder = currentName,
            confirmText = "Simpan",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                when (target) {
                    is RenameTarget.Local -> onRenameLocalNode(target.node, newName)
                    is RenameTarget.Saf -> onRenameSafNode(target.node, newName)
                }
            }
        )
    }

    deleteTarget?.let { target ->
        val name = when (target) {
            is DeleteTarget.Local -> target.node.name
            is DeleteTarget.Saf -> target.node.name
        }
        val isDir = when (target) {
            is DeleteTarget.Local -> target.node.isDirectory
            is DeleteTarget.Saf -> target.node.isDirectory
        }
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Padam '$name'?") },
            text = {
                Text(
                    if (isDir) {
                        "Folder ini dan semua fail di dalamnya akan dipadam secara kekal dari storan telefon."
                    } else {
                        "Fail ini akan dipadam secara kekal dari storan telefon."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        when (target) {
                            is DeleteTarget.Local -> onDeleteLocalNode(target.node)
                            is DeleteTarget.Saf -> onDeleteSafNode(target.node)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Padam") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun StoragePermissionHome(
    uiState: FileZUiState,
    isDarkMode: Boolean,
    savedFolders: List<SavedFolderEntity>,
    standaloneFiles: List<StagedFile>,
    onRequestStoragePermission: () -> Unit,
    onPickFolder: () -> Unit,
    onPickStandaloneFiles: () -> Unit,
    onOpenSavedFolder: (SavedFolderEntity) -> Unit,
    onRemoveSavedFolder: (String) -> Unit,
    onRemoveStandaloneFile: (StagedFile) -> Unit,
    onRefreshStorageAnalysis: () -> Unit,
    onProceedToPush: () -> Unit,
    onToggleDarkMode: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FileZBrandMark(size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "File Z Manager",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Senaraikan semua fail & folder storan telefon",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onToggleDarkMode,
                    modifier = Modifier.testTag("files_home_theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = stringResource(R.string.cd_toggle_theme),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Primary All-Files Storage Access Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    MonoBadge(
                        text = "AKSES STORAN TELEFON",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Papar semua folder & fail di peranti anda",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Aktifkan kebenaran Akses Semua Fail supaya File Z Manager boleh menyenaraikan terus Download, Documents, DCIM, Pictures, folder projek, fail APK/ZIP dan fail tersembunyi untuk dipilih dan di-push ke GitHub.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onRequestStoragePermission,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("grant_storage_permission_button")
                    ) {
                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Beri Akses Storan Telefon")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onPickFolder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_folder_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAF Folder")
                        }
                        OutlinedButton(
                            onClick = onPickStandaloneFiles,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_files_button")
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pilih Fail")
                        }
                    }
                }
            }
        }

        if (uiState.storageStats.totalBytes > 0L || uiState.storageAnalysis != null) {
            item {
                StorageAnalysisCard(
                    analysis = uiState.storageAnalysis,
                    fallbackStats = uiState.storageStats,
                    selectedScope = uiState.storageAnalysisScope,
                    isAnalyzing = uiState.isAnalyzingStorage,
                    allowScopeSwitch = false,
                    onSelectScope = {},
                    onRefresh = onRefreshStorageAnalysis
                )
            }
        }

        if (standaloneFiles.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Fail Pilihan (${standaloneFiles.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onProceedToPush,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("standalone_proceed_push_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Terus Push")
                    }
                }
            }
            items(standaloneFiles, key = { it.uri.toString() }) { staged ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        FileTypeBadge(fileName = staged.name, isDirectory = false)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = staged.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${FormatUtils.formatBytes(staged.sizeBytes)} · ${staged.mimeType}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemoveStandaloneFile(staged) }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_delete))
                        }
                    }
                }
            }
        }

        if (savedFolders.isNotEmpty()) {
            item {
                Text(text = "Folder SAF Tersimpan", style = MaterialTheme.typography.titleMedium)
            }
            items(savedFolders, key = { it.treeUri }) { saved ->
                Surface(
                    onClick = { onOpenSavedFolder(saved) },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_folder_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        FileTypeBadge(fileName = saved.displayName, isDirectory = true)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = saved.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Dibuka: ${FormatUtils.formatTimestamp(saved.lastOpenedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemoveSavedFolder(saved.treeUri) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileNodeCard(
    name: String,
    isDirectory: Boolean,
    subtitle: String,
    isHidden: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onPreview: () -> Unit,
    onSimulate: (() -> Unit)?,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("file_node_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() }
            )
            FileTypeBadge(fileName = name, isDirectory = isDirectory)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isHidden) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (onSimulate != null) {
                        DropdownMenuItem(
                            text = { Text(if (isDirectory) "Simulasi Folder" else "Simulasi Kod") },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onSimulate()
                            }
                        )
                    }
                    if (!isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Pratonton") },
                            leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPreview()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Kongsi (ShareMe)") },
                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isSelected) "Nyahpilih" else "Pilih untuk Push") },
                        leadingIcon = {
                            Icon(
                                if (isSelected) Icons.Rounded.CheckBoxOutlineBlank else Icons.Rounded.CheckBox,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleSelect()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Tukar Nama") },
                        leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Padam", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToolChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FilePreviewSheet(
    target: PreviewTarget,
    isLoading: Boolean,
    result: FilePreviewResult?,
    onClose: () -> Unit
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
            FileTypeBadge(fileName = target.name, isDirectory = false)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatBytes(target.sizeBytes)} · ${target.mimeType}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            result is FilePreviewResult.TextPreview -> {
                Surface(
                    color = ConsoleBackground,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ConsoleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 420.dp)
                ) {
                    Text(
                        text = result.content.ifEmpty { "(Fail kosong)" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = ConsoleText,
                            lineHeight = 18.sp
                        ),
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp)
                    )
                }
                if (result.truncated) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Pratonton dihadkan kepada 128 KB pertama. Fail penuh akan tetap di-push ke GitHub.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
            result is FilePreviewResult.BinaryInfo -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Fail Binari / Media", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Fail ini disokong penuh untuk di-push sebagai Base64 Blob ke GitHub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            result is FilePreviewResult.Error -> {
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun SimpleNameDialog(
    title: String,
    label: String,
    placeholder: String,
    confirmText: String,
    initialValue: String = "",
    inputTestTag: String = "simple_name_input",
    confirmTestTag: String = "simple_name_confirm_button",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag)
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag(confirmTestTag)
            ) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun CreateFileDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cipta Fail Baharu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama atau Laluan Fail") },
                    placeholder = { Text("cth. README.md atau app/main.py") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_file_name_input")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Kandungan (pilihan)") },
                    placeholder = { Text("Biarkan kosong untuk mencipta fail kosong (0 B)...") },
                    minLines = 3,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_file_content_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), content) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("create_file_confirm_button")
            ) { Text("Cipta") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
