package com.hlhaya.porta.ui

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import kotlinx.coroutines.flow.first

private const val FULL_TOTAL_MS = 2750
private const val LITE_TOTAL_MS = 980
private const val DOUBLE_TAP_WINDOW_MS = 420L

/**
 * Zero-recomposition 120fps opening overlay:
 * - Daily first launch plays full 2750ms <H> -> PORTA ceremony; subsequent launches play silky 980ms lite bloom.
 * - Double-tapping during the full ceremony smoothly accelerates into the lite bloom; double-tapping in lite finishes immediately.
 * - All per-frame clock reads stay strictly in Canvas/graphicsLayer draw phases so root/chat never recompose.
 */
@Composable
fun OpeningOverlay(
    fullCeremony: Boolean,
    targetRectState: State<Rect?>,
    revealState: MutableFloatState,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val view = LocalView.current

    var finished by remember { mutableStateOf(false) }
    var activeFull by remember(fullCeremony) { mutableStateOf(fullCeremony) }
    var accelerated by remember(fullCeremony) { mutableStateOf(false) }
    var lastTapAt by remember { mutableLongStateOf(0L) }
    val stageSize = remember { mutableStateOf(IntSize.Zero) }
    val wordSize = remember { mutableStateOf(IntSize.Zero) }
    val clockMs = remember(fullCeremony) { mutableFloatStateOf(0f) }

    fun finishNow() {
        if (finished) return
        finished = true
        revealState.floatValue = 1f
        onComplete()
    }

    fun handleTap() {
        if (finished) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTapAt <= DOUBLE_TAP_WINDOW_MS) {
            lastTapAt = 0L
            PortaHaptics.tick(view)
            if (activeFull) {
                accelerated = true
                activeFull = false
            } else {
                finishNow()
            }
        } else {
            lastTapAt = now
        }
    }

    // Keyed only on the ceremony variant: a late appearance/motion change must never restart the clock.
    LaunchedEffect(activeFull) {
        if (!ValueAnimator.areAnimatorsEnabled() || !motion.enabled) {
            finishNow()
            return@LaunchedEffect
        }
        if (stageSize.value.width <= 0) {
            snapshotFlow { stageSize.value.width > 0 && stageSize.value.height > 0 }.first { it }
        }
        // Wait for layout & one clean compositor frame before starting frame 0
        if (!accelerated) {
            withFrameNanos { }
        }
        val targetTotal = (if (activeFull) FULL_TOTAL_MS else LITE_TOTAL_MS).toFloat()
        val homeShow = if (activeFull) 2220f else 520f
        val revealDur = if (activeFull) 300f else 240f
        var cur = if (accelerated && !activeFull) 90f else 0f
        clockMs.floatValue = cur
        var prevNanos = withFrameNanos { it }
        while (cur < targetTotal && !finished) {
            val now = withFrameNanos { it }
            // Clamp per-frame delta to 33ms so cold-start JIT hiccups never skip/teleport the bloom
            val dtMs = ((now - prevNanos) / 1_000_000f).coerceIn(0f, 33f)
            prevNanos = now
            cur = (cur + dtMs).coerceAtMost(targetTotal)
            clockMs.floatValue = cur
            val r = PortaMarkGeometry.ease((cur - homeShow) / revealDur)
            revealState.floatValue = r
        }
        finishNow()
    }

    val maxStartPx = with(density) { 136.dp.toPx() }
    val minStartPx = with(density) { 88.dp.toPx() }
    val liftMaxPx = with(density) { 16.dp.toPx() }
    val fallbackEndY = with(density) { 120.dp.toPx() }
    val fallbackEndSide = with(density) { 64.dp.toPx() }
    val wordGapPx = with(density) { 28.dp.toPx() }
    val wordInDropPx = with(density) { 10.dp.toPx() }
    val wordOutLiftPx = with(density) { 8.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(PortaTags.OPENING)
            .semantics { contentDescription = "双击加速开场动画" }
            .onSizeChanged { stageSize.value = it }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { handleTap() },
    ) {
        // Draw-phase only Canvas: zero Compose recomposition across all 120fps frames
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val isFull = activeFull
            val ms = clockMs.floatValue
            val lockMs = if (isFull) 1780f else 390f
            val flightStart = if (isFull) 2120f else 460f
            val flightEnd = if (isFull) 2710f else 945f
            val portaIn = if (isFull) 1460f else 140f
            val homeShow = if (isFull) 2220f else 520f

            val fly = PortaMarkGeometry.handoffEase((ms - flightStart) / (flightEnd - flightStart))
            val bgAlpha = (1f - PortaMarkGeometry.ease((ms - (homeShow - 40f)) / if (isFull) 320f else 260f)).coerceIn(0f, 1f)
            if (bgAlpha > 0.003f) {
                drawRect(color = colors.bg.copy(alpha = bgAlpha))
            }

            val startSide = minOf(maxStartPx, h * 0.34f, w * 0.44f).coerceAtLeast(minStartPx)
            val lift = liftMaxPx * PortaMarkGeometry.handoffEase((ms - portaIn) / if (isFull) 380f else 220f)
            val target = targetRectState.value
            val endX = target?.center?.x ?: (w * 0.5f)
            val endY = target?.center?.y ?: fallbackEndY
            val endSide = target?.let { minOf(it.width, it.height) * 1.24f } ?: fallbackEndSide

            val x = PortaMarkGeometry.mix(w * 0.5f, endX, fly)
            val y = PortaMarkGeometry.mix(h * 0.48f - lift, endY, fly)
            val side = PortaMarkGeometry.mix(startSide, endSide, fly)
            val landed = ms >= flightEnd
            val markAlpha = if (landed) 0f else if (target == null) {
                1f - PortaMarkGeometry.ease((ms - (flightStart + 80f)) / (flightEnd - flightStart - 80f))
            } else {
                1f
            }

            drawPortaMark(
                colors = colors,
                cx = x,
                cy = y,
                markSize = side,
                ms = minOf(ms, lockMs),
                dock = if (ms >= lockMs && fly > 0.01f) 1f else 0f,
                repeat = !isFull,
                alpha = markAlpha,
            )
        }

        // Pure GPU-layer animated wordmark: fixed letterSpacing eliminates per-frame text relayout
        Text(
            text = "PORTA",
            color = colors.accent,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 5.5.sp,
            modifier = Modifier
                .onSizeChanged { wordSize.value = it }
                .graphicsLayer {
                    val sz = stageSize.value
                    if (sz.width <= 0 || sz.height <= 0) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val isFull = activeFull
                    val ms = clockMs.floatValue
                    val portaIn = if (isFull) 1460f else 140f
                    val portaFull = if (isFull) 1850f else 360f
                    val portaOut = if (isFull) 2090f else 440f
                    if (ms < portaIn) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val pIn = PortaMarkGeometry.handoffEase((ms - portaIn) / (portaFull - portaIn))
                    val pOut = PortaMarkGeometry.ease((ms - portaOut) / if (isFull) 250f else 190f)
                    val a = (pIn * (1f - pOut)).coerceIn(0f, 1f)
                    alpha = a
                    if (a <= 0.005f) return@graphicsLayer

                    val flightStart = if (isFull) 2120f else 460f
                    val flightEnd = if (isFull) 2710f else 945f
                    val fly = PortaMarkGeometry.handoffEase((ms - flightStart) / (flightEnd - flightStart))
                    val w = sz.width.toFloat()
                    val h = sz.height.toFloat()
                    val startSide = minOf(maxStartPx, h * 0.34f, w * 0.44f).coerceAtLeast(minStartPx)
                    val lift = liftMaxPx * PortaMarkGeometry.handoffEase((ms - portaIn) / if (isFull) 380f else 220f)
                    val target = targetRectState.value
                    val endX = target?.center?.x ?: (w * 0.5f)
                    val endY = target?.center?.y ?: fallbackEndY
                    val endSide = target?.let { minOf(it.width, it.height) * 1.24f } ?: fallbackEndSide

                    val x = PortaMarkGeometry.mix(w * 0.5f, endX, fly)
                    val y = PortaMarkGeometry.mix(h * 0.48f - lift, endY, fly)
                    val side = PortaMarkGeometry.mix(startSide, endSide, fly)
                    val wordScale = PortaMarkGeometry.mix(0.96f, 1.0f, pIn) * (1f - 0.10f * pOut)

                    translationX = x - wordSize.value.width * 0.5f
                    translationY = y + side * 0.48f + (wordGapPx * wordScale) + wordInDropPx * (1f - pIn) - wordOutLiftPx * pOut
                    scaleX = wordScale * PortaMarkGeometry.mix(1.06f, 1.0f, pIn)
                    scaleY = wordScale
                },
        )
    }
}
