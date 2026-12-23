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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.GitHubRepo
import com.example.ui.FileZUiState
import com.example.ui.components.DirectRepoCreatorCard
import com.example.ui.components.FileZBrandMark
import com.example.ui.components.MonoBadge
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun AccountScreen(
    uiState: FileZUiState,
    onTokenInputChange: (String) -> Unit,
    onVerifyToken: () -> Unit,
    onDisconnectToken: () -> Unit,
    onUpdateDefaultBranch: (String) -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleExcludeGit: (Boolean) -> Unit,
    onToggleExcludeBuild: (Boolean) -> Unit,
    onToggleExcludeNodeModules: (Boolean) -> Unit,
    onToggleIncludeHidden: (Boolean) -> Unit,
    onDirectRepoNameChange: (String) -> Unit,
    onDirectRepoDescChange: (String) -> Unit,
    onDirectRepoPrivateChange: (Boolean) -> Unit,
    onDirectRepoAutoInitChange: (Boolean) -> Unit,
    onDirectRepoGitignoreChange: (String?) -> Unit,
    onCreateRepoDirectly: () -> Unit,
    onOpenCreatedRepo: (GitHubRepo) -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var showTokenText by remember { mutableStateOf(false) }
    // 0 = Token GitHub, 1 = Cipta Repo, 2 = Tetapan
    var subTab by remember { mutableIntStateOf(0) }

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
                modifier = Modifier.fillMaxWidth()
            ) {
                FileZBrandMark(size = 40.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pengurusan GitHub & Tetapan",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Token ghp_, penciptaan repo awam/peribadi & tetapan APK",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    AccountModuleTabChip(
                        label = "Token GitHub",
                        icon = Icons.Rounded.Key,
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        modifier = Modifier.testTag("account_tab_token")
                    )
                }
                item {
                    AccountModuleTabChip(
                        label = "Cipta Repo",
                        icon = Icons.Rounded.AddCircleOutline,
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        modifier = Modifier.testTag("account_tab_create_repo")
                    )
                }
                item {
                    AccountModuleTabChip(
                        label = "Tetapan",
                        icon = Icons.Rounded.Tune,
                        selected = subTab == 2,
                        onClick = { subTab = 2 },
                        modifier = Modifier.testTag("account_tab_settings")
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            when (subTab) {
                0 -> {
                    // Connected Profile & Scope Audit Card
                    uiState.account?.let { account ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("connected_account_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (!account.user.avatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = account.user.avatarUrl,
                                                contentDescription = account.user.login,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            ) {
                                                Text(
                                                    text = account.user.login.take(1).uppercase(),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = account.user.name?.takeIf { it.isNotBlank() } ?: account.user.login,
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            val privateCount = account.user.totalPrivateRepos ?: 0
                                            Text(
                                                text = "@${account.user.login} · ${account.user.publicRepos} awam · $privateCount peribadi",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        MonoBadge(
                                            text = account.tokenPrefixType,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                        MonoBadge(
                                            text = if (account.hasRepoScope) "repo OK" else "tiada skop repo",
                                            containerColor = if (account.hasRepoScope) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.errorContainer
                                            },
                                            contentColor = if (account.hasRepoScope) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            }
                                        )
                                        MonoBadge(
                                            text = if (account.hasDeleteRepoScope) "delete_repo OK" else "tiada delete_repo",
                                            containerColor = if (account.hasDeleteRepoScope) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            },
                                            contentColor = if (account.hasDeleteRepoScope) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            }
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = { subTab = 1 },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("account_quick_create_repo_button")
                                        ) {
                                            Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Cipta Repo", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = onDisconnectToken,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("disconnect_token_button")
                                        ) {
                                            Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Putuskan", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Token Input & Keystore Vault Card
                    item {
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Token API GitHub (ghp_...)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }

                                OutlinedTextField(
                                    value = uiState.tokenInput,
                                    onValueChange = onTokenInputChange,
                                    label = { Text("Personal Access Token") },
                                    placeholder = { Text("ghp_xxxxxxxxxxxxxxxxxxxx") },
                                    singleLine = true,
                                    visualTransformation = if (showTokenText) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    trailingIcon = {
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    val pasted = clipboardManager.getText()?.text.orEmpty()
                                                    if (pasted.isNotBlank()) onTokenInputChange(pasted.trim())
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentPaste,
                                                    contentDescription = stringResource(R.string.cd_paste_token)
                                                )
                                            }
                                            IconButton(onClick = { showTokenText = !showTokenText }) {
                                                Icon(
                                                    imageVector = if (showTokenText) {
                                                        Icons.Rounded.VisibilityOff
                                                    } else {
                                                        Icons.Rounded.Visibility
                                                    },
                                                    contentDescription = stringResource(R.string.cd_toggle_token)
                                                )
                                            }
                                        }
                                    },
                                    isError = !uiState.tokenError.isNullOrBlank(),
                                    supportingText = {
                                        val err = uiState.tokenError
                                        when {
                                            !err.isNullOrBlank() -> Text(err, color = MaterialTheme.colorScheme.error)
                                            uiState.tokenInput.isNotBlank() &&
                                                !uiState.tokenInput.trim().startsWith("ghp_") &&
                                                !uiState.tokenInput.trim().startsWith("github_pat_") -> {
                                                Text(
                                                    "Tip: Token klasik GitHub biasanya bermula dengan 'ghp_'.",
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                            else -> Text("Disimpan dengan penyulitan perkakasan Android Keystore AES-256.")
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ghp_token_input")
                                )

                                Button(
                                    onClick = onVerifyToken,
                                    enabled = !uiState.isVerifyingToken && uiState.tokenInput.isNotBlank(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("verify_token_button")
                                ) {
                                    if (uiState.isVerifyingToken) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Mengesahkan...")
                                    } else {
                                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Sahkan & Simpan Token")
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onOpenUrl("https://github.com/settings/tokens/new?scopes=repo,delete_repo&description=FileZManager") },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Jana Token ghp_ Baharu di GitHub")
                                }
                            }
                        }
                    }

                    // Security & Scope Guide
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Skop Diperlukan (Classic Token)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "• Skop 'repo' untuk mencipta repo awam/peribadi, muat naik fail/folder, senaraikan kandungan repo serta padam fail/folder.\n• Skop 'delete_repo' (pilihan) diperlukan untuk memadam keseluruhan repositori terus dari APK.\n• Token disulitkan setempat dan hanya berkomunikasi dengan api.github.com.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        DirectRepoCreatorCard(
                            uiState = uiState,
                            onRepoNameChange = onDirectRepoNameChange,
                            onRepoDescriptionChange = onDirectRepoDescChange,
                            onIsPrivateChange = onDirectRepoPrivateChange,
                            onAutoInitChange = onDirectRepoAutoInitChange,
                            onGitignoreChange = onDirectRepoGitignoreChange,
                            onCreateRepo = onCreateRepoDirectly,
                            onGoToTokenTab = { subTab = 0 },
                            onCopyUrl = onCopyUrl,
                            onOpenUrl = onOpenUrl,
                            onOpenCreatedRepo = onOpenCreatedRepo
                        )
                    }
                }

                else -> {
                    // Default GitHub Branch Selector Card
                    item {
                        var customBranch by remember(uiState.defaultBranch) { mutableStateOf(uiState.defaultBranch) }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("default_branch_settings_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountTree,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Cawangan GitHub Lalai (Branch)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Text(
                                    text = "Pilih nama cawangan lalai sebelum melakukan push ke GitHub.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listOf("main", "master", "develop").forEach { preset ->
                                        FilterChip(
                                            selected = uiState.defaultBranch == preset,
                                            onClick = {
                                                customBranch = preset
                                                onUpdateDefaultBranch(preset)
                                            },
                                            label = {
                                                Text(
                                                    text = preset,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("default_branch_chip_$preset")
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = customBranch,
                                        onValueChange = { customBranch = it },
                                        label = { Text("Cawangan Tersuai") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("default_branch_custom_input")
                                    )
                                    Button(
                                        onClick = { onUpdateDefaultBranch(customBranch) },
                                        enabled = customBranch.isNotBlank() && customBranch.trim() != uiState.defaultBranch,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 50.dp)
                                            .testTag("save_default_branch_button")
                                    ) {
                                        Text("Simpan")
                                    }
                                }
                            }
                        }
                    }

                    // Theme & Filter Preferences
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                PreferenceSwitchRow(
                                    title = if (uiState.isDarkMode) "Mod Gelap (Merah & Hitam)" else "Mod Cerah (Hijau Tua & Putih)",
                                    subtitle = if (uiState.isDarkMode) "Ketik untuk tukar ke Hijau Tua & Putih" else "Ketik untuk tukar ke Merah & Hitam",
                                    checked = uiState.isDarkMode,
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onCheckedChange = { onToggleDarkMode() }
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                PreferenceSwitchRow(
                                    title = "Abaikan folder .git",
                                    subtitle = "Elak metadata Git tempatan bercampur dengan repo",
                                    checked = uiState.ignoreRules.excludeGit,
                                    onCheckedChange = onToggleExcludeGit
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                PreferenceSwitchRow(
                                    title = "Sertakan fail tersembunyi (dotfiles)",
                                    subtitle = "Termasuk .gitignore, .env.example, .github/",
                                    checked = uiState.ignoreRules.includeHidden,
                                    onCheckedChange = onToggleIncludeHidden
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                PreferenceSwitchRow(
                                    title = "Abaikan folder build/",
                                    subtitle = "Langkau output binaan berat semasa imbas folder",
                                    checked = uiState.ignoreRules.excludeBuild,
                                    onCheckedChange = onToggleExcludeBuild
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                PreferenceSwitchRow(
                                    title = "Abaikan node_modules/",
                                    subtitle = "Langkau kebergantungan npm yang terlalu banyak fail",
                                    checked = uiState.ignoreRules.excludeNodeModules,
                                    onCheckedChange = onToggleExcludeNodeModules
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
private fun AccountModuleTabChip(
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
            Spacer(modifier = Modifier.width(6.dp))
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

@Composable
private fun PreferenceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    icon: (@Composable () -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            icon()
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
