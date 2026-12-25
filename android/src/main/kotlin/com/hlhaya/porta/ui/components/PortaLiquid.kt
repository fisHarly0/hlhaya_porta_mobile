package com.hlhaya.porta.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Tactile press highlight:
 * - In rounded modes (Day / Night / Custom): fingertip radial press glow + subtle veil (55ms attack / 170ms release).
 * - In Terminal Night (when `flatTerminal = true`): crisp uniform phosphor flash.
 */
data class PortaLiquidIndication(
    private val isDark: Boolean,
    private val overlayColor: Color? = null,
    private val flatTerminal: Boolean = false,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): Modifier.Node =
        PressGlowNode(interactionSource, isDark, overlayColor, flatTerminal)

    private class PressGlowNode(
        private val source: InteractionSource,
        private val isDark: Boolean,
        private val overlayColor: Color?,
        private val flatTerminal: Boolean,
    ) : Modifier.Node(), androidx.compose.ui.node.DrawModifierNode {
        private val progress = Animatable(0f)
        private var animJob: Job? = null
        private var touchPoint: Offset = Offset.Unspecified

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect { event ->
                    when (event) {
                        is PressInteraction.Press -> {
                            touchPoint = event.pressPosition
                            animJob?.cancel()
                            animJob = coroutineScope.launch {
                                progress.animateTo(1f, tween(55, easing = FastOutSlowInEasing))
                            }
                        }
                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            animJob?.cancel()
                            animJob = coroutineScope.launch {
                                progress.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
                            }
                        }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            val p = progress.value
            if (p <= 0.01f || size.width <= 0f || size.height <= 0f) return
            if (flatTerminal && overlayColor != null) {
                drawRect(color = overlayColor.copy(alpha = overlayColor.alpha * p))
                return
            }
            val baseColor = if (isDark) Color.White else Color.Black
            val veilAlpha = (if (isDark) 0.052f else 0.032f) * p
            val maxDim = max(size.width, size.height)
            val radius = min(140.dp.toPx(), maxDim * 0.78f).coerceAtLeast(38.dp.toPx())
            val dimScale = if (maxDim > radius * 2.8f) 0.55f else 1f
            val peak = (if (isDark) 0.085f else 0.048f) * dimScale
            clipRect(right = size.width, bottom = size.height) {
                drawRect(color = baseColor.copy(alpha = veilAlpha))
                if (touchPoint != Offset.Unspecified) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(baseColor.copy(alpha = peak), baseColor.copy(alpha = peak * 0.35f), Color.Transparent),
                            center = touchPoint,
                            radius = radius,
                        ),
                        alpha = p,
                        center = touchPoint,
                        radius = radius,
                    )
                }
            }
        }
    }
}

fun Modifier.portaPressScale(
    interaction: MutableInteractionSource,
    pressedScale: Float = 0.972f,
): Modifier = composed {
    val motion = LocalPortaMotion.current
    val pressed by interaction.collectIsPressedAsState()
    val target = if (pressed && motion.enabled && !motion.isStepStyle) pressedScale else 1f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = motion.snapBouncy(),
        label = "portaPressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun Modifier.portaPressGrow(
    interaction: MutableInteractionSource,
    growFraction: Float = 0.02f,
): Modifier = portaPressScale(interaction, 1f + growFraction)

@Suppress("UNUSED_PARAMETER")
fun Modifier.portaTouchLean(interaction: MutableInteractionSource, maxOffset: Dp = 5.dp): Modifier = this

@Suppress("UNUSED_PARAMETER")
fun Modifier.portaTouchGlow(interaction: MutableInteractionSource, radius: Dp = 44.dp): Modifier = this

/**
 * Diagonal specular light sweep triggered on state changes (inspired by ReveriePaint `liquidSheen`).
 * Skips initial composition and respects reduced-motion / sharp Terminal step mode.
 */
fun Modifier.portaSheen(trigger: Any?): Modifier = composed {
    val motion = LocalPortaMotion.current
    val colors = LocalPortaColors.current
    val progress = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }

    LaunchedEffect(trigger) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (!motion.enabled || motion.isStepStyle) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 480, easing = CubicBezierEasing(0.2f, 0f, 0.15f, 1f)))
    }

    drawWithContent {
        drawContent()
        val p = progress.value
        if (p < 0.999f && size.width > 0f && size.height > 0f) {
            val bandX = size.width * (p * 2.2f - 0.6f)
            val half = (size.width * 0.24f).coerceAtLeast(16.dp.toPx())
            val peakAlpha = (if (colors.isDark) 0.22f else 0.26f) * (1f - p)
            clipRect(right = size.width, bottom = size.height) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = peakAlpha), Color.Transparent),
                        start = Offset(bandX - half, 0f),
                        end = Offset(bandX + half, size.height),
                    ),
                )
            }
        }
    }
}

