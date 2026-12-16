package com.hlhaya.porta.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Pointy-top regular hexagon matching the Porta logo's inner hexagon geometry. */
val HexShape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = minOf(size.width, size.height) / 2f
    for (i in 0 until 6) {
        val angle = (-90.0 + i * 60.0) * PI / 180.0
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * Signature brand cursor mark (Visual Spec v1 §4.1):
 * Hard-cut 530ms ON / 530ms OFF terminal blink via graphicsLayer (zero recompositions).
 * Steady ON when system or user reduced-motion is enabled.
 */
@Composable
fun CursorMark(
    modifier: Modifier = Modifier,
    color: Color = LocalPortaColors.current.accent,
    vertical: Boolean = false,
) {
    val motion = LocalPortaMotion.current
    val blinkAlpha = if (motion.enabled) {
        val inf = rememberInfiniteTransition(label = "porta_cursor_blink")
        inf.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1060, easing = { if (it < 0.5f) 0f else 1f }),
                repeatMode = RepeatMode.Restart,
            ),
            label = "cursor_alpha",
        ).value
    } else {
        1f
    }

    if (vertical) {
        Box(
            modifier = modifier
                .size(width = 2.dp, height = 14.dp)
                .graphicsLayer { alpha = blinkAlpha }
                .background(color),
        )
    } else {
        Text(
            text = "_",
            color = color,
            style = PortaType.mono,
            fontWeight = FontWeight.Bold,
            modifier = modifier.graphicsLayer { alpha = blinkAlpha },
        )
    }
}

/**
 * Terminal-style status line (e.g. `thinking_`, `loading_`, `streaming_`) paired with CursorMark.
 */
@Composable
fun TerminalStatusLine(
    label: String,
    modifier: Modifier = Modifier,
    preview: String = "",
    color: Color = LocalPortaColors.current.accent,
) {
    val colors = LocalPortaColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = color,
            style = PortaType.mono,
            maxLines = 1,
        )
        CursorMark(color = color)
        if (preview.isNotBlank()) {
            Spacer(Modifier.width(PortaSpacing.space2))
            Text(
                text = preview,
                color = colors.subText,
                style = PortaType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * Signature pointy-top hexagon mark (Visual Spec v1 §4.2):
 * Used for selection indicators, branch nodes, and avatar frames. Stroke width 1.5dp.
 */
@Composable
fun HexMark(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = LocalPortaColors.current.accent,
    filled: Boolean = false,
    checked: Boolean = false,
    strokeWidth: Dp = 1.5.dp,
    checkColor: Color = LocalPortaColors.current.onAccent,
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val sw = strokeWidth.toPx()
        val r = (minOf(this.size.width, this.size.height) - sw) / 2f
        val hex = Path().apply {
            for (i in 0 until 6) {
                val angle = (-90.0 + i * 60.0) * PI / 180.0
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        if (filled || checked) {
            drawPath(hex, color = color, style = Fill)
        } else {
            drawPath(hex, color = color, style = Stroke(width = sw, join = StrokeJoin.Round))
        }
        if (checked) {
            val tick = Path().apply {
                moveTo(cx - r * 0.36f, cy + r * 0.02f)
                lineTo(cx - r * 0.08f, cy + r * 0.30f)
                lineTo(cx + r * 0.40f, cy - r * 0.24f)
            }
            drawPath(
                path = tick,
                color = checkColor,
                style = Stroke(width = sw * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/**
 * Hexagonal monogram avatar frame replacing generic circles (Visual Spec v1 §4.2 & §6.3).
 */
@Composable
fun HexAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    official: Boolean = true,
) {
    val colors = LocalPortaColors.current
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "H"
    val bg = if (official) colors.accentSoft else colors.panelHi
    val fg = if (official) colors.accent else colors.text
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(HexShape)
                .background(bg),
        )
        HexMark(size = size, color = fg.copy(alpha = if (official) 0.55f else 0.28f), strokeWidth = 1.5.dp)
        Text(
            text = initial,
            color = fg,
            style = if (size >= 38.dp) PortaType.body else PortaType.caption,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Monospace status / numeric tag (Visual Spec v1 §4.3): e.g. `[ ONLINE ]`, `1.00x`, `CNY`.
 */
@Composable
fun MonoTag(
    text: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(PortaSpacing.shapeS)
            .background(bg)
            .padding(horizontal = PortaSpacing.space2, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = fg,
            style = PortaType.monoMicro,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
