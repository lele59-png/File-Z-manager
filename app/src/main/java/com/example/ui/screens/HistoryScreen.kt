package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PushFileLogEntity
import com.example.data.local.PushHistoryEntity
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.MonoBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils
import com.example.utils.LogExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    history: List<PushHistoryEntity>,
    selectedHistory: PushHistoryEntity?,
    selectedFileLogs: List<PushFileLogEntity>,
    isLoadingFileLogs: Boolean,
    onInspectHistory: (PushHistoryEntity) -> Unit,
    onCloseInspect: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onExportAllLogs: () -> Unit,
    onExportEntryLogs: (PushHistoryEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClear by remember { mutableStateOf(false) }
    // 0 = Semua, 1 = Muat Naik, 2 = Padam, 3 = Gagal
    var filterTab by remember { mutableIntStateOf(0) }

    val isWriteAction = { action: String ->
        action == PushHistoryEntity.ACTION_UPLOAD ||
            action == PushHistoryEntity.ACTION_CREATE_FILE ||
            action == PushHistoryEntity.ACTION_CREATE_FOLDER ||
            action == PushHistoryEntity.ACTION_EDIT_FILE
    }
    val successCount = remember(history) { history.count { it.status == "SUCCESS" } }
    val uploadCount = remember(history) { history.count { isWriteAction(it.actionType) } }
    val deleteCount = remember(history) { history.count { !isWriteAction(it.actionType) } }
    val failedCount = remember(history) { history.count { it.status != "SUCCESS" } }

    val filteredHistory = remember(history, filterTab) {
        when (filterTab) {
            1 -> history.filter { isWriteAction(it.actionType) }
            2 -> history.filter { !isWriteAction(it.actionType) }
            3 -> history.filter { it.status != "SUCCESS" }
            else -> history
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Log Aktiviti",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Sejarah muat naik, padam fail & eksport laporan .txt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (history.isNotEmpty()) {
                OutlinedButton(
                    onClick = onExportAllLogs,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("export_all_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = stringResource(R.string.cd_export_logs),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Eksport .txt", style = MaterialTheme.typography.labelSmall)
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.cd_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (history.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(54.dp)
                    )
                    Text(
                        text = "Belum ada log aktiviti push",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Setiap repositori dan status kejayaan setiap fail yang anda push akan direkodkan di sini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Summary Stats Row
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StatCard(
                            label = "Jumlah Log",
                            value = history.size.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = "Berjaya",
                            value = successCount.toString(),
                            accent = true,
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = "Padam / Push",
                            value = "$deleteCount / $uploadCount",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Filter Chips
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = filterTab == 0,
                            onClick = { filterTab = 0 },
                            label = { Text("Semua (${history.size})", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = filterTab == 1,
                            onClick = { filterTab = 1 },
                            label = { Text("Muat Naik ($uploadCount)", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = filterTab == 2,
                            onClick = { filterTab = 2 },
                            label = { Text("Padam ($deleteCount)", style = MaterialTheme.typography.labelSmall) }
                        )
                        if (failedCount > 0) {
                            FilterChip(
                                selected = filterTab == 3,
                                onClick = { filterTab = 3 },
                                label = { Text("Gagal ($failedCount)", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                items(filteredHistory, key = { it.id }) { entry ->
                    HistoryEntryCard(
                        entry = entry,
                        onInspectFiles = { onInspectHistory(entry) },
                        onOpenUrl = { if (entry.repoUrl.isNotBlank()) onOpenUrl(entry.repoUrl) },
                        onCopyUrl = { if (entry.repoUrl.isNotBlank()) onCopyUrl(entry.repoUrl) },
                        onExportEntry = { onExportEntryLogs(entry) },
                        onDelete = { onDeleteItem(entry.id) }
                    )
                }
            }
        }
    }

    // Per-File Activity Log Detail Bottom Sheet
    selectedHistory?.let { entry ->
        ModalBottomSheet(
            onDismissRequest = onCloseInspect,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            PerFileLogSheet(
                entry = entry,
                logs = selectedFileLogs,
                isLoading = isLoadingFileLogs,
                onExportTxt = { onExportEntryLogs(entry) },
                onClose = onCloseInspect
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Kosongkan semua log aktiviti?") },
            text = { Text("Ini hanya memadam rekod tempatan dan log status fail di peranti anda. Repositori di GitHub tidak terjejas.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Kosongkan") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HistoryEntryCard(
    entry: PushHistoryEntity,
    onInspectFiles: () -> Unit,
    onOpenUrl: () -> Unit,
    onCopyUrl: () -> Unit,
    onExportEntry: () -> Unit,
    onDelete: () -> Unit
) {
    val isSuccess = entry.status == "SUCCESS"
    val isDeleteAction = entry.actionType in setOf(
        PushHistoryEntity.ACTION_DELETE_FILE,
        PushHistoryEntity.ACTION_DELETE_FOLDER,
        PushHistoryEntity.ACTION_DELETE_REPO,
        PushHistoryEntity.ACTION_DELETE_LOCAL
    )
    Surface(
        onClick = onInspectFiles,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_entry_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = if (isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.repoFullName,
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
                IconButton(
                    onClick = onExportEntry,
                    modifier = Modifier.testTag("export_entry_log_button_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = stringResource(R.string.cd_export_logs),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoBadge(
                    text = LogExporter.formatActionLabel(entry.actionType),
                    containerColor = if (isDeleteAction) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (isDeleteAction) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
                if (entry.branch.isNotBlank()) {
                    MonoBadge(text = entry.branch)
                }
                if (entry.commitSha.isNotBlank()) {
                    MonoBadge(text = entry.commitSha.take(7))
                }
                if (entry.isNewRepo) {
                    MonoBadge(
                        text = "BAHARU",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Icon(
                    imageVector = if (entry.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }

            Text(
                text = entry.commitMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = buildString {
                    append("${entry.fileCount} berjaya")
                    if (entry.skippedCount > 0) append(" · ${entry.skippedCount} dilangkau")
                    append(" · ${FormatUtils.formatBytes(entry.totalBytes)} · dari ${entry.sourceFolderName}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!isSuccess && !entry.errorMessage.isNullOrBlank()) {
                Text(
                    text = entry.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onInspectFiles,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inspect_history_files_button")
                ) {
                    Icon(Icons.Rounded.ListAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Status Fail", style = MaterialTheme.typography.labelSmall)
                }
                if (entry.repoUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = onOpenUrl,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(0.75f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buka", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onCopyUrl) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_url)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PerFileLogSheet(
    entry: PushHistoryEntity,
    logs: List<PushFileLogEntity>,
    isLoading: Boolean,
    onExportTxt: () -> Unit,
    onClose: () -> Unit
) {
    // 0 = Semua, 1 = Berjaya, 2 = Dilangkau, 3 = Gagal
    var filter by remember { mutableIntStateOf(0) }
    val okCount = remember(logs) { logs.count { it.status == "SUCCESS" } }
    val skipCount = remember(logs) { logs.count { it.status == "SKIPPED" } }
    val failCount = remember(logs) { logs.count { it.status == "FAILED" } }

    val filtered = remember(logs, filter) {
        when (filter) {
            1 -> logs.filter { it.status == "SUCCESS" }
            2 -> logs.filter { it.status == "SKIPPED" }
            3 -> logs.filter { it.status == "FAILED" }
            else -> logs
        }
    }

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
                    text = "Status Setiap Fail",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${entry.repoFullName} · ${LogExporter.formatActionLabel(entry.actionType)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onExportTxt,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("export_single_log_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Eksport .txt", style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = filter == 0,
                onClick = { filter = 0 },
                label = { Text("Semua (${logs.size})", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = filter == 1,
                onClick = { filter = 1 },
                label = { Text("OK ($okCount)", style = MaterialTheme.typography.labelSmall) }
            )
            if (skipCount > 0) {
                FilterChip(
                    selected = filter == 2,
                    onClick = { filter = 2 },
                    label = { Text("Langkau ($skipCount)", style = MaterialTheme.typography.labelSmall) }
                )
            }
            if (failCount > 0) {
                FilterChip(
                    selected = filter == 3,
                    onClick = { filter = 3 },
                    label = { Text("Gagal ($failCount)", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            isLoading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    CircularProgressIndicator()
                }
            }
            filtered.isEmpty() -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (logs.isEmpty()) {
                            "Tiada log fail individu direkodkan untuk entri ini."
                        } else {
                            "Tiada fail dalam penapis ini."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 420.dp)
                ) {
                    items(filtered, key = { it.id }) { fileLog ->
                        val (statusIcon, statusTint, statusLabel) = when (fileLog.status) {
                            "SUCCESS" -> Triple(Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.primary, "BERJAYA")
                            "SKIPPED" -> Triple(Icons.Rounded.SkipNext, MaterialTheme.colorScheme.tertiary, "LANGKAU")
                            else -> Triple(Icons.Rounded.ErrorOutline, MaterialTheme.colorScheme.error, "GAGAL")
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("per_file_log_row")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                FileTypeBadge(
                                    fileName = fileLog.relativePath.substringAfterLast('/'),
                                    isDirectory = false
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fileLog.relativePath,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(FormatUtils.formatBytes(fileLog.sizeBytes))
                                            if (fileLog.blobSha.isNotBlank()) append(" · sha:${fileLog.blobSha.take(7)}")
                                            if (!fileLog.detailMessage.isNullOrBlank()) append(" · ${fileLog.detailMessage}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = statusLabel,
                                        tint = statusTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = statusTint,
                                            fontWeight = FontWeight.Bold
                                        )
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