private data class SlideTrailSample(val pos: Offset, val timeMs: Long)

/**
 * Passive, zero-misfire finger-slide feedback overlay (combining ReveriePaint `liquidHighlight`
 * passive pointer observation and cccodroid `{ passive: true }` non-consuming touch discipline):
 * - Observes `PointerEventPass.Final` ONLY and NEVER calls `.consume()` -> 0% interference with taps, scrolls, inputs, or gestures.
 * - Activates strictly after finger slides past `touchSlop * 1.15f` (ordinary taps produce zero trail).
 * - Rounded modes: silky primary-tinted comet ribbon + soft fingertip aura; Terminal mode: crisp 1dp phosphor vector trace.
 */
fun Modifier.portaSlideTrailOverlay(enabled: Boolean = true): Modifier = composed {
    val motion = LocalPortaMotion.current
    val colors = LocalPortaColors.current
    val viewConfig = LocalViewConfiguration.current
    val touchExploration = rememberTouchExplorationEnabled()
    val samples = remember { mutableStateListOf<SlideTrailSample>() }
    var activeFinger by remember { mutableStateOf(false) }
    var tickNowMs by remember { mutableLongStateOf(0L) }
    val decayMs = if (motion.isStepStyle) 130L else 210L

    LaunchedEffect(activeFinger, samples.size) {
        while (samples.isNotEmpty()) {
            val now = android.os.SystemClock.uptimeMillis()
            tickNowMs = now
            samples.removeAll { now - it.timeMs > decayMs }
            if (samples.isEmpty() && !activeFinger) break
            delay(16L)
        }
    }

    if (!enabled || !motion.enabled || touchExploration) {
        this
    } else {
        this
            .pointerInput(motion.isStepStyle) {
                val minSlideDist = viewConfig.touchSlop * 1.15f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    val start = down.position
                    var sliding = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Final)
                            if (event.changes.count { it.pressed } > 1) {
                                sliding = false
                                activeFinger = false
                                samples.clear()
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val pos = change.position
                            if (!sliding && (pos - start).getDistance() >= minSlideDist) {
                                sliding = true
                                activeFinger = true
                            }
                            if (sliding) {
                                val now = android.os.SystemClock.uptimeMillis()
                                val last = samples.lastOrNull()
                                if (last == null || (pos - last.pos).getDistance() >= 4f) {
                                    if (samples.size >= 14) samples.removeAt(0)
                                    samples.add(SlideTrailSample(pos, now))
                                    tickNowMs = now
                                }
                            }
                        }
                    } finally {
                        activeFinger = false
                    }
                }
            }
            .drawWithContent {
                drawContent()
                if (samples.isEmpty()) return@drawWithContent
                val now = max(tickNowMs, samples.last().timeMs)
                val tint = colors.primary
                if (motion.isStepStyle) {
                    for (i in 1 until samples.size) {
                        val a = samples[i - 1]
                        val b = samples[i]
                        val life = (1f - (now - b.timeMs).toFloat() / decayMs).coerceIn(0f, 1f)
                        if (life > 0.02f) {
                            drawLine(
                                color = tint.copy(alpha = 0.28f * life),
                                start = a.pos,
                                end = b.pos,
                                strokeWidth = 1.2.dp.toPx(),
                            )
                        }
                    }
                    val head = samples.last()
                    val headLife = (1f - (now - head.timeMs).toFloat() / decayMs).coerceIn(0f, 1f)
                    if (headLife > 0.02f) {
                        val arm = 8.dp.toPx()
                        drawLine(tint.copy(alpha = 0.34f * headLife), Offset(head.pos.x - arm, head.pos.y), Offset(head.pos.x + arm, head.pos.y), 1.dp.toPx())
                        drawLine(tint.copy(alpha = 0.34f * headLife), Offset(head.pos.x, head.pos.y - arm), Offset(head.pos.x, head.pos.y + arm), 1.dp.toPx())
                    }
                } else {
                    val baseAlpha = if (colors.isDark) 0.16f else 0.11f
                    for (i in 1 until samples.size) {
                        val a = samples[i - 1]
                        val b = samples[i]
                        val life = (1f - (now - b.timeMs).toFloat() / decayMs).coerceIn(0f, 1f)
                        val rank = i.toFloat() / samples.size.toFloat()
                        val strength = life * rank
                        if (strength > 0.02f) {
                            drawLine(
                                color = tint.copy(alpha = baseAlpha * strength),
                                start = a.pos,
                                end = b.pos,
                                strokeWidth = (2.5f + 5.5f * strength).dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    val head = samples.last()
                    val headLife = (1f - (now - head.timeMs).toFloat() / decayMs).coerceIn(0f, 1f)
                    if (headLife > 0.02f) {
                        val r = 28.dp.toPx()
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(tint.copy(alpha = baseAlpha * 0.95f * headLife), Color.Transparent),
                                center = head.pos,
                                radius = r,
                            ),
                            radius = r,
                            center = head.pos,
                        )
                    }
                }
            }
    }
}

