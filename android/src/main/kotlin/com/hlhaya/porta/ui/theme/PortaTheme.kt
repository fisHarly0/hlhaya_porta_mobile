package com.hlhaya.porta.ui.theme

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ContrastLevel(val encoded: Double, val label: String) {
    SOFT(0.5, "柔和"),
    STANDARD(1.0, "标准"),
    HIGH(1.5, "高对比");

    companion object {
        fun from(value: Double): ContrastLevel = when {
            value < 0.75 -> SOFT
            value > 1.25 -> HIGH
            else -> STANDARD
        }
    }
}

@Immutable
data class PortaColors(
    val isDark: Boolean,
    val isTerminalDark: Boolean,
    val bg: Color,
    val panel: Color,
    val panelHi: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val copper: Color,
    val copperText: Color,
    val copperSoft: Color,
    val text: Color,
    val textBody: Color,
    val textMono: Color,
    val subText: Color,
    val icon: Color,
    val hairline: Color,
    val surfaceSunken: Color,
    val scrim: Color,
    val error: Color,
    val errorSoft: Color,
    val border: Color = Color.Transparent,
)

private val WarmStudioLight = PortaColors(
    isDark = false,
    isTerminalDark = false,
    bg = Color(0xFFF5F2E9),
    panel = Color(0xFFFAF8F2),
    panelHi = Color(0xFFECE8DF),
    accent = Color(0xFF0E6B47),
    accentSoft = Color(0xFFE3EFEA),
    onAccent = Color(0xFFFFFFFF),
    copper = Color(0xFFC07D2A),
    copperText = Color(0xFF8F5A17),
    copperSoft = Color(0xFFF4EBD9),
    text = Color(0xFF1D1F1E),
    textBody = Color(0xFF2E3330),
    textMono = Color(0xFF2E3330),
    subText = Color(0xFF646866),
    icon = Color(0xFF5C605E),
    hairline = Color(0x141D1F1E),
    surfaceSunken = Color(0xFFECE8DF),
    scrim = Color(0x38000000),
    error = Color(0xFFC83E37),
    errorSoft = Color(0xFFF9E8E6),
)

private val GraphiteStudioDark = PortaColors(
    isDark = true,
    isTerminalDark = false,
    bg = Color(0xFF131416),
    panel = Color(0xFF1C1E21),
    panelHi = Color(0xFF26292E),
    accent = Color(0xFF3AE8A5),
    accentSoft = Color(0xFF162C23),
    onAccent = Color(0xFF051A11),
    copper = Color(0xFFE0A342),
    copperText = Color(0xFFE8B05A),
    copperSoft = Color(0xFF2B2111),
    text = Color(0xFFF2F4F3),
    textBody = Color(0xFFD7DCDA),
    textMono = Color(0xFFD7DCDA),
    subText = Color(0xFF979CA1),
    icon = Color(0xFF9DA2A7),
    hairline = Color(0x14FFFFFF),
    surfaceSunken = Color(0xFF0F1012),
    scrim = Color(0x7A000000),
    error = Color(0xFFFF6B6B),
    errorSoft = Color(0xFF2D1616),
)

private val TerminalNightDark = PortaColors(
    isDark = true,
    isTerminalDark = true,
    bg = Color(0xFF000000),
    panel = Color(0xFF061A12),
    panelHi = Color(0xFF0B261C),
    accent = Color(0xFF3AE8A5),
    accentSoft = Color(0xFF0A2A1E),
    onAccent = Color(0xFF02140C),
    copper = Color(0xFFE0A342),
    copperText = Color(0xFFE8B05A),
    copperSoft = Color(0xFF241A0A),
    text = Color(0xFFE6FFF2),
    textBody = Color(0xFFC7F0DC),
    textMono = Color(0xFF9FF5CF),
    subText = Color(0xFF68B896),
    icon = Color(0xFF68B896),
    hairline = Color(0x1F3AE8A5),
    surfaceSunken = Color(0xFF020A06),
    scrim = Color(0x88000000),
    error = Color(0xFFFF6B6B),
    errorSoft = Color(0xFF291010),
)

