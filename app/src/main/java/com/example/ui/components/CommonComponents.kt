package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.PushLogEntry
import com.example.data.repository.PushLogLevel
import com.example.data.repository.PushStage
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleError
import com.example.ui.theme.ConsoleInfo
import com.example.ui.theme.ConsoleMuted
import com.example.ui.theme.ConsoleSuccess
import com.example.ui.theme.ConsoleWarn
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

@Composable
fun FileZBrandMark(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.ic_file_z_red_green_1797947756640),
        contentDescription = stringResource(R.string.cd_app_logo),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.26f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(size * 0.26f)
            )
    )
}

@Composable
fun FileTypeBadge(
    fileName: String,
    isDirectory: Boolean,
    modifier: Modifier = Modifier
) {
    val (icon, tint, bg) = resolveFileVisuals(fileName, isDirectory)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun resolveFileVisuals(fileName: String, isDirectory: Boolean): Triple<ImageVector, Color, Color> {
    if (isDirectory) {
        return Triple(
            Icons.Rounded.Folder,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        )
    }
    val ext = FormatUtils.fileExtension(fileName)
    val isHidden = fileName.startsWith(".")
    return when {
        ext in setOf("kt", "kts", "java", "js", "jsx", "ts", "tsx", "py", "go", "rs", "php", "rb", "c", "cpp", "h", "swift", "dart", "html", "css", "xml", "json", "yaml", "yml", "sql") ->
            Triple(
                Icons.Rounded.Code,
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            )
        ext in setOf("apk", "aab") ->
            Triple(
                Icons.Rounded.Android,
                Color(0xFF34D399),
                Color(0xFF34D399).copy(alpha = 0.14f)
            )
        ext in setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "ico", "heic") ->
            Triple(
                Icons.Rounded.Image,
                Color(0xFFF472B6),
                Color(0xFFF472B6).copy(alpha = 0.15f)
            )
        ext in setOf("mp4", "mkv", "mov", "avi", "webm") ->
            Triple(
                Icons.Rounded.VideoFile,
                Color(0xFFA78BFA),
                Color(0xFFA78BFA).copy(alpha = 0.15f)
            )
        ext in setOf("mp3", "wav", "ogg", "flac", "m4a", "aac") ->
            Triple(
                Icons.Rounded.AudioFile,
                Color(0xFFFB923C),
                Color(0xFFFB923C).copy(alpha = 0.15f)
            )
        ext in setOf("zip", "rar", "7z", "tar", "gz", "jar") ->
            Triple(
                Icons.Rounded.Archive,
                MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
            )
        ext == "pdf" ->
            Triple(
                Icons.Rounded.PictureAsPdf,
                MaterialTheme.colorScheme.error,
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            )
        ext in setOf("sh", "bat", "ps1", "gradle", "properties", "toml", "ini") || isHidden ->
            Triple(
                Icons.Rounded.Settings,
                MaterialTheme.colorScheme.secondary,
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            )
        ext in setOf("md", "txt", "csv", "log", "doc", "docx") ->
            Triple(
                Icons.Rounded.Description,
                MaterialTheme.colorScheme.onSurfaceVariant,
                MaterialTheme.colorScheme.surfaceContainerHighest
            )
        else ->
            Triple(
                Icons.Rounded.InsertDriveFile,
                MaterialTheme.colorScheme.onSurfaceVariant,
                MaterialTheme.colorScheme.surfaceContainerHighest
            )
    }
}

@Composable
fun MonoBadge(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
        border = borderColor?.let { BorderStroke(1.dp, it) },
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PushPipelineSteps(
    currentStage: PushStage,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        1 to "Repo",
        2 to "Branch",
        3 to "Fail",
        4 to "Tree",
        5 to "Commit",
        6 to "Push"
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEach { (num, label) ->
            val isCompleted = currentStage == PushStage.DONE || currentStage.stepNumber > num
            val isActive = currentStage != PushStage.DONE && currentStage.stepNumber == num
            val circleColor by animateColorAsState(
                targetValue = when {
                    isCompleted -> MaterialTheme.colorScheme.primary
                    isActive -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "step_color"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(circleColor)
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    } else {
                        Text(
                            text = num.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.onSecondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive || isCompleted) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
fun ConsoleLogCard(
    logs: List<PushLogEntry>,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Surface(
        color = ConsoleBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ConsoleBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = ConsoleSuccess,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "LOG PROSES GIT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = ConsoleMuted,
                        letterSpacing = 0.8.sp
                    )
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${logs.size} baris",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = ConsoleMuted
                    )
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 210.dp)
            ) {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(logs) { entry ->
                        val color = when (entry.level) {
                            PushLogLevel.INFO -> ConsoleInfo
                            PushLogLevel.SUCCESS -> ConsoleSuccess
                            PushLogLevel.WARN -> ConsoleWarn
                            PushLogLevel.ERROR -> ConsoleError
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = entry.time,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ConsoleMuted
                                )
                            )
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = color,
                                    lineHeight = 15.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
