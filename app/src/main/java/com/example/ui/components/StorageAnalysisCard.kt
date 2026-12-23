package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.files.DeviceStorageAnalysis
import com.example.data.files.StorageAnalysisScope
import com.example.data.files.StorageCategoryType
import com.example.data.files.StorageStats
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils

private data class StorageDonutSlice(
    val id: String,
    val label: String,
    val bytes: Long,
    val fileCount: Int?,
    val color: Color,
    val icon: ImageVector
)

@Composable
fun StorageAnalysisCard(
    analysis: DeviceStorageAnalysis?,
    fallbackStats: StorageStats,
    selectedScope: StorageAnalysisScope,
    isAnalyzing: Boolean,
    allowScopeSwitch: Boolean,
    onSelectScope: (StorageAnalysisScope) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSliceIdx by remember { mutableIntStateOf(-1) }
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(analysis, fallbackStats) {
        animateTrigger = true
        selectedSliceIdx = -1
    }

    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "storage_donut_sweep"
    )

    val mediaColor = Color(0xFF3B82F6)
    val codeColor = Color(0xFF10B981)
    val docsColor = Color(0xFFF59E0B)
    val archiveColor = Color(0xFFEC4899)
    val otherColor = Color(0xFF8B5CF6)
    val systemColor = MaterialTheme.colorScheme.secondary
    val freeColor = MaterialTheme.colorScheme.outlineVariant

    val totalCapacity = analysis?.totalCapacityBytes?.takeIf { it > 0L } ?: fallbackStats.totalBytes
    val freeBytes = analysis?.freeBytes ?: fallbackStats.freeBytes
    val usedBytes = analysis?.usedBytes ?: fallbackStats.usedBytes

    val slices = remember(analysis, totalCapacity, freeBytes, usedBytes, systemColor, freeColor) {
        val list = mutableListOf<StorageDonutSlice>()
        if (analysis != null) {
            analysis.categories.forEach { cat ->
                val (color, icon) = when (cat.category) {
                    StorageCategoryType.MEDIA -> mediaColor to Icons.Rounded.PermMedia
                    StorageCategoryType.CODE -> codeColor to Icons.Rounded.Code
                    StorageCategoryType.DOCUMENTS -> docsColor to Icons.Rounded.Description
                    StorageCategoryType.ARCHIVES_APK -> archiveColor to Icons.Rounded.FolderZip
                    StorageCategoryType.OTHER -> otherColor to Icons.Rounded.InsertDriveFile
                }
                if (cat.totalBytes > 0L || cat.fileCount > 0) {
                    list += StorageDonutSlice(
                        id = cat.category.name,
                        label = cat.category.label,
                        bytes = cat.totalBytes,
                        fileCount = cat.fileCount,
                        color = color,
                        icon = icon
                    )
                }
            }
            if (analysis.scope == StorageAnalysisScope.DEVICE && analysis.systemAndOtherBytes > 0L) {
                list += StorageDonutSlice(
                    id = "SYSTEM",
                    label = "Sistem & Aplikasi",
                    bytes = analysis.systemAndOtherBytes,
                    fileCount = null,
                    color = systemColor,
                    icon = Icons.Rounded.PhoneAndroid
                )
            }
            if (analysis.scope == StorageAnalysisScope.DEVICE && freeBytes > 0L) {
                list += StorageDonutSlice(
                    id = "FREE",
                    label = "Ruang Kosong",
                    bytes = freeBytes,
                    fileCount = null,
                    color = freeColor,
                    icon = Icons.Rounded.Storage
                )
            }
        } else if (totalCapacity > 0L) {
            if (usedBytes > 0L) {
                list += StorageDonutSlice(
                    id = "USED",
                    label = "Ruang Digunakan",
                    bytes = usedBytes,
                    fileCount = null,
                    color = mediaColor,
                    icon = Icons.Rounded.PhoneAndroid
                )
            }
            if (freeBytes > 0L) {
                list += StorageDonutSlice(
                    id = "FREE",
                    label = "Ruang Kosong",
                    bytes = freeBytes,
                    fileCount = null,
                    color = freeColor,
                    icon = Icons.Rounded.Storage
                )
            }
        }
        list
    }

    val chartTotalBytes = remember(slices) {
        slices.sumOf { it.bytes }.coerceAtLeast(1L)
    }

    val activeSlice = slices.getOrNull(selectedSliceIdx)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_analysis_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Card Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DonutLarge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Analisis Ruang Storan",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = when {
                            isAnalyzing -> "Mengimbas jenis fail & kapasiti storan..."
                            analysis != null -> "${analysis.scopeLabel} · ${analysis.totalScannedFiles} fail · ${analysis.totalScannedFolders} folder"
                            totalCapacity > 0L -> "Kapasiti keseluruhan peranti Android"
                            else -> "Sedia menganalisis ruang storan"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isAnalyzing,
                    modifier = Modifier.testTag("refresh_storage_analysis_button")
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_storage_analysis),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (allowScopeSwitch) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StorageAnalysisScope.entries.forEach { scope ->
                        FilterChip(
                            selected = selectedScope == scope,
                            onClick = { onSelectScope(scope) },
                            label = {
                                Text(
                                    text = scope.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("storage_scope_${scope.name.lowercase()}")
                        )
                    }
                }
            }

            // Donut Chart + KPI Summary Side-by-Side
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(142.dp)
                        .testTag("storage_donut_chart")
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 20.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(
                            (size.width - diameter) / 2f,
                            (size.height - diameter) / 2f
                        )
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )

                        if (slices.isNotEmpty() && chartTotalBytes > 0L) {
                            var startAngle = -90f
                            val gapDegrees = if (slices.count { it.bytes > 0L } > 1) 2.2f else 0f
                            slices.forEachIndexed { idx, slice ->
                                val rawSweep = (slice.bytes.toFloat() / chartTotalBytes.toFloat()) * 360f * sweepProgress
                                if (rawSweep > 0.5f) {
                                    val drawSweep = (rawSweep - gapDegrees).coerceAtLeast(1.2f)
                                    val isSelected = idx == selectedSliceIdx
                                    drawArc(
                                        color = slice.color,
                                        startAngle = startAngle,
                                        sweepAngle = drawSweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(
                                            width = if (isSelected) strokeWidth + 5.dp.toPx() else strokeWidth,
                                            cap = StrokeCap.Butt
                                        )
                                    )
                                }
                                startAngle += rawSweep
                            }
                        }
                    }

                    // Center cutout readout
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    ) {
                        if (activeSlice != null) {
                            val pct = ((activeSlice.bytes.toFloat() / chartTotalBytes.toFloat()) * 100f)
                            Text(
                                text = String.format("%.1f%%", pct),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = activeSlice.color
                            )
                            Text(
                                text = FormatUtils.formatBytes(activeSlice.bytes),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                maxLines = 1
                            )
                        } else {
                            val usedPct = if (totalCapacity > 0L) {
                                ((usedBytes.toFloat() / totalCapacity.toFloat()) * 100f).toInt()
                            } else 0
                            Text(
                                text = "$usedPct%",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Digunakan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Right Column: Capacity Metrics
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StorageMetricRow(
                        label = "Digunakan",
                        value = FormatUtils.formatBytes(usedBytes),
                        accent = MaterialTheme.colorScheme.primary
                    )
                    StorageMetricRow(
                        label = "Ruang Kosong",
                        value = FormatUtils.formatBytes(freeBytes),
                        accent = MaterialTheme.colorScheme.secondary
                    )
                    StorageMetricRow(
                        label = "Jumlah Storan",
                        value = FormatUtils.formatBytes(totalCapacity),
                        accent = MaterialTheme.colorScheme.onSurface
                    )
                    if (analysis != null && analysis.scannedFilesBytes > 0L) {
                        StorageMetricRow(
                            label = "Fail Diimbas",
                            value = FormatUtils.formatBytes(analysis.scannedFilesBytes),
                            accent = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            // Interactive File-Type Legend & Breakdown Bars
            AnimatedVisibility(visible = slices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    slices.forEachIndexed { idx, slice ->
                        val isSelected = idx == selectedSliceIdx
                        val pct = (slice.bytes.toFloat() / chartTotalBytes.toFloat()).coerceIn(0f, 1f)
                        Surface(
                            onClick = {
                                selectedSliceIdx = if (isSelected) -1 else idx
                            },
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) slice.color else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("storage_slice_${slice.id.lowercase()}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(slice.color)
                                    )
                                    Icon(
                                        imageVector = slice.icon,
                                        contentDescription = null,
                                        tint = slice.color,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (slice.fileCount != null) {
                                        Text(
                                            text = "${slice.fileCount} fail",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = FormatUtils.formatBytes(slice.bytes),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { pct * sweepProgress },
                                    color = slice.color,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }

            if (analysis?.isTruncated == true) {
                Text(
                    text = "* Imbasan pantas dihadkan ke ${analysis.totalScannedFiles} fail terawal untuk prestasi optimum.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StorageMetricRow(
    label: String,
    value: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
    }
}