@Composable
fun <T> PortaSlidingSegment(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val rects = remember(options.size) { mutableStateMapOf<Int, Rect>() }
    val selectedIdx = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val target = rects[selectedIdx]
    val hasTarget = target != null && target.width > 1f

    val pillX by animateFloatAsState(if (hasTarget) target.left else 0f, motion.springSnap(), label = "segX")
    val pillW by animateFloatAsState(if (hasTarget) target.width else 0f, motion.springSnap(), label = "segW")
    val pillH by animateFloatAsState(if (hasTarget) target.height else 0f, motion.springSnap(), label = "segH")
    val pillY by animateFloatAsState(if (hasTarget) target.top else 0f, motion.springSnap(), label = "segY")

    val hasPrimaryOutline = colors.primaryFillBorder != Color.Transparent
    val thumbFill = if (hasPrimaryOutline) colors.primaryFill else colors.surface
    val thumbStroke = if (hasPrimaryOutline) colors.primaryFillBorder else Color.Transparent
    val cornerRadiusDp = if (shapes.cardOuterRadius == 0.dp) 0.dp else 999.dp

    val viewConfig = LocalViewConfiguration.current
    val currentOptions by rememberUpdatedState(options)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shapes.button)
            .background(colors.surfaceContainer)
            .then(
                if (hasPrimaryOutline) Modifier.border(1.dp, colors.outline, shapes.button) else Modifier
            )
            .portaSheen(selectedIdx)
            .pointerInput(options.size) {
                val slop = viewConfig.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    var dx = 0f
                    var dy = 0f
                    var scrubbing = false
                    while (true) {
                        val ev = awaitPointerEvent(pass = if (scrubbing) PointerEventPass.Initial else PointerEventPass.Main)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            if (scrubbing) ch.consume()
                            break
                        }
                        val d = ch.positionChange()
                        dx += d.x
                        dy += d.y
                        if (!scrubbing) {
                            if (abs(dy) > slop && abs(dy) >= abs(dx)) break
                            if (abs(dx) > slop && abs(dx) > abs(dy) * 1.35f) {
                                scrubbing = true
                                ch.consume()
                            }
                        }
                        if (scrubbing) {
                            ch.consume()
                            val hitIdx = rects.entries.firstOrNull { (_, r) ->
                                ch.position.x >= r.left && ch.position.x <= r.right
                            }?.key
                            if (hitIdx != null && hitIdx in currentOptions.indices) {
                                val nextVal = currentOptions[hitIdx].first
                                if (nextVal != currentSelected) {
                                    PortaHaptics.tick(view)
                                    currentOnSelect(nextVal)
                                }
                            }
                        }
                    }
                }
            }
            .padding(3.dp)
            .selectableGroup()
            .drawBehind {
                if (pillW > 1f && pillH > 1f) {
                    val rPx = minOf(cornerRadiusDp.toPx(), pillH * 0.5f)
                    val cr = CornerRadius(rPx, rPx)
                    if (spec.allowShadow) {
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.06f),
                            topLeft = Offset(pillX, pillY + 1.dp.toPx()),
                            size = Size(pillW, pillH),
                            cornerRadius = cr,
                        )
                    }
                    drawRoundRect(
                        color = thumbFill,
                        topLeft = Offset(pillX, pillY),
                        size = Size(pillW, pillH),
                        cornerRadius = cr,
                    )
                    if (thumbStroke != Color.Transparent) {
                        drawRoundRect(
                            color = thumbStroke,
                            topLeft = Offset(pillX, pillY),
                            size = Size(pillW, pillH),
                            cornerRadius = cr,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { idx, (value, label) ->
            val active = idx == selectedIdx
            val src = remember { MutableInteractionSource() }
            val activeFg = if (hasPrimaryOutline) colors.onPrimaryFill else colors.text
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp)
                    .portaPressScale(src, 0.97f)
                    .clip(shapes.button)
                    .onGloballyPositioned {
                        rects[idx] = Rect(it.positionInParent(), Size(it.size.width.toFloat(), it.size.height.toFloat()))
                    }
                    .selectable(
                        selected = active,
                        interactionSource = src,
                        indication = null,
                        role = Role.Tab,
                    ) {
                        if (!active) {
                            PortaHaptics.tick(view)
                            onSelect(value)
                        }
                    }
                    .padding(horizontal = if (compact) PortaSpacing.space2 else PortaSpacing.space3, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (active) activeFg else colors.textSecondary,
                    style = if (compact) PortaType.labelMedium else PortaType.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
