package com.hlhaya.porta.ui.components

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
    val am = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember(am) { mutableStateOf(am?.isTouchExplorationEnabled == true) }
    DisposableEffect(am) {
        if (am == null) return@DisposableEffect onDispose {}
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { active ->
            enabled = active
        }
        enabled = am.isTouchExplorationEnabled
        am.addTouchExplorationStateChangeListener(listener)
        onDispose { am.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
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
    onDragTouchY: (Float) -> Unit = {},
): Modifier = composed {
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val view = LocalView.current
    val viewConfig = LocalViewConfiguration.current
    val touchExploration = rememberTouchExplorationEnabled()
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragProgress by rememberUpdatedState(onDragProgress)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragTouchY by rememberUpdatedState(onDragTouchY)
    val edgePx = with(density) { SwipeGuardRules.SYSTEM_EDGE_EXCLUSION_DP.dp.toPx() }
    val leftEdgePx by rememberUpdatedState(maxOf(edgePx, WindowInsets.systemGestures.getLeft(density, layoutDir).toFloat()))
    val rightEdgePx by rememberUpdatedState(maxOf(edgePx, WindowInsets.systemGestures.getRight(density, layoutDir).toFloat()))
    val topPx by rememberUpdatedState(with(density) { topExclusion.toPx() } + WindowInsets.statusBars.getTop(density))
    val bottomPx by rememberUpdatedState(with(density) { bottomExclusion.toPx() } +
        maxOf(WindowInsets.navigationBars.getBottom(density), WindowInsets.ime.getBottom(density)))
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

                // Guard 1: system edge back zone + top bar + composer/keyboard zone
                if (startPos.x < leftEdgePx || startPos.x > (widthPx - rightEdgePx)) return@awaitEachGesture
                if (startPos.y < topPx || startPos.y > (heightPx - bottomPx)) return@awaitEachGesture

                val downUptime = down.uptimeMillis
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)

                var totalDx = 0f
                var totalDy = 0f
                var locked = false
                var settled = false
                var crossedDetent = false
                var progress = 0f

                try {
                    while (true) {
                        val event = awaitPointerEvent(pass = if (locked) PointerEventPass.Initial else PointerEventPass.Main)
                        val activeCount = event.changes.count { it.pressed }
                        if (activeCount > 1) {
                            if (locked && !settled) { settled = true; currentOnDragEnd(false) }
                            return@awaitEachGesture
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (locked) {
                                val cleanRelease = change.changedToUp()
                                change.consume()
                                settled = true
                                val commit = if (cleanRelease) {
                                    val vxDp = tracker.calculateVelocity().x / density.density
                                    SwipeGuardRules.shouldCommitDrawer(opening = true, progress = progress, velocityXDpPerSec = vxDp)
                                } else false
                                currentOnDragEnd(commit)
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
                                currentOnDragStart()
                                change.consume()
                            }
                        }

                        if (locked) {
                            change.consume()
                            currentOnDragTouchY(change.position.y)
                            val effectiveDx = (totalDx - slopPx).coerceAtLeast(0f)
                            progress = (effectiveDx / drawerWidthPx).coerceIn(0f, 1f)
                            val pastDetent = progress >= SwipeGuardRules.DRAWER_COMMIT_FRACTION
                            if (pastDetent != crossedDetent) {
                                crossedDetent = pastDetent
                                PortaHaptics.tick(view)
                            }
                            currentOnDragProgress(progress)
                        }
                    }
                } finally {
                    if (locked && !settled) {
                        settled = true
                        currentOnDragEnd(false)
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
    val currentProgressProvider by rememberUpdatedState(currentProgress)
    val currentOnDragProgress by rememberUpdatedState(onDragProgress)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val slopPx = viewConfig.touchSlop
    val longPressMs = viewConfig.longPressTimeoutMillis

    if (!enabled || touchExploration || drawerWidthPx <= 1f) {
        this
    } else {
        pointerInput(enabled, drawerWidthPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val downUptime = down.uptimeMillis
                val startProgress = currentProgressProvider().coerceIn(0f, 1f)
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)

                var totalDx = 0f
                var totalDy = 0f
                var locked = false
                var settled = false
                var crossedDetent = false
                var progress = startProgress

                try {
                    while (true) {
                        val event = awaitPointerEvent(pass = if (locked) PointerEventPass.Initial else PointerEventPass.Main)
                        if (event.changes.count { it.pressed } > 1) {
                            if (locked && !settled) { settled = true; currentOnDragEnd(true) }
                            return@awaitEachGesture
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (locked) {
                                val cleanRelease = change.changedToUp()
                                change.consume()
                                settled = true
                                val keepOpen = if (cleanRelease) {
                                    val vxDp = tracker.calculateVelocity().x / density.density
                                    SwipeGuardRules.shouldCommitDrawer(opening = false, progress = progress, velocityXDpPerSec = vxDp)
                                } else true
                                currentOnDragEnd(keepOpen)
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
                            currentOnDragProgress(progress)
                        }
                    }
                } finally {
                    if (locked && !settled) {
                        settled = true
                        currentOnDragEnd(
                            SwipeGuardRules.shouldCommitDrawer(
                                opening = false,
                                progress = progress,
                                velocityXDpPerSec = 0f,
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Prevents outer horizontal gestures (WorkspaceDrawer pull & SwipeToQuote) from misfiring when
 * the user drags horizontally on wide code blocks, formulas, or tables — even at scroll boundaries
 * (`value == 0` or `value == maxValue`), matching cccodroid's `hScrollable` anti-misfire discipline.
 */
fun Modifier.portaHorizontalScrollGuard(scrollState: ScrollState): Modifier = composed {
    val viewConfig = LocalViewConfiguration.current
    pointerInput(scrollState) {
        val slop = viewConfig.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
            if (scrollState.maxValue <= 0) return@awaitEachGesture
            var dx = 0f
            var dy = 0f
            var claimed = false
            while (true) {
                val ev = awaitPointerEvent(pass = PointerEventPass.Main)
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) break
                val d = ch.positionChange()
                dx += d.x
                dy += d.y
                if (!claimed) {
                    if (abs(dy) > slop && abs(dy) >= abs(dx)) break
                    if (abs(dx) > slop * 0.85f && abs(dx) > abs(dy)) claimed = true
                }
                if (claimed && !ch.isConsumed) {
                    ch.consume()
                }
            }
        }
    }
}
