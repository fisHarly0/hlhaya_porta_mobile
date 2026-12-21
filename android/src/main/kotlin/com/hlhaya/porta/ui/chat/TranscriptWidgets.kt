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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.CursorMark
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import kotlinx.coroutines.delay

/**
 * DeepSeek / ChatGPT-style initial reasoning pill displayed immediately after the user bubble
 * pops into the transcript while awaiting the first thought or answer token.
 */
@Composable
internal fun ThinkingStatusPill(
    elapsedSeconds: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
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
        horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
        modifier = modifier
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .graphicsLayer { alpha = dotAlpha }
                .clip(CircleShape)
                .background(colors.copper),
        )
        Text(
            text = if (elapsedSeconds > 0) "正在思考 · ${elapsedSeconds}s" else "思考中…",
            color = colors.copperText,
            style = PortaType.caption.tnum(),
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun ThoughtCard(
    label: String,
    text: String,
    streaming: Boolean,
    autoCollapseOnFinish: Boolean = false,
) {
    val colors = LocalPortaColors.current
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
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
            .animateContentSize(animationSpec = motion.enterSpring())
            .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
            .clickable(role = Role.Button) {
                PortaHaptics.tick(view)
                userToggled = true
                expanded = !expanded
            }
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
                modifier = Modifier.weight(1f),
            ) {
                if (streaming) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .graphicsLayer { alpha = dotAlpha }
                            .clip(CircleShape)
                            .background(colors.copper),
                    )
                    Text(
                        text = label,
                        color = colors.copperText,
                        style = PortaType.caption.tnum(),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (!expanded && preview.isNotBlank()) {
                        Text(
                            text = preview,
                            color = colors.subText.copy(alpha = 0.78f),
                            style = PortaType.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = colors.copper, modifier = Modifier.size(15.dp))
                    Text(
                        text = label,
                        color = colors.text,
                        style = PortaType.caption.tnum(),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (!expanded && preview.isNotBlank()) {
                        Text(
                            text = preview,
                            color = colors.subText.copy(alpha = 0.78f),
                            style = PortaType.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起思考" else "展开思考",
                tint = colors.subText,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronRot },
            )
        }
        if (expanded) {
            Spacer(Modifier.height(PortaSpacing.space2))
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(1.dp))
                        .background(if (streaming) colors.copper.copy(alpha = 0.65f) else colors.hairline),
                )
                Text(
                    text = text,
                    color = colors.subText,
                    style = PortaType.caption,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun ReplyActionChip(
    icon: ImageVector,
    desc: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(PortaSpacing.touchTarget)
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = null,
                role = Role.Button,
            ) {
                PortaHaptics.tick(view)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .portaPressScale(src, 0.88f)
                .clip(CircleShape)
                .indication(src, PortaLiquidIndication(colors.isDark)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = desc,
                tint = if (enabled) colors.subText else colors.subText.copy(alpha = 0.3f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Strips the redundant `[图片] ` history prefix once the image itself is rendered above the caption. */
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
    StudioDialog(onDismiss = onDismiss) {
        Text("图片预览", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp, max = 420.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceSunken),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "已发送图片大图预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        StudioPillButton("关闭", primary = true, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}

@Composable
internal fun PendingUserTurnBubble(content: String, photo: ImageBitmap? = null) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val progress = remember { Animatable(if (motion.enabled) 0f else 1f) }
    LaunchedEffect(content) {
        if (motion.enabled) {
            progress.snapTo(0f)
            progress.animateTo(1f, motion.enterSpring())
        } else {
            progress.snapTo(1f)
        }
    }
    val liftPx = with(density) { 14.dp.toPx() }
    val bubbleShape = RoundedCornerShape(
        topStart = PortaSpacing.radiusL,
        topEnd = PortaSpacing.radiusL,
        bottomStart = PortaSpacing.radiusL,
        bottomEnd = PortaSpacing.space1,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PortaSpacing.space4)
            .graphicsLayer {
                val p = progress.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * liftPx
                val s = 0.96f + 0.04f * p
                scaleX = s
                scaleY = s
            },
        horizontalAlignment = Alignment.End,
    ) {
        if (photo != null) {
            val caption = formatUserBubbleText(content, true)
            Image(
                bitmap = photo,
                contentDescription = "正在发送的图片",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .heightIn(min = 96.dp, max = 220.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(PortaSpacing.hairline, colors.hairline, RoundedCornerShape(14.dp)),
            )
            if (caption.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .clip(bubbleShape)
                        .background(colors.panelHi)
                        .border(PortaSpacing.hairline, colors.hairline, bubbleShape)
                        .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                ) {
                    Text(text = caption, color = colors.text, style = PortaType.body)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(bubbleShape)
                    .background(colors.panelHi)
                    .border(PortaSpacing.hairline, colors.hairline, bubbleShape)
                    .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
            ) {
                Text(
                    text = content,
                    color = colors.text,
                    style = PortaType.body,
                )
            }
        }
    }
}

@Composable
internal fun LiveAssistantBlock(
    turnKey: Int,
    modelName: String,
    thought: String,
    stream: String,
    onOpenCodeViewer: (String, String) -> Unit,
    onCopyFeedback: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val stillThinking = stream.isEmpty()
    var elapsedSeconds by remember(turnKey) { mutableIntStateOf(0) }
    LaunchedEffect(turnKey, stillThinking) {
        while (stillThinking) {
            delay(1000L)
            elapsedSeconds++
        }
    }
    val pulse = if (motion.enabled) {
        val inf = rememberInfiniteTransition(label = "stream_pulse")
        inf.animateFloat(
            initialValue = 0.62f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(920), RepeatMode.Reverse),
            label = "pulse_alpha",
        ).value
    } else 1f

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.space4)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
            modifier = Modifier.padding(bottom = PortaSpacing.space2),
        ) {
            PortaMarkStatic(
                alpha = pulse,
                modifier = Modifier.size(16.dp).graphicsLayer {
                    val s = 0.95f + 0.08f * ((pulse - 0.62f) / 0.38f)
                    scaleX = s; scaleY = s
                },
            )
            Text(text = "PORTA", color = colors.subText, style = PortaType.monoMicro)
            if (modelName.isNotBlank()) {
                Text("· $modelName", color = colors.subText.copy(alpha = 0.78f), style = PortaType.caption, maxLines = 1)
            }
        }
        if (thought.isEmpty() && stream.isEmpty()) {
            ThinkingStatusPill(elapsedSeconds = elapsedSeconds)
        } else {
            if (thought.isNotBlank()) {
                val thoughtLabel = when {
                    stillThinking && elapsedSeconds > 0 -> "正在思考 · ${elapsedSeconds}s"
                    stillThinking -> "正在思考…"
                    elapsedSeconds > 0 -> "已深度思考（用时 ${elapsedSeconds}s）"
                    else -> "已完成思考"
                }
                ThoughtCard(
                    label = thoughtLabel,
                    text = thought,
                    streaming = stillThinking,
                    autoCollapseOnFinish = true,
                )
                if (stream.isNotBlank()) {
                    Spacer(Modifier.height(PortaSpacing.space3))
                }
            }
            if (stream.isNotBlank()) {
                RichMessageBody(
                    markdown = stream,
                    streaming = true,
                    onOpenCodeViewer = onOpenCodeViewer,
                    onCopyFeedback = onCopyFeedback,
                )
                Spacer(Modifier.height(PortaSpacing.space1))
                CursorMark(color = colors.accent)
            }
        }
    }
}
