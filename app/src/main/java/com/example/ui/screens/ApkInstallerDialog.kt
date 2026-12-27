package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.InstallerBlack
import com.example.ui.theme.InstallerCrimson
import com.example.ui.theme.InstallerCrimsonGlow
import com.example.ui.theme.InstallerEmerald
import com.example.ui.theme.InstallerEmeraldGlow
import com.example.ui.theme.InstallerMuted
import com.example.ui.theme.InstallerObsidian
import com.example.ui.theme.InstallerSurface
import com.example.ui.theme.InstallerText
import com.example.utils.ApkInstallSession
import com.example.utils.ApkInstallStage
import com.example.utils.FormatUtils

@Composable
fun ApkInstallerDialog(
    session: ApkInstallSession,
    canLaunchInstalledApp: Boolean,
    onInstallClick: () -> Unit,
    onUseSessionInstaller: () -> Unit = {},
    onUseSystemInstaller: () -> Unit = {},
    onGrantPermissionClick: () -> Unit,
    onCheckInstallStatus: () -> Unit,
    onMarkInstalledManually: () -> Unit,
    onDeleteApkYes: () -> Unit,
    onKeepApkNo: () -> Unit,
    onLaunchInstalledApp: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val isInstalling = session.stage == ApkInstallStage.INSTALLING
    val transition = rememberInfiniteTransition(label = "apk_installer_rgb_transition")

    val cyclePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "apk_cycle_phase"
    )
    val rotationDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "apk_ring_rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "apk_ring_pulse"
    )

    val dynamicAccentColor = if (isInstalling) {
        when {
            cyclePhase < 1f -> lerp(InstallerCrimsonGlow, InstallerObsidian, cyclePhase)
            cyclePhase < 2f -> lerp(InstallerObsidian, InstallerEmeraldGlow, cyclePhase - 1f)
            else -> lerp(InstallerEmeraldGlow, InstallerCrimsonGlow, cyclePhase - 2f)
        }
    } else {
        when (session.stage) {
            ApkInstallStage.READY -> InstallerEmerald
            ApkInstallStage.NEEDS_PERMISSION -> InstallerCrimsonGlow
            ApkInstallStage.INSTALLED_ASK_DELETE,
            ApkInstallStage.DELETED,
            ApkInstallStage.KEPT -> InstallerEmeraldGlow
            ApkInstallStage.FAILED -> InstallerCrimsonGlow
            ApkInstallStage.INSTALLING -> InstallerCrimsonGlow
        }
    }

    val dynamicBorderColor by animateColorAsState(
        targetValue = if (isInstalling) {
            when {
                cyclePhase < 1f -> lerp(InstallerCrimsonGlow, InstallerCrimson, cyclePhase)
                cyclePhase < 2f -> lerp(InstallerObsidian, InstallerEmeraldGlow, cyclePhase - 1f)
                else -> lerp(InstallerEmeraldGlow, InstallerCrimsonGlow, cyclePhase - 2f)
            }
        } else {
            dynamicAccentColor.copy(alpha = 0.72f)
        },
        animationSpec = tween(durationMillis = 240),
        label = "apk_border_color"
    )

    val activePhaseIndex = if (isInstalling) {
        when {
            cyclePhase < 1f -> 0 // Merah
            cyclePhase < 2f -> 1 // Hitam
            else -> 2 // Hijau
        }
    } else {
        -1
    }

    val dynamicSurfaceColor by animateColorAsState(
        targetValue = if (isInstalling) {
            when {
                cyclePhase < 1f -> lerp(InstallerSurface, InstallerCrimson.copy(alpha = 0.28f), 0.55f)
                cyclePhase < 2f -> InstallerBlack
                else -> lerp(InstallerSurface, InstallerEmerald.copy(alpha = 0.28f), 0.55f)
            }
        } else {
            InstallerSurface
        },
        animationSpec = tween(durationMillis = 240),
        label = "apk_surface_color"
    )

    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            dynamicAccentColor.copy(alpha = if (isInstalling) 0.34f else 0.16f),
            InstallerObsidian,
            InstallerBlack
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = dynamicSurfaceColor,
                border = BorderStroke(
                    width = if (isInstalling) 2.5.dp else 1.5.dp,
                    color = dynamicBorderColor
                ),
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("apk_installer_dialog")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    // Header row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = InstallerCrimson.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, InstallerEmerald.copy(alpha = 0.5f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    tint = InstallerEmeraldGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "PEMASANG APK",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = InstallerText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("apk_installer_top_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup pemasang APK",
                                tint = InstallerMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Central animated Red-Black-Green emblem
                    ApkInstallerAnimatedEmblem(
                        stage = session.stage,
                        isInstalling = isInstalling,
                        cyclePhase = cyclePhase,
                        rotationDeg = rotationDeg,
                        pulse = pulse,
                        borderColor = dynamicBorderColor
                    )

                    if (isInstalling) {
                        Spacer(modifier = Modifier.height(8.dp))
                        RgbCyclePhaseStrip(activePhaseIndex = activePhaseIndex)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // App title & badge
                    Text(
                        text = session.appLabel.ifBlank { session.fileName },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = InstallerText,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (session.packageName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = session.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = InstallerMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Metadata chips
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = InstallerBlack,
                        border = BorderStroke(1.dp, InstallerObsidian),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            MetadataRow(
                                label = "Fail",
                                value = session.fileName,
                                valueColor = InstallerText
                            )
                            MetadataRow(
                                label = "Versi",
                                value = if (session.versionCode > 0L) {
                                    "${session.versionName} (${session.versionCode})"
                                } else {
                                    session.versionName
                                },
                                valueColor = InstallerEmeraldGlow
                            )
                            MetadataRow(
                                label = "Saiz",
                                value = FormatUtils.formatBytes(session.fileSizeBytes),
                                valueColor = InstallerCrimsonGlow
                            )
                            MetadataRow(
                                label = "Status",
                                value = if (session.isUpdate) "Kemas Kini Aplikasi" else "Pemasangan Baharu",
                                valueColor = if (session.isUpdate) InstallerEmeraldGlow else InstallerText
                            )
                            if (session.androidVersionInfo.isNotBlank()) {
                                MetadataRow(
                                    label = "Sistem",
                                    value = session.androidVersionInfo,
                                    valueColor = InstallerEmeraldGlow
                                )
                            }
                            if (session.systemInstallerPackage.isNotBlank()) {
                                MetadataRow(
                                    label = "Enjin",
                                    value = session.systemInstallerPackage,
                                    valueColor = InstallerMuted
                                )
                            }
                            if (session.apkMinSdk > 0) {
                                MetadataRow(
                                    label = "Keserasian",
                                    value = if (session.isCompatibleWithDevice) {
                                        "API ${session.apkMinSdk}+ · Serasi"
                                    } else {
                                        "Perlu API ${session.apkMinSdk}+"
                                    },
                                    valueColor = if (session.isCompatibleWithDevice) {
                                        InstallerEmeraldGlow
                                    } else {
                                        InstallerCrimsonGlow
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Stage-specific body and actions
                    when (session.stage) {
                        ApkInstallStage.READY -> {
                            ReadyStageSection(
                                isUpdate = session.isUpdate,
                                isCompatibleWithDevice = session.isCompatibleWithDevice,
                                systemInstallerPackage = session.systemInstallerPackage,
                                onInstallClick = onInstallClick,
                                onUseSessionInstaller = onUseSessionInstaller,
                                onCancel = onDismiss
                            )
                        }

                        ApkInstallStage.NEEDS_PERMISSION -> {
                            NeedsPermissionSection(
                                onGrantPermissionClick = onGrantPermissionClick,
                                onCancel = onDismiss
                            )
                        }

                        ApkInstallStage.INSTALLING -> {
                            InstallingStageSection(
                                cyclePhase = cyclePhase,
                                installProgress = session.installProgress,
                                statusDetail = session.statusDetail,
                                onCheckInstallStatus = onCheckInstallStatus,
                                onMarkInstalledManually = onMarkInstalledManually,
                                onDismiss = onDismiss
                            )
                        }

                        ApkInstallStage.INSTALLED_ASK_DELETE -> {
                            InstalledAskDeleteSection(
                                fileName = session.fileName,
                                fileSizeBytes = session.fileSizeBytes,
                                canDeleteOriginal = session.canDeleteOriginal,
                                canLaunchInstalledApp = canLaunchInstalledApp,
                                onDeleteYes = onDeleteApkYes,
                                onKeepNo = onKeepApkNo,
                                onLaunchApp = onLaunchInstalledApp
                            )
                        }

                        ApkInstallStage.DELETED -> {
                            ResultStageSection(
                                icon = Icons.Rounded.DeleteForever,
                                iconTint = InstallerCrimsonGlow,
                                borderColor = InstallerCrimson,
                                title = "Fail APK Telah Dipadam",
                                subtitle = "Ruang storan sebanyak ${FormatUtils.formatBytes(session.fileSizeBytes)} telah dibebaskan.",
                                canLaunchInstalledApp = canLaunchInstalledApp,
                                onLaunchApp = onLaunchInstalledApp,
                                onDismiss = onDismiss
                            )
                        }

                        ApkInstallStage.KEPT -> {
                            ResultStageSection(
                                icon = Icons.Rounded.FolderOpen,
                                iconTint = InstallerEmeraldGlow,
                                borderColor = InstallerEmerald,
                                title = "Fail APK Disimpan",
                                subtitle = "'${session.fileName}' kekal disimpan dalam storan peranti anda.",
                                canLaunchInstalledApp = canLaunchInstalledApp,
                                onLaunchApp = onLaunchInstalledApp,
                                onDismiss = onDismiss
                            )
                        }

                        ApkInstallStage.FAILED -> {
                            FailedStageSection(
                                errorMessage = session.errorMessage
                                    ?: "Pemasangan tidak dapat diteruskan. Sila cuba lagi.",
                                onRetry = onRetry,
                                onUseSystemInstaller = onUseSystemInstaller,
                                onDismiss = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkInstallerAnimatedEmblem(
    stage: ApkInstallStage,
    isInstalling: Boolean,
    cyclePhase: Float,
    rotationDeg: Float,
    pulse: Float,
    borderColor: Color
) {
    val activeInnerColor = if (isInstalling) {
        when {
            cyclePhase < 1f -> InstallerCrimsonGlow
            cyclePhase < 2f -> InstallerObsidian
            else -> InstallerEmeraldGlow
        }
    } else {
        when (stage) {
            ApkInstallStage.READY -> InstallerEmerald
            ApkInstallStage.NEEDS_PERMISSION -> InstallerCrimson
            ApkInstallStage.INSTALLED_ASK_DELETE,
            ApkInstallStage.DELETED,
            ApkInstallStage.KEPT -> InstallerEmeraldGlow
            ApkInstallStage.FAILED -> InstallerCrimsonGlow
            ApkInstallStage.INSTALLING -> InstallerCrimsonGlow
        }
    }

    val centerIcon = when (stage) {
        ApkInstallStage.READY,
        ApkInstallStage.INSTALLING -> Icons.Rounded.Android
        ApkInstallStage.NEEDS_PERMISSION -> Icons.Rounded.Security
        ApkInstallStage.INSTALLED_ASK_DELETE -> Icons.Rounded.CheckCircle
        ApkInstallStage.DELETED -> Icons.Rounded.DeleteForever
        ApkInstallStage.KEPT -> Icons.Rounded.DownloadDone
        ApkInstallStage.FAILED -> Icons.Rounded.ErrorOutline
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(134.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = minOf(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = minDim * 0.42f

            // Outer pulsing halo
            val haloRadius = baseRadius * (1.02f + pulse * if (isInstalling) 0.14f else 0.05f)
            drawCircle(
                color = if (isInstalling) {
                    activeInnerColor.copy(alpha = 0.24f)
                } else {
                    borderColor.copy(alpha = 0.14f)
                },
                radius = haloRadius,
                center = center
            )

            // Dark track circle
            drawCircle(
                color = InstallerBlack,
                radius = baseRadius,
                center = center
            )

            // Three alternating Red / Black / Green arcs
            val strokeWidth = minDim * 0.06f
            val arcDiameter = minDim * 0.84f
            val arcTopLeft = Offset(
                (size.width - arcDiameter) / 2f,
                (size.height - arcDiameter) / 2f
            )
            val arcSize = Size(arcDiameter, arcDiameter)

            val startBase = if (isInstalling) rotationDeg else -90f
            val arcColors = listOf(InstallerCrimsonGlow, InstallerObsidian, InstallerEmeraldGlow)
            arcColors.forEachIndexed { idx, color ->
                drawArc(
                    color = if (idx == 1 && !isInstalling) InstallerBlack else color,
                    startAngle = startBase + idx * 120f + 6f,
                    sweepAngle = 104f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Thin inner crisp ring
            drawCircle(
                color = borderColor.copy(alpha = if (isInstalling) 0.9f else 0.55f),
                radius = baseRadius * 0.78f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Surface(
            shape = CircleShape,
            color = if (isInstalling && cyclePhase >= 1f && cyclePhase < 2f) {
                InstallerBlack
            } else {
                InstallerSurface
            },
            border = BorderStroke(2.dp, borderColor),
            modifier = Modifier.size(70.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = centerIcon,
                    contentDescription = null,
                    tint = if (isInstalling && cyclePhase >= 1f && cyclePhase < 2f) {
                        InstallerEmeraldGlow
                    } else {
                        activeInnerColor
                    },
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
private fun RgbCyclePhaseStrip(activePhaseIndex: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PhasePill(
            label = "MERAH",
            dotColor = InstallerCrimsonGlow,
            active = activePhaseIndex == 0
        )
        PhasePill(
            label = "HITAM",
            dotColor = InstallerBlack,
            borderHint = InstallerMuted,
            active = activePhaseIndex == 1
        )
        PhasePill(
            label = "HIJAU",
            dotColor = InstallerEmeraldGlow,
            active = activePhaseIndex == 2
        )
    }
}

@Composable
private fun PhasePill(
    label: String,
    dotColor: Color,
    active: Boolean,
    borderHint: Color = dotColor
) {
    Surface(
        shape = CircleShape,
        color = if (active) InstallerSurface else InstallerBlack,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) borderHint else InstallerObsidian
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) InstallerText else InstallerMuted
            )
        }
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InstallerMuted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun ReadyStageSection(
    isUpdate: Boolean,
    isCompatibleWithDevice: Boolean,
    systemInstallerPackage: String,
    onInstallClick: () -> Unit,
    onUseSessionInstaller: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (!isCompatibleWithDevice) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = InstallerCrimson.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, InstallerCrimsonGlow.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Amaran: APK ini memerlukan versi Android lebih baharu daripada peranti anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InstallerText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        val engineHint = if (systemInstallerPackage.isNotBlank()) {
            " ($systemInstallerPackage)"
        } else {
            ""
        }
        Text(
            text = if (isUpdate) {
                "Sedia mengemas kini melalui pemasang sistem Android anda$engineHint."
            } else {
                "Memasang terus melalui pemasang pakej sistem Android anda$engineHint. Selepas dipasang, anda boleh pilih padam atau simpan fail APK."
            },
            style = MaterialTheme.typography.bodySmall,
            color = InstallerMuted,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onInstallClick,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InstallerEmerald,
                contentColor = InstallerBlack
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("apk_installer_install_button")
        ) {
            Icon(Icons.Rounded.InstallMobile, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isUpdate) "KEMAS KINI (SISTEM)" else "PASANG (PEMASANG SISTEM)",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onUseSessionInstaller,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, InstallerEmerald.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = InstallerEmeraldGlow),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_session_install_button")
        ) {
            Icon(Icons.Rounded.Android, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Pasang Guna Sesi Dalam Apl",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, InstallerCrimson.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = InstallerText),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_cancel_button")
        ) {
            Text("Batal")
        }
    }
}

@Composable
private fun NeedsPermissionSection(
    onGrantPermissionClick: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = InstallerCrimson.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, InstallerCrimson.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Kebenaran 'Pasang aplikasi tidak diketahui' diperlukan supaya File Z Manager boleh membuka pemasang APK Android.",
                style = MaterialTheme.typography.bodySmall,
                color = InstallerText,
                modifier = Modifier.padding(12.dp)
            )
        }

        Button(
            onClick = onGrantPermissionClick,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InstallerCrimson,
                contentColor = InstallerText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("apk_installer_permission_button")
        ) {
            Icon(Icons.Rounded.Security, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("BENARKAN SUMBER", fontWeight = FontWeight.Bold)
        }

        TextButton(
            onClick = onCancel,
            colors = ButtonDefaults.textButtonColors(contentColor = InstallerMuted),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_close_button")
        ) {
            Text("Tutup")
        }
    }
}

@Composable
private fun InstallingStageSection(
    cyclePhase: Float,
    installProgress: Float,
    statusDetail: String,
    onCheckInstallStatus: () -> Unit,
    onMarkInstalledManually: () -> Unit,
    onDismiss: () -> Unit
) {
    val clampedProgress = installProgress.coerceIn(0f, 1f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Animated cycling Red -> Black -> Green progress bar (real percentage when active)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
        ) {
            val barWidth = size.width
            drawRect(color = InstallerBlack, size = size)
            if (clampedProgress > 0f) {
                val fillWidth = (barWidth * clampedProgress).coerceAtLeast(12.dp.toPx().coerceAtMost(barWidth))
                val fillBrush = Brush.horizontalGradient(
                    colors = listOf(InstallerCrimsonGlow, InstallerEmeraldGlow),
                    startX = 0f,
                    endX = fillWidth
                )
                drawRect(
                    brush = fillBrush,
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, size.height)
                )
            } else {
                val offsetFraction = (cyclePhase / 3f).coerceIn(0f, 1f)
                val segWidth = barWidth * 0.45f
                val startX = offsetFraction * (barWidth + segWidth) - segWidth
                val barBrush = Brush.horizontalGradient(
                    colors = listOf(InstallerCrimsonGlow, InstallerObsidian, InstallerEmeraldGlow),
                    startX = startX,
                    endX = startX + segWidth
                )
                drawRect(
                    brush = barBrush,
                    topLeft = Offset(startX, 0f),
                    size = Size(segWidth, size.height)
                )
            }
        }

        val percentLabel = if (clampedProgress > 0f) {
            "${(clampedProgress * 100f).toInt()}% · "
        } else {
            ""
        }
        Text(
            text = "$percentLabel${statusDetail.ifBlank { "Sedang memasang APK melalui PackageInstaller Android…" }}",
            style = MaterialTheme.typography.bodySmall,
            color = InstallerText,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onCheckInstallStatus,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InstallerEmerald,
                contentColor = InstallerBlack
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_check_status_button")
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Semak Status Pemasangan", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onMarkInstalledManually,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, InstallerCrimson.copy(alpha = 0.8f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = InstallerText),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_mark_installed_button")
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = InstallerEmeraldGlow)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sudah Siap Dipasang")
        }

        TextButton(
            onClick = onDismiss,
            colors = ButtonDefaults.textButtonColors(contentColor = InstallerMuted),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_close_button")
        ) {
            Text("Tutup")
        }
    }
}

@Composable
private fun InstalledAskDeleteSection(
    fileName: String,
    fileSizeBytes: Long,
    canDeleteOriginal: Boolean,
    canLaunchInstalledApp: Boolean,
    onDeleteYes: () -> Unit,
    onKeepNo: () -> Unit,
    onLaunchApp: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = InstallerBlack,
            border = BorderStroke(1.5.dp, InstallerEmeraldGlow.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "APK Telah Dipasang!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = InstallerEmeraldGlow,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (canDeleteOriginal) {
                        "Adakah anda mahu memadam fail APK '$fileName' (${FormatUtils.formatBytes(fileSizeBytes)})?"
                    } else {
                        "Adakah anda mahu memadam salinan fail APK '$fileName' (${FormatUtils.formatBytes(fileSizeBytes)})?"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InstallerText,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onDeleteYes,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InstallerCrimson,
                    contentColor = InstallerText
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .testTag("apk_installer_delete_yes_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "YA, PADAM",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onKeepNo,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InstallerEmerald,
                    contentColor = InstallerBlack
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .testTag("apk_installer_delete_no_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "TIDAK, SIMPAN",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (canLaunchInstalledApp) {
            OutlinedButton(
                onClick = onLaunchApp,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, InstallerEmeraldGlow.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = InstallerEmeraldGlow),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("apk_installer_launch_button")
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buka Aplikasi")
            }
        }
    }
}

@Composable
private fun ResultStageSection(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    borderColor: Color,
    title: String,
    subtitle: String,
    canLaunchInstalledApp: Boolean,
    onLaunchApp: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = InstallerBlack,
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = InstallerText
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = InstallerMuted
                    )
                }
            }
        }

        if (canLaunchInstalledApp) {
            Button(
                onClick = onLaunchApp,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InstallerEmerald,
                    contentColor = InstallerBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("apk_installer_launch_button")
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buka Aplikasi", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, InstallerMuted.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = InstallerText),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_close_button")
        ) {
            Text("Tutup")
        }
    }
}

@Composable
private fun FailedStageSection(
    errorMessage: String,
    onRetry: () -> Unit,
    onUseSystemInstaller: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = InstallerCrimson.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, InstallerCrimsonGlow.copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = InstallerText,
                modifier = Modifier.padding(12.dp)
            )
        }

        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InstallerCrimson,
                contentColor = InstallerText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_retry_button")
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cuba Lagi", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onUseSystemInstaller,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, InstallerEmerald.copy(alpha = 0.75f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = InstallerEmeraldGlow),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_system_fallback_button")
        ) {
            Icon(Icons.Rounded.InstallMobile, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Guna Pemasang Sistem Android")
        }

        TextButton(
            onClick = onDismiss,
            colors = ButtonDefaults.textButtonColors(contentColor = InstallerMuted),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("apk_installer_close_button")
        ) {
            Text("Tutup")
        }
    }
}
