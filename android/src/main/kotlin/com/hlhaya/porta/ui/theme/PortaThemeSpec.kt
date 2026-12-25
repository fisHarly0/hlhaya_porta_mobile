package com.hlhaya.porta.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class MotionStyle { SPRING, STEPS }

/**
 * Shape tokens:
 * - Rounded modes (Day / Night / Custom): 6 / 10 / 14 / 20 / 28 / 50%, plus frameless linked cards (20dp outer / 4dp inner / 3dp physical seam gap).
 * - Hidden Terminal mode: 0dp sharp corners everywhere except circular avatars/dots, 0dp seam gap (1dp phosphor lines).
 */
@Immutable
data class PortaShapes(
    val xs: RoundedCornerShape,
    val s: RoundedCornerShape,
    val m: RoundedCornerShape,
    val l: RoundedCornerShape,
    val xl: RoundedCornerShape,
    val full: RoundedCornerShape,
    val button: RoundedCornerShape,
    val sheetTop: RoundedCornerShape,
    val userBubble: RoundedCornerShape,
    val seamShape: RoundedCornerShape,
    val seamGap: Dp,
    val cardInnerRadius: Dp,
    val cardOuterRadius: Dp,
) {
    fun toMaterialShapes(): Shapes = Shapes(
        extraSmall = xs,
        small = s,
        medium = m,
        large = l,
        extraLarge = xl,
    )
}

val StudioShapes = PortaShapes(
    xs = RoundedCornerShape(6.dp),
    s = RoundedCornerShape(10.dp),
    m = RoundedCornerShape(14.dp),
    l = RoundedCornerShape(20.dp),
    xl = RoundedCornerShape(28.dp),
    full = RoundedCornerShape(percent = 50),
    button = RoundedCornerShape(percent = 50),
    sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    userBubble = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
    seamShape = RoundedCornerShape(4.dp),
    seamGap = 3.dp,
    cardInnerRadius = 4.dp,
    cardOuterRadius = 20.dp,
)

val TerminalShapes = PortaShapes(
    xs = RoundedCornerShape(0.dp),
    s = RoundedCornerShape(0.dp),
    m = RoundedCornerShape(0.dp),
    l = RoundedCornerShape(0.dp),
    xl = RoundedCornerShape(0.dp),
    full = RoundedCornerShape(percent = 50),
    button = RoundedCornerShape(0.dp),
    sheetTop = RoundedCornerShape(0.dp),
    userBubble = RoundedCornerShape(0.dp),
    seamShape = RoundedCornerShape(0.dp),
    seamGap = 0.dp,
    cardInnerRadius = 0.dp,
    cardOuterRadius = 0.dp,
)

@Immutable
data class PortaThemeSpec(
    val id: String,
    val colors: PortaColors,
    val shapes: PortaShapes,
    val typeFamily: FontFamily,
    val motion: MotionStyle,
    val allowBlur: Boolean,
    val allowShadow: Boolean,
)

/**
 * Mode 1 — 白天 (Day):
 * Terminal Day's warm paper & forest-emerald palette (#F5F2E9 / #00703F / #0B1F15) paired with
 * Studio soft rounded geometry, frameless linked cards (groupBorder = Transparent), and spring motion.
 */
val StudioLightColors = PortaColors(
    isDark = false,
    isTerminal = false,
    bg = Color(0xFFF5F2E9),
    surface = Color(0xFFFCFBF7),
    surfaceContainer = Color(0xFFECE8DC),
    surfaceContainerHigh = Color(0xFFE3DECF),
    outline = Color(0xFFD6D9CC),
    outlineStrong = Color(0xFFB7C4B4),
    text = Color(0xFF0B1F15),
    textSecondary = Color(0xFF3D5E4D),
    textTertiary = Color(0xFF5D7869),
    primary = Color(0xFF00703F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBE1),
    onPrimaryContainer = Color(0xFF04331D),
    money = Color(0xFF8A5A00),
    moneyContainer = Color(0xFFEAE1C8),
    success = Color(0xFF00703F),
    successContainer = Color(0xFFDCEBE1),
    warning = Color(0xFF8A5A00),
    warningContainer = Color(0xFFEAE1C8),
    danger = Color(0xFFB3261E),
    dangerContainer = Color(0xFFF4DFDC),
    info = Color(0xFF1F57C3),
    infoContainer = Color(0xFFDFE6F4),
    codeBg = Color(0xFFECE8DC),
    codeText = Color(0xFF0B1F15),
    scrim = Color(0x520B1F15),
    primaryFill = Color(0xFF00703F),
    onPrimaryFill = Color(0xFFFFFFFF),
    primaryFillBorder = Color.Transparent,
    groupBorder = Color.Transparent,
    pressOverlay = Color(0x120B1F15),
    snackbarBg = Color(0xFF16241C),
    snackbarText = Color(0xFFF5F2E9),
    snackbarAction = Color(0xFF7AD9AF),
    snackbarBorder = Color.Transparent,
)

