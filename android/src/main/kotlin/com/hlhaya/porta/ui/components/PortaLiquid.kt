package com.hlhaya.porta.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Clean-room radial press highlight replacing default Material grey ripples.
 * Adapts tone between Warm Studio Light (subtle graphite mist) and Dark (soft white sheen).
 */
data class PortaLiquidIndication(private val isDark: Boolean) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): Modifier.Node =
        PressGlowNode(interactionSource, isDark)

    private class PressGlowNode(
        private val source: InteractionSource,
        private val isDark: Boolean,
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
                            animJob = coroutineScope.launch { progress.animateTo(1f, tween(55, easing = FastOutSlowInEasing)) }
                        }
                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            animJob?.cancel()
                            animJob = coroutineScope.launch { progress.animateTo(0f, tween(170, easing = FastOutSlowInEasing)) }
                        }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            val p = progress.value
            if (p <= 0.01f || size.width <= 0f || size.height <= 0f) return
            val baseColor = if (isDark) Color.White else Color(0xFF1D1F1E)
            val veilAlpha = (if (isDark) 0.055f else 0.032f) * p
            val maxDim = max(size.width, size.height)
            val radius = min(140.dp.toPx(), maxDim * 0.78f).coerceAtLeast(38.dp.toPx())
            val dimScale = if (maxDim > radius * 2.8f) 0.55f else 1f
            val peak = (if (isDark) 0.085f else 0.045f) * dimScale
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
    pressedScale: Float = 0.975f,
): Modifier = composed {
    val motion = LocalPortaMotion.current
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion.enabled) pressedScale else 1f,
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
    growFraction: Float = 0.035f,
): Modifier = portaPressScale(interaction, 1f + growFraction)

/**
 * Bounded tactile lean toward press offset using tanh saturation.
 */
fun Modifier.portaTouchLean(
    interaction: MutableInteractionSource,
    maxOffset: Dp = 5.dp,
): Modifier = composed {
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val maxPx = with(density) { maxOffset.toPx() }.coerceAtLeast(1f)
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val ox = remember { Animatable(0f) }
    val oy = remember { Animatable(0f) }

    LaunchedEffect(interaction, motion.activeSpeed) {
        interaction.interactions.collect { event ->
            if (!motion.enabled) {
                ox.snapTo(0f); oy.snapTo(0f)
                return@collect
            }
            when (event) {
                is PressInteraction.Press -> {
                    val dx = event.pressPosition.x - boxSize.width * 0.5f
                    val dy = event.pressPosition.y - boxSize.height * 0.5f
                    val tx = (maxPx * tanh(0.065 * dx / maxPx)).toFloat()
                    val ty = (maxPx * tanh(0.065 * dy / maxPx)).toFloat()
                    coroutineScope {
                        launch { ox.animateTo(tx, motion.springSnap()) }
                        launch { oy.animateTo(ty, motion.springSnap()) }
                    }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    coroutineScope {
                        launch { ox.animateTo(0f, motion.springJelly()) }
                        launch { oy.animateTo(0f, motion.springJelly()) }
                    }
                }
            }
        }
    }

    this
        .onSizeChanged { boxSize = it }
        .offset { IntOffset(ox.value.roundToInt(), oy.value.roundToInt()) }
}

/**
 * Pointer-following specular glow for primary pills and floating capsules.
 */
fun Modifier.portaTouchGlow(
    interaction: MutableInteractionSource,
    radius: Dp = 44.dp,
): Modifier = composed {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val rPx = with(LocalDensity.current) { radius.toPx() }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var spot by remember { mutableStateOf(Offset.Unspecified) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(interaction) {
        interaction.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> {
                    spot = Offset(
                        event.pressPosition.x.coerceIn(0f, boxSize.width.toFloat().coerceAtLeast(1f)),
                        event.pressPosition.y.coerceIn(0f, boxSize.height.toFloat().coerceAtLeast(1f)),
                    )
                    alpha.animateTo(if (colors.isDark) 0.22f else 0.14f, motion.springSnap())
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    alpha.animateTo(0f, motion.springSoft())
                }
            }
        }
    }

    pointerInput(boxSize) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull() ?: break
                if (!change.pressed) break
                spot = Offset(
                    change.position.x.coerceIn(0f, boxSize.width.toFloat().coerceAtLeast(1f)),
                    change.position.y.coerceIn(0f, boxSize.height.toFloat().coerceAtLeast(1f)),
                )
            }
        }
    }

    val glowColor = if (colors.isDark) Color.White else colors.accent
    this
        .onSizeChanged { boxSize = it }
        .drawWithContent {
            drawContent()
            if (alpha.value > 0.01f && spot != Offset.Unspecified) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = alpha.value), Color.Transparent),
                        center = spot,
                        radius = rPx,
                    ),
                    radius = rPx,
                    center = spot,
                )
            }
        }
}

/**
 * Diagonal sheen flash triggered on selection change.
 */
fun Modifier.portaSheen(trigger: Any?): Modifier = composed {
    val motion = LocalPortaMotion.current
    val sweep = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }

    LaunchedEffect(trigger) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (!motion.enabled) return@LaunchedEffect
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(480, easing = CubicBezierEasing(0.22f, 0f, 0.16f, 1f)))
    }

    drawWithContent {
        drawContent()
        val p = sweep.value
        if (p < 0.995f && size.width > 0f) {
            val cx = size.width * (p * 2.1f - 0.55f)
            val half = size.width * 0.22f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.24f * (1f - p)), Color.Transparent),
                    start = Offset(cx - half, 0f),
                    end = Offset(cx + half, size.height),
                )
            )
        }
    }
}

/**
 * Borderless sliding-pill segmented selector with spring physics.
 */
@Composable
fun <T> PortaSlidingSegment(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = LocalPortaColors.current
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

    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(PortaSpacing.radiusM + 3.dp))
            .background(colors.surfaceSunken)
            .padding(3.dp)
            .selectableGroup()
            .drawBehind {
                if (pillW > 1f && pillH > 1f) {
                    val cr = CornerRadius(PortaSpacing.radiusM.toPx())
                    drawRoundRect(
                        color = colors.panel,
                        topLeft = Offset(pillX, pillY),
                        size = Size(pillW, pillH),
                        cornerRadius = cr,
                    )
                    drawRoundRect(
                        color = colors.hairline,
                        topLeft = Offset(pillX, pillY),
                        size = Size(pillW, pillH),
                        cornerRadius = cr,
                        style = Stroke(width = PortaSpacing.hairline.toPx()),
                    )
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { idx, (value, label) ->
            val active = idx == selectedIdx
            val src = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp)
                    .portaPressScale(src, 0.975f)
                    .clip(PortaSpacing.shapeM)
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
                    color = if (active) colors.accent else colors.subText,
                    style = if (compact) PortaType.caption else PortaType.label,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
