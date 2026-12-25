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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Pointy-top regular hexagon matching the Porta logo's inner hexagon geometry (preserved brand asset). */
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
 * Streaming cursor bar (only used as live streaming caret; steady ON when reduced-motion is enabled).
 */
@Composable
fun CursorMark(
    modifier: Modifier = Modifier,
    color: Color = LocalPortaColors.current.primary,
    vertical: Boolean = true,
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
                .size(width = 2.dp, height = 15.dp)
                .graphicsLayer { alpha = blinkAlpha }
                .background(color),
        )
    } else {
        Box(
            modifier = modifier
                .size(width = 8.dp, height = 2.dp)
                .graphicsLayer { alpha = blinkAlpha }
                .background(color),
        )
    }
}

/**
 * Calm localized inline progress indicator replacing old English `loading_` / `thinking_` terminal lines.
 */
@Composable
fun TerminalStatusLine(
    label: String,
    modifier: Modifier = Modifier,
    preview: String = "",
    color: Color = LocalPortaColors.current.primary,
) {
    val colors = LocalPortaColors.current
    val localized = when (label.trim().lowercase()) {
        "loading", "loading_" -> "正在加载"
        "thinking", "thinking_" -> "思考中"
        "streaming", "streaming_" -> "正在回复"
        else -> label.removeSuffix("_")
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PortaSpacing.inline),
    ) {
        CircularProgressIndicator(
            color = color,
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = localized,
            color = colors.textSecondary,
            style = PortaType.bodyMedium,
            maxLines = 1,
        )
        if (preview.isNotBlank()) {
            Text(
                text = preview,
                color = colors.textTertiary,
                style = PortaType.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * Signature pointy-top hexagon mark preserved exclusively for brand identity and avatars (DESIGN.md §0).
 */
@Composable
fun HexMark(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = LocalPortaColors.current.primary,
    filled: Boolean = false,
    checked: Boolean = false,
    strokeWidth: Dp = 1.5.dp,
    checkColor: Color = LocalPortaColors.current.onPrimary,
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
 * Hexagonal monogram avatar frame.
 */
@Composable
fun HexAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    official: Boolean = true,
) {
    val colors = LocalPortaColors.current
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "H"
    val bg = if (official) colors.primaryContainer else colors.surfaceContainerHigh
    val fg = if (official) colors.onPrimaryContainer else colors.text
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
        HexMark(size = size, color = colors.primary.copy(alpha = if (official) 0.42f else 0.22f), strokeWidth = 1.dp)
        Text(
            text = initial,
            color = fg,
            style = if (size >= 38.dp) PortaType.titleMedium else PortaType.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Restyled v2 badge replacing decorative monospace tags (DESIGN.md §0 & §8):
 * strips `[ ]` brackets, uses `xs` (6dp) corners and clean `labelMedium` with `tnum` alignment.
 */
@Composable
fun MonoTag(
    text: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    val shapes = LocalPortaShapes.current
    val cleaned = text.trim().removePrefix("[").removeSuffix("]").trim()
    Box(
        modifier = modifier
            .clip(shapes.xs)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = cleaned,
            color = fg,
            style = PortaType.labelMedium.tnum(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
