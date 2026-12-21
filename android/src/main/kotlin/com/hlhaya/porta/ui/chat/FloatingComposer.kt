package com.hlhaya.porta.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.CursorMark
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import com.hlhaya.porta.ui.theme.portaGlassSurface
import dev.chrisbanes.haze.HazeState

/**
 * Floating frosted 2-tier editorial input island with dynamic multi-line fullscreen studio trigger.
 */
@Composable
fun FloatingComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    hint: String,
    generating: Boolean,
    hasPhoto: Boolean,
    photoPreview: ImageBitmap? = null,
    reasoningEffort: String,
    extended: Boolean,
    extract: Boolean,
    hazeState: HazeState?,
    onRemovePhoto: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenThinkingEffort: () -> Unit,
    onOpenFullScreen: () -> Unit,
    onOpenContext: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    var lineCount by remember { mutableIntStateOf(1) }
    var showPhotoDialog by remember(hasPhoto) { mutableStateOf(false) }
    val showExpand = lineCount >= 2 || draft.contains('\n') || draft.length >= 36
    val canSend = (draft.isNotBlank() || hasPhoto) && !generating
    val placeholderText = if (hasPhoto && draft.isEmpty()) "输入问题，或直接发送图片识别…" else hint
    val islandShape = RoundedCornerShape(26.dp)

    val bottomScrim = remember(colors.bg) {
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.34f to colors.bg.copy(alpha = 0.78f),
            0.74f to colors.bg.copy(alpha = 0.97f),
            1.00f to colors.bg,
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(bottomScrim)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .portaGlassSurface(shape = islandShape, hazeState = hazeState, alpha = 0.84f, elevation = 14.dp)
                .animateContentSize(motion.enterSpring())
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
        ) {
            // Optional attachment / context strip
            AnimatedVisibility(
                visible = hasPhoto || extended || extract,
                enter = fadeIn(motion.enterSpring()) + expandVertically(motion.enterSpring()),
                exit = fadeOut(motion.exitTween()) + shrinkVertically(motion.exitTween()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasPhoto) {
                        Box(modifier = Modifier.size(56.dp)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accentSoft)
                                    .border(PortaSpacing.hairline, colors.hairline, RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button) { PortaHaptics.tick(view); showPhotoDialog = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (photoPreview != null) {
                                    Image(
                                        bitmap = photoPreview,
                                        contentDescription = "已选图片预览",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Rounded.Image, "已选图片", tint = colors.accent, modifier = Modifier.size(22.dp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable(role = Role.Button) { PortaHaptics.tick(view); showPhotoDialog = false; onRemovePhoto() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, "移除图片", tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                    if (extended) {
                        StudioBadge(
                            "64 轮长上下文",
                            fg = colors.copperText,
                            bg = colors.copperSoft,
                            modifier = Modifier.clickable { onOpenContext() },
                        )
                    }
                    if (extract) {
                        StudioBadge(
                            "短摘已开",
                            fg = colors.accent,
                            bg = colors.accentSoft,
                            modifier = Modifier.clickable { onOpenContext() },
                        )
                    }
                }
            }

            // Tier 1: Full-width transparent editor + animated top-right fullscreen expand button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 4.dp, bottom = 6.dp, end = 4.dp),
                ) {
                    if (draft.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(placeholderText, color = colors.subText, style = PortaType.body)
                            if (!generating) {
                                Spacer(Modifier.width(2.dp))
                                CursorMark(color = colors.accent.copy(alpha = 0.8f))
                            }
                        }
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = onDraftChange,
                        enabled = !generating,
                        minLines = 1,
                        maxLines = 5,
                        cursorBrush = SolidColor(colors.accent),
                        textStyle = PortaType.body.copy(color = colors.text),
                        onTextLayout = { layout -> lineCount = layout.lineCount.coerceAtLeast(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(PortaTags.INPUT),
                    )
                }

                AnimatedVisibility(
                    visible = showExpand && !generating,
                    enter = fadeIn(motion.enterSpring()) + scaleIn(initialScale = 0.8f, animationSpec = motion.enterSpring()),
                    exit = fadeOut(motion.exitTween()) + scaleOut(targetScale = 0.8f, animationSpec = motion.exitTween()),
                ) {
                    val expSrc = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(PortaSpacing.touchTarget)
                            .clickable(interactionSource = expSrc, indication = null, role = Role.Button) {
                                PortaHaptics.tick(view)
                                onOpenFullScreen()
                            }
                            .semantics { contentDescription = "展开全屏输入" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .portaPressScale(expSrc, 0.93f)
                                .clip(CircleShape)
                                .background(colors.panelHi)
                                .indication(expSrc, PortaLiquidIndication(colors.isDark)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.OpenInFull, null, tint = colors.icon, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Tier 2: Bottom action dock (+ tools, thinking effort, line/char chip, send/stop button)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space1),
                ) {
                    val plusSrc = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(PortaSpacing.touchTarget)
                            .clickable(interactionSource = plusSrc, indication = null, role = Role.Button) {
                                PortaHaptics.tick(view)
                                onOpenTools()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .portaPressScale(plusSrc, 0.93f)
                                .clip(CircleShape)
                                .background(colors.panelHi)
                                .indication(plusSrc, PortaLiquidIndication(colors.isDark)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, "工具与附件", tint = colors.icon, modifier = Modifier.size(20.dp))
                        }
                    }

                    val thinkSrc = remember { MutableInteractionSource() }
                    val thinkBg = when (reasoningEffort) {
                        "xhigh" -> colors.copperSoft
                        "low", "medium", "high" -> colors.accentSoft
                        else -> colors.panelHi
                    }
                    val thinkFg = when (reasoningEffort) {
                        "xhigh" -> colors.copperText
                        "low", "medium", "high" -> colors.accent
                        else -> colors.subText
                    }
                    val thinkIconTint = if (reasoningEffort == "xhigh") colors.copper else thinkFg
                    val thinkLabel = if (showExpand) {
                        when (reasoningEffort) {
                            "none" -> "关"
                            "low" -> "低"
                            "medium" -> "中"
                            "high" -> "高"
                            "xhigh" -> "极高"
                            else -> "自动"
                        }
                    } else {
                        when (reasoningEffort) {
                            "none" -> "不思考"
                            "low" -> "思考 · 低"
                            "medium" -> "思考 · 中"
                            "high" -> "思考 · 高"
                            "xhigh" -> "思考 · 极高"
                            else -> "思考 · 自动"
                        }
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = PortaSpacing.touchTarget)
                            .clickable(
                                enabled = !generating,
                                interactionSource = thinkSrc,
                                indication = null,
                                role = Role.Button,
                            ) {
                                PortaHaptics.tick(view)
                                onOpenThinkingEffort()
                            }
                            .semantics { contentDescription = "选择思考强度" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .portaPressScale(thinkSrc, 0.96f)
                                .clip(PortaSpacing.shapeFull)
                                .background(thinkBg)
                                .indication(thinkSrc, PortaLiquidIndication(colors.isDark))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Psychology, null, tint = thinkIconTint, modifier = Modifier.size(15.dp))
                            Text(
                                text = thinkLabel,
                                color = thinkFg,
                                style = PortaType.caption,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showExpand && !generating,
                        enter = fadeIn(motion.enterSpring()),
                        exit = fadeOut(motion.exitTween()),
                    ) {
                        val chipSrc = remember { MutableInteractionSource() }
                        val logicalLines = maxOf(lineCount, draft.count { it == '\n' } + 1)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .portaPressScale(chipSrc, 0.97f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.panelHi)
                                .clickable(interactionSource = chipSrc, indication = PortaLiquidIndication(colors.isDark)) {
                                    PortaHaptics.tick(view)
                                    onOpenFullScreen()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "$logicalLines 行 · ${draft.length} 字 · 全屏",
                                color = colors.subText,
                                style = PortaType.caption.tnum(),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Primary Send / Stop button — red Stop is shown strictly during active chat generation
                val sendSrc = remember { MutableInteractionSource() }
                val sendBg by animateColorAsState(
                    targetValue = when {
                        generating -> colors.error
                        canSend -> colors.accent
                        else -> colors.panelHi
                    },
                    animationSpec = motion.enterSpring(),
                    label = "sendBg",
                )
                val sendFg = when {
                    generating -> Color.White
                    canSend -> colors.onAccent
                    else -> colors.subText.copy(alpha = 0.6f)
                }
                Box(
                    modifier = Modifier
                        .size(PortaSpacing.touchTarget)
                        .testTag(PortaTags.SEND)
                        .clickable(
                            enabled = canSend || generating,
                            interactionSource = sendSrc,
                            indication = null,
                            role = Role.Button,
                        ) {
                            PortaHaptics.tap(view)
                            if (generating) onStop() else onSend()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .then(if (canSend || generating) Modifier.portaPressScale(sendSrc, 0.93f) else Modifier)
                            .clip(CircleShape)
                            .background(sendBg)
                            .indication(sendSrc, PortaLiquidIndication(isDark = true)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (generating) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                            contentDescription = if (generating) "停止回复" else "发送消息",
                            tint = sendFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    if (showPhotoDialog && hasPhoto) {
        StudioDialog(onDismiss = { showPhotoDialog = false }) {
            Text("图片预览", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 280.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceSunken),
                contentAlignment = Alignment.Center,
            ) {
                if (photoPreview != null) {
                    Image(
                        bitmap = photoPreview,
                        contentDescription = "已选图片大图预览",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    )
                } else {
                    Icon(Icons.Rounded.Image, "已选图片", tint = colors.accent, modifier = Modifier.size(36.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("移除图片", primary = false, modifier = Modifier.weight(1f)) {
                    showPhotoDialog = false
                    onRemovePhoto()
                }
                StudioPillButton("关闭", primary = true, modifier = Modifier.weight(1f)) {
                    showPhotoDialog = false
                }
            }
        }
    }
}
