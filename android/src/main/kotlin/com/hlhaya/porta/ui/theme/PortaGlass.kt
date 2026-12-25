package com.hlhaya.porta.ui.theme

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** Synchronous plain-text clipboard helper replacing deprecated LocalClipboardManager. */
fun copyPlainText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Porta", text))
}

/** API 31+ RenderEffect real-time background blur capability check. */
val glassHardwareSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

object PortaGlass {
    val blurRadius: Dp = 22.dp
    private const val NOISE_FACTOR: Float = 0.015f

    @Composable
    fun style(alpha: Float = 0.84f, surface: Color = LocalPortaColors.current.surface): HazeStyle {
        val tintAlpha = alpha.coerceIn(0.60f, 0.94f)
        return remember(surface, tintAlpha) {
            HazeStyle(
                backgroundColor = surface,
                tint = HazeTint(surface.copy(alpha = tintAlpha)),
                blurRadius = blurRadius,
                noiseFactor = NOISE_FACTOR,
            )
        }
    }
}

/**
 * Floating surface (DESIGN.md §4.3):
 * - Hierarchy is declared once: either soft floating shadow (Studio Light) or 1dp outline border (Studio Dark / Terminal).
 * - Haze blur is strictly reserved for the scrolled top bar and floating composer when `spec.allowBlur` is true.
 */
fun Modifier.portaGlassSurface(
    shape: Shape,
    hazeState: HazeState?,
    alpha: Float = 0.86f,
    elevation: Dp = 4.dp,
    surfaceOverride: Color? = null,
): Modifier = composed {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val useGlass = LocalPortaGlass.current && spec.allowBlur && hazeState != null
    val base = surfaceOverride ?: colors.surfaceContainerHigh
    val useShadow = spec.allowShadow && elevation > 0.dp

    this
        .then(
            if (useShadow) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    spotColor = Color.Black.copy(alpha = 0.08f),
                    ambientColor = Color.Black.copy(alpha = 0.05f),
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .then(
            if (useGlass) {
                Modifier.hazeEffect(
                    state = hazeState,
                    style = PortaGlass.style(alpha = alpha, surface = base),
                )
            } else {
                Modifier.background(base)
            }
        )
        .then(
            if (!useShadow) {
                Modifier.border(width = 1.dp, color = colors.outline, shape = shape)
            } else {
                Modifier
            }
        )
}
