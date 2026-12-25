package com.hlhaya.porta.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.InterruptedTurn
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.tnum

/** Gap between the sent bubble landing and the assistant thinking block appearing (DESIGN.md §5). */
internal const val LIVE_REVEAL_DELAY_MS = 320L

/** Soft rise-and-fade entrance for the live assistant block in Studio; instant flash in Terminal (DESIGN.md §5). */
@Composable
internal fun LiveAssistantEntrance(content: @Composable () -> Unit) {
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val animateRise = motion.enabled && !motion.isStepStyle
    val p = remember { Animatable(if (animateRise) 0f else 1f) }
    LaunchedEffect(Unit) { if (animateRise) p.animateTo(1f, motion.enterSpring()) }
    val rise = with(density) { 8.dp.toPx() }
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = p.value.coerceIn(0f, 1f)
                translationY = (1f - p.value) * rise
            },
    ) {
        content()
    }
}

/**
 * Compact strip rendered inside FloatingComposer showing queued follow-up messages (DESIGN.md §7.3).
 */
@Composable
internal fun QueuedMessagesStrip(
    queued: List<String>,
    paused: Boolean,
    generating: Boolean,
    onSendNow: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onResume: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    if (queued.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(shapes.s)
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outline, shapes.s)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (paused) "排队消息（${queued.size}）· 已暂停" else "排队消息（${queued.size}）",
                color = if (paused) colors.warning else colors.primary,
                style = PortaType.labelMedium.tnum(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (paused && !generating) {
                    Text(
                        "继续发送",
                        color = colors.primary,
                        style = PortaType.labelMedium,
                        modifier = Modifier.clickable { onResume() },
                    )
                }
                Text(
                    "清空",
                    color = colors.textSecondary,
                    style = PortaType.labelMedium,
                    modifier = Modifier.clickable { onClear() },
                )
            }
        }
        queued.take(4).forEachIndexed { idx, msg ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = msg.replace('\n', ' '),
                    color = colors.text,
                    style = PortaType.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!generating) {
                    Text(
                        "立即发送",
                        color = colors.primary,
                        style = PortaType.labelMedium,
                        modifier = Modifier.clickable { onSendNow(idx) },
                    )
                }
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "移除排队消息",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp).clickable { onRemove(idx) },
                )
            }
        }
        if (queued.size > 4) {
            Text("还有 ${queued.size - 4} 条待发送", color = colors.textSecondary, style = PortaType.bodySmall)
        }
    }
}

/**
 * Inline interrupted-turn recovery block with preserved partial reply and continue action (DESIGN.md §6.6 & §7.2).
 */
@Composable
internal fun InterruptedTurnCard(
    turn: InterruptedTurn,
    busy: Boolean,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
    onCopyFeedback: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val sec = (turn.elapsedMs / 1000L).coerceAtLeast(0L)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PortaSpacing.gutter),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (turn.text.isNotBlank()) {
            Text(
                text = turn.text,
                color = colors.text,
                style = PortaType.bodyLarge,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.m)
                .background(colors.dangerContainer)
                .then(
                    if (colors.primaryFillBorder != Color.Transparent) {
                        Modifier.border(1.dp, colors.danger, shapes.m)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = colors.danger, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (sec > 0L) "回复已中断（${sec}s），已保留上文，点继续生成" else "回复已中断，已保留上文，点继续生成",
                        color = colors.text,
                        style = PortaType.bodyMedium.tnum(),
                    )
                }
                if (turn.text.isNotBlank()) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "复制已生成内容",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp).clickable {
                            copyPlainText(context, turn.text)
                            onCopyFeedback("已复制已生成内容")
                        },
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PortaButton(
                    text = "继续生成",
                    onClick = onContinue,
                    variant = PortaButtonVariant.TONAL,
                    enabled = !busy,
                )
                StudioTextButton(text = "丢弃", onClick = onDismiss)
            }
        }
    }
}
