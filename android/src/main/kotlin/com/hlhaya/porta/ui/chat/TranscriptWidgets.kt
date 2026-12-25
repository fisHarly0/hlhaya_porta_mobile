package com.hlhaya.porta.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.CursorMark
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import kotlinx.coroutines.delay

/**
 * Editorial model header above assistant replies:
 * 16dp Porta hexagonal mark + `PORTA` + short model display name (+ optional live streaming elapsed timer).
 */
@Composable
internal fun AssistantModelHeader(
    modelName: String,
    elapsedSeconds: Int = 0,
    streaming: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val prettyModel = remember(modelName) { ModelCatalog.shortName(modelName) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier.padding(bottom = 8.dp),
    ) {
        PortaMarkStatic(modifier = Modifier.size(16.dp))
        Text(
            text = "PORTA",
            color = colors.textSecondary,
            style = PortaType.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (prettyModel.isNotBlank()) {
            Text(
                text = "· $prettyModel",
                color = colors.textSecondary.copy(alpha = 0.85f),
                style = PortaType.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (streaming && elapsedSeconds > 0) {
            Text(
                text = "${elapsedSeconds}s",
                color = colors.primary,
                style = PortaType.labelSmall.tnum(),
            )
        }
    }
}

/**
 * Card-style initial reasoning pill shown while awaiting the first thought or answer token.
 */
@Composable
internal fun ThinkingStatusPill(
    elapsedSeconds: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val motion = LocalPortaMotion.current
    val dotAlpha = if (motion.enabled) {
        val inf = rememberInfiniteTransition(label = "thinking_pill_pulse")
        inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
            label = "thinking_dot_alpha",
        ).value
    } else 1f

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(shapes.l)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .graphicsLayer { alpha = dotAlpha }
                .clip(CircleShape)
                .background(colors.money),
        )
        Text(
            text = if (elapsedSeconds > 0) "正在思考 · ${elapsedSeconds}s" else "思考中…",
            color = colors.money,
            style = PortaType.labelLarge.tnum(),
        )
    }
}

/**
 * Card-style collapsible thinking box:
 * - Frameless 20dp `surface` card in Day / Night / Custom; sharp 0dp `1dp` phosphor-bordered card in Terminal.
 * - Shows a single-line live preview when collapsed, and a left accent rail when expanded.
 */
@Composable
internal fun ThoughtCard(
    label: String,
    text: String,
    streaming: Boolean,
    autoCollapseOnFinish: Boolean = false,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    var userToggled by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(streaming) }
    LaunchedEffect(streaming, autoCollapseOnFinish) {
        if (streaming && !userToggled) {
            expanded = true
        } else if (!streaming && autoCollapseOnFinish && !userToggled) {
            expanded = false
        }
    }
    val chevronRot by animateFloatAsState(if (expanded) 180f else 0f, motion.springSnap(), label = "thought_rot")
    val preview = remember(text, streaming) {
        if (streaming) text.lines().lastOrNull { it.isNotBlank() }?.trim().orEmpty()
        else text.replace('\n', ' ').trim()
    }
    val dotAlpha = if (streaming && motion.enabled) {
        val inf = rememberInfiniteTransition(label = "thought_stream_dot")
        inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(760), RepeatMode.Reverse),
            label = "thought_dot",
        ).value
    } else 1f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier
            )
            .animateContentSize(animationSpec = motion.enterSpring())
            .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
            .clickable(role = Role.Button) {
                PortaHaptics.tick(view)
                userToggled = true
                expanded = !expanded
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .clip(CircleShape)
                        .background(if (streaming) colors.money else colors.primary),
                )
                Text(
                    text = label,
                    color = if (streaming) colors.money else colors.text,
                    style = PortaType.labelLarge.tnum(),
                    fontWeight = FontWeight.SemiBold,
                )
                if (!expanded && preview.isNotBlank()) {
                    Text(
                        text = preview,
                        color = colors.textTertiary,
                        style = PortaType.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "收起思考" else "展开思考",
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronRot },
            )
        }
        if (expanded && text.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(shapes.full)
                        .background(colors.primary.copy(alpha = 0.45f)),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = text.trim(),
                    color = colors.textSecondary,
                    style = PortaType.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Tactile capsule action chip below assistant replies:
 * Rounded pill in Day / Night / Custom; sharp 0dp wireframe chip in Terminal.
 */
@Composable
internal fun ReplyActionChip(
    icon: ImageVector,
    desc: String,
    label: String = "",
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    val hasBorder = colors.primaryFillBorder != Color.Transparent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .portaPressScale(src, 0.95f)
            .clip(shapes.button)
            .background(colors.surface)
            .then(
                if (hasBorder) Modifier.border(1.dp, colors.outline, shapes.button) else Modifier
            )
            .semantics { contentDescription = desc }
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = indication,
                role = Role.Button,
            ) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = if (label.isNotBlank()) 11.dp else 10.dp, vertical = 6.dp),
    ) {
        val fg = if (enabled) colors.textSecondary else colors.textTertiary.copy(alpha = 0.38f)
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        if (label.isNotBlank()) {
            Text(text = label, color = fg, style = PortaType.labelMedium, maxLines = 1)
        }
    }
}

