package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.simulator.DiagnosticSeverity
import com.example.data.termux.TermuxFileItem
import com.example.data.termux.TermuxLineStyle
import com.example.data.termux.TermuxUiState
import com.example.data.termux.TermuxWorkspaceMode
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.launch

private val TermuxBlack = Color(0xFF000000)
private val TermuxHeaderBg = Color(0xFF0A0A0A)
private val TermuxPanelBg = Color(0xFF0F1112)
private val TermuxBorder = Color(0xFF23272A)
private val TermuxGreen = Color(0xFF22C55E)
private val TermuxCyan = Color(0xFF38BDF8)
private val TermuxRed = Color(0xFFFF5555)
private val TermuxWhite = Color(0xFFFFFFFF)
private val TermuxMuted = Color(0xFF9CA3AF)

@Composable
fun TermuxScreen(
    termuxState: TermuxUiState,
    onCommandInputChange: (String) -> Unit,
    onExecuteCommand: (String) -> Unit,
    onExtraKey: (TermuxExtraKey) -> Unit,
    onModeChange: (TermuxWorkspaceMode) -> Unit,
    onClearTerminal: () -> Unit,
    onSelectWorkspaceFile: (TermuxFileItem) -> Unit,
    onCreateWorkspaceFile: (String) -> Unit,
    onEditorCodeChange: (String) -> Unit,
    onSaveAndRunEditorCode: () -> Unit,
    onPushActiveFile: () -> Unit,
    onWebConsoleLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileNameInput by remember { mutableStateOf("script.py") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TermuxBlack)
    ) {
        // Authentic Termux Top Session & Mode Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(TermuxHeaderBg)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF17251B))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "[${termuxState.sessionIndex}] ${termuxState.activeDistro} (proot)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = TermuxGreen
                    )
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(TermuxWorkspaceMode.entries) { m ->
                    val selected = termuxState.mode == m
                    FilterChip(
                        selected = selected,
                        onClick = { onModeChange(m) },
                        leadingIcon = {
                            Icon(
                                imageVector = when (m) {
                                    TermuxWorkspaceMode.SPLIT -> Icons.Rounded.ViewAgenda
                                    TermuxWorkspaceMode.TERMINAL -> Icons.Rounded.Terminal
                                    TermuxWorkspaceMode.CODE_OUTPUT -> Icons.Rounded.Code
                                },
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = m.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = TermuxPanelBg,
                            labelColor = TermuxMuted,
                            iconColor = TermuxMuted,
                            selectedContainerColor = Color(0xFF163824),
                            selectedLabelColor = TermuxGreen,
                            selectedLeadingIconColor = TermuxGreen
                        ),
                        modifier = Modifier.testTag("termux_mode_${m.name.lowercase()}")
                    )
                }
            }

            IconButton(
                onClick = onClearTerminal,
                modifier = Modifier.testTag("termux_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "Kosongkan terminal",
                    tint = TermuxMuted
                )
            }
        }

        // Main Workspace Area (Responsive Split or Single Pane)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 700.dp
            when (termuxState.mode) {
                TermuxWorkspaceMode.TERMINAL -> {
                    TerminalPane(
                        termuxState = termuxState,
                        onCommandInputChange = onCommandInputChange,
                        onExecuteCommand = onExecuteCommand,
                        onExtraKey = onExtraKey,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                TermuxWorkspaceMode.CODE_OUTPUT -> {
                    CodeAndLiveResultPane(
                        termuxState = termuxState,
                        onSelectWorkspaceFile = onSelectWorkspaceFile,
                        onOpenNewFileDialog = { showNewFileDialog = true },
                        onEditorCodeChange = onEditorCodeChange,
                        onSaveAndRun = onSaveAndRunEditorCode,
                        onPushActiveFile = onPushActiveFile,
                        onWebConsoleLog = onWebConsoleLog,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                TermuxWorkspaceMode.SPLIT -> {
                    if (isWide) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            TerminalPane(
                                termuxState = termuxState,
                                onCommandInputChange = onCommandInputChange,
                                onExecuteCommand = onExecuteCommand,
                                onExtraKey = onExtraKey,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(TermuxBorder)
                            )
                            CodeAndLiveResultPane(
                                termuxState = termuxState,
                                onSelectWorkspaceFile = onSelectWorkspaceFile,
                                onOpenNewFileDialog = { showNewFileDialog = true },
                                onEditorCodeChange = onEditorCodeChange,
                                onSaveAndRun = onSaveAndRunEditorCode,
                                onPushActiveFile = onPushActiveFile,
                                onWebConsoleLog = onWebConsoleLog,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            TerminalPane(
                                termuxState = termuxState,
                                onCommandInputChange = onCommandInputChange,
                                onExecuteCommand = onExecuteCommand,
                                onExtraKey = onExtraKey,
                                modifier = Modifier
                                    .weight(0.47f)
                                    .fillMaxWidth()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(TermuxBorder)
                            )
                            CodeAndLiveResultPane(
                                termuxState = termuxState,
                                onSelectWorkspaceFile = onSelectWorkspaceFile,
                                onOpenNewFileDialog = { showNewFileDialog = true },
                                onEditorCodeChange = onEditorCodeChange,
                                onSaveAndRun = onSaveAndRunEditorCode,
                                onPushActiveFile = onPushActiveFile,
                                onWebConsoleLog = onWebConsoleLog,
                                modifier = Modifier
                                    .weight(0.53f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Fail Kod Baharu (Termux)") },
            text = {
                OutlinedTextField(
                    value = newFileNameInput,
                    onValueChange = { newFileNameInput = it },
                    label = { Text("Nama fail (.py, .html, .js, .kt, .rs, .java)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newFileNameInput.trim()
                        if (trimmed.isNotBlank()) {
                            onCreateWorkspaceFile(trimmed)
                            showNewFileDialog = false
                        }
                    }
                ) {
                    Text("Cipta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun TerminalPane(
    termuxState: TermuxUiState,
    onCommandInputChange: (String) -> Unit,
    onExecuteCommand: (String) -> Unit,
    onExtraKey: (TermuxExtraKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val infiniteTransition = rememberInfiniteTransition(label = "termux_cursor")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_blink"
    )

    LaunchedEffect(termuxState.lines.size) {
        if (termuxState.lines.isNotEmpty()) {
            listState.animateScrollToItem(termuxState.lines.lastIndex)
        }
    }

    Column(
        modifier = modifier.background(TermuxBlack)
    ) {
        // Pure #000000 Terminal Output Buffer
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("termux_terminal_buffer")
        ) {
            items(termuxState.lines, key = { it.id }) { line ->
                val textColor = when (line.style) {
                    TermuxLineStyle.BANNER -> TermuxWhite
                    TermuxLineStyle.PROMPT -> TermuxGreen
                    TermuxLineStyle.STDOUT -> TermuxWhite
                    TermuxLineStyle.STDERR -> TermuxRed
                    TermuxLineStyle.SYSTEM -> Color(0xFF86EFAC)
                    TermuxLineStyle.CYAN -> TermuxCyan
                }
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (line.style == TermuxLineStyle.BANNER || line.style == TermuxLineStyle.PROMPT) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Normal
                        },
                        color = textColor
                    )
                )
            }

            // Active prompt cursor line
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "${termuxState.promptPathLabel} \$ ",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TermuxGreen
                        )
                    )
                    Text(
                        text = termuxState.commandInput,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = TermuxWhite
                        )
                    )
                    Box(
                        modifier = Modifier
                            .width(7.dp)
                            .height(14.dp)
                            .alpha(cursorAlpha)
                            .background(TermuxGreen)
                    )
                }
            }
        }

        // Quick command snippets strip
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(TermuxHeaderBg)
        ) {
            val quickCmds = listOf(
                "proot-distro list",
                "proot-distro install archlinux",
                "arch",
                "debian",
                "ubuntu",
                "ls -la",
                "python3 ${termuxState.activeFileName}",
                "pkg list-installed",
                "llama-server",
                "help"
            )
            items(quickCmds) { cmd ->
                Surface(
                    color = Color(0xFF15181A),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, TermuxBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onExecuteCommand(cmd) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = cmd,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = TermuxCyan
                            )
                        )
                    }
                }
            }
        }

        // Command Input Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(TermuxHeaderBg)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "$ ",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    color = TermuxGreen
                )
            )
            BasicTextField(
                value = termuxState.commandInput,
                onValueChange = onCommandInputChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 13.sp,
                    color = TermuxWhite
                ),
                cursorBrush = SolidColor(TermuxGreen),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    onExecuteCommand(termuxState.commandInput)
                }),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (termuxState.commandInput.isEmpty()) {
                            Text(
                                text = "Taip arahan bash (cth. ls, python3 main.py)...",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    color = TermuxMuted
                                )
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
                    .testTag("termux_command_input")
            )
            IconButton(
                onClick = { onExecuteCommand(termuxState.commandInput) },
                modifier = Modifier.testTag("termux_run_command_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
                    contentDescription = "Jalankan arahan",
                    tint = TermuxGreen
                )
            }
        }

        // Authentic Termux Two-Row Extra Keys Bar
        TermuxExtraKeysBar(
            ctrlActive = termuxState.ctrlActive,
            altActive = termuxState.altActive,
            onKeyPress = { key ->
                when (key) {
                    TermuxExtraKey.PGUP -> scope.launch {
                        val target = (listState.firstVisibleItemIndex - 6).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    }
                    TermuxExtraKey.PGDN -> scope.launch {
                        if (termuxState.lines.isNotEmpty()) {
                            val target = (listState.firstVisibleItemIndex + 6).coerceAtMost(termuxState.lines.lastIndex)
                            listState.animateScrollToItem(target)
                        }
                    }
                    else -> onExtraKey(key)
                }
            }
        )
    }
}

