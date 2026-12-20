package com.hlhaya.porta.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import kotlinx.coroutines.launch

/**
 * Guarded rubber-band left-swipe wrapper for individual transcript turns that reveals a tactile
 * quote badge on the right edge without interfering with vertical scroll, horizontal code/table
 * scroll, system edge-back gestures, or long-press actions.
 */
@Composable
fun SwipeToQuoteContainer(
    enabled: Boolean,
    onQuote: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val view = LocalView.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()
    val touchExploration = rememberTouchExplorationEnabled()

    val edgePx = with(density) { SwipeGuardRules.SYSTEM_EDGE_EXCLUSION_DP.dp.toPx() }
    val thresholdPx = with(density) { SwipeGuardRules.QUOTE_THRESHOLD_DP.dp.toPx() }
    val maxPullPx = with(density) { SwipeGuardRules.QUOTE_MAX_OFFSET_DP.dp.toPx() }
    val slopPx = viewConfig.touchSlop
    val longPressMs = viewConfig.longPressTimeoutMillis

    val settleAnim = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPullPx by remember { mutableFloatStateOf(0f) }
    var armed by remember { mutableStateOf(false) }

    val badgePop by animateFloatAsState(
        targetValue = if (armed) 1.08f else 1f,
        animationSpec = motion.snapBouncy(),
        label = "quote_badge_pop",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!enabled || touchExploration) Modifier
                else Modifier.pointerInput(enabled) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                        val widthPx = size.width.toFloat()
                        if (SwipeGuardRules.isInSystemEdgeZone(down.position.x, widthPx, edgePx)) {
                            return@awaitEachGesture
                        }
                        val downUptime = down.uptimeMillis
                        var totalDx = 0f
                        var totalDy = 0f
                        var locked = false
                        var triggeredDetent = false

                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Main)
                            if (event.changes.count { it.pressed } > 1) {
                                if (locked) {
                                    val releaseFrom = dragPullPx
                                    isDragging = false
                                    dragPullPx = 0f
                                    armed = false
                                    scope.launch {
                                        settleAnim.snapTo(releaseFrom)
                                        settleAnim.animateTo(0f, motion.springJelly())
                                    }
                                }
                                return@awaitEachGesture
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (locked) {
                                    val releaseFrom = dragPullPx
                                    val shouldTrigger = triggeredDetent
                                    isDragging = false
                                    dragPullPx = 0f
                                    armed = false
                                    scope.launch {
                                        settleAnim.snapTo(releaseFrom)
                                        settleAnim.animateTo(0f, motion.springJelly())
                                    }
                                    if (shouldTrigger) {
                                        onQuote()
                                    }
                                }
                                break
                            }
                            if (!locked && change.isConsumed) return@awaitEachGesture

                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y

                            if (!locked) {
                                if (SwipeGuardRules.shouldCancelToVertical(totalDx, totalDy, slopPx)) {
                                    return@awaitEachGesture
                                }
                                if (totalDx > slopPx) {
                                    // Rightward swipe belongs to WorkspaceDrawer
                                    return@awaitEachGesture
                                }
                                val elapsed = change.uptimeMillis - downUptime
                                if (totalDx < 0f && SwipeGuardRules.shouldLockHorizontal(
                                        dx = totalDx,
                                        dy = totalDy,
                                        slopPx = slopPx,
                                        ratio = SwipeGuardRules.QUOTE_LOCK_RATIO,
                                        elapsedMs = elapsed,
                                        longPressTimeoutMs = longPressMs,
                                    )
                                ) {
                                    locked = true
                                    isDragging = true
                                    change.consume()
                                }
                            }

                            if (locked) {
                                change.consume()
                                val raw = (-totalDx - slopPx).coerceAtLeast(0f)
                                val pull = SwipeGuardRules.rubberBandPull(raw, maxPullPx)
                                dragPullPx = pull
                                val nowArmed = pull >= thresholdPx * 0.78f
                                if (nowArmed != triggeredDetent) {
                                    triggeredDetent = nowArmed
                                    armed = nowArmed
                                    if (nowArmed) PortaHaptics.tap(view) else PortaHaptics.tick(view)
                                }
                            }
                        }
                    }
                }
            ),
    ) {
        val currentPull = if (isDragging) dragPullPx else settleAnim.value
        val fraction = (currentPull / (thresholdPx * 0.85f)).coerceIn(0f, 1f)
        if (currentPull > 1f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .graphicsLayer {
                        alpha = fraction
                        val baseScale = 0.62f + 0.38f * fraction
                        scaleX = baseScale * badgePop
                        scaleY = baseScale * badgePop
                        translationX = (1f - fraction) * 10.dp.toPx()
                    }
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (armed) colors.accent else colors.panelHi)
                    .border(
                        width = 1.dp,
                        color = if (armed) colors.accent else colors.hairline,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatQuote,
                    contentDescription = "引用消息",
                    tint = if (armed) colors.onAccent else colors.subText,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = -currentPull },
        ) {
            content()
        }
    }
}