fun formatUserBubbleText(rawContent: String, hasDisplayedPhoto: Boolean): String {
    if (!hasDisplayedPhoto) return rawContent
    if (rawContent == "[图片] 识别图片") return ""
    return if (rawContent.startsWith("[图片] ")) rawContent.removePrefix("[图片] ").trim() else rawContent
}

@Composable
internal fun SentPhotoPreviewDialog(
    bitmap: ImageBitmap,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    StudioDialog(onDismiss = onDismiss) {
        Text("图片预览", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp, max = 420.dp)
                .clip(shapes.m)
                .background(colors.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "已发送图片大图预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        PortaButton("关闭", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}

@Composable
internal fun PendingUserTurnBubble(content: String, photo: ImageBitmap? = null) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val hasBorder = colors.primaryFillBorder != Color.Transparent
    val animateBubble = motion.enabled && !motion.isStepStyle
    val progress = remember { Animatable(if (animateBubble) 0f else 1f) }
    LaunchedEffect(content) {
        if (animateBubble) {
            progress.snapTo(0f)
            progress.animateTo(1f, motion.enterSpring())
        } else {
            progress.snapTo(1f)
        }
    }
    val liftPx = with(density) { 14.dp.toPx() }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PortaSpacing.gutter)
            .graphicsLayer {
                val p = progress.value
                val s = 0.94f + 0.06f * p.coerceIn(0f, 1.06f)
                transformOrigin = TransformOrigin(1f, 1f)
                alpha = p.coerceIn(0f, 1f)
                scaleX = s
                scaleY = s
                translationY = (1f - p) * liftPx
            },
        contentAlignment = Alignment.CenterEnd,
    ) {
        val maxBubbleWidth = maxWidth * 0.80f
        Column(horizontalAlignment = Alignment.End) {
            if (photo != null) {
                val caption = formatUserBubbleText(content, true)
                Image(
                    bitmap = photo,
                    contentDescription = "正在发送的图片",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .heightIn(min = 96.dp, max = 220.dp)
                        .clip(shapes.s)
                        .border(1.dp, colors.outline, shapes.s),
                )
                if (caption.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .widthIn(max = maxBubbleWidth)
                            .clip(shapes.userBubble)
                            .background(colors.surfaceContainer)
                            .then(if (hasBorder) Modifier.border(1.dp, colors.outline, shapes.userBubble) else Modifier)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(text = caption, color = colors.text, style = PortaType.bodyLarge)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .widthIn(max = maxBubbleWidth)
                        .clip(shapes.userBubble)
                        .background(colors.surfaceContainer)
                        .then(if (hasBorder) Modifier.border(1.dp, colors.outline, shapes.userBubble) else Modifier)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(text = content, color = colors.text, style = PortaType.bodyLarge)
                }
            }
        }
    }
}

@Composable
internal fun LiveAssistantBlock(
    turnKey: Int,
    modelName: String = "",
    thought: String,
    stream: String,
    turnStartedMs: Long = 0L,
    onOpenCodeViewer: (String, String) -> Unit,
    onCopyFeedback: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val stillThinking = stream.isEmpty()
    var elapsedSeconds by remember(turnKey, turnStartedMs) {
        mutableIntStateOf(
            if (turnStartedMs > 0L) ((System.currentTimeMillis() - turnStartedMs) / 1000L).toInt().coerceAtLeast(0) else 0
        )
    }
    LaunchedEffect(turnKey, stillThinking, turnStartedMs) {
        while (stillThinking) {
            delay(1000L)
            elapsedSeconds = if (turnStartedMs > 0L) {
                ((System.currentTimeMillis() - turnStartedMs) / 1000L).toInt().coerceAtLeast(elapsedSeconds + 1)
            } else {
                elapsedSeconds + 1
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.gutter)) {
        AssistantModelHeader(
            modelName = modelName,
            elapsedSeconds = elapsedSeconds,
            streaming = true,
        )
        if (thought.isEmpty() && stream.isEmpty()) {
            ThinkingStatusPill(elapsedSeconds = elapsedSeconds)
        } else {
            if (thought.isNotBlank()) {
                val thoughtLabel = when {
                    stillThinking && elapsedSeconds > 0 -> "正在思考 · ${elapsedSeconds}s"
                    stillThinking -> "思考中…"
                    elapsedSeconds > 0 -> "思考过程 · ${elapsedSeconds}s"
                    else -> "思考过程"
                }
                ThoughtCard(
                    label = thoughtLabel,
                    text = thought,
                    streaming = stillThinking,
                    autoCollapseOnFinish = true,
                )
                if (stream.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                }
            }
            if (stream.isNotBlank()) {
                RichMessageBody(
                    markdown = stream,
                    streaming = true,
                    onOpenCodeViewer = onOpenCodeViewer,
                    onCopyFeedback = onCopyFeedback,
                )
                Spacer(Modifier.height(4.dp))
                CursorMark(color = colors.primary)
            }
        }
    }
}
