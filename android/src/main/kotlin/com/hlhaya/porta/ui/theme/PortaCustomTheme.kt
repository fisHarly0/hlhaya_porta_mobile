package com.hlhaya.porta.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.min

/**
 * The 4 appearance modes of Porta Mobile:
 * 1. DAY: Rounded warm-paper daylight (Terminal Day palette + soft Studio corners)
 * 2. NIGHT: Rounded warm-graphite dark
 * 3. CUSTOM: Curated famous pigment presets (Klein Blue, Marrs Green, Burgundy, etc.) + Light/Dark base + Custom Hex
 * 4. TERMINAL: Hidden 0dp phosphor-green Terminal Night (unlocked via 13 taps on Version in About)
 */
enum class PortaThemeMode(val label: String) {
    DAY("白天"),
    NIGHT("黑夜"),
    CUSTOM("自定义"),
    TERMINAL("终端"),
}

@Immutable
data class FamousColorPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val hex: String,
    val swatch: Color,
)

val FAMOUS_COLOR_PRESETS: List<FamousColorPreset> = listOf(
    FamousColorPreset("klein", "克莱因蓝", "国际克莱因蓝 · #002FA7", "#002FA7", Color(0xFF002FA7)),
    FamousColorPreset("marrs", "马尔斯绿", "深海松石绿 · #01847F", "#01847F", Color(0xFF01847F)),
    FamousColorPreset("burgundy", "勃艮第红", "古典酒红 · #800020", "#800020", Color(0xFF800020)),
    FamousColorPreset("prussian", "普鲁士蓝", "深邃建筑蓝 · #003153", "#003153", Color(0xFF003153)),
    FamousColorPreset("hermes", "爱马仕橙", "暖调赤陶橙 · #D85622", "#D85622", Color(0xFFD85622)),
    FamousColorPreset("morandi", "莫兰迪绿", "静谧灰豆绿 · #4E6E5D", "#4E6E5D", Color(0xFF4E6E5D)),
    FamousColorPreset("tiffany", "蒂芙尼蓝", "知更鸟青蓝 · #0A9E9A", "#0A9E9A", Color(0xFF0A9E9A)),
    FamousColorPreset("byzantine", "拜占庭紫", "鸢尾皇家紫 · #5B3CC4", "#5B3CC4", Color(0xFF5B3CC4)),
)

@Immutable
data class ThemeExtraPrefs(
    val customEnabled: Boolean = false,
    val customHex: String = "#002FA7",
    val customDark: Boolean = false,
    val terminalUnlocked: Boolean = false,
)

object PortaThemeStore {
    private const val PREFS = "porta_launch_appearance"
    private const val KEY_CUSTOM_ENABLED = "custom_enabled"
    private const val KEY_CUSTOM_HEX = "custom_hex"
    private const val KEY_CUSTOM_DARK = "custom_dark"
    private const val KEY_TERMINAL_UNLOCKED = "terminal_unlocked"

    private val _state = MutableStateFlow(ThemeExtraPrefs())
    val state: StateFlow<ThemeExtraPrefs> = _state.asStateFlow()
    var current: ThemeExtraPrefs by mutableStateOf(ThemeExtraPrefs())
        private set
    private var initialized = false

    private fun commitState(next: ThemeExtraPrefs) {
        current = next
        _state.value = next
    }

    fun ensureLoaded(context: Context): ThemeExtraPrefs {
        if (!initialized) {
            val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            commitState(
                ThemeExtraPrefs(
                    customEnabled = sp.getBoolean(KEY_CUSTOM_ENABLED, false),
                    customHex = normalizeHex(sp.getString(KEY_CUSTOM_HEX, "#002FA7") ?: "#002FA7") ?: "#002FA7",
                    customDark = sp.getBoolean(KEY_CUSTOM_DARK, false),
                    terminalUnlocked = sp.getBoolean(KEY_TERMINAL_UNLOCKED, false),
                )
            )
            initialized = true
        }
        return current
    }

