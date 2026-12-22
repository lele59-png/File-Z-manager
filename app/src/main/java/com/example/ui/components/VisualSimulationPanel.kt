package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.simulator.SimLanguage
import com.example.data.simulator.SimRunResult
import com.example.data.simulator.VisualFlowStep
import com.example.data.simulator.VisualMemorySlot
import com.example.data.simulator.VisualStepKind
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSuccess
import com.example.ui.theme.ConsoleText
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualSimulationPanel(
    result: SimRunResult,
    modifier: Modifier = Modifier
) {
    val steps = result.visualSteps
    val langAccent = Color(result.language.colorHex)
    var activeIndex by remember(result.sourceName, result.linesOfCode, result.durationMs) {
        mutableIntStateOf(steps.lastIndex.coerceAtLeast(0))
    }
    var isPlaying by remember(result.sourceName, result.durationMs) {
        mutableStateOf(false)
    }

    LaunchedEffect(isPlaying, steps.size) {
        if (isPlaying && steps.isNotEmpty()) {
            if (activeIndex >= steps.lastIndex) {
                activeIndex = 0
            }
            while (isPlaying && activeIndex < steps.lastIndex) {
                delay(750L)
                activeIndex++
            }
            isPlaying = false
        }
    }

    val visibleOutputs = remember(steps, activeIndex) {
        steps.filter { it.index <= activeIndex && !it.outputText.isNullOrBlank() }
            .mapNotNull { it.outputText }
    }

    val activeMemory = remember(result.memorySlots, steps, activeIndex) {
        if (activeIndex >= steps.lastIndex) {
            result.memorySlots
        } else {
            val declaredNames = steps
                .filter { it.index <= activeIndex && it.varName != null }
                .mapNotNull { it.varName }
                .toSet()
            result.memorySlots.filter { it.name in declaredNames }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Playback Control Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, langAccent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = {
                        if (isPlaying) {
                            isPlaying = false
                        } else {
                            if (activeIndex >= steps.lastIndex) activeIndex = 0
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.testTag("visual_sim_play_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda simulasi" else "Main simulasi visual",
                        tint = langAccent
                    )
                }
                IconButton(
                    onClick = {
                        isPlaying = false
                        if (steps.isNotEmpty()) {
                            activeIndex = (activeIndex + 1).coerceAtMost(steps.lastIndex)
                        }
                    },
                    modifier = Modifier.testTag("visual_sim_step_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Langkah seterusnya"
                    )
                }
                IconButton(
                    onClick = {
                        isPlaying = false
                        activeIndex = 0
                    },
                    modifier = Modifier.testTag("visual_sim_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Ulang dari mula"
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = runtimeTitleFor(result.language),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (steps.isEmpty()) "0 langkah" else "Langkah ${activeIndex + 1} / ${steps.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = langAccent
                    )
                }
                MonoBadge(text = result.language.shortBadge)
            }
        }

        // Language-Specific Visual Runtime Frame
        LanguageVisualFrame(
            result = result,
            langAccent = langAccent,
            visibleOutputs = visibleOutputs,
            activeMemory = activeMemory
        )

        // Interactive Flow Execution Graph
        if (steps.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountTree,
                            contentDescription = null,
                            tint = langAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ALIRAN EKSEKUSI (${steps.size} LANGKAH)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    steps.forEachIndexed { idx, step ->
                        VisualFlowNodeRow(
                            step = step,
                            isFirst = idx == 0,
                            isLast = idx == steps.lastIndex,
                            isReached = idx <= activeIndex,
                            isActive = idx == activeIndex,
                            accent = langAccent,
                            onClick = {
                                isPlaying = false
                                activeIndex = idx
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageVisualFrame(
    result: SimRunResult,
    langAccent: Color,
    visibleOutputs: List<String>,
    activeMemory: List<VisualMemorySlot>
) {
    Surface(
        color = ConsoleBackground,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ConsoleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Window Traffic-light Title Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFE53935)))
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFFB547)))
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF2D8A5A)))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${runtimeFrameLabel(result.language)} · ${result.sourceName}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = ConsoleText.copy(alpha = 0.78f)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // HTML DOM Visual Pills OR Memory Register Slots
            if (result.language == SimLanguage.HTML && result.domTags.isNotEmpty()) {
                Text(
                    text = "Struktur DOM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = langAccent
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    result.domTags.forEach { tag ->
                        MonoBadge(
                            text = tag,
                            containerColor = langAccent.copy(alpha = 0.16f),
                            contentColor = ConsoleText,
                            borderColor = langAccent.copy(alpha = 0.45f)
                        )
                    }
                }
            } else if (activeMemory.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = langAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = memoryHeaderFor(result.language),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = langAccent
                        )
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeMemory.forEach { slot ->
                        Surface(
                            color = Color(0xFF17171B),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (slot.isMutable) Color(0xFFFF9E64).copy(alpha = 0.55f)
                                else langAccent.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${slot.typeLabel} ${slot.name}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (slot.isMutable) Color(0xFFFFB88A) else langAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = " = ${slot.value}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = ConsoleText
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Progressive Output Screen
            Surface(
                color = Color(0xFF040406),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ConsoleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (result.language == SimLanguage.PYTHON) ">>> Output REPL" else "$ Output Visual",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = ConsoleSuccess,
                            fontSize = 10.sp
                        )
                    )
                    if (visibleOutputs.isEmpty()) {
                        Text(
                            text = "(Tekan Play / Next untuk melihat output mengalir langkah demi langkah)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = ConsoleText.copy(alpha = 0.55f)
                            )
                        )
                    } else {
                        visibleOutputs.forEach { out ->
                            Text(
                                text = out,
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

@Composable
private fun VisualFlowNodeRow(
    step: VisualFlowStep,
    isFirst: Boolean,
    isLast: Boolean,
    isReached: Boolean,
    isActive: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val nodeColor by animateColorAsState(
        targetValue = when {
            isActive -> accent
            isReached -> accent.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "flow_node_color"
    )
    val lineColor = if (isReached) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
    val icon = iconForStep(step.kind)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clickable(onClick = onClick)
    ) {
        // Vertical Connector + Glowing Circle Node
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight()
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f
                if (!isFirst) {
                    drawLine(
                        color = lineColor,
                        start = Offset(centerX, 0f),
                        end = Offset(centerX, centerY - 12.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                if (!isLast) {
                    drawLine(
                        color = lineColor,
                        start = Offset(centerX, centerY + 12.dp.toPx()),
                        end = Offset(centerX, size.height),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                if (isActive) {
                    drawCircle(
                        color = accent.copy(alpha = 0.25f),
                        radius = 15.dp.toPx(),
                        center = Offset(centerX, centerY)
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(nodeColor)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isReached) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Step Detail Pill Card
        Surface(
            color = if (isActive) {
                accent.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) accent else MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = step.detail,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                step.line?.let { line ->
                    Text(
                        text = "L$line",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    }
}

private fun iconForStep(kind: VisualStepKind): ImageVector = when (kind) {
    VisualStepKind.START -> Icons.Rounded.PlayArrow
    VisualStepKind.IMPORT -> Icons.Rounded.AccountTree
    VisualStepKind.DECLARE_VAR -> Icons.Rounded.Memory
    VisualStepKind.DECLARE_FUNC -> Icons.Rounded.Code
    VisualStepKind.LOOP_BRANCH -> Icons.Rounded.Loop
    VisualStepKind.OUTPUT -> Icons.Rounded.Terminal
    VisualStepKind.END -> Icons.Rounded.CheckCircle
}

private fun runtimeTitleFor(language: SimLanguage): String = when (language) {
    SimLanguage.CSHARP -> "Visual .NET CLR"
    SimLanguage.PYTHON -> "Visual Python REPL"
    SimLanguage.RUST -> "Visual Cargo / Ownership"
    SimLanguage.KOTLIN -> "Visual Kotlin Runtime"
    SimLanguage.HTML -> "Visual DOM Tree"
    SimLanguage.JAVASCRIPT -> "Visual JS Event Loop"
    SimLanguage.JAVA -> "Visual JVM Heap"
}

private fun runtimeFrameLabel(language: SimLanguage): String = when (language) {
    SimLanguage.CSHARP -> "dotnet run"
    SimLanguage.PYTHON -> "python3"
    SimLanguage.RUST -> "cargo run"
    SimLanguage.KOTLIN -> "kotlinc"
    SimLanguage.HTML -> "DOM Inspector"
    SimLanguage.JAVASCRIPT -> "node / browser"
    SimLanguage.JAVA -> "java Main"
}

private fun memoryHeaderFor(language: SimLanguage): String = when (language) {
    SimLanguage.CSHARP -> "CLR Managed Variables"
    SimLanguage.PYTHON -> "Python Namespace (locals)"
    SimLanguage.RUST -> "Ownership & Bindings (let / mut)"
    SimLanguage.KOTLIN -> "Kotlin Values (val / var)"
    SimLanguage.HTML -> "DOM Nodes"
    SimLanguage.JAVASCRIPT -> "JS Heap Scope (const / let / var)"
    SimLanguage.JAVA -> "JVM Stack & Fields"
}
