package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.simulator.DiagnosticSeverity
import com.example.data.simulator.FolderSimulationSummary
import com.example.data.simulator.SimLanguage
import com.example.data.simulator.SimRunResult
import com.example.data.simulator.SimulatedProjectFile
import com.example.ui.FileZUiState
import com.example.ui.components.MonoBadge
import com.example.ui.components.VisualSimulationPanel
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleError
import com.example.ui.theme.ConsoleInfo
import com.example.ui.theme.ConsoleMuted
import com.example.ui.theme.ConsoleSuccess
import com.example.ui.theme.ConsoleText
import com.example.ui.theme.ConsoleWarn
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun SimulatorScreen(
    uiState: FileZUiState,
    onSetFolderMode: (Boolean) -> Unit,
    onSelectLanguageSample: (SimLanguage) -> Unit,
    onCodeChange: (String) -> Unit,
    onRunSimulation: () -> Unit,
    onScanCurrentFolder: () -> Unit,
    onPickProjectFile: (SimulatedProjectFile) -> Unit,
    onLiveConsoleLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = Visual, 1 = Konsol, 2 = Sintaks, 3 = Web HTML/JS
    var outputTab by remember { mutableIntStateOf(0) }
    val simResult = uiState.simRunResult
    val hasWebPreview = simResult?.bundledHtml != null

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Header + Mod Simulasi Pill
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Simulator Kod",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "C#, Python, Rust, Kotlin, HTML, JS & Java",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MonoBadge(
                    text = "MOD SIMULASI",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        // Mode Toggle: Fail / Kod vs Folder Projek
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SimModeButton(
                    label = "Fail / Kod",
                    icon = Icons.Rounded.Code,
                    selected = !uiState.simFolderMode,
                    onClick = { onSetFolderMode(false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sim_mode_code_button")
                )
                SimModeButton(
                    label = "Folder Projek",
                    icon = Icons.Rounded.FolderOpen,
                    selected = uiState.simFolderMode,
                    onClick = {
                        onSetFolderMode(true)
                        if (uiState.simFolderSummary == null && !uiState.simIsScanningFolder) {
                            onScanCurrentFolder()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sim_mode_folder_button")
                )
            }
        }

        if (!uiState.simFolderMode) {
            // 7 Language Selector / Sample Bar
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(SimLanguage.entries) { lang ->
                        val selected = uiState.simLanguage == lang
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onSelectLanguageSample(lang)
                                outputTab = 0
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(Color(lang.colorHex))
                                )
                            },
                            label = {
                                Text(
                                    text = lang.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            modifier = Modifier.testTag("sim_lang_${lang.name.lowercase()}")
                        )
                    }
                }
            }

            // Code Editor Card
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
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(uiState.simLanguage.colorHex))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.simSourceName,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            MonoBadge(text = uiState.simLanguage.shortBadge)
                        }

                        OutlinedTextField(
                            value = uiState.simCode,
                            onValueChange = onCodeChange,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = ConsoleText,
                                lineHeight = 19.sp
                            ),
                            minLines = 7,
                            maxLines = 14,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ConsoleBackground,
                                unfocusedContainerColor = ConsoleBackground,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ConsoleBorder,
                                cursorColor = ConsoleSuccess
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sim_code_editor")
                        )

                        Button(
                            onClick = {
                                onRunSimulation()
                                outputTab = 0
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("sim_run_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Jalankan Simulasi ${uiState.simLanguage.displayName}")
                        }
                    }
                }
            }

            // Simulation Results Panel
            if (simResult != null) {
                item {
                    SimulationOutputCard(
                        result = simResult,
                        selectedTab = outputTab.let { if (it == 3 && !hasWebPreview) 0 else it },
                        liveConsoleLogs = uiState.simLiveConsoleLogs,
                        onSelectTab = { outputTab = it },
                        onLiveConsoleLog = onLiveConsoleLog
                    )
                }
            }
        } else {
            // FOLDER PROJECT SIMULATOR MODE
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
                        Text(
                            text = "Analisis & Simulasi Folder Projek",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Imbas folder aktif dari tab Fail untuk mengesan semua fail C#, Python, Rust, Kotlin, HTML, JS, dan Java beserta semakan sintaks & titik masuk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onScanCurrentFolder,
                            enabled = !uiState.simIsScanningFolder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sim_scan_folder_button")
                        ) {
                            if (uiState.simIsScanningFolder) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mengimbas folder...")
                            } else {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Imbas Folder Semasa")
                            }
                        }
                    }
                }
            }

            uiState.simFolderSummary?.let { summary ->
                item {
                    FolderSummaryCard(summary = summary)
                }
                if (summary.supportedFiles.isNotEmpty()) {
                    item {
                        Text(
                            text = "Fail Kod Ditemui (${summary.supportedFiles.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(summary.supportedFiles, key = { it.pathOrUri }) { pFile ->
                        Surface(
                            onClick = {
                                onPickProjectFile(pFile)
                                outputTab = 0
                            },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sim_project_file_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(pFile.language.colorHex).copy(alpha = 0.18f))
                                ) {
                                    Text(
                                        text = pFile.language.shortBadge,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = Color(pFile.language.colorHex)
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pFile.relativePath,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${pFile.lineCount} baris")
                                            if (pFile.hasEntryPoint) append(" · Titik masuk")
                                            if (pFile.errorCount > 0) append(" · ${pFile.errorCount} ralat")
                                            else if (pFile.warnCount > 0) append(" · ${pFile.warnCount} amaran")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            pFile.errorCount > 0 -> MaterialTheme.colorScheme.error
                                            pFile.hasEntryPoint -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Simulasi fail",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tiada fail C#, Python, Rust, Kotlin, HTML, JS atau Java ditemui dalam '${summary.folderName}'. Cuba buka folder projek lain di tab Fail.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderSummaryCard(summary: FolderSimulationSummary) {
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
                    text = summary.folderName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                MonoBadge(text = "${summary.totalLinesOfCode} LOC")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoBadge(text = "${summary.supportedFiles.size}/${summary.totalFilesScanned} fail kod")
                MonoBadge(
                    text = "${summary.totalErrors} ralat",
                    containerColor = if (summary.totalErrors > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (summary.totalErrors > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
                MonoBadge(text = "${summary.totalWarnings} amaran")
            }

            if (summary.languageStats.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.languageStats.forEach { stat ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stat.language.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${stat.fileCount} fail · ${stat.totalLines} baris (${(stat.fraction * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { stat.fraction.coerceIn(0.02f, 1f) },
                                color = Color(stat.language.colorHex),
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulationOutputCard(
    result: SimRunResult,
    selectedTab: Int,
    liveConsoleLogs: List<String>,
    onSelectTab: (Int) -> Unit,
    onLiveConsoleLog: (String) -> Unit
) {
    val hasWeb = result.bundledHtml != null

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
            // Output View Selector Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { onSelectTab(0) },
                        leadingIcon = { Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Visual", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("sim_output_tab_visual")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { onSelectTab(1) },
                        leadingIcon = { Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Konsol", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("sim_output_tab_console")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { onSelectTab(2) },
                        leadingIcon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Sintaks (${result.diagnostics.size})", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("sim_output_tab_syntax")
                    )
                }
                if (hasWeb) {
                    item {
                        FilterChip(
                            selected = selectedTab == 3,
                            onClick = { onSelectTab(3) },
                            leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Web HTML/JS", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("sim_output_tab_web")
                        )
                    }
                }
            }

            // Metadata pills
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonoBadge(text = "${result.linesOfCode} baris")
                MonoBadge(text = "${result.durationMs}ms")
                result.detectedEntryPoint?.let {
                    MonoBadge(text = it)
                }
            }

            when (selectedTab) {
                0 -> {
                    VisualSimulationPanel(result = result)
                }

                1 -> {
                    Surface(
                        color = ConsoleBackground,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ConsoleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            result.stdout.forEach { line ->
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = when {
                                            line.isError -> ConsoleError
                                            line.isSystem -> ConsoleSuccess
                                            else -> ConsoleText
                                        },
                                        lineHeight = 16.sp
                                    )
                                )
                            }
                            if (liveConsoleLogs.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "── WebView Console ──",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = ConsoleMuted
                                    )
                                )
                                liveConsoleLogs.forEach { log ->
                                    Text(
                                        text = log,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            color = ConsoleInfo
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (result.detectedSymbols.isNotEmpty()) {
                        Text(
                            text = "Simbol dikesan: ${result.detectedSymbols.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (result.detectedImports.isNotEmpty()) {
                        Text(
                            text = "Import / Dependensi: ${result.detectedImports.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                2 -> {
                    if (result.diagnostics.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tiada ralat atau amaran sintaks asas dikesan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            result.diagnostics.forEach { diag ->
                                val (icon, tint) = when (diag.severity) {
                                    DiagnosticSeverity.ERROR -> Icons.Rounded.ErrorOutline to ConsoleError
                                    DiagnosticSeverity.WARN -> Icons.Rounded.WarningAmber to ConsoleWarn
                                    DiagnosticSeverity.INFO -> Icons.Rounded.Info to ConsoleInfo
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = (if (diag.line != null) "Baris ${diag.line}: " else "") + diag.message,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    result.bundledHtml?.let { html ->
                        SandboxedWebPreview(
                            html = html,
                            onConsoleLog = onLiveConsoleLog,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedWebPreview(
    html: String,
    onConsoleLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    blockNetworkLoads = true
                    domStorageEnabled = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    loadWithOverviewMode = true
                    useWideViewPort = true
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = true
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        consoleMessage?.message()?.let { msg ->
                            onConsoleLog("[JS] $msg")
                        }
                        return true
                    }
                }
                loadDataWithBaseURL("about:blank", html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL("about:blank", html, "text/html", "UTF-8", null)
        },
        modifier = modifier
    )
}

@Composable
private fun SimModeButton(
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
