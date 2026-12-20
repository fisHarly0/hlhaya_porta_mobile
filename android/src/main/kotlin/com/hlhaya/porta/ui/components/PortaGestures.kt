package com.hlhaya.porta.ui.components

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.PortaHaptics
import kotlin.math.abs
import kotlin.math.tanh

/**
 * Pure, deterministic anti-misfire gesture rules for Porta Mobile.
 * Keeps Android system edge-back gestures, vertical transcript scrolling, horizontal code/table
 * scrolling, text inputs, and long-press menus strictly protected from accidental triggers.
 */
object SwipeGuardRules {
    const val SYSTEM_EDGE_EXCLUSION_DP = 20f
    const val HORIZONTAL_LOCK_RATIO = 1.65f
    const val QUOTE_LOCK_RATIO = 1.85f
    const val DRAWER_COMMIT_FRACTION = 0.28f
    const val DRAWER_FLING_MIN_FRACTION = 0.08f
    const val DRAWER_FLING_VELOCITY_DP_S = 620f
    const val QUOTE_THRESHOLD_DP = 44f
    const val QUOTE_MAX_OFFSET_DP = 56f

    fun isInSystemEdgeZone(xPx: Float, containerWidthPx: Float, edgePx: Float): Boolean {
        if (containerWidthPx <= 0f || edgePx <= 0f) return false
        return xPx < edgePx || xPx > (containerWidthPx - edgePx)
    }

    fun shouldLockHorizontal(
        dx: Float,
        dy: Float,
        slopPx: Float,
        ratio: Float = HORIZONTAL_LOCK_RATIO,
        elapsedMs: Long = 0L,
        longPressTimeoutMs: Long = 400L,
    ): Boolean {
        val absX = abs(dx)
        val absY = abs(dy)
        if (elapsedMs >= longPressTimeoutMs) return false
        return absX > slopPx * 1.25f && absX > absY * ratio
    }

    fun shouldCancelToVertical(dx: Float, dy: Float, slopPx: Float): Boolean {
        val absX = abs(dx)
        val absY = abs(dy)
        return absY > slopPx && absY >= absX
    }

    fun shouldCommitDrawer(
        opening: Boolean,
        progress: Float,
        velocityXDpPerSec: Float,
    ): Boolean {
        val clamped = progress.coerceIn(0f, 1f)
        return if (opening) {
            clamped >= DRAWER_COMMIT_FRACTION ||
                (clamped >= DRAWER_FLING_MIN_FRACTION && velocityXDpPerSec >= DRAWER_FLING_VELOCITY_DP_S)
        } else {
            val closedAmount = 1f - clamped
            val stayOpen = !(closedAmount >= DRAWER_COMMIT_FRACTION ||
                (closedAmount >= DRAWER_FLING_MIN_FRACTION && -velocityXDpPerSec >= DRAWER_FLING_VELOCITY_DP_S))
            stayOpen
        }
    }

    fun rubberBandPull(rawDragPx: Float, maxOffsetPx: Float): Float {
        if (rawDragPx <= 0f || maxOffsetPx <= 0f) return 0f
        return (maxOffsetPx * tanh((rawDragPx / (maxOffsetPx * 1.35f)).toDouble())).toFloat()
    }
}

@Composable
fun rememberTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val am = context.getSystemService(AccessibilityManager::class.java)
        am?.isTouchExplorationEnabled == true
    }
}

/**
 * Interactive right-swipe gesture detector for pulling open the WorkspaceDrawer with strict
 * anti-misfire guards:
 * - Respects Android system edge-back zones (20dp left/right)
 * - Excludes top bar and floating composer regions
 * - Yields immediately to horizontally scrollable children (code blocks, tables, math cards)
 * - Locks out on vertical scrolling, multi-touch, or long-press timeout
 */