@Composable
private fun CodeAndLiveResultPane(
    termuxState: TermuxUiState,
    onSelectWorkspaceFile: (TermuxFileItem) -> Unit,
    onOpenNewFileDialog: () -> Unit,
    onEditorCodeChange: (String) -> Unit,
    onSaveAndRun: () -> Unit,
    onPushActiveFile: () -> Unit,
    onWebConsoleLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = Editor Kod, 1 = Hasil Langsung (Konsol / WebView)
    var paneTab by remember { mutableIntStateOf(0) }
    val runResult = termuxState.liveRunResult

    Column(
        modifier = modifier
            .background(TermuxPanelBg)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Workspace File Chips + Add File
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(termuxState.workspaceFiles.filterNot { it.isDirectory }, key = { it.path }) { f ->
                val selected = f.name == termuxState.activeFileName
                FilterChip(
                    selected = selected,
                    onClick = { onSelectWorkspaceFile(f) },
                    label = {
                        Text(
                            text = f.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = TermuxBlack,
                        labelColor = TermuxMuted,
                        selectedContainerColor = Color(0xFF163824),
                        selectedLabelColor = TermuxGreen
                    )
                )
            }
            item {
                OutlinedButton(
                    onClick = onOpenNewFileDialog,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("termux_new_file_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fail", color = TermuxWhite)
                }
            }
        }

        // Toggle: Kod vs Hasil + Action Run
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = paneTab == 0,
                onClick = { paneTab = 0 },
                label = { Text("Editor (${termuxState.activeFileName})", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("termux_tab_editor")
            )
            FilterChip(
                selected = paneTab == 1,
                onClick = { paneTab = 1 },
                label = {
                    val tag = if (runResult?.bundledHtml != null) "Hasil Web" else "Hasil (${runResult?.stdout?.size ?: 0})"
                    Text(tag, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("termux_tab_output")
            )
            Button(
                onClick = {
                    onSaveAndRun()
                    paneTab = 1
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TermuxGreen,
                    contentColor = TermuxBlack
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("termux_run_code_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Run", fontWeight = FontWeight.Bold)
            }
        }

        if (paneTab == 0) {
            OutlinedTextField(
                value = termuxState.editorCode,
                onValueChange = onEditorCodeChange,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    color = TermuxWhite,
                    lineHeight = 18.sp
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = TermuxBlack,
                    unfocusedContainerColor = TermuxBlack,
                    focusedBorderColor = TermuxGreen,
                    unfocusedBorderColor = TermuxBorder,
                    cursorColor = TermuxGreen
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("termux_code_editor")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSaveAndRun,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, tint = TermuxGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan & Run", color = TermuxWhite)
                }
                OutlinedButton(
                    onClick = onPushActiveFile,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("termux_push_file_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = TermuxCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stage Push", color = TermuxWhite)
                }
            }
        } else {
            // Live Output / WebView Sandbox Result
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TermuxBlack)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (runResult == null) {
                    Text(
                        text = "Tekan 'Run' untuk melihat hasil pelaksanaan kod ${termuxState.activeFileName}.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = TermuxMuted
                        )
                    )
                } else {
                    if (runResult.bundledHtml != null) {
                        TermuxWebSandboxPreview(
                            html = runResult.bundledHtml,
                            onConsoleLog = onWebConsoleLog,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(runResult.stdout) { line ->
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = when {
                                            line.isError -> TermuxRed
                                            line.isSystem -> TermuxGreen
                                            else -> TermuxWhite
                                        }
                                    )
                                )
                            }
                            if (runResult.diagnostics.isNotEmpty()) {
                                item {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "── Diagnostik ──",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            color = TermuxMuted
                                        )
                                    )
                                }
                                items(runResult.diagnostics) { diag ->
                                    Text(
                                        text = (if (diag.line != null) "Baris ${diag.line}: " else "") + diag.message,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            color = if (diag.severity == DiagnosticSeverity.ERROR) TermuxRed else TermuxCyan
                                        )
                                    )
                                }
                            }
                        }
                    }
                    if (termuxState.liveWebConsoleLogs.isNotEmpty()) {
                        Text(
                            text = "Konsol JS: ${termuxState.liveWebConsoleLogs.last()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = TermuxCyan
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
