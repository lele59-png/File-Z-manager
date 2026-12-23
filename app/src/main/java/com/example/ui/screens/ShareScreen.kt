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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ShareHistoryEntity
import com.example.data.share.ShareCategory
import com.example.data.share.ShareQueueItem
import com.example.data.share.WebShareServerState
import com.example.data.share.WifiDirectBand
import com.example.data.share.WifiDirectPeer
import com.example.data.share.WifiDirectTransferPhase
import com.example.ui.FileZUiState
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.MonoBadge
import com.example.ui.components.QrCodeCard
import com.example.ui.components.QuickQrShareDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

@Composable
fun ShareScreen(
    uiState: FileZUiState,
    shareHistory: List<ShareHistoryEntity>,
    onPickFilesToShare: () -> Unit,
    onPickFolderToShare: () -> Unit,
    onGoToStorageBrowser: () -> Unit,
    onImportStagedToShare: () -> Unit,
    onRemoveShareItem: (ShareQueueItem) -> Unit,
    onClearShareQueue: () -> Unit,
    onShareSingleItem: (ShareQueueItem) -> Unit,
    onShareAllQueue: (forceZip: Boolean) -> Unit,
    onToggleWebShare: () -> Unit,
    onEnsureQrWebShare: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onReshareHistory: (ShareHistoryEntity, Boolean) -> Unit,
    onDeleteShareHistory: (Long) -> Unit,
    onClearShareHistory: () -> Unit,
    onSetWifiDirectBand: (WifiDirectBand) -> Unit,
    onSetWifiDirectCloseRange: (Boolean) -> Unit,
    onScanWifiDirectPeers: () -> Unit,
    onSelectWifiDirectPeer: (WifiDirectPeer) -> Unit,
    onStartWifiDirectSim: () -> Unit,
    onTogglePauseWifiDirectSim: () -> Unit,
    onResetWifiDirectSim: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = Giliran, 1 = Wi-Fi Direct (Simulasi), 2 = WebShare, 3 = Semula
    var subTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(ShareCategory.ALL) }
    var showQuickQrDialog by remember { mutableStateOf(false) }

    val queue = uiState.shareQueue
    val folderCount = remember(queue) { queue.count { it.isDirectory } }
    val totalBytes = remember(queue) { queue.sumOf { it.sizeBytes } }
    val filteredQueue = remember(queue, selectedCategory) {
        if (selectedCategory == ShareCategory.ALL) queue
        else queue.filter { it.category == selectedCategory }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Sub-tabs
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kongsi Fail & Folder",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Reshare semua format fail & folder macam ShareMe",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (uiState.webShareState.isRunning) {
                    MonoBadge(
                        text = "QR LIVE",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else if (uiState.wifiDirectSim.phase == WifiDirectTransferPhase.TRANSFERRING) {
                    MonoBadge(
                        text = "P2P SIM",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    ShareSubTabChip(
                        label = if (queue.isNotEmpty()) "Giliran (${queue.size})" else "Giliran",
                        icon = Icons.Rounded.Share,
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        modifier = Modifier.testTag("share_subtab_queue")
                    )
                }
                item {
                    ShareSubTabChip(
                        label = "Wi-Fi Direct",
                        icon = Icons.Rounded.Bolt,
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        modifier = Modifier.testTag("share_subtab_wifi_direct")
                    )
                }
                item {
                    ShareSubTabChip(
                        label = "WebShare",
                        icon = Icons.Rounded.WifiTethering,
                        selected = subTab == 2,
                        onClick = { subTab = 2 },
                        modifier = Modifier.testTag("share_subtab_web")
                    )
                }
                item {
                    ShareSubTabChip(
                        label = if (shareHistory.isNotEmpty()) "Semula (${shareHistory.size})" else "Semula",
                        icon = Icons.Rounded.History,
                        selected = subTab == 3,
                        onClick = { subTab = 3 },
                        modifier = Modifier.testTag("share_subtab_history")
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Quick Source Pickers
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    text = "Tambah Semua Jenis Fail & Folder",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = onPickFilesToShare,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("share_pick_files_button")
                                    ) {
                                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Fail (*/*)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = onPickFolderToShare,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("share_pick_folder_button")
                                    ) {
                                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = onGoToStorageBrowser,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("share_from_storage_button")
                                    ) {
                                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Storan Telefon", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (uiState.stagedFiles.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = onImportStagedToShare,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("share_import_staged_button")
                                        ) {
                                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Dari Push (${uiState.stagedFiles.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Progress indicator while zipping or preparing URIs
                    if (uiState.isPreparingShare) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Text(
                                        text = uiState.shareProgressMessage.ifBlank { "Menyediakan pakej kongsi..." },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                        }
                    }

                    if (queue.isEmpty()) {
                        item {
                            ShareEmptyStateCard(
                                onPickFiles = onPickFilesToShare,
                                onPickFolder = onPickFolderToShare
                            )
                        }
                    } else {
                        // Queue Summary + Action Buttons
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${queue.size} item sedia dikongsi",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = buildString {
                                                    if (folderCount > 0) append("$folderCount folder · ")
                                                    append("${queue.size - folderCount} fail · ")
                                                    append(FormatUtils.formatBytes(totalBytes))
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = onClearShareQueue,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("clear_share_queue_button")
                                        ) {
                                            Text("Kosongkan", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = { onShareAllQueue(false) },
                                            enabled = !uiState.isPreparingShare,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 50.dp)
                                                .testTag("share_now_button")
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (folderCount > 0) "Kongsi / Zip" else "Kongsi Terus",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onShareAllQueue(true) },
                                            enabled = !uiState.isPreparingShare,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 50.dp)
                                                .testTag("zip_and_share_button")
                                        ) {
                                            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Zip Semua", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        FilledTonalButton(
                                            onClick = {
                                                onEnsureQrWebShare()
                                                showQuickQrDialog = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("quick_qr_share_button")
                                        ) {
                                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Kod QR Pantas", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(
                                            onClick = { subTab = 1 },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("open_wifi_direct_sim_shortcut")
                                        ) {
                                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Wi-Fi Direct", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        // Category Filter Strip
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ShareCategory.entries) { cat ->
                                    val count = if (cat == ShareCategory.ALL) queue.size else queue.count { it.category == cat }
                                    if (cat == ShareCategory.ALL || count > 0) {
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            label = {
                                                Text(
                                                    text = "${cat.label} ($count)",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        items(filteredQueue, key = { it.id }) { item ->
                            ShareQueueCard(
                                item = item,
                                isBusy = uiState.isPreparingShare,
                                onShareSingle = { onShareSingleItem(item) },
                                onRemove = { onRemoveShareItem(item) }
                            )
                        }
                    }
                }
            }

            1 -> {
                WifiDirectSimSection(
                    queue = queue,
                    sim = uiState.wifiDirectSim,
                    webState = uiState.webShareState,
                    onSetBand = onSetWifiDirectBand,
                    onSetCloseRange = onSetWifiDirectCloseRange,
                    onScanPeers = onScanWifiDirectPeers,
                    onSelectPeer = onSelectWifiDirectPeer,
                    onStartTransfer = onStartWifiDirectSim,
                    onTogglePause = onTogglePauseWifiDirectSim,
                    onReset = onResetWifiDirectSim,
                    onEnsureQrWebShare = onEnsureQrWebShare,
                    onCopyPayload = onCopyUrl,
                    onOpenUrl = onOpenUrl,
                    onGoToQueueTab = { subTab = 0 },
                    modifier = Modifier.weight(1f)
                )
            }

            2 -> {
                WebShareSection(
                    queue = queue,
                    webState = uiState.webShareState,
                    onToggleServer = onToggleWebShare,
                    onCopyUrl = onCopyUrl,
                    onOpenUrl = onOpenUrl,
                    onGoToQueueTab = { subTab = 0 },
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                ReshareHistorySection(
                    history = shareHistory,
                    isBusy = uiState.isPreparingShare,
                    onReshare = onReshareHistory,
                    onDeleteItem = onDeleteShareHistory,
                    onClearAll = onClearShareHistory,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showQuickQrDialog) {
        QuickQrShareDialog(
            url = uiState.webShareState.url,
            itemCount = queue.size,
            isRunning = uiState.webShareState.isRunning,
            error = uiState.webShareState.error,
            onCopyUrl = onCopyUrl,
            onOpenUrl = onOpenUrl,
            onOpenWifiDirectTab = { subTab = 1 },
            onDismiss = { showQuickQrDialog = false }
        )
    }
}

@Composable
private fun ShareQueueCard(
    item: ShareQueueItem,
    isBusy: Boolean,
    onShareSingle: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("share_queue_item_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            FileTypeBadge(fileName = item.name, isDirectory = item.isDirectory)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonoBadge(text = item.category.label.uppercase())
                    Text(
                        text = if (item.isDirectory) {
                            if (item.itemCount > 0) "${item.itemCount} item · Auto ZIP" else "Folder · Auto ZIP"
                        } else {
                            FormatUtils.formatBytes(item.sizeBytes)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onShareSingle,
                enabled = !isBusy,
                modifier = Modifier.testTag("share_single_item_${item.name}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.cd_share_item),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ShareEmptyStateCard(
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Archive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "Giliran kongsi masih kosong",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Pilih APK, ZIP, video, gambar, dokumen atau seluruh folder untuk dikongsi terus ke aplikasi lain atau melalui Wi-Fi WebShare.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onPickFiles,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Pilih Fail")
                }
                OutlinedButton(
                    onClick = onPickFolder,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Pilih Folder")
                }
            }
        }
    }
}

@Composable
private fun WebShareSection(
    queue: List<ShareQueueItem>,
    webState: WebShareServerState,
    onToggleServer: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onGoToQueueTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    1.dp,
                    if (webState.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (webState.isRunning) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiTethering,
                                contentDescription = null,
                                tint = if (webState.isRunning) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (webState.isRunning) "Pelayan WebShare Aktif" else "Kongsi Wi-Fi / Hotspot (WebShare)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (webState.isRunning) {
                                    "${queue.size} item sedia dimuat turun oleh peranti berdekatan"
                                } else {
                                    "Hantar semua fail & folder (.zip automatik) ke telefon atau PC pada rangkaian sama"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!webState.error.isNullOrBlank()) {
                        Text(
                            text = webState.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (queue.isEmpty()) {
                        OutlinedButton(
                            onClick = onGoToQueueTab,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Tambah Fail atau Folder Terlebih Dahulu")
                        }
                    } else {
                        Button(
                            onClick = onToggleServer,
                            colors = if (webState.isRunning) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("toggle_webshare_server_button")
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (webState.isRunning) "Hentikan Pelayan WebShare" else "Mulakan Pelayan WebShare")
                        }
                    }

                    AnimatedVisibility(visible = webState.isRunning && webState.url.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Text(
                                        text = "Buka pautan ini di pelayar peranti penerima:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = webState.url,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (webState.allUrls.size > 1) {
                                        Text(
                                            text = "Alternatif: ${webState.allUrls.drop(1).joinToString(" · ")}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { onCopyUrl(webState.url) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("webshare_copy_url_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Salin URL")
                                }
                                OutlinedButton(
                                    onClick = { onOpenUrl(webState.url) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("webshare_open_portal_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Uji Portal")
                                }
                            }

                            QrCodeCard(
                                payload = webState.url,
                                title = "Imbas Kod QR WebShare",
                                subtitle = "Halakan kamera telefon penerima pada kod QR ini untuk membuka pautan muat turun terus pada rangkaian Wi-Fi sama.",
                                badgeText = "IMBAS QR",
                                onCopyPayload = onCopyUrl,
                                onOpenPayload = onOpenUrl,
                                qrSize = 200.dp,
                                modifier = Modifier.testTag("webshare_qr_code_card")
                            )
                        }
                    }
                }
            }
        }

        if (webState.transferLogs.isNotEmpty()) {
            item {
                Text(
                    text = "Pemindahan WebShare (${webState.transferLogs.size})",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            items(webState.transferLogs, key = { it.id }) { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.itemName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${log.clientIp} · ${FormatUtils.formatBytes(log.bytesSent)} · ${FormatUtils.formatTimestamp(log.timestamp)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MonoBadge(text = "DIHANTAR")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReshareHistorySection(
    history: List<ShareHistoryEntity>,
    isBusy: Boolean,
    onReshare: (ShareHistoryEntity, Boolean) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (history.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Belum ada sejarah kongsi",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Setiap fail atau folder yang anda kongsi akan disimpan di sini untuk dikongsi semula dengan satu ketikan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Kongsi Semula Cepat (${history.size})",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearAll) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(history, key = { it.id }) { entry ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_history_card_${entry.id}")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = FormatUtils.formatTimestamp(entry.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteItem(entry.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MonoBadge(text = entry.method)
                            MonoBadge(text = "${entry.itemCount} item")
                            if (entry.folderCount > 0) {
                                MonoBadge(text = "${entry.folderCount} folder")
                            }
                            MonoBadge(text = FormatUtils.formatBytes(entry.totalBytes))
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onReshare(entry, false) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reshare_history_button_${entry.id}")
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kongsi Semula")
                            }
                            OutlinedButton(
                                onClick = { onReshare(entry, true) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Zip")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareSubTabChip(
    label: String,
    icon: ImageVector,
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
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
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
