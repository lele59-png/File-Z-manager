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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.InApkLlamaState
import com.example.data.ai.LlamaCppModel
import com.example.data.ai.LlamaModelCategory
import com.example.data.ai.LlamaServerStatus
import com.example.data.ai.LocalGgufFile
import com.example.ui.components.MonoBadge
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSuccess
import com.example.ui.theme.ConsoleText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

@Composable
fun AiZeroModelsTab(
    catalog: List<LlamaCppModel>,
    selectedModelId: String,
    localFiles: List<LocalGgufFile>,
    loadedModelPath: String,
    isLoadingModel: Boolean,
    downloadingModelId: String?,
    downloadProgress: Float,
    isScanning: Boolean,
    onSelectModel: (LlamaCppModel) -> Unit,
    onDownloadModel: (LlamaCppModel) -> Unit,
    onLoadLocalGguf: (LocalGgufFile) -> Unit,
    onDeleteLocalGguf: (LocalGgufFile) -> Unit,
    onScanLocal: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<LlamaModelCategory?>(null) }

    val filteredCatalog = remember(catalog, selectedCategory) {
        if (selectedCategory == null) catalog
        else catalog.filter { it.category == selectedCategory }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Local GGUF Scanner Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fail .gguf di Peranti (${localFiles.size})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Imbas folder models/ dalam APK & Download/ (terus muat ke RAM bila perlu)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onScanLocal,
                            modifier = Modifier.testTag("ai_scan_gguf_button")
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Imbas semula GGUF")
                            }
                        }
                    }

                    if (localFiles.isEmpty()) {
                        Text(
                            text = "Tiada fail .gguf ditemui secara tempatan. Muat turun model ringan (contoh: Qwen2.5-Coder-0.5B atau SmolLM2-360M) untuk dijalankan terus di dalam APK.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        localFiles.forEach { file ->
                            val isLoaded = file.path == loadedModelPath && loadedModelPath.isNotBlank()
                            Surface(
                                color = if (isLoaded) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = if (isLoaded) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = file.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (isLoaded) {
                                                MonoBadge(
                                                    text = "DIMUAT",
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${FormatUtils.formatBytes(file.sizeBytes)} · ${file.path}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isLoaded) {
                                        OutlinedButton(
                                            onClick = { onLoadLocalGguf(file) },
                                            enabled = !isLoadingModel,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("load_gguf_${file.name}")
                                        ) {
                                            Text("Muatkan", maxLines = 1)
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteLocalGguf(file) },
                                        modifier = Modifier.testTag("delete_gguf_${file.name}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Padam fail GGUF",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Semua (${catalog.size})", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                items(LlamaModelCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        items(filteredCatalog, key = { it.id }) { model ->
            val isSelected = model.id == selectedModelId
            val localMatch = localFiles.firstOrNull {
                it.matchedModelId == model.id || it.name.equals(model.ggufFileName, ignoreCase = true)
            }
            val isLoadedInServer = localMatch != null && localMatch.path == loadedModelPath
            val isDownloadingThis = downloadingModelId == model.id

            Surface(
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("llama_model_card_${model.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = model.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = model.hfRepo,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Model aktif",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { MonoBadge(text = model.parameterSize) }
                        item { MonoBadge(text = model.quantization) }
                        item { MonoBadge(text = FormatUtils.formatBytes(model.sizeBytes)) }
                        item { MonoBadge(text = "${model.minRamGb}GB+ RAM") }
                        if (isLoadedInServer) {
                            item {
                                MonoBadge(
                                    text = "AKTIF DI APK",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        } else if (localMatch != null) {
                            item {
                                MonoBadge(
                                    text = "TERPASANG",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        } else if (model.isRecommendedForCommit) {
                            item {
                                MonoBadge(
                                    text = "COMMIT SYOR",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    Text(
                        text = model.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isDownloadingThis) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { downloadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "Memuat turun GGUF... ${(downloadProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSelectModel(model) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("select_llama_model_${model.id}")
                        ) {
                            Text(
                                text = if (isSelected) "Dipilih" else "Guna Model",
                                maxLines = 1
                            )
                        }
                        if (localMatch == null) {
                            OutlinedButton(
                                onClick = { onDownloadModel(model) },
                                enabled = downloadingModelId == null,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("download_llama_model_${model.id}")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Muat Turun", maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onLoadLocalGguf(localMatch) },
                                enabled = !isLoadingModel && !isLoadedInServer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("load_catalog_model_${model.id}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isLoadedInServer) "Dimuatkan" else "Muatkan APK", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiZeroServerTab(
    endpointInput: String,
    serverStatus: LlamaServerStatus,
    inApkState: InApkLlamaState,
    selectedModel: LlamaCppModel,
    isCheckingHealth: Boolean,
    onEndpointChange: (String) -> Unit,
    onToggleInApkServer: () -> Unit,
    onCheckHealth: () -> Unit,
    onUnloadModel: () -> Unit,
    onUpdateInApkConfig: (contextSize: Int, threads: Int) -> Unit,
    onSetIdleAutoSleep: (enabled: Boolean, timeoutSeconds: Int) -> Unit,
    onOpenModelsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Embedded In-APK Server Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (inApkState.isServerRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pelayan Tempatan llama.cpp", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Enjin natif libllama.so terbina terus dalam APK",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MonoBadge(
                            text = if (inApkState.isServerRunning) "AKTIF :${inApkState.boundPort}" else "TIDUR · JIMAT RAM",
                            containerColor = if (inApkState.isServerRunning) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            },
                            contentColor = if (inApkState.isServerRunning) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }

                    Text(
                        text = serverStatus.statusDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (serverStatus.isOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = endpointInput,
                        onValueChange = onEndpointChange,
                        label = { Text("Endpoint HTTP Dalam APK (OpenAI-compatible)") },
                        placeholder = { Text("http://127.0.0.1:8080") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("llama_endpoint_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onToggleInApkServer,
                            colors = if (inApkState.isServerRunning) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("llama_toggle_server_button")
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (inApkState.isServerRunning) "Tidurkan (Jimat RAM)" else "Hidupkan Sekarang",
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onCheckHealth,
                            enabled = !isCheckingHealth,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                                .testTag("llama_check_health_button")
                        ) {
                            if (isCheckingHealth) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Uji /health", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // RAM Optimization / Auto-Sleep Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BatterySaver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mod Jimat RAM (Auto-Tidur)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Matikan pelayan & lepaskan RAM GGUF bila terbiar; hidup automatik bila diperlukan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = inApkState.isIdleAutoSleepEnabled,
                            onCheckedChange = { enabled ->
                                onSetIdleAutoSleep(enabled, inApkState.idleTimeoutSeconds)
                            },
                            modifier = Modifier.testTag("llama_autosleep_switch")
                        )
                    }

                    if (inApkState.isIdleAutoSleepEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30 to "30 saat", 90 to "90 saat", 180 to "3 minit").forEach { (sec, label) ->
                                FilterChip(
                                    selected = inApkState.idleTimeoutSeconds == sec,
                                    onClick = { onSetIdleAutoSleep(true, sec) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("llama_sleep_${sec}s")
                                )
                            }
                        }
                    }

                    if (inApkState.autoSleepCount > 0) {
                        Text(
                            text = "RAM telah dijimatkan secara automatik ${inApkState.autoSleepCount} kali.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // Loaded Model in RAM Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Model GGUF dalam Memori APK",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (inApkState.lastTokensPerSec > 0f) {
                            MonoBadge(text = String.format("%.1f tok/s", inApkState.lastTokensPerSec))
                        }
                    }

                    when {
                        inApkState.isLoadingModel -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Memuatkan model .gguf ke memori natif llama.cpp...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        inApkState.loadedModelPath.isNotBlank() -> {
                            Text(
                                text = inApkState.loadedModelName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            )
                            Text(
                                text = inApkState.loadedModelPath,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onUnloadModel,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("llama_unload_model_button")
                            ) {
                                Icon(Icons.Rounded.Eject, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lepaskan Model dari RAM")
                            }
                        }

                        else -> {
                            val readyPath = inApkState.preferredModelPath
                            Text(
                                text = if (readyPath.isNotBlank()) {
                                    "Model siap sedia ($readyPath) dan akan dimuatkan automatik ke RAM apabila anda menggunakan Ai zer0."
                                } else {
                                    "Tiada fail .gguf dimuatkan. Model dipilih (${selectedModel.displayName}) boleh dimuat turun atau dipilih di tab Model."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenModelsTab,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("llama_goto_models_button")
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pilih / Muat Turun Model GGUF")
                            }
                        }
                    }

                    inApkState.lastError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Thread, Context & Native Engine Info Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Konfigurasi CPU & Konteks", style = MaterialTheme.typography.titleSmall)

                    Text("Thread CPU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 4, 6).forEach { t ->
                            FilterChip(
                                selected = inApkState.threads == t,
                                onClick = { onUpdateInApkConfig(inApkState.contextSize, t) },
                                label = { Text("$t Thread", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Text("Saiz Konteks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1024, 2048, 4096).forEach { ctx ->
                            FilterChip(
                                selected = inApkState.contextSize == ctx,
                                onClick = { onUpdateInApkConfig(ctx, inApkState.threads) },
                                label = { Text("$ctx ctx", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Surface(
                        color = ConsoleBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ConsoleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Info Enjin Natif libllama.so",
                                style = MaterialTheme.typography.labelSmall.copy(color = ConsoleSuccess)
                            )
                            Text(
                                text = inApkState.nativeSystemInfo.ifBlank { "Menunggu maklumat sistem llama.cpp..." },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ConsoleText,
                                    lineHeight = 16.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