fun Modifier.portaDrawerOpenGesture(
    enabled: Boolean,
    drawerWidthPx: Float,
    topExclusion: Dp = 92.dp,
    bottomExclusion: Dp = 132.dp,
    onDragStart: () -> Unit,
    onDragProgress: (Float) -> Unit,
    onDragEnd: (commitOpen: Boolean) -> Unit,
): Modifier = composed {
    val density = LocalDensity.current
    val view = LocalView.current
    val viewConfig = LocalViewConfiguration.current
    val touchExploration = rememberTouchExplorationEnabled()
    val edgePx = with(density) { SwipeGuardRules.SYSTEM_EDGE_EXCLUSION_DP.dp.toPx() }
    val topPx = with(density) { topExclusion.toPx() }
    val bottomPx = with(density) { bottomExclusion.toPx() }
    val slopPx = viewConfig.touchSlop
    val longPressMs = viewConfig.longPressTimeoutMillis

    if (!enabled || touchExploration || drawerWidthPx <= 1f) {
        this
    } else {
        pointerInput(enabled, drawerWidthPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val startPos = down.position
                val widthPx = size.width.toFloat()
                val heightPx = size.height.toFloat()

                // Guard 1: system edge back zone + top bar + composer zone
                if (SwipeGuardRules.isInSystemEdgeZone(startPos.x, widthPx, edgePx)) return@awaitEachGesture
                if (startPos.y < topPx || startPos.y > (heightPx - bottomPx)) return@awaitEachGesture

                val downUptime = down.uptimeMillis
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)

                var totalDx = 0f
                var totalDy = 0f
                var locked = false
                var crossedDetent = false
                var progress = 0f

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Main)
                    val activeCount = event.changes.count { it.pressed }
                    if (activeCount > 1) {
                        if (locked) onDragEnd(false)
                        return@awaitEachGesture
                    }
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (locked) {
                            val vxDp = tracker.calculateVelocity().x / density.density
                            onDragEnd(SwipeGuardRules.shouldCommitDrawer(opening = true, progress = progress, velocityXDpPerSec = vxDp))
                        }
                        break
                    }

                    // Guard 2: if a child (code fence, wide table, math card, slider) consumed it, yield cleanly
                    if (!locked && change.isConsumed) return@awaitEachGesture

                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y
                    tracker.addPosition(change.uptimeMillis, change.position)

                    if (!locked) {
                        if (SwipeGuardRules.shouldCancelToVertical(totalDx, totalDy, slopPx)) {
                            return@awaitEachGesture
                        }
                        if (totalDx < -slopPx) {
                            // Leftward movement belongs to message swipe-to-quote or horizontal child
                            return@awaitEachGesture
                        }
                        val elapsed = change.uptimeMillis - downUptime
                        if (totalDx > 0f && SwipeGuardRules.shouldLockHorizontal(
                                dx = totalDx,
                                dy = totalDy,
                                slopPx = slopPx,
                                ratio = SwipeGuardRules.HORIZONTAL_LOCK_RATIO,
                                elapsedMs = elapsed,
                                longPressTimeoutMs = longPressMs,
                            )
                        ) {
                            locked = true
                            onDragStart()
                            change.consume()
                        }
                    }

                    if (locked) {
                        change.consume()
                        val effectiveDx = (totalDx - slopPx).coerceAtLeast(0f)
                        progress = (effectiveDx / drawerWidthPx).coerceIn(0f, 1f)
                        val pastDetent = progress >= SwipeGuardRules.DRAWER_COMMIT_FRACTION
                        if (pastDetent != crossedDetent) {
                            crossedDetent = pastDetent
                            PortaHaptics.tick(view)
                        }
                        onDragProgress(progress)
                    }
                }
            }
        }
    }
}

/**
 * Interactive left-swipe gesture on open WorkspaceDrawer (and scrim) that continuously tracks
 * the finger back to closed while keeping vertical history scrolling smooth and misfire-free.
 */
fun Modifier.portaDrawerCloseGesture(
    enabled: Boolean,
    drawerWidthPx: Float,
    currentProgress: () -> Float,
    onDragProgress: (Float) -> Unit,
    onDragEnd: (keepOpen: Boolean) -> Unit,
): Modifier = composed {
    val density = LocalDensity.current
    val view = LocalView.current
    val viewConfig = LocalViewConfiguration.current
    val touchExploration = rememberTouchExplorationEnabled()
    val slopPx = viewConfig.touchSlop
    val longPressMs = viewConfig.longPressTimeoutMillis

    if (!enabled || touchExploration || drawerWidthPx <= 1f) {
        this
    } else {
        pointerInput(enabled, drawerWidthPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val downUptime = down.uptimeMillis
                val startProgress = currentProgress().coerceIn(0f, 1f)
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)

                var totalDx = 0f
                var totalDy = 0f
                var locked = false
                var crossedDetent = false
                var progress = startProgress

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Main)
                    if (event.changes.count { it.pressed } > 1) {
                        if (locked) onDragEnd(true)
                        return@awaitEachGesture
                    }
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (locked) {
                            val vxDp = tracker.calculateVelocity().x / density.density
                            onDragEnd(SwipeGuardRules.shouldCommitDrawer(opening = false, progress = progress, velocityXDpPerSec = vxDp))
                        }
                        break
                    }
                    if (!locked && change.isConsumed) return@awaitEachGesture

                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y
                    tracker.addPosition(change.uptimeMillis, change.position)

                    if (!locked) {
                        if (SwipeGuardRules.shouldCancelToVertical(totalDx, totalDy, slopPx)) {
                            return@awaitEachGesture
                        }
                        val elapsed = change.uptimeMillis - downUptime
                        if (totalDx < 0f && SwipeGuardRules.shouldLockHorizontal(
                                dx = totalDx,
                                dy = totalDy,
                                slopPx = slopPx,
                                ratio = SwipeGuardRules.HORIZONTAL_LOCK_RATIO,
                                elapsedMs = elapsed,
                                longPressTimeoutMs = longPressMs,
                            )
                        ) {
                            locked = true
                            change.consume()
                        }
                    }

                    if (locked) {
                        change.consume()
                        val effectiveDx = (totalDx + slopPx).coerceAtMost(0f)
                        progress = (startProgress + effectiveDx / drawerWidthPx).coerceIn(0f, 1f)
                        val pastClose = (1f - progress) >= SwipeGuardRules.DRAWER_COMMIT_FRACTION
                        if (pastClose != crossedDetent) {
                            crossedDetent = pastClose
                            PortaHaptics.tick(view)
                        }
                        onDragProgress(progress)
                    }
                }
            }
        }
    }
}
