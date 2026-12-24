package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.GitHubCommitListItem
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.MonoBadge
import com.example.ui.components.SyntaxHighlighter
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleMuted
import com.example.ui.theme.ConsoleText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteCodePreviewDialog(
    repo: GitHubRepo?,
    branch: String,
    item: GitHubContentItem,
    content: String?,
    isEditable: Boolean,
    isEditing: Boolean,
    editError: String?,
    isLoading: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onToggleEditMode: (Boolean) -> Unit,
    onOpenCommitHistory: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onSaveEdit: (newContent: String, commitMessage: String) -> Unit,
    onRequestDelete: () -> Unit
) {
    var wrapLines by remember { mutableStateOf(false) }
    var editorValue by remember(item.path) { mutableStateOf(TextFieldValue(content.orEmpty())) }
    var lastSyncedContent by remember(item.path) { mutableStateOf<String?>(null) }
    var editCommitMsg by remember(item.path) { mutableStateOf("Update ${item.name} via File Z Manager") }
    var showFindReplace by remember(item.path) { mutableStateOf(false) }
    var findQuery by remember(item.path) { mutableStateOf("") }
    var replaceText by remember(item.path) { mutableStateOf("") }
    var findReplaceNote by remember(item.path) { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var discardShouldCloseDialog by remember { mutableStateOf(false) }
    var showSaveConfirmDialog by remember { mutableStateOf(false) }
    var saveConfirmFileNameInput by remember(item.path) { mutableStateOf("") }

    val rawText = content.orEmpty()
    val editedText = editorValue.text
    val hasUnsavedChanges = isEditing && editedText != rawText
    val rawLineCount = remember(rawText) {
        if (rawText.isEmpty()) 1 else rawText.count { it == '\n' } + 1
    }

    LaunchedEffect(item.path, content) {
        if (content != null && content != lastSyncedContent) {
            editorValue = TextFieldValue(content)
            lastSyncedContent = content
            findReplaceNote = null
        }
    }

    val activeText = if (isEditing) editedText else rawText
    val languageLabel = remember(item.name) { SyntaxHighlighter.detectLanguageLabel(item.name) }
    val highlighted = remember(rawText, item.name) {
        SyntaxHighlighter.highlight(rawText, item.name)
    }
    val lineCount = remember(activeText) {
        if (activeText.isEmpty()) 1 else activeText.count { it == '\n' } + 1
    }
    val lineNumbersText = remember(lineCount) {
        (1..lineCount).joinToString("\n")
    }

    val requestDismiss: () -> Unit = {
        if (!isMutating) {
            if (hasUnsavedChanges) {
                discardShouldCloseDialog = true
                showDiscardDialog = true
            } else {
                onDismiss()
            }
        }
    }

    val requestCancelEdit: () -> Unit = {
        if (!isMutating) {
            if (hasUnsavedChanges) {
                discardShouldCloseDialog = false
                showDiscardDialog = true
            } else {
                editorValue = TextFieldValue(rawText)
                showFindReplace = false
                findReplaceNote = null
                onToggleEditMode(false)
            }
        }
    }

    Dialog(
        onDismissRequest = requestDismiss,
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
                            onClick = requestDismiss,
                            enabled = !isMutating,
                            modifier = Modifier.testTag("code_preview_back_button")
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
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.path} · ${FormatUtils.formatBytes(item.size)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (!isLoading && isEditable) {
                            IconButton(
                                onClick = {
                                    if (isEditing) {
                                        requestCancelEdit()
                                    } else {
                                        if (!hasUnsavedChanges) {
                                            editorValue = TextFieldValue(rawText)
                                        }
                                        onToggleEditMode(true)
                                    }
                                },
                                enabled = !isMutating,
                                modifier = Modifier.testTag("code_preview_edit_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = if (isEditing) "Batal edit" else "Edit fail",
                                    tint = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (!isEditing && item.htmlUrl != null) {
                            IconButton(
                                onClick = { onOpenUrl(item.htmlUrl) },
                                modifier = Modifier.testTag("code_preview_open_github_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Buka di GitHub"
                                )
                            }
                        }
                        if (repo != null && !isEditing) {
                            IconButton(
                                onClick = onOpenCommitHistory,
                                modifier = Modifier.testTag("code_preview_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = "Sejarah commit fail"
                                )
                            }
                        }
                        if (!isLoading && activeText.isNotEmpty()) {
                            IconButton(
                                onClick = { onCopyCode(activeText) },
                                modifier = Modifier.testTag("code_preview_copy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin kod"
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    if (isEditing) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            OutlinedButton(
                                onClick = requestCancelEdit,
                                enabled = !isMutating,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("code_preview_cancel_edit_button")
                            ) {
                                Text("Batal", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    saveConfirmFileNameInput = ""
                                    showSaveConfirmDialog = true
                                },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .heightIn(min = 48.dp)
                                    .testTag("code_preview_save_edit_button")
                            ) {
                                if (isMutating) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isMutating) "Menyimpan..." else "Simpan ke GitHub",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            if (repo != null) {
                                OutlinedButton(
                                    onClick = onOpenCommitHistory,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("code_preview_footer_history_button")
                                ) {
                                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Commit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (isEditable) {
                                Button(
                                    onClick = {
                                        if (!hasUnsavedChanges) {
                                            editorValue = TextFieldValue(rawText)
                                        }
                                        onToggleEditMode(true)
                                    },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .heightIn(min = 48.dp)
                                        .testTag("code_preview_footer_edit_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Edit Kod", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = onRequestDelete,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("code_preview_delete_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Padam", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Metadata + Syntax controls strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FileTypeBadge(fileName = item.name, isDirectory = false)
                    MonoBadge(
                        text = languageLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    MonoBadge(text = "$lineCount baris")
                    MonoBadge(text = "${activeText.length} aksara")
                    MonoBadge(text = branch)
                    if (hasUnsavedChanges) {
                        MonoBadge(
                            text = "Diubah",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    FilterChip(
                        selected = wrapLines,
                        onClick = { wrapLines = !wrapLines },
                        leadingIcon = {
                            Icon(Icons.Rounded.WrapText, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = { Text("Balut", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("code_preview_wrap_chip")
                    )
                }

                // Syntax-highlighted code viewer OR editor surface
                if (isEditing && !isLoading) {
                    if (!editError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("code_preview_edit_error_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = editError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // Editor toolbar: Find/Replace, +2 Spaces indent, Revert
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = showFindReplace,
                            onClick = {
                                showFindReplace = !showFindReplace
                                findReplaceNote = null
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("Cari & Ganti", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("code_editor_find_replace_toggle")
                        )
                        OutlinedButton(
                            onClick = {
                                val sel = editorValue.selection
                                val start = minOf(sel.start, sel.end).coerceIn(0, editorValue.text.length)
                                val end = maxOf(sel.start, sel.end).coerceIn(0, editorValue.text.length)
                                val nextText = editorValue.text.replaceRange(start, end, "  ")
                                editorValue = TextFieldValue(nextText, TextRange(start + 2))
                            },
                            enabled = !isMutating,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("code_editor_indent_button")
                        ) {
                            Icon(Icons.Rounded.SpaceBar, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+2 Spasi", style = MaterialTheme.typography.labelSmall)
                        }
                        if (hasUnsavedChanges) {
                            OutlinedButton(
                                onClick = {
                                    editorValue = TextFieldValue(rawText)
                                    findReplaceNote = null
                                },
                                enabled = !isMutating,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("code_editor_revert_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Set Semula", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (showFindReplace) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = findQuery,
                                        onValueChange = {
                                            findQuery = it
                                            findReplaceNote = null
                                        },
                                        label = { Text("Cari") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("code_editor_find_input")
                                    )
                                    OutlinedTextField(
                                        value = replaceText,
                                        onValueChange = { replaceText = it },
                                        label = { Text("Ganti dengan") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("code_editor_replace_input")
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = findReplaceNote ?: "Cari padanan tepat dalam kod.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (findQuery.isNotEmpty()) {
                                                val occurrences = editorValue.text.split(findQuery).size - 1
                                                if (occurrences > 0) {
                                                    val replaced = editorValue.text.replace(findQuery, replaceText)
                                                    editorValue = TextFieldValue(replaced, TextRange(replaced.length))
                                                    findReplaceNote = "$occurrences padanan diganti."
                                                } else {
                                                    findReplaceNote = "Tiada padanan ditemui."
                                                }
                                            }
                                        },
                                        enabled = findQuery.isNotEmpty() && !isMutating,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("code_editor_replace_all_button")
                                    ) {
                                        Text("Ganti Semua", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editCommitMsg,
                        onValueChange = { editCommitMsg = it },
                        label = { Text("Mesej Commit") },
                        singleLine = true,
                        enabled = !isMutating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_preview_edit_commit_input")
                    )
                    OutlinedTextField(
                        value = editorValue,
                        onValueChange = { editorValue = it },
                        enabled = !isMutating,
                        placeholder = {
                            Text(
                                text = "Fail ini kosong. Taip atau tampal kod anda di sini...",
                                color = ConsoleMuted,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = ConsoleText,
                            lineHeight = 19.sp
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ConsoleBackground,
                            unfocusedContainerColor = ConsoleBackground,
                            disabledContainerColor = ConsoleBackground,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = ConsoleBorder,
                            cursorColor = ConsoleText
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("code_preview_edit_content_input")
                    )
                } else {
                    Surface(
                        color = ConsoleBackground,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ConsoleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("syntax_highlighted_code_surface")
                    ) {
                        if (isLoading) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = ConsoleText)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Memuatkan & menyerlahkan sintaks...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ConsoleMuted
                                    )
                                }
                            }
                        } else if (rawText.isEmpty()) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(20.dp)
                                ) {
                                    Text(
                                        text = "Fail ini masih kosong (0 aksara).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ConsoleMuted
                                    )
                                    if (isEditable) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = {
                                                editorValue = TextFieldValue("")
                                                onToggleEditMode(true)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Mula Tulis Kod")
                                        }
                                    }
                                }
                            }
                        } else {
                            val vScroll = rememberScrollState()
                            val hScroll = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(vScroll)
                                    .padding(vertical = 12.dp, horizontal = 10.dp)
                            ) {
                                Text(
                                    text = lineNumbersText,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = ConsoleMuted,
                                        lineHeight = 19.sp
                                    ),
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .heightIn(min = 24.dp)
                                        .background(ConsoleBorder)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                SelectionContainer(
                                    modifier = if (wrapLines) {
                                        Modifier.weight(1f)
                                    } else {
                                        Modifier
                                            .weight(1f)
                                            .horizontalScroll(hScroll)
                                    }
                                ) {
                                    Text(
                                        text = highlighted,
                                        softWrap = wrapLines,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            lineHeight = 19.sp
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

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Buang Perubahan Kod?") },
            text = {
                Text("Anda mempunyai suntingan kod yang belum disimpan ke GitHub pada fail '${item.name}'. Teruskan membuang perubahan?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        editorValue = TextFieldValue(rawText)
                        showFindReplace = false
                        findReplaceNote = null
                        onToggleEditMode(false)
                        if (discardShouldCloseDialog) {
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("code_editor_discard_confirm_button")
                ) {
                    Text("Buang")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Terus Edit")
                }
            }
        )
    }

    if (showSaveConfirmDialog) {
        val fileNameMatches = saveConfirmFileNameInput.trim() == item.name
        val resolvedCommitMsg = editCommitMsg.trim().ifEmpty { "Update ${item.path} via File Z Manager" }
        AlertDialog(
            onDismissRequest = {
                if (!isMutating) {
                    showSaveConfirmDialog = false
                    saveConfirmFileNameInput = ""
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Setujui Perubahan Fail GitHub?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Text(
                                text = "${repo?.fullName ?: "GitHub"} ($branch)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Fail: ${item.path}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (hasUnsavedChanges) {
                                    "Perubahan: $rawLineCount baris -> $lineCount baris (${editedText.length} aksara)"
                                } else {
                                    "Tiada perubahan kandungan dikesan ($lineCount baris)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Commit: $resolvedCommitMsg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "Untuk menyetujui perubahan fail ini di GitHub, taip nama fail '${item.name}' di bawah:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = saveConfirmFileNameInput,
                        onValueChange = { saveConfirmFileNameInput = it },
                        label = { Text("Taip '${item.name}' untuk sahkan") },
                        placeholder = { Text(item.name) },
                        singleLine = true,
                        isError = saveConfirmFileNameInput.isNotEmpty() && !fileNameMatches,
                        supportingText = {
                            Text(
                                text = when {
                                    fileNameMatches -> "Nama fail sepadan. Sedia untuk commit ke GitHub."
                                    saveConfirmFileNameInput.isNotEmpty() -> "Nama fail tidak sepadan dengan '${item.name}'."
                                    else -> "Sahkan dengan menulis tepat nama fail di GitHub."
                                }
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_editor_confirm_filename_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveConfirmDialog = false
                        saveConfirmFileNameInput = ""
                        onSaveEdit(editedText, editCommitMsg)
                    },
                    enabled = fileNameMatches && !isMutating,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("code_editor_confirm_save_button")
                ) {
                    Text("Setuju & Simpan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSaveConfirmDialog = false
                        saveConfirmFileNameInput = ""
                    },
                    enabled = !isMutating,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Semak Semula")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubCommitHistoryDialog(
    repo: GitHubRepo,
    branch: String,
    filePath: String?,
    commits: List<GitHubCommitListItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopySha: (String) -> Unit
) {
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
                            modifier = Modifier.testTag("commit_history_back_button")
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
                                text = if (filePath.isNullOrBlank()) {
                                    "Sejarah Commit Repo"
                                } else {
                                    "Sejarah Commit Fail"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (filePath.isNullOrBlank()) {
                                    "${repo.fullName} ($branch)"
                                } else {
                                    "${repo.name}/$filePath ($branch)"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !isLoading,
                            modifier = Modifier.testTag("commit_history_refresh_button")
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

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountTree,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                MonoBadge(text = branch)
                                if (!filePath.isNullOrBlank()) {
                                    MonoBadge(text = filePath)
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = "${commits.size} commit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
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
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    if (!isLoading && commits.isEmpty() && errorMessage.isNullOrBlank()) {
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
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Tiada sejarah commit ditemui", style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    } else {
                        items(commits, key = { it.sha }) { item ->
                            val headline = item.commit.message.lineSequence().firstOrNull().orEmpty().ifBlank { "(Tiada mesej commit)" }
                            val body = item.commit.message.lineSequence().drop(1).joinToString("\n").trim()
                            val authorLabel = item.author?.login?.let { "@$it" }
                                ?: item.commit.author?.name
                                ?: "GitHub User"
                            val dateFormatted = formatIsoCommitDate(item.commit.author?.date)

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("commit_card_${item.sha.take(7)}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!item.author?.avatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = item.author?.avatarUrl,
                                                contentDescription = authorLabel,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                            ) {
                                                Text(
                                                    text = authorLabel.removePrefix("@").take(1).uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = authorLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (dateFormatted.isNotBlank()) {
                                                Text(
                                                    text = dateFormatted,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        MonoBadge(
                                            text = item.sha.take(7),
                                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }

                                    Text(
                                        text = headline,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (body.isNotBlank()) {
                                        Text(
                                            text = body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = { onCopySha(item.sha) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Salin SHA", style = MaterialTheme.typography.labelSmall)
                                        }
                                        item.htmlUrl?.let { url ->
                                            OutlinedButton(
                                                onClick = { onOpenUrl(url) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Buka GitHub", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatIsoCommitDate(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return iso.replace("T", " ").removeSuffix("Z").take(16)
}
