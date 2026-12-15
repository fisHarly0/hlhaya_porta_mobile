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
import androidx.compose.ui.graphics.Brush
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
    val blurRadius: Dp = 24.dp
    private const val NOISE_FACTOR: Float = 0.025f

    @Composable
    fun style(alpha: Float = 0.78f, surface: Color = LocalPortaColors.current.panel): HazeStyle {
        val tintAlpha = alpha.coerceIn(0.18f, 0.90f)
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
 * Frosted floating surface using Haze RenderEffect on API 31+ when enabled,
 * falling back gracefully to a crisp translucent surface on older devices.
 */
fun Modifier.portaGlassSurface(
    shape: Shape,
    hazeState: HazeState?,
    alpha: Float = 0.80f,
    elevation: Dp = 10.dp,
    surfaceOverride: Color? = null,
): Modifier = composed {
    val colors = LocalPortaColors.current
    val useGlass = LocalPortaGlass.current && hazeState != null
    val base = surfaceOverride ?: colors.panel
    val shadowSpot = if (colors.isDark) Color.Black.copy(alpha = 0.44f) else colors.text.copy(alpha = 0.13f)
    val shadowAmbient = if (colors.isDark) Color.Black.copy(alpha = 0.30f) else colors.text.copy(alpha = 0.07f)
    val edgeSpec = remember(colors.isDark) {
        Brush.verticalGradient(
            listOf(
                if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.75f),
                Color.Transparent,
            )
        )
    }

    this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    spotColor = shadowSpot,
                    ambientColor = shadowAmbient,
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .then(
            if (useGlass) {
                val effectiveAlpha = (alpha - 0.08f).coerceIn(0.68f, 0.84f)
                Modifier.hazeEffect(
                    state = hazeState,
                    style = PortaGlass.style(alpha = effectiveAlpha, surface = base),
                )
            } else {
                Modifier.background(base.copy(alpha = (alpha + 0.06f).coerceAtMost(0.96f)))
            }
        )
        .border(width = 0.5.dp, brush = edgeSpec, shape = shape)
}