    fun selectBuiltin(context: Context) {
        ensureLoaded(context)
        if (!current.customEnabled) return
        commitState(current.copy(customEnabled = false))
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_CUSTOM_ENABLED, false).apply()
    }

    fun updateCustom(
        context: Context,
        enabled: Boolean = true,
        hex: String = current.customHex,
        dark: Boolean = current.customDark,
    ) {
        ensureLoaded(context)
        val cleanHex = normalizeHex(hex) ?: current.customHex
        commitState(current.copy(customEnabled = enabled, customHex = cleanHex, customDark = dark))
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CUSTOM_ENABLED, enabled)
            .putString(KEY_CUSTOM_HEX, cleanHex)
            .putBoolean(KEY_CUSTOM_DARK, dark)
            .apply()
    }

    fun setTerminalUnlocked(context: Context, unlocked: Boolean) {
        ensureLoaded(context)
        commitState(current.copy(terminalUnlocked = unlocked))
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_TERMINAL_UNLOCKED, unlocked).apply()
    }
}

/** Normalizes `#RRGGBB` / `RRGGBB` (6 hex digits); returns null if invalid. */
fun normalizeHex(raw: String): String? {
    val clean = raw.trim().removePrefix("#").uppercase()
    if (clean.length != 6) return null
    if (!clean.all { it in '0'..'9' || it in 'A'..'F' }) return null
    return "#$clean"
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF002FA7)): Color {
    val norm = normalizeHex(hex) ?: return fallback
    val rgb = norm.substring(1).toLongOrNull(16) ?: return fallback
    return Color(0xFF000000L or rgb)
}

fun resolveActiveMode(prefs: AppearancePrefs, extra: ThemeExtraPrefs, systemDark: Boolean): PortaThemeMode {
    if (prefs.terminalDark) return PortaThemeMode.TERMINAL
    if (extra.customEnabled) return PortaThemeMode.CUSTOM
    val dark = when (prefs.theme) { 2 -> true; 1 -> false; else -> systemDark }
    return if (dark) PortaThemeMode.NIGHT else PortaThemeMode.DAY
}

/**
 * Synthesizes a complete, WCAG-legible `PortaThemeSpec` from any `#RRGGBB` pigment on Light or Dark base.
 */