/**
 * Mode 2 — 黑夜 (Night):
 * Rich warm-graphite dark canvas (#131416 bg / #1C1E21 card panel / #3AE8A5 emerald) with clear tonal separation for frameless linked cards.
 */
val StudioDarkColors = PortaColors(
    isDark = true,
    isTerminal = false,
    bg = Color(0xFF131416),
    surface = Color(0xFF1C1E21),
    surfaceContainer = Color(0xFF23262B),
    surfaceContainerHigh = Color(0xFF2A2E34),
    outline = Color(0xFF2F333A),
    outlineStrong = Color(0xFF3E434C),
    text = Color(0xFFF2F4F3),
    textSecondary = Color(0xFF9EA3A8),
    textTertiary = Color(0xFF6E7378),
    primary = Color(0xFF3AE8A5),
    onPrimary = Color(0xFF051A11),
    primaryContainer = Color(0xFF162E24),
    onPrimaryContainer = Color(0xFFC4F5DF),
    money = Color(0xFFE8B05A),
    moneyContainer = Color(0xFF2C2212),
    success = Color(0xFF3AE8A5),
    successContainer = Color(0xFF152E23),
    warning = Color(0xFFE8B05A),
    warningContainer = Color(0xFF2D2312),
    danger = Color(0xFFFF726B),
    dangerContainer = Color(0xFF321818),
    info = Color(0xFF7FA8FF),
    infoContainer = Color(0xFF16233B),
    codeBg = Color(0xFF101113),
    codeText = Color(0xFFD8E0DB),
    scrim = Color(0x8A000000),
    primaryFill = Color(0xFF3AE8A5),
    onPrimaryFill = Color(0xFF051A11),
    primaryFillBorder = Color.Transparent,
    groupBorder = Color.Transparent,
    pressOverlay = Color(0x14FFFFFF),
    snackbarBg = Color(0xFF26292E),
    snackbarText = Color(0xFFF2F4F3),
    snackbarAction = Color(0xFF3AE8A5),
    snackbarBorder = Color(0xFF3E434C),
)

/**
 * Mode 4 — 隐藏终端模式 (Terminal Night):
 * 1:1 harly-api terminal-tokens (#000000 OLED black, #00FF9C phosphor green, 0dp sharp corners, monospace, 110ms step cuts).
 */
val TerminalNightColors = PortaColors(
    isDark = true,
    isTerminal = true,
    bg = Color(0xFF000000),
    surface = Color(0xFF03100A),
    surfaceContainer = Color(0xFF03100A),
    surfaceContainerHigh = Color(0xFF062016),
    outline = Color(0xFF00331F),
    outlineStrong = Color(0xFF004D2F),
    text = Color(0xFF00E08A),
    textSecondary = Color(0xFF00A869),
    textTertiary = Color(0xFF00915A),
    primary = Color(0xFF00FF9C),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF062016),
    onPrimaryContainer = Color(0xFFE6FFF2),
    money = Color(0xFFFFCC1A),
    moneyContainer = Color(0xFF1F1800),
    success = Color(0xFF4DFFB5),
    successContainer = Color(0xFF042216),
    warning = Color(0xFFFFCC1A),
    warningContainer = Color(0xFF1F1800),
    danger = Color(0xFFFF5252),
    dangerContainer = Color(0xFF240909),
    info = Color(0xFF5C9DFF),
    infoContainer = Color(0xFF07182E),
    codeBg = Color(0xFF03100A),
    codeText = Color(0xFF00E08A),
    scrim = Color(0xB8000000),
    primaryFill = Color(0x1400FF9C),
    onPrimaryFill = Color(0xFFE6FFF2),
    primaryFillBorder = Color(0xFF00FF9C),
    groupBorder = Color(0xFF00331F),
    pressOverlay = Color(0x1F00FF9C),
    snackbarBg = Color(0xFF062016),
    snackbarText = Color(0xFFE6FFF2),
    snackbarAction = Color(0xFF00FF9C),
    snackbarBorder = Color(0xFF00FF9C),
)