fun resolvePortaColors(
    dark: Boolean,
    terminalDark: Boolean,
    contrast: ContrastLevel,
): PortaColors {
    if (!dark) {
        return when (contrast) {
            ContrastLevel.SOFT -> WarmStudioLight.copy(
                panel = Color(0xFFF8F5EE),
                panelHi = Color(0xFFEAE5DB),
                text = Color(0xFF2A2D2B),
                textBody = Color(0xFF3B403D),
                textMono = Color(0xFF3B403D),
                subText = Color(0xFF6C706E),
            )
            ContrastLevel.STANDARD -> WarmStudioLight
            ContrastLevel.HIGH -> WarmStudioLight.copy(
                bg = Color(0xFFF3EFE3),
                panel = Color(0xFFFFFFFF),
                panelHi = Color(0xFFE5E0D4),
                text = Color(0xFF0E1110),
                textBody = Color(0xFF1A201D),
                textMono = Color(0xFF1A201D),
                subText = Color(0xFF565A58),
                icon = Color(0xFF3B403D),
                hairline = Color(0x221D1F1E),
            )
        }
    }
    val base = if (terminalDark) TerminalNightDark else GraphiteStudioDark
    return when (contrast) {
        ContrastLevel.SOFT -> base.copy(
            panel = if (terminalDark) Color(0xFF082016) else Color(0xFF202226),
            panelHi = if (terminalDark) Color(0xFF0F2D21) else Color(0xFF2B2E34),
            text = Color(0xFFE2E6E4),
            textBody = Color(0xFFC7CECB),
            textMono = if (terminalDark) Color(0xFF9FF5CF) else Color(0xFFC7CECB),
        )
        ContrastLevel.STANDARD -> base
        ContrastLevel.HIGH -> base.copy(
            panel = if (terminalDark) Color(0xFF04140E) else Color(0xFF17191C),
            panelHi = if (terminalDark) Color(0xFF0C2B1F) else Color(0xFF282C32),
            text = Color(0xFFFFFFFF),
            textBody = Color(0xFFEBF0EE),
            textMono = if (terminalDark) Color(0xFFB5FADC) else Color(0xFFEBF0EE),
            subText = if (terminalDark) Color(0xFF8AD9B8) else Color(0xFFA2A8AE),
            hairline = if (terminalDark) Color(0x333AE8A5) else Color(0x24FFFFFF),
        )
    }
}

val LocalPortaColors = staticCompositionLocalOf { WarmStudioLight }
val LocalPortaGlass = staticCompositionLocalOf { true }

@Composable
fun PortaTheme(
    prefs: AppearancePrefs,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (prefs.theme) {
        2 -> true
        1 -> false
        else -> systemDark
    }
    val colors = remember(useDark, prefs.terminalDark, prefs.contrast) {
        resolvePortaColors(
            dark = useDark,
            terminalDark = prefs.terminalDark,
            contrast = ContrastLevel.from(prefs.contrast),
        )
    }
    val motion = remember(prefs.speed) { MotionConfig.from(prefs.speed) }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>()
                .firstOrNull()
            activity?.window?.let { win ->
                val ctrl = WindowCompat.getInsetsController(win, view)
                ctrl.isAppearanceLightStatusBars = !colors.isDark
                ctrl.isAppearanceLightNavigationBars = !colors.isDark
            }
        }
    }

    val m3Scheme = remember(colors) {
        if (colors.isDark) {
            darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                secondary = colors.copper,
                background = colors.bg,
                surface = colors.panel,
                surfaceVariant = colors.panelHi,
                onBackground = colors.text,
                onSurface = colors.text,
                onSurfaceVariant = colors.subText,
                error = colors.error,
            )
        } else {
            lightColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                secondary = colors.copper,
                background = colors.bg,
                surface = colors.panel,
                surfaceVariant = colors.panelHi,
                onBackground = colors.text,
                onSurface = colors.text,
                onSurfaceVariant = colors.subText,
                error = colors.error,
            )
        }
    }

    CompositionLocalProvider(
        LocalPortaColors provides colors,
        LocalPortaMotion provides motion,
        LocalPortaGlass provides (prefs.glass && glassHardwareSupported),
    ) {
        MaterialTheme(colorScheme = m3Scheme, typography = PortaType.toMaterialTypography(), content = content)
    }
}
