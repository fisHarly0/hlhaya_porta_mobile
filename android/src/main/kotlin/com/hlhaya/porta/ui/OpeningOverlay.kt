package com.hlhaya.porta.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import kotlin.math.roundToInt

/**
 * Single-clock opening overlay: 2750ms first ceremony and 980ms repeat quick bloom,
 * seamlessly flying onto the measured Home anchor rect.
 */
@Composable
fun OpeningOverlay(
    fullCeremony: Boolean,
    targetRect: Rect?,
    onProgress: (Float) -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalMs = if (fullCeremony) 2750 else 980
    val lockMs = if (fullCeremony) 1780f else 410f
    val flightStart = if (fullCeremony) 2120f else 500f
    val flightEnd = if (fullCeremony) 2710f else 945f
    val portaIn = if (fullCeremony) 1460f else 160f
    val portaFull = if (fullCeremony) 1850f else 380f
    val portaOut = if (fullCeremony) 2090f else 475f
    val homeShow = if (fullCeremony) 2220f else 560f

    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    var finished by remember { mutableStateOf(false) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val clock = remember(fullCeremony) { Animatable(0f) }

    fun finishNow() {
        if (finished) return
        finished = true
        onProgress(1f)
        onComplete()
    }

    LaunchedEffect(fullCeremony, motion.activeSpeed) {
        if (!ValueAnimator.areAnimatorsEnabled() || !motion.enabled) {
            finishNow()
            return@LaunchedEffect
        }
        clock.snapTo(0f)
        clock.animateTo(
            targetValue = totalMs.toFloat(),
            animationSpec = tween(durationMillis = totalMs, easing = LinearEasing),
        )
        finishNow()
    }

    val ms = clock.value
    val fly = if (fullCeremony) {
        PortaMarkGeometry.handoffEase((ms - 2120f) / 590f)
    } else {
        PortaMarkGeometry.handoffEase((ms - 500f) / 445f)
    }
    val contentReveal = PortaMarkGeometry.ease((ms - homeShow) / if (fullCeremony) 300f else 210f)
    SideEffect {
        if (!finished) onProgress(contentReveal)
    }

    val bgAlpha = 1f - PortaMarkGeometry.ease((ms - (homeShow - 40f)) / if (fullCeremony) 320f else 220f)
    val startSizePx = with(density) {
        minOf(136.dp.toPx(), stageSize.height * 0.34f, stageSize.width * 0.44f).coerceAtLeast(88.dp.toPx())
    }
    val liftPx = with(density) { 16.dp.toPx() } * PortaMarkGeometry.handoffEase((ms - portaIn) / if (fullCeremony) 380f else 220f)
    val endX = targetRect?.center?.x ?: (stageSize.width * 0.5f)
    val endY = targetRect?.center?.y ?: with(density) { 120.dp.toPx() }
    val endSizePx = targetRect?.let { minOf(it.width, it.height) * 1.24f } ?: with(density) { 64.dp.toPx() }

    val x = PortaMarkGeometry.mix(stageSize.width * 0.5f, endX, fly)
    val y = PortaMarkGeometry.mix(stageSize.height * 0.48f - liftPx, endY, fly)
    val side = PortaMarkGeometry.mix(startSizePx, endSizePx, fly)
    val landed = ms >= flightEnd
    val markAlpha = if (landed) 0f else if (targetRect == null) {
        1f - PortaMarkGeometry.ease((ms - (flightStart + 80f)) / (flightEnd - flightStart - 80f))
    } else {
        1f
    }

    val pIn = PortaMarkGeometry.handoffEase((ms - portaIn) / (portaFull - portaIn))
    val pOut = PortaMarkGeometry.ease((ms - portaOut) / if (fullCeremony) 250f else 180f)
    val wordAlpha = if (ms < portaIn) 0f else pIn * (1f - pOut)
    val wordScale = PortaMarkGeometry.mix(0.96f, 1.0f, pIn) * (1f - 0.10f * pOut)
    val letterTrack = PortaMarkGeometry.mix(9.5f, 5.5f, pIn)
    val wordOffsetY = y + side * 0.48f + with(density) { (28.dp.toPx() * wordScale) + 10.dp.toPx() * (1f - pIn) - 8.dp.toPx() * pOut }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(PortaTags.OPENING)
            .semantics { contentDescription = "跳过开场动画" }
            .onSizeChanged { stageSize = it }
            .background(colors.bg.copy(alpha = bgAlpha.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { finishNow() },
    ) {
        if (stageSize.width > 0 && stageSize.height > 0) {
            Canvas(Modifier.fillMaxSize()) {
                drawPortaMark(
                    colors = colors,
                    cx = x,
                    cy = y,
                    markSize = side,
                    ms = minOf(ms, lockMs),
                    dock = if (ms >= lockMs && fly > 0.01f) 1f else 0f,
                    repeat = !fullCeremony,
                    alpha = markAlpha,
                )
            }
            if (wordAlpha > 0.01f) {
                var wordW by remember { mutableStateOf(0) }
                Text(
                    text = "PORTA",
                    color = colors.accent,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = letterTrack.sp,
                    modifier = Modifier
                        .onSizeChanged { wordW = it.width }
                        .offset { IntOffset((x - wordW * 0.5f).roundToInt(), wordOffsetY.roundToInt()) }
                        .graphicsLayer {
                            alpha = wordAlpha
                            scaleX = wordScale
                            scaleY = wordScale
                        },
                )
            }
        }
    }
}
