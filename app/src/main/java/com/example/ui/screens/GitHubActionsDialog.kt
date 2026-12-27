package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.remote.ArtifactDownloadResult
import com.example.data.remote.DownloadedArtifactFile
import com.example.data.remote.GitHubArtifact
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubWorkflowRun
import com.example.ui.components.MonoBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

data class ActionsBuildAlert(
    val runId: Long,
    val repoFullName: String,
    val repoName: String,
    val workflowLabel: String,
    val runNumber: Int,
    val branch: String,
    val artifactCount: Int,
    val timestampLabel: String
)

data class ArtifactDownloadProgress(
    val artifactId: Long,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val statusText: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubActionsDialog(
    repo: GitHubRepo,
    runs: List<GitHubWorkflowRun>,
    repoArtifacts: List<GitHubArtifact>,
    runArtifactsMap: Map<Long, List<GitHubArtifact>>,
    loadingRunArtifactsIds: Set<Long>,
    expandedRunId: Long?,
    isLoading: Boolean,
    errorMessage: String?,
    notificationsEnabled: Boolean,
    hasNotificationPermission: Boolean,
    autoExtractZip: Boolean,
    activeDownload: ArtifactDownloadProgress?,
    downloadedResults: Map<Long, ArtifactDownloadResult>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleAutoExtract: (Boolean) -> Unit,
    onToggleExpandRun: (Long) -> Unit,
    onDownloadArtifact: (GitHubArtifact) -> Unit,
    onOpenDownloadedFile: (DownloadedArtifactFile) -> Unit,
    onShareDownloadedFile: (DownloadedArtifactFile) -> Unit,
    onBrowseLocalFolder: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var selectedTab by remember(repo.id) { mutableIntStateOf(0) } // 0 = Runs, 1 = All Artifacts

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("actions_dialog_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "GitHub Actions",
                                style = MaterialTheme.typography.titleMedium,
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
                    },
                    actions = {
                        IconButton(
                            onClick = { onToggleNotifications(!notificationsEnabled) },
                            modifier = Modifier.testTag("actions_notif_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (notificationsEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                contentDescription = if (notificationsEnabled) {
                                    "Matikan notifikasi build"
                                } else {
                                    "Aktifkan notifikasi build"
                                },
                                tint = if (notificationsEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            enabled = !isLoading,
                            modifier = Modifier.testTag("actions_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Notification Permission Strip (Android 13+)
                if (!hasNotificationPermission && notificationsEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Benarkan notifikasi supaya anda diberitahu apabila build berjaya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onRequestNotificationPermission,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("actions_request_notif_permission_button")
                            ) {
                                Text("Benarkan", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Sub-tabs + Auto-extract toggle
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            label = { Text("Workflow (${runs.size})") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("actions_tab_runs")
                        )
                        FilterChip(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            label = { Text("Semua Fail (${repoArtifacts.size})") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("actions_tab_artifacts")
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-ekstrak ZIP selepas muat turun",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "Keluarkan fail .apk, .exe, .aab atau apa sahaja terus ke Downloads",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = autoExtractZip,
                                onCheckedChange = onToggleAutoExtract,
                                modifier = Modifier.testTag("actions_auto_extract_switch")
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (selectedTab == 0) {
                        if (!isLoading && runs.isEmpty() && errorMessage.isNullOrBlank()) {
                            item {
                                ActionsEmptyCard(
                                    title = "Tiada workflow GitHub Actions ditemui",
                                    subtitle = "Jalankan workflow di repositori ini atau pastikan fail .github/workflows telah di-push."
                                )
                            }
                        } else {
                            items(runs, key = { it.id }) { run ->
                                val isExpanded = expandedRunId == run.id
                                val isLoadingRunArtifacts = run.id in loadingRunArtifactsIds
                                val artifactsForRun = runArtifactsMap[run.id]
                                    ?: repoArtifacts.filter { it.workflowRun?.id == run.id }

                                WorkflowRunCard(
                                    run = run,
                                    isExpanded = isExpanded,
                                    isLoadingArtifacts = isLoadingRunArtifacts,
                                    artifacts = artifactsForRun,
                                    activeDownload = activeDownload,
                                    downloadedResults = downloadedResults,
                                    onToggleExpand = { onToggleExpandRun(run.id) },
                                    onOpenUrl = onOpenUrl,
                                    onDownloadArtifact = onDownloadArtifact,
                                    onOpenDownloadedFile = onOpenDownloadedFile,
                                    onShareDownloadedFile = onShareDownloadedFile,
                                    onBrowseLocalFolder = onBrowseLocalFolder
                                )
                            }
                        }
                    } else {
                        if (!isLoading && repoArtifacts.isEmpty() && errorMessage.isNullOrBlank()) {
                            item {
                                ActionsEmptyCard(
                                    title = "Tiada fail artifact tersedia",
                                    subtitle = "Fail seperti .apk, .exe atau arkib build akan muncul di sini apabila workflow selesai dengan upload-artifact."
                                )
                            }
                        } else {
                            items(repoArtifacts, key = { it.id }) { artifact ->
                                ArtifactCard(
                                    artifact = artifact,
                                    activeDownload = activeDownload,
                                    downloadedResult = downloadedResults[artifact.id],
                                    onDownload = { onDownloadArtifact(artifact) },
                                    onOpenFile = onOpenDownloadedFile,
                                    onShareFile = onShareDownloadedFile,
                                    onBrowseFolder = onBrowseLocalFolder
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowRunCard(
    run: GitHubWorkflowRun,
    isExpanded: Boolean,
    isLoadingArtifacts: Boolean,
    artifacts: List<GitHubArtifact>,
    activeDownload: ArtifactDownloadProgress?,
    downloadedResults: Map<Long, ArtifactDownloadResult>,
    onToggleExpand: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDownloadArtifact: (GitHubArtifact) -> Unit,
    onOpenDownloadedFile: (DownloadedArtifactFile) -> Unit,
    onShareDownloadedFile: (DownloadedArtifactFile) -> Unit,
    onBrowseLocalFolder: (String) -> Unit
) {
    val isSuccess = run.isCompletedSuccess
    val isFailed = run.status.equals("completed", true) &&
        (run.conclusion.equals("failure", true) || run.conclusion.equals("timed_out", true))
    val isCancelled = run.status.equals("completed", true) &&
        run.conclusion.equals("cancelled", true)
    val isRunning = !run.status.equals("completed", true)

    val statusText = when {
        isSuccess -> "BERJAYA"
        isFailed -> "GAGAL"
        isCancelled -> "DIBATALKAN"
        isRunning -> "BERJALAN"
        else -> run.conclusion?.uppercase() ?: run.status.uppercase()
    }
    val statusIcon = when {
        isSuccess -> Icons.Rounded.CheckCircle
        isFailed -> Icons.Rounded.ErrorOutline
        isCancelled -> Icons.Rounded.Cancel
        else -> Icons.Rounded.Schedule
    }
    val statusContainerColor = when {
        isSuccess -> MaterialTheme.colorScheme.secondaryContainer
        isFailed -> MaterialTheme.colorScheme.errorContainer
        isCancelled -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val statusContentColor = when {
        isSuccess -> MaterialTheme.colorScheme.onSecondaryContainer
        isFailed -> MaterialTheme.colorScheme.onErrorContainer
        isCancelled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSuccess) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("actions_run_card_${run.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = statusContainerColor,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusContentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusContentColor
                        )
                    }
                }
                Text(
                    text = "${run.label} #${run.runNumber}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                run.headBranch?.takeIf { it.isNotBlank() }?.let { branch ->
                    MonoBadge(text = branch)
                }
                if (run.headSha.isNotBlank()) {
                    MonoBadge(text = run.headSha.take(7))
                }
                if (run.event.isNotBlank()) {
                    MonoBadge(text = run.event)
                }
                run.updatedAt?.takeIf { it.isNotBlank() }?.let { ts ->
                    MonoBadge(text = formatActionsTime(ts))
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onToggleExpand,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("actions_run_artifacts_button_${run.id}")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.Archive else Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isExpanded) "Tutup Fail" else if (artifacts.isNotEmpty()) {
                            "Fail (${artifacts.size})"
                        } else {
                            "Lihat Fail"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                run.htmlUrl?.let { url ->
                    OutlinedButton(
                        onClick = { onOpenUrl(url) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("actions_open_run_url_${run.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GitHub", maxLines = 1)
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    if (isLoadingArtifacts) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Memuatkan senarai fail artifact...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (artifacts.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tiada artifact (APK/EXE/fail) dihasilkan oleh run ini atau ia telah tamat tempoh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        artifacts.forEach { artifact ->
                            ArtifactCard(
                                artifact = artifact,
                                activeDownload = activeDownload,
                                downloadedResult = downloadedResults[artifact.id],
                                onDownload = { onDownloadArtifact(artifact) },
                                onOpenFile = onOpenDownloadedFile,
                                onShareFile = onShareDownloadedFile,
                                onBrowseFolder = onBrowseLocalFolder
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtifactCard(
    artifact: GitHubArtifact,
    activeDownload: ArtifactDownloadProgress?,
    downloadedResult: ArtifactDownloadResult?,
    onDownload: () -> Unit,
    onOpenFile: (DownloadedArtifactFile) -> Unit,
    onShareFile: (DownloadedArtifactFile) -> Unit,
    onBrowseFolder: (String) -> Unit
) {
    val isDownloadingThis = activeDownload?.artifactId == artifact.id
    val isAnyDownloading = activeDownload != null
    val progressFraction = if (isDownloadingThis && activeDownload.totalBytes > 0L) {
        (activeDownload.downloadedBytes.toFloat() / activeDownload.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artifact_card_${artifact.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = FormatUtils.formatBytes(artifact.sizeInBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        artifact.workflowRun?.headBranch?.takeIf { it.isNotBlank() }?.let { br ->
                            Text(
                                text = "· $br",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (artifact.expired) {
                            Text(
                                text = "· Tamat tempoh",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (isDownloadingThis) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (activeDownload.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Text(
                        text = "${activeDownload.statusText} ${FormatUtils.formatBytes(activeDownload.downloadedBytes)}" +
                            if (activeDownload.totalBytes > 0L) " / ${FormatUtils.formatBytes(activeDownload.totalBytes)}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (downloadedResult != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = "Disimpan: ${downloadedResult.displayLocation}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val filesToShow = downloadedResult.extractedFiles.ifEmpty {
                            listOf(downloadedResult.zipFile)
                        }
                        filesToShow.forEach { file ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = FormatUtils.formatBytes(file.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenFile(file) },
                                    modifier = Modifier.testTag("open_downloaded_file_${file.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Buka ${file.name}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onShareFile(file) },
                                    modifier = Modifier.testTag("share_downloaded_file_${file.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Kongsi ${file.name}"
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onBrowseFolder(downloadedResult.outputDirectoryPath) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("browse_artifact_folder_${artifact.id}")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka Folder di Tab Fail")
                        }
                    }
                }
            } else {
                Button(
                    onClick = onDownload,
                    enabled = !artifact.expired && !isAnyDownloading,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("download_artifact_button_${artifact.id}")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            artifact.expired -> "Artifact Tamat Tempoh"
                            isDownloadingThis -> "Sedang Memuat Turun..."
                            else -> "Muat Turun Fail"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionsEmptyCard(
    title: String,
    subtitle: String
) {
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
                imageVector = Icons.Rounded.Archive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatActionsTime(iso: String): String =
    iso.replace("T", " ").removeSuffix("Z").take(16)
