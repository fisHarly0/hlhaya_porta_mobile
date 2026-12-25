package com.hlhaya.porta.ui.theme

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Retained only for backwards-compatible snapshot deserialization. */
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

/**
 * Semantic color roles for Porta Studio 2 (DESIGN.md §2.1).
 * Includes v1 aliases so existing call sites remain source-compatible while reading v2 tokens.
 */
@Immutable
data class PortaColors(
    val isDark: Boolean,
    val isTerminal: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val outline: Color,
    val outlineStrong: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val money: Color,
    val moneyContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val codeBg: Color,
    val codeText: Color,
    val scrim: Color,
    val primaryFill: Color,
    val onPrimaryFill: Color,
    val primaryFillBorder: Color,
    val groupBorder: Color,
    val pressOverlay: Color,
    val snackbarBg: Color,
    val snackbarText: Color,
    val snackbarAction: Color,
    val snackbarBorder: Color,
) {
    // Compatibility aliases mapped 1:1 per DESIGN.md §2.1
    val isTerminalDark: Boolean get() = isTerminal && isDark
    val panel: Color get() = surface
    val panelHi: Color get() = surfaceContainerHigh
    val accent: Color get() = primary
    val accentSoft: Color get() = primaryContainer
    val onAccent: Color get() = onPrimary
    val copper: Color get() = money
    val copperText: Color get() = money
    val copperSoft: Color get() = moneyContainer
    val textBody: Color get() = text
    val textMono: Color get() = codeText
    val subText: Color get() = textSecondary
    val icon: Color get() = textSecondary
    val hairline: Color get() = outline
    val border: Color get() = outline
    val surfaceSunken: Color get() = surfaceContainer
    val error: Color get() = danger
    val errorSoft: Color get() = dangerContainer
}

fun resolvePortaColors(
    dark: Boolean,
    terminalDark: Boolean,
    @Suppress("UNUSED_PARAMETER") contrast: ContrastLevel = ContrastLevel.STANDARD,
): PortaColors = resolvePortaThemeSpec(dark = dark, terminal = terminalDark).colors

val LocalPortaColors = staticCompositionLocalOf { StudioLightColors }
val LocalPortaGlass = staticCompositionLocalOf { true }

@Composable
fun PortaTheme(
    prefs: AppearancePrefs,
    specOverride: PortaThemeSpec? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    remember(context) { PortaThemeStore.ensureLoaded(context) }
    val extra by PortaThemeStore.state.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val useDark = when (prefs.theme) {
        2 -> true
        1 -> false
        else -> systemDark
    }
    val spec = specOverride ?: remember(useDark, prefs.terminalDark, extra) {
        when {
            prefs.terminalDark -> resolvePortaThemeSpec(dark = useDark, terminal = true)
            extra.customEnabled -> buildCustomThemeSpec(hex = extra.customHex, dark = extra.customDark)
            else -> resolvePortaThemeSpec(dark = useDark, terminal = false)
        }
    }
    val colors = spec.colors
    val motion = remember(prefs.speed, spec.motion) { MotionConfig.from(prefs.speed, spec.motion) }
    val typography = remember(spec.typeFamily) { PortaType.toMaterialTypography(spec.typeFamily) }
    val m3Shapes = remember(spec.shapes) { spec.shapes.toMaterialShapes() }

    val view = LocalView.current
    if (!view.isInEditMode && specOverride == null) {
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
                primary = colors.primary,
                onPrimary = colors.onPrimary,
                primaryContainer = colors.primaryContainer,
                onPrimaryContainer = colors.onPrimaryContainer,
                secondary = colors.money,
                secondaryContainer = colors.moneyContainer,
                background = colors.bg,
                surface = colors.surface,
                surfaceVariant = colors.surfaceContainer,
                surfaceContainer = colors.surfaceContainer,
                surfaceContainerHigh = colors.surfaceContainerHigh,
                onBackground = colors.text,
                onSurface = colors.text,
                onSurfaceVariant = colors.textSecondary,
                outline = colors.outlineStrong,
                outlineVariant = colors.outline,
                error = colors.danger,
                errorContainer = colors.dangerContainer,
                scrim = colors.scrim,
            )
        } else {
            lightColorScheme(
                primary = colors.primary,
                onPrimary = colors.onPrimary,
                primaryContainer = colors.primaryContainer,
                onPrimaryContainer = colors.onPrimaryContainer,
                secondary = colors.money,
                secondaryContainer = colors.moneyContainer,
                background = colors.bg,
                surface = colors.surface,
                surfaceVariant = colors.surfaceContainer,
                surfaceContainer = colors.surfaceContainer,
                surfaceContainerHigh = colors.surfaceContainerHigh,
                onBackground = colors.text,
                onSurface = colors.text,
                onSurfaceVariant = colors.textSecondary,
                outline = colors.outlineStrong,
                outlineVariant = colors.outline,
                error = colors.danger,
                errorContainer = colors.dangerContainer,
                scrim = colors.scrim,
            )
        }
    }

    CompositionLocalProvider(
        LocalPortaThemeSpec provides spec,
        LocalPortaColors provides colors,
        LocalPortaShapes provides spec.shapes,
        LocalPortaMotion provides motion,
        LocalPortaGlass provides (spec.allowBlur && glassHardwareSupported),
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = typography,
            shapes = m3Shapes,
            content = content,
        )
    }
}