/** Kept for programmatic audit compatibility (`c.appearance(1, ..., terminalDark = true)`). */
val TerminalDayColors = PortaColors(
    isDark = false,
    isTerminal = true,
    bg = Color(0xFFF5F2E9),
    surface = Color(0xFFF0ECE2),
    surfaceContainer = Color(0xFFECE8DC),
    surfaceContainerHigh = Color(0xFFE3DECF),
    outline = Color(0xFFD6D9CC),
    outlineStrong = Color(0xFFB7C4B4),
    text = Color(0xFF0B1F15),
    textSecondary = Color(0xFF3D5E4D),
    textTertiary = Color(0xFF4D6B5B),
    primary = Color(0xFF00703F),
    onPrimary = Color(0xFFF5F2E9),
    primaryContainer = Color(0xFFDCEBE1),
    onPrimaryContainer = Color(0xFF04331D),
    money = Color(0xFF8A5A00),
    moneyContainer = Color(0xFFEAE1C8),
    success = Color(0xFF00703F),
    successContainer = Color(0xFFDCEBE1),
    warning = Color(0xFF8A5A00),
    warningContainer = Color(0xFFEAE1C8),
    danger = Color(0xFFB3261E),
    dangerContainer = Color(0xFFF4DFDC),
    info = Color(0xFF1F57C3),
    infoContainer = Color(0xFFDFE6F4),
    codeBg = Color(0xFFECE8DC),
    codeText = Color(0xFF0B1F15),
    scrim = Color(0x730B1F15),
    primaryFill = Color(0x1400703F),
    onPrimaryFill = Color(0xFF04331D),
    primaryFillBorder = Color(0xFF00703F),
    groupBorder = Color(0xFFD6D9CC),
    pressOverlay = Color(0x1F00703F),
    snackbarBg = Color(0xFFE3DECF),
    snackbarText = Color(0xFF0B1F15),
    snackbarAction = Color(0xFF00703F),
    snackbarBorder = Color(0xFF00703F),
)

val StudioLightSpec = PortaThemeSpec(
    id = "day-rounded",
    colors = StudioLightColors,
    shapes = StudioShapes,
    typeFamily = FontFamily.Default,
    motion = MotionStyle.SPRING,
    allowBlur = true,
    allowShadow = true,
)

val StudioDarkSpec = PortaThemeSpec(
    id = "night-rounded",
    colors = StudioDarkColors,
    shapes = StudioShapes,
    typeFamily = FontFamily.Default,
    motion = MotionStyle.SPRING,
    allowBlur = true,
    allowShadow = false,
)

val TerminalDaySpec = PortaThemeSpec(
    id = "terminal-day",
    colors = TerminalDayColors,
    shapes = TerminalShapes,
    typeFamily = FontFamily.Monospace,
    motion = MotionStyle.STEPS,
    allowBlur = false,
    allowShadow = false,
)

val TerminalNightSpec = PortaThemeSpec(
    id = "terminal-night",
    colors = TerminalNightColors,
    shapes = TerminalShapes,
    typeFamily = FontFamily.Monospace,
    motion = MotionStyle.STEPS,
    allowBlur = false,
    allowShadow = false,
)

fun resolvePortaThemeSpec(dark: Boolean, terminal: Boolean): PortaThemeSpec = when {
    terminal && dark -> TerminalNightSpec
    terminal && !dark -> TerminalDaySpec
    dark -> StudioDarkSpec
    else -> StudioLightSpec
}

val LocalPortaShapes = staticCompositionLocalOf { StudioShapes }
val LocalPortaThemeSpec = staticCompositionLocalOf { StudioLightSpec }
