package com.hlhaya.porta.ui.components

import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PortaBottomSheet(
    onDismiss: () -> Unit,
    title: String = "",
    subtitle: String = "",
    trailingHeader: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val shapes = spec.shapes
    val motion = LocalPortaMotion.current
    val scope = rememberCoroutineScope()
    val enterProgress = remember { Animatable(if (motion.enabled) 0f else 1f) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        if (motion.enabled) enterProgress.animateTo(1f, motion.sheetEnter())
        else enterProgress.snapTo(1f)
    }

    fun dismissSmoothly() {
        scope.launch {
            if (motion.enabled) enterProgress.animateTo(0f, motion.exitTween(150))
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { dismissSmoothly() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { win ->
                WindowCompat.setDecorFitsSystemWindows(win, false)
                win.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                win.setGravity(Gravity.BOTTOM)
                win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = enterProgress.value.coerceIn(0f, 1f) }
                    .background(colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { dismissSmoothly() },
                    ),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .offset { IntOffset(0, dragOffsetPx.coerceAtLeast(0f).roundToInt()) }
                    .graphicsLayer {
                        val slide = (1f - enterProgress.value).coerceIn(0f, 1f)
                        translationY = slide * 280.dp.toPx()
                        alpha = enterProgress.value.coerceIn(0f, 1f)
                    }
                    .then(
                        if (spec.allowShadow) {
                            Modifier.shadow(
                                elevation = 16.dp,
                                shape = shapes.sheetTop,
                                spotColor = Color.Black.copy(alpha = 0.14f),
                                ambientColor = Color.Black.copy(alpha = 0.08f),
                            )
                        } else Modifier
                    )
                    .clip(shapes.sheetTop)
                    .background(colors.surface)
                    .then(if (!spec.allowShadow) Modifier.border(1.dp, colors.outline, shapes.sheetTop) else Modifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetPx > 96.dp.toPx()) dismissSmoothly()
                                    else dragOffsetPx = 0f
                                },
                                onDragCancel = { dragOffsetPx = 0f },
                            ) { _, dragAmount ->
                                dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                            }
                        }
                        .padding(top = 10.dp, start = PortaSpacing.gutter, end = PortaSpacing.gutter),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(width = 32.dp, height = 4.dp)
                            .clip(shapes.full)
                            .background(colors.outlineStrong),
                    )
                    if (title.isNotBlank() || trailingHeader != null) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                if (title.isNotBlank()) Text(title, color = colors.text, style = PortaType.titleMedium)
                                if (subtitle.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(subtitle, color = colors.textSecondary, style = PortaType.bodyMedium)
                                }
                            }
                            if (trailingHeader != null) trailingHeader()
                            else {
                                StudioIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "关闭",
                                    onClick = { dismissSmoothly() },
                                    size = 36.dp,
                                    iconSize = 18.dp,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    } else {
                        Spacer(Modifier.height(10.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PortaSpacing.gutter)
                        .padding(bottom = 16.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun PortaSnackbar(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val shapes = spec.shapes
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .then(
                if (spec.allowShadow) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shapes.m,
                        spotColor = Color.Black.copy(alpha = 0.14f),
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                    )
                } else Modifier
            )
            .clip(shapes.m)
            .background(colors.snackbarBg)
            .then(if (colors.snackbarBorder != Color.Transparent) Modifier.border(1.dp, colors.snackbarBorder, shapes.m) else Modifier)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = message,
            color = colors.snackbarText,
            style = PortaType.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = actionLabel,
                color = colors.snackbarAction,
                style = PortaType.labelLarge,
                modifier = Modifier
                    .clip(shapes.xs)
                    .clickable {
                        onAction()
                        onDismiss()
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun <T> PortaUnderlineTabs(
    tabs: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val scrollState = rememberScrollState()
    val rects = remember(tabs.size) { mutableStateMapOf<Int, Rect>() }
    val selectedIdx = tabs.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val target = rects[selectedIdx]
    val hasTarget = target != null && target.width > 1f

    val indX by animateFloatAsState(if (hasTarget) target.left else 0f, motion.springSnap(), label = "tabX")
    val indW by animateFloatAsState(if (hasTarget) target.width else 0f, motion.springSnap(), label = "tabW")

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = PortaSpacing.gutter)
                .drawBehind {
                    if (indW > 1f) {
                        val h = 2.dp.toPx()
                        drawRect(
                            color = colors.primary,
                            topLeft = Offset(indX, size.height - h),
                            size = Size(indW, h),
                        )
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, (value, label) ->
                val active = idx == selectedIdx
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .onGloballyPositioned {
                            rects[idx] = Rect(
                                it.positionInParent(),
                                Size(it.size.width.toFloat(), it.size.height.toFloat()),
                            )
                        }
                        .clickable(role = Role.Tab) {
                            if (!active) {
                                PortaHaptics.tick(view)
                                onSelect(value)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.primary else colors.textSecondary,
                        style = PortaType.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.outline)
    }
}
