package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiMessageRole
import com.example.data.ai.AiZeroMessage
import com.example.data.ai.CommitStyle
import com.example.data.ai.LlamaCppModel
import com.example.data.ai.LocalGgufFile
import com.example.ui.FileZUiState
import com.example.ui.components.MonoBadge
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun AiZeroScreen(
    uiState: FileZUiState,
    catalogModels: List<LlamaCppModel>,
    selectedModel: LlamaCppModel,
    onSelectModel: (LlamaCppModel) -> Unit,
    onDownloadModel: (LlamaCppModel) -> Unit,
    onLoadLocalGguf: (LocalGgufFile) -> Unit,
    onDeleteLocalGguf: (LocalGgufFile) -> Unit,
    onScanLocalGguf: () -> Unit,
    onEndpointChange: (String) -> Unit,
    onToggleInApkServer: () -> Unit,
    onCheckServerHealth: () -> Unit,
    onUnloadModel: () -> Unit,
    onUpdateInApkConfig: (contextSize: Int, threads: Int) -> Unit,
    onSetIdleAutoSleep: (enabled: Boolean, timeoutSeconds: Int) -> Unit,
    onCommitStyleChange: (CommitStyle) -> Unit,
    onCommitContextNoteChange: (String) -> Unit,
    onGenerateConciseCommit: () -> Unit,
    onApplyCommitToPush: (String) -> Unit,
    onSendCopilotPrompt: (String) -> Unit,
    onClearChat: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = Copilot & Commit, 1 = Model llama.cpp, 2 = Pelayan
    var subTab by remember { mutableIntStateOf(0) }
    var promptInput by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Active llama.cpp Badge
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SmartToy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ai zer0 · llama.cpp",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Pelayan llama.cpp terbina dalam APK · Jimat RAM automatik",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val inApk = uiState.inApkLlamaState
                    val isModelActive = inApk.isServerRunning && inApk.loadedModelPath.isNotBlank()
                    val isServerAwake = inApk.isServerRunning || uiState.llamaServerStatus.isOnline
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isModelActive || uiState.llamaServerStatus.isModelLoaded -> MaterialTheme.colorScheme.secondary
                                    isServerAwake -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.tertiary
                                }
                            )
                    )
                    MonoBadge(
                        text = when {
                            isModelActive || uiState.llamaServerStatus.isModelLoaded -> "APK AKTIF"
                            isServerAwake -> "SEDIA GGUF"
                            else -> "JIMAT RAM"
                        }
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AiSubTabChip(
                    label = "Copilot",
                    icon = Icons.Rounded.AutoAwesome,
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("aizero_tab_copilot")
                )
                AiSubTabChip(
                    label = "Model (${catalogModels.size})",
                    icon = Icons.Rounded.Memory,
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("aizero_tab_models")
                )
                AiSubTabChip(
                    label = "Pelayan",
                    icon = Icons.Rounded.SettingsEthernet,
                    selected = subTab == 2,
                    onClick = { subTab = 2 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("aizero_tab_server")
                )
            }
        }

        when (subTab) {
            1 -> AiZeroModelsTab(
                catalog = catalogModels,
                selectedModelId = selectedModel.id,
                localFiles = uiState.localGgufFiles,
                loadedModelPath = uiState.inApkLlamaState.loadedModelPath,
                isLoadingModel = uiState.inApkLlamaState.isLoadingModel,
                downloadingModelId = uiState.downloadingGgufModelId,
                downloadProgress = uiState.downloadingGgufProgress,
                isScanning = uiState.isScanningGguf,
                onSelectModel = onSelectModel,
                onDownloadModel = onDownloadModel,
                onLoadLocalGguf = onLoadLocalGguf,
                onDeleteLocalGguf = onDeleteLocalGguf,
                onScanLocal = onScanLocalGguf,
                modifier = Modifier.weight(1f)
            )

            2 -> AiZeroServerTab(
                endpointInput = uiState.llamaEndpointInput,
                serverStatus = uiState.llamaServerStatus,
                inApkState = uiState.inApkLlamaState,
                selectedModel = selectedModel,
                isCheckingHealth = uiState.isCheckingLlamaHealth,
                onEndpointChange = onEndpointChange,
                onToggleInApkServer = onToggleInApkServer,
                onCheckHealth = onCheckServerHealth,
                onUnloadModel = onUnloadModel,
                onUpdateInApkConfig = onUpdateInApkConfig,
                onSetIdleAutoSleep = onSetIdleAutoSleep,
                onOpenModelsTab = { subTab = 1 },
                modifier = Modifier.weight(1f)
            )

            else -> {
                Column(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // Active Model + Concise Commit Generator Card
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
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Penjana Mesej Commit Ringkas",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "Model aktif: ${selectedModel.displayName} (${selectedModel.quantization})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        MonoBadge(
                                            text = "${uiState.stagedFiles.size} staged"
                                        )
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(CommitStyle.entries) { style ->
                                            FilterChip(
                                                selected = uiState.aiCommitStyle == style,
                                                onClick = { onCommitStyleChange(style) },
                                                label = {
                                                    Text(
                                                        text = style.label,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                },
                                                modifier = Modifier.testTag("commit_style_${style.name.lowercase()}")
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = uiState.aiCommitContextNote,
                                        onValueChange = onCommitContextNoteChange,
                                        label = { Text("Nota perubahan (pilihan)") },
                                        placeholder = { Text("cth. tambah skrin termux & ikon koding") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("aizero_commit_note_input")
                                    )

                                    Button(
                                        onClick = onGenerateConciseCommit,
                                        enabled = !uiState.isGeneratingCommit,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("aizero_generate_commit_button")
                                    ) {
                                        if (uiState.isGeneratingCommit) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Menjana mesej commit...")
                                        } else {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Jana Mesej Commit Ringkas")
                                        }
                                    }

                                    if (uiState.lastGeneratedCommit.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("aizero_generated_commit_box")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = uiState.lastGeneratedCommit,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                )
                                                if (uiState.lastGeneratedCommitSource.isNotBlank()) {
                                                    Text(
                                                        text = uiState.lastGeneratedCommitSource,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = { onApplyCommitToPush(uiState.lastGeneratedCommit) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("aizero_apply_commit_button")
                                                    ) {
                                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Guna di Push")
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onCopyText(uiState.lastGeneratedCommit) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Salin")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Quick Copilot Prompts Row
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Copilot Chat (llama.cpp)",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onClearChat,
                                    modifier = Modifier.testTag("aizero_clear_chat_button")
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Kosongkan sembang")
                                }
                            }
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickPrompts = listOf(
                                    "Semak kod Termux saya sekarang",
                                    "Cadangkan mesej commit ringkas untuk fail staged",
                                    "Tulis fungsi Python baca fail JSON",
                                    "Terangkan cara jimat RAM dengan model GGUF"
                                )
                                items(quickPrompts) { qp ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onSendCopilotPrompt(qp) },
                                        label = {
                                            Text(qp, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        }
                                    )
                                }
                            }
                        }

                        items(uiState.aiZeroMessages, key = { it.id }) { msg ->
                            CopilotChatBubble(
                                message = msg,
                                onCopy = onCopyText,
                                onApplyCommit = onApplyCommitToPush
                            )
                        }
                    }

                    // Bottom Chat Input Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 3.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            OutlinedTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it },
                                placeholder = { Text("Tanya Ai zer0 (${selectedModel.parameterSize})...") },
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("aizero_chat_input")
                            )
                            Button(
                                onClick = {
                                    val text = promptInput.trim()
                                    if (text.isNotBlank()) {
                                        promptInput = ""
                                        onSendCopilotPrompt(text)
                                    }
                                },
                                enabled = promptInput.isNotBlank() && !uiState.isAiThinking,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("aizero_send_button")
                            ) {
                                if (uiState.isAiThinking) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Hantar soalan")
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
private fun CopilotChatBubble(
    message: AiZeroMessage,
    onCopy: (String) -> Unit,
    onApplyCommit: (String) -> Unit
) {
    val isUser = message.role == AiMessageRole.USER
    val container = when (message.role) {
        AiMessageRole.USER -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        AiMessageRole.SYSTEM -> MaterialTheme.colorScheme.surfaceContainerHigh
        AiMessageRole.ASSISTANT -> MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(
        color = container,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isUser) "Anda" else "Ai zer0 · ${message.modelTag}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.weight(1f)
                )
                message.latencyMs?.let { ms ->
                    MonoBadge(text = "${ms}ms")
                }
                IconButton(onClick = { onCopy(message.content) }) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Salin mesej",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = if (!isUser && message.content.contains("```")) JetBrainsMonoFamily else MaterialTheme.typography.bodySmall.fontFamily,
                    lineHeight = 18.sp
                )
            )
            message.suggestedCommit?.let { commitLine ->
                OutlinedButton(
                    onClick = { onApplyCommit(commitLine) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guna Commit: $commitLine", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun AiSubTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
