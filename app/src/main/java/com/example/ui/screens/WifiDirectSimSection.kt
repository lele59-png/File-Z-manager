package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.share.ShareQueueItem
import com.example.data.share.WebShareServerState
import com.example.data.share.WifiDirectBand
import com.example.data.share.WifiDirectItemProgress
import com.example.data.share.WifiDirectPeer
import com.example.data.share.WifiDirectSimState
import com.example.data.share.WifiDirectTransferPhase
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.MonoBadge
import com.example.ui.components.QrCodeCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.utils.FormatUtils
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WifiDirectSimSection(
    queue: List<ShareQueueItem>,
    sim: WifiDirectSimState,
    webState: WebShareServerState,
    onSetBand: (WifiDirectBand) -> Unit,
    onSetCloseRange: (Boolean) -> Unit,
    onScanPeers: () -> Unit,
    onSelectPeer: (WifiDirectPeer) -> Unit,
    onStartTransfer: () -> Unit,
    onTogglePause: () -> Unit,
    onReset: () -> Unit,
    onEnsureQrWebShare: () -> Unit,
    onCopyPayload: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onGoToQueueTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPairingQr by remember { mutableStateOf(true) }
    val isBusy = sim.phase == WifiDirectTransferPhase.SCANNING ||
        sim.phase == WifiDirectTransferPhase.CONNECTING ||
        sim.phase == WifiDirectTransferPhase.TRANSFERRING

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Explicit simulation mode disclosure banner + Band & Proximity controls
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_direct_sim_header")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Wi-Fi Direct Berkelajuan Tinggi",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            Text(
                                text = "Pemindahan P2P jarak dekat tanpa internet (${sim.band.channelDesc})",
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

                    // Band selection chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WifiDirectBand.entries.forEach { band ->
                            FilterChip(
                                selected = sim.band == band,
                                onClick = { if (!isBusy) onSetBand(band) },
                                enabled = !isBusy,
                                label = {
                                    Text(
                                        text = if (band == WifiDirectBand.BAND_5GHZ) "5 GHz Turbo (128 MB/s)" else "2.4 GHz Standard",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("wifi_direct_band_${band.name.lowercase()}")
                            )
                        }
                    }

                    // Proximity mode chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = sim.closeRangeMode,
                            onClick = { if (!isBusy) onSetCloseRange(true) },
                            enabled = !isBusy,
                            label = {
                                Text(
                                    text = "Jarak Dekat (<1.5m)",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wifi_direct_close_range_chip")
                        )
                        FilterChip(
                            selected = !sim.closeRangeMode,
                            onClick = { if (!isBusy) onSetCloseRange(false) },
                            enabled = !isBusy,
                            label = {
                                Text(
                                    text = "Jarak Sederhana (~5m)",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wifi_direct_medium_range_chip")
                        )
                    }
                }
            }
        }

        // Radar & Nearby Device Discovery Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Radar Peranti Berdekatan (P2P)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = when (sim.phase) {
                                    WifiDirectTransferPhase.SCANNING -> "Mengimbas saluran ${sim.band.channelDesc}..."
                                    WifiDirectTransferPhase.CONNECTING -> "Membentuk kumpulan Wi-Fi Direct..."
                                    WifiDirectTransferPhase.TRANSFERRING -> "Saluran terus 5 GHz aktif ke ${sim.selectedPeer?.deviceName ?: "Peranti"}"
                                    WifiDirectTransferPhase.PAUSED -> "Pemindahan dijeda sementara"
                                    WifiDirectTransferPhase.COMPLETED -> "Semua item selesai dipindah (Simulasi)"
                                    WifiDirectTransferPhase.IDLE -> if (sim.peers.isEmpty()) {
                                        "Tekan Imbas Peranti untuk mencari penerima jarak dekat"
                                    } else {
                                        "${sim.peers.size} peranti jarak dekat bersedia disambungkan"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onScanPeers,
                            enabled = sim.phase != WifiDirectTransferPhase.TRANSFERRING &&
                                sim.phase != WifiDirectTransferPhase.CONNECTING,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("scan_wifi_direct_peers_button")
                        ) {
                            Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (sim.phase == WifiDirectTransferPhase.SCANNING) "Mengimbas..." else "Imbas")
                        }
                    }

                    WifiDirectRadarCanvas(
                        peers = sim.peers,
                        selectedPeerId = sim.selectedPeer?.id,
                        isActive = sim.phase == WifiDirectTransferPhase.SCANNING ||
                            sim.phase == WifiDirectTransferPhase.CONNECTING ||
                            sim.phase == WifiDirectTransferPhase.TRANSFERRING,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                    )

                    if (sim.peers.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sim.peers.forEach { peer ->
                                val isSelected = sim.selectedPeer?.id == peer.id
                                Surface(
                                    onClick = { if (!isBusy) onSelectPeer(peer) },
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("wifi_direct_peer_${peer.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Devices,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = peer.deviceName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${peer.modelTag} · ${peer.distanceMeters}m · ${peer.signalDbm} dBm",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        MonoBadge(text = if (isSelected) "DIPILIH" else "${peer.distanceMeters}m")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Queue status + Transfer Execution & Live MB/s Sparkline
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    if (queue.isEmpty()) {
                        Text(
                            text = "Tiada fail atau folder dalam Giliran lagi",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Pilih fail atau folder di tab Giliran dahulu untuk mensimulasikan pemindahan berkelajuan tinggi 5 GHz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onGoToQueueTab,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Pergi ke Tab Giliran")
                        }
                    } else {
                        // Primary transfer controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            when (sim.phase) {
                                WifiDirectTransferPhase.TRANSFERRING,
                                WifiDirectTransferPhase.PAUSED -> {
                                    Button(
                                        onClick = onTogglePause,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                            .testTag("pause_resume_wifi_direct_button")
                                    ) {
                                        Icon(
                                            imageVector = if (sim.phase == WifiDirectTransferPhase.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (sim.phase == WifiDirectTransferPhase.PAUSED) "Sambung" else "Jeda")
                                    }
                                    OutlinedButton(
                                        onClick = onReset,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 50.dp)
                                            .testTag("reset_wifi_direct_button")
                                    ) {
                                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Set Semula")
                                    }
                                }
                                WifiDirectTransferPhase.CONNECTING,
                                WifiDirectTransferPhase.SCANNING -> {
                                    Button(
                                        onClick = {},
                                        enabled = false,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                    ) {
                                        Text(
                                            if (sim.phase == WifiDirectTransferPhase.SCANNING) {
                                                "Mengimbas Peranti..."
                                            } else {
                                                "Menyambung Terowong P2P..."
                                            }
                                        )
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = onStartTransfer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                            .testTag("start_wifi_direct_sim_button")
                                    ) {
                                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            if (sim.phase == WifiDirectTransferPhase.COMPLETED) {
                                                "Simulasi Semula (${queue.size} item)"
                                            } else {
                                                "Hantar Kilat (${queue.size} item)"
                                            }
                                        )
                                    }
                                    if (sim.phase == WifiDirectTransferPhase.COMPLETED) {
                                        OutlinedButton(
                                            onClick = onReset,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 50.dp)
                                        ) {
                                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = sim.itemProgress.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // KPI Strip: Current MB/s, Peak MB/s, ETA
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    SpeedKpiTile(
                                        label = "Kelajuan Semasa",
                                        value = String.format("%.1f MB/s", sim.currentSpeedMBps),
                                        modifier = Modifier.weight(1f)
                                    )
                                    SpeedKpiTile(
                                        label = "Puncak",
                                        value = String.format("%.1f MB/s", sim.peakSpeedMBps),
                                        modifier = Modifier.weight(1f)
                                    )
                                    SpeedKpiTile(
                                        label = "Baki Masa",
                                        value = if (sim.phase == WifiDirectTransferPhase.COMPLETED) "Selesai" else "${sim.etaSeconds}s",
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Live throughput sparkline chart
                                WifiDirectSpeedSparkline(
                                    samples = sim.speedHistory,
                                    maxScale = sim.band.maxMBps.toFloat() * 1.15f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                )

                                // Overall progress bar
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${FormatUtils.formatBytes(sim.transferredBytes)} / ${FormatUtils.formatBytes(sim.totalBytes)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${(sim.overallFraction * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { sim.overallFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Per-item live transfer queue cards
        if (sim.itemProgress.isNotEmpty()) {
            items(sim.itemProgress, key = { it.itemId }) { item ->
                WifiDirectItemRow(item = item)
            }
        }

        // Pairing / Quick QR card inside Wi-Fi Direct
        item {
            val activeQrPayload = if (webState.isRunning && webState.url.isNotBlank()) {
                webState.url
            } else {
                "WIFI:S:${sim.sessionSsid};T:WPA;P:${sim.sessionPin};;"
            }
            val qrTitle = if (webState.isRunning) {
                "Kod QR WebShare Aktif"
            } else {
                "Kod QR Pemasangan Wi-Fi Direct"
            }
            val qrSubtitle = if (webState.isRunning) {
                "Imbas dengan telefon penerima untuk memuat turun fail terus melalui sambungan Wi-Fi tempatan."
            } else {
                "Imbas untuk berpasangan terus ke saluran ${sim.sessionSsid} (PIN ${sim.sessionPin}), atau tekan Hidupkan WebShare QR untuk muat turun pelayar."
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { showPairingQr = !showPairingQr },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showPairingQr) "Sembunyi Kod QR" else "Papar Kod QR")
                    }
                    if (!webState.isRunning && queue.isNotEmpty()) {
                        Button(
                            onClick = onEnsureQrWebShare,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wifi_direct_activate_webshare_qr")
                        ) {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("QR Muat Turun")
                        }
                    }
                }

                AnimatedVisibility(visible = showPairingQr) {
                    QrCodeCard(
                        payload = activeQrPayload,
                        title = qrTitle,
                        subtitle = qrSubtitle,
                        badgeText = if (webState.isRunning) "LIVE HTTP" else "P2P QR",
                        onCopyPayload = onCopyPayload,
                        onOpenPayload = if (webState.isRunning) onOpenUrl else null,
                        modifier = Modifier.testTag("wifi_direct_qr_card")
                    )
                }
            }
        }
    }
}

@Composable
private fun WifiDirectRadarCanvas(
    peers: List<WifiDirectPeer>,
    selectedPeerId: String?,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh

    val transition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_deg"
    )

    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, outline),
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = (minOf(size.width, size.height) * 0.44f).coerceAtLeast(24f)

            // Concentric proximity rings
            listOf(0.34f, 0.67f, 1.0f).forEach { ratio ->
                drawCircle(
                    color = outline.copy(alpha = 0.7f),
                    radius = maxRadius * ratio,
                    center = center,
                    style = Stroke(width = 2f)
                )
            }

            // Crosshair axes
            drawLine(
                color = outline.copy(alpha = 0.4f),
                start = Offset(center.x - maxRadius, center.y),
                end = Offset(center.x + maxRadius, center.y),
                strokeWidth = 1.5f
            )
            drawLine(
                color = outline.copy(alpha = 0.4f),
                start = Offset(center.x, center.y - maxRadius),
                end = Offset(center.x, center.y + maxRadius),
                strokeWidth = 1.5f
            )

            // Rotating sweep arc when active
            if (isActive) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.75f to Color.Transparent,
                        1.0f to primary.copy(alpha = 0.42f),
                        center = center
                    ),
                    startAngle = sweepAngle - 75f,
                    sweepAngle = 75f,
                    useCenter = true,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = androidx.compose.ui.geometry.Size(maxRadius * 2f, maxRadius * 2f)
                )
            }

            // Center host dot
            drawCircle(color = primary, radius = 9f, center = center)

            // Discovered peer dots placed by distance & index angle
            peers.forEachIndexed { idx, peer ->
                val angleRad = Math.toRadians((idx * 122.0) - 35.0)
                val normDist = (peer.distanceMeters / 3.5f).coerceIn(0.28f, 0.92f)
                val px = center.x + (cos(angleRad) * maxRadius * normDist).toFloat()
                val py = center.y + (sin(angleRad) * maxRadius * normDist).toFloat()
                val selected = peer.id == selectedPeerId
                if (selected) {
                    drawLine(
                        color = primary.copy(alpha = 0.65f),
                        start = center,
                        end = Offset(px, py),
                        strokeWidth = 3f
                    )
                    drawCircle(color = primary.copy(alpha = 0.28f), radius = 17f, center = Offset(px, py))
                }
                drawCircle(
                    color = if (selected) primary else secondary,
                    radius = if (selected) 9f else 7f,
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
private fun WifiDirectSpeedSparkline(
    samples: List<Float>,
    maxScale: Float,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant

    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, outline),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                if (samples.size < 2) {
                    drawLine(
                        color = outline.copy(alpha = 0.6f),
                        start = Offset(0f, size.height * 0.7f),
                        end = Offset(size.width, size.height * 0.7f),
                        strokeWidth = 3f
                    )
                    return@Canvas
                }
                val safeMax = maxScale.coerceAtLeast(10f)
                val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
                val linePath = Path()
                val fillPath = Path()

                samples.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val ratio = (value / safeMax).coerceIn(0.05f, 1f)
                    val y = size.height * (1f - ratio)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo((samples.size - 1) * stepX, size.height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(primary.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
                drawPath(
                    path = linePath,
                    color = primary,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Graf Kelajuan Masa Nyata (MB/s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SpeedKpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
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
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WifiDirectItemRow(item: WifiDirectItemProgress) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (item.status == "MENGHANTAR") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FileTypeBadge(fileName = item.name, isDirectory = item.isDirectory)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${FormatUtils.formatBytes(item.transferredBytes)} / ${FormatUtils.formatBytes(item.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.status == "SELESAI") {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selesai",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    MonoBadge(text = item.status)
                }
            }
            LinearProgressIndicator(
                progress = { item.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
    }
}