fun buildCustomThemeSpec(hex: String, dark: Boolean): PortaThemeSpec {
    val seed = parseHexColor(hex)
    val hsl = rgbToHsl(seed)
    val colors = if (!dark) {
        // Light warm-paper base subtly harmonized with the chosen pigment
        val bg = lerp(Color(0xFFF5F2E9), seed, 0.025f)
        val surface = Color(0xFFFCFBF8)
        val container = lerp(Color(0xFFECE8DD), seed, 0.045f)
        val containerHigh = lerp(Color(0xFFE3DFD2), seed, 0.065f)
        val outline = lerp(Color(0xFFD6D8CD), seed, 0.08f)
        val outlineStrong = lerp(Color(0xFFB8C0B6), seed, 0.14f)

        // Ensure text/icon primary has >= 4.5:1 contrast against warm paper while preserving hue
        val textPrimary = if (seed.luminance() > 0.36f) {
            hslToColor(hsl[0], max(hsl[1], 0.45f), 0.32f)
        } else seed
        val fillPrimary = if (seed.luminance() > 0.62f) {
            hslToColor(hsl[0], max(hsl[1], 0.50f), 0.40f)
        } else seed
        val onFill = if (fillPrimary.luminance() > 0.34f) Color(0xFF101414) else Color(0xFFFFFFFF)
        val pContainer = lerp(surface, seed, 0.13f)
        val onPContainer = hslToColor(hsl[0], min(1f, hsl[1] * 0.95f + 0.1f), min(hsl[2], 0.24f))

        StudioLightColors.copy(
            bg = bg,
            surface = surface,
            surfaceContainer = container,
            surfaceContainerHigh = containerHigh,
            outline = outline,
            outlineStrong = outlineStrong,
            primary = textPrimary,
            onPrimary = onFill,
            primaryContainer = pContainer,
            onPrimaryContainer = onPContainer,
            primaryFill = fillPrimary,
            onPrimaryFill = onFill,
            primaryFillBorder = Color.Transparent,
            groupBorder = Color.Transparent,
            snackbarAction = hslToColor(hsl[0], max(0.55f, hsl[1]), 0.74f),
        )
    } else {
        // Rich warm-graphite dark base subtly tinted with the chosen pigment
        val bg = lerp(Color(0xFF131416), seed, 0.04f)
        val surface = lerp(Color(0xFF1C1E21), seed, 0.055f)
        val container = lerp(Color(0xFF23262B), seed, 0.075f)
        val containerHigh = lerp(Color(0xFF2A2E34), seed, 0.095f)
        val outline = lerp(Color(0xFF2F333A), seed, 0.10f)
        val outlineStrong = lerp(Color(0xFF3E434C), seed, 0.16f)

        // Lift dark pigments (e.g. Klein Blue #002FA7, Prussian #003153, Burgundy #800020) for crisp text/icon legibility on dark surfaces
        val liftedPrimary = if (seed.luminance() < 0.26f) {
            hslToColor(hsl[0], max(0.58f, min(0.95f, hsl[1])), 0.66f)
        } else seed
        // Keep button fill rich and iconic (slightly lifted if ultra-dark so it stands clearly off #16181B surface)
        val fillPrimary = if (seed.luminance() < 0.06f) {
            hslToColor(hsl[0], max(0.60f, hsl[1]), 0.36f)
        } else seed
        val onFill = if (fillPrimary.luminance() > 0.36f) Color(0xFF0B0E11) else Color(0xFFFFFFFF)
        val pContainer = lerp(surface, liftedPrimary, 0.22f)
        val onPContainer = hslToColor(hsl[0], max(0.45f, hsl[1] * 0.85f), 0.86f)

        StudioDarkColors.copy(
            bg = bg,
            surface = surface,
            surfaceContainer = container,
            surfaceContainerHigh = containerHigh,
            outline = outline,
            outlineStrong = outlineStrong,
            primary = liftedPrimary,
            onPrimary = onFill,
            primaryContainer = pContainer,
            onPrimaryContainer = onPContainer,
            primaryFill = fillPrimary,
            onPrimaryFill = onFill,
            primaryFillBorder = Color.Transparent,
            groupBorder = Color.Transparent,
            snackbarAction = liftedPrimary,
        )
    }

    return PortaThemeSpec(
        id = "custom-${if (dark) "dark" else "light"}-${hex.removePrefix("#")}",
        colors = colors,
        shapes = StudioShapes,
        typeFamily = FontFamily.Default,
        motion = MotionStyle.SPRING,
        allowBlur = true,
        allowShadow = !dark,
    )
}

private fun rgbToHsl(c: Color): FloatArray {
    val r = c.red
    val g = c.green
    val b = c.blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val l = (maxC + minC) / 2f
    if (maxC == minC) return floatArrayOf(0f, 0f, l)
    val d = maxC - minC
    val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
    val h = when (maxC) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) / 6f
        g -> ((b - r) / d + 2f) / 6f
        else -> ((r - g) / d + 4f) / 6f
    }
    return floatArrayOf(h * 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(hDeg: Float, s: Float, l: Float): Color {
    val h = ((hDeg % 360f) + 360f) % 360f / 360f
    val sc = s.coerceIn(0f, 1f)
    val lc = l.coerceIn(0f, 1f)
    if (sc == 0f) return Color(lc, lc, lc, 1f)
    val q = if (lc < 0.5f) lc * (1f + sc) else lc + sc - lc * sc
    val p = 2f * lc - q
    fun hue2rgb(tRaw: Float): Float {
        var t = tRaw
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 1f / 2f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }
    return Color(
        red = hue2rgb(h + 1f / 3f).coerceIn(0f, 1f),
        green = hue2rgb(h).coerceIn(0f, 1f),
        blue = hue2rgb(h - 1f / 3f).coerceIn(0f, 1f),
        alpha = 1f,
    )
}
