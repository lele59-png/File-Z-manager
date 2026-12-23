package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.GitHubRepo
import com.example.ui.FileZUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

private val GITIGNORE_PRESETS = listOf(
    null to "Tiada",
    "Android" to "Android",
    "Kotlin" to "Kotlin",
    "Python" to "Python",
    "Node" to "Node.js",
    "Rust" to "Rust"
)

@Composable
fun DirectRepoCreatorCard(
    uiState: FileZUiState,
    onRepoNameChange: (String) -> Unit,
    onRepoDescriptionChange: (String) -> Unit,
    onIsPrivateChange: (Boolean) -> Unit,
    onAutoInitChange: (Boolean) -> Unit,
    onGitignoreChange: (String?) -> Unit,
    onCreateRepo: () -> Unit,
    onGoToTokenTab: (() -> Unit)? = null,
    onCopyUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenCreatedRepo: (GitHubRepo) -> Unit,
    modifier: Modifier = Modifier
) {
    val sanitizedSlug = FormatUtils.sanitizeRepoName(uiState.directRepoName)
    val isSlugValid = FormatUtils.isValidRepoName(sanitizedSlug)
    val ownerLogin = uiState.account?.user?.login ?: "akaun-anda"

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (uiState.account == null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Token GitHub diperlukan untuk mencipta repo",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Sahkan Personal Access Token (ghp_) dengan skop 'repo' terlebih dahulu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (onGoToTokenTab != null) {
                        OutlinedButton(
                            onClick = onGoToTokenTab,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("direct_repo_goto_token_button")
                        ) {
                            Text("Pergi ke Pengurusan Token")
                        }
                    }
                }
            }
        }

        // Direct Creation Form Surface
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("direct_repo_creator_card")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cipta Repositori Baharu",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Bina repositori awam atau peribadi terus melalui GitHub API",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = uiState.directRepoName,
                    onValueChange = onRepoNameChange,
                    label = { Text("Nama Repositori") },
                    placeholder = { Text("cth. file-z-toolkit") },
                    singleLine = true,
                    isError = !uiState.directRepoError.isNullOrBlank(),
                    supportingText = {
                        when {
                            !uiState.directRepoError.isNullOrBlank() -> Text(
                                text = uiState.directRepoError,
                                color = MaterialTheme.colorScheme.error
                            )
                            uiState.directRepoName.isNotBlank() -> Text(
                                text = "github.com/$ownerLogin/$sanitizedSlug",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = if (isSlugValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            else -> Text("Huruf, nombor, '-', '_' dan '.' dibenarkan.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_repo_name_input")
                )

                OutlinedTextField(
                    value = uiState.directRepoDescription,
                    onValueChange = onRepoDescriptionChange,
                    label = { Text("Penerangan (Pilihan)") },
                    placeholder = { Text("Repositori dicipta secara langsung dari File Z Manager") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_repo_desc_input")
                )

                Text(
                    text = "Tahap Keterlihatan (Visibility)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VisibilityOptionCard(
                        title = "Awam (Public)",
                        subtitle = "Terbuka kepada semua",
                        icon = Icons.Rounded.Public,
                        selected = !uiState.directRepoPrivate,
                        onClick = { onIsPrivateChange(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_repo_public_card")
                    )
                    VisibilityOptionCard(
                        title = "Peribadi (Private)",
                        subtitle = "Hanya anda & jemputan",
                        icon = Icons.Rounded.Lock,
                        selected = uiState.directRepoPrivate,
                        onClick = { onIsPrivateChange(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_repo_private_card")
                    )
                }

                // Auto-init README toggle
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mulakan dengan README.md",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "Cipta cawangan awal secara automatik supaya sedia untuk push/teroka",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.directRepoAutoInit,
                            onCheckedChange = onAutoInitChange
                        )
                    }
                }

                // .gitignore template presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Templat .gitignore (Pilihan)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GITIGNORE_PRESETS) { (value, label) ->
                            FilterChip(
                                selected = uiState.directRepoGitignore == value,
                                onClick = { onGitignoreChange(value) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onCreateRepo,
                    enabled = !uiState.isCreatingDirectRepo && uiState.account != null && isSlugValid,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("direct_repo_submit_button")
                ) {
                    if (uiState.isCreatingDirectRepo) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mencipta Repositori...")
                    } else {
                        Icon(
                            imageVector = if (uiState.directRepoPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (uiState.directRepoPrivate) {
                                "Cipta Repo Peribadi Sekarang"
                            } else {
                                "Cipta Repo Awam Sekarang"
                            }
                        )
                    }
                }
            }
        }

        // Created repo confirmation card
        AnimatedVisibility(visible = uiState.lastCreatedDirectRepo != null) {
            uiState.lastCreatedDirectRepo?.let { created ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_repo_success_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Berjaya Dicipta: ${created.fullName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (created.private) "Peribadi" else "Awam"} · Branch ${created.defaultBranch}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onCopyUrl(created.htmlUrl) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Salin", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenUrl(created.htmlUrl) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("GitHub", maxLines = 1)
                            }
                            Button(
                                onClick = { onOpenCreatedRepo(created) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Teroka", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisibilityOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.heightIn(min = 66.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
