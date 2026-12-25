package com.hlhaya.porta.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.portaGlassSurface
import dev.chrisbanes.haze.HazeState

/**
 * Single-capsule floating input island (DESIGN.md §7.3):
 * - `surfaceContainerHigh` (frosted Haze when scrolled content is underneath), `xl` (28dp) shape, min 52dp, max 6 lines, 12dp outer horizontal margin.
 * - Left: `+` icon button opening tools bottom sheet.
 * - Center: `bodyLarge` editor with placeholder `"给 Porta 发消息"`.
 * - Right: 36dp circular send button (`primary` + white upward arrow; empty -> `surfaceContainer` + `textTertiary`; generating -> `text` solid fill + square stop icon, never red).
 * - Thinking effort & context chips sit quietly beneath the input row; attachments & queued items appear inside the top of the island.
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
    queued: List<String> = emptyList(),
    queuePaused: Boolean = false,
    onQueue: (String) -> Unit = {},
    onSendQueuedNow: (Int) -> Unit = {},
    onRemoveQueued: (Int) -> Unit = {},
    onResumeQueued: () -> Unit = {},
    onClearQueued: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val shapes = spec.shapes
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    var lineCount by remember { mutableIntStateOf(1) }
    var showPhotoDialog by remember(hasPhoto) { mutableStateOf(false) }
    val showExpand = lineCount >= 3 || draft.contains('\n') || draft.length >= 48
    val canSend = (draft.isNotBlank() || hasPhoto) && !generating
    val placeholderText = if (hasPhoto && draft.isEmpty()) "输入问题，或直接发送图片" else hint
    val hasPrimaryOutline = colors.primaryFillBorder != Color.Transparent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .portaGlassSurface(
                    shape = shapes.xl,
                    hazeState = hazeState,
                    alpha = 0.88f,
                    elevation = 4.dp,
                    surfaceOverride = colors.surfaceContainerHigh,
                )
                .animateContentSize(motion.enterSpring())
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            QueuedMessagesStrip(
                queued = queued,
                paused = queuePaused,
                generating = generating,
                onSendNow = onSendQueuedNow,
                onRemove = onRemoveQueued,
                onResume = onResumeQueued,
                onClear = onClearQueued,
            )

            // Attachment preview inside top of island (56dp thumbnail)
            AnimatedVisibility(
                visible = hasPhoto,
                enter = fadeIn(motion.enterSpring()) + expandVertically(motion.enterSpring()),
                exit = fadeOut(motion.exitTween()) + shrinkVertically(motion.exitTween()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(60.dp)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .size(56.dp)
                                .clip(shapes.s)
                                .background(colors.surfaceContainer)
                                .border(1.dp, colors.outline, shapes.s)
                                .clickable(role = Role.Button) {
                                    PortaHaptics.tick(view)
                                    showPhotoDialog = true
                                },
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
                                Icon(Icons.Rounded.Image, "已选图片", tint = colors.primary, modifier = Modifier.size(22.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(colors.text)
                                .clickable(role = Role.Button) {
                                    PortaHaptics.tick(view)
                                    showPhotoDialog = false
                                    onRemovePhoto()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "移除图片", tint = colors.bg, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }

            // Primary input capsule row: [+] [Input] [Expand?] [Queue?] [Send/Stop]
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                // Left `+` icon button
                val plusSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clickable(interactionSource = plusSrc, indication = null, role = Role.Button) {
                            PortaHaptics.tick(view)
                            onOpenTools()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .portaPressScale(plusSrc, 0.95f)
                            .clip(CircleShape)
                            .background(colors.surfaceContainer)
                            .indication(plusSrc, PortaLiquidIndication(colors.isDark, colors.pressOverlay)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "工具与附件",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Center input field (max 6 lines)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = placeholderText,
                            color = colors.textTertiary,
                            style = PortaType.bodyLarge,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = onDraftChange,
                        enabled = true,
                        minLines = 1,
                        maxLines = 6,
                        cursorBrush = SolidColor(colors.primary),
                        textStyle = PortaType.bodyLarge.copy(
                            color = colors.text,
                            fontFamily = spec.typeFamily,
                        ),
                        onTextLayout = { layout -> lineCount = layout.lineCount.coerceAtLeast(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(PortaTags.INPUT),
                    )
                }

                // Optional fullscreen editor button for multi-line drafts
                if (showExpand && !generating) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                PortaHaptics.tick(view)
                                onOpenFullScreen()
                            }
                            .semantics { contentDescription = "展开全屏输入" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.OpenInFull,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Queue chip when typing while generating
                if (generating && draft.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .padding(end = 4.dp, bottom = 2.dp)
                            .clip(shapes.button)
                            .background(colors.primaryContainer)
                            .clickable(role = Role.Button) {
                                PortaHaptics.tick(view)
                                onQueue(draft)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text("排队", color = colors.onPrimaryContainer, style = PortaType.labelMedium)
                    }
                }

                // Right 36dp circular send / stop button (never red!)
                val sendSrc = remember { MutableInteractionSource() }
                val targetBg = when {
                    generating -> if (hasPrimaryOutline) colors.primaryFill else colors.text
                    canSend -> colors.primaryFill
                    else -> colors.surfaceContainer
                }
                val sendBg by animateColorAsState(
                    targetValue = targetBg,
                    animationSpec = motion.enterSpring(),
                    label = "sendBg",
                )
                val sendFg = when {
                    generating -> if (hasPrimaryOutline) colors.onPrimaryFill else colors.bg
                    canSend -> colors.onPrimaryFill
                    else -> colors.textTertiary
                }
                val sendBorder = when {
                    (generating || canSend) && hasPrimaryOutline -> colors.primaryFillBorder
                    hasPrimaryOutline -> colors.outline
                    else -> Color.Transparent
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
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
                            .size(36.dp)
                            .then(if (canSend || generating) Modifier.portaPressScale(sendSrc, 0.94f) else Modifier)
                            .clip(CircleShape)
                            .background(sendBg)
                            .then(
                                if (sendBorder != Color.Transparent) Modifier.border(1.dp, sendBorder, CircleShape) else Modifier
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (generating) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                            contentDescription = if (generating) "停止生成" else "发送消息",
                            tint = sendFg,
                            modifier = Modifier.size(if (generating) 16.dp else 19.dp),
                        )
                    }
                }
            }
        }

        // Compact footer strip below island: thinking effort & active context indicators
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val thinkText = when (reasoningEffort) {
                "none" -> "思考：关"
                "low" -> "思考：低"
                "medium" -> "思考：中"
                "high" -> "思考：高"
                "xhigh" -> "思考：极高"
                else -> "思考：自动"
            }
            val thinkActive = reasoningEffort.isNotBlank() && reasoningEffort != "none"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .clip(shapes.xs)
                    .clickable(enabled = !generating, role = Role.Button) {
                        PortaHaptics.tick(view)
                        onOpenThinkingEffort()
                    }
                    .semantics { contentDescription = "选择思考强度" }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text(
                    text = thinkText,
                    color = if (thinkActive) colors.primary else colors.textSecondary,
                    style = PortaType.labelMedium,
                )
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (thinkActive) colors.primary else colors.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }

            if (extended) {
                StudioBadge(
                    text = "64 轮上下文",
                    fg = colors.onPrimaryContainer,
                    bg = colors.primaryContainer,
                    modifier = Modifier.clickable { onOpenContext() },
                )
            }
            if (extract) {
                StudioBadge(
                    text = "附带短摘",
                    fg = colors.textSecondary,
                    bg = colors.surfaceContainer,
                    modifier = Modifier.clickable { onOpenContext() },
                )
            }
        }
    }

    if (showPhotoDialog && hasPhoto) {
        StudioDialog(onDismiss = { showPhotoDialog = false }) {
            Text("图片预览", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 280.dp)
                    .clip(shapes.m)
                    .background(colors.surfaceContainer),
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
                    Icon(Icons.Rounded.Image, "已选图片", tint = colors.primary, modifier = Modifier.size(36.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("移除图片", primary = false, outlined = true, modifier = Modifier.weight(1f)) {
                    showPhotoDialog = false
                    onRemovePhoto()
                }
                StudioPillButton("完成", primary = true, modifier = Modifier.weight(1f)) {
                    showPhotoDialog = false
                }
            }
        }
    }
}
