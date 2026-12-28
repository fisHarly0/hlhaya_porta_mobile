package com.hlhaya.porta.overlay

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.provider.Settings
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Preferences for the floating overlay plugin, MediaProjection screen capture (Plan B),
 * background generation keep-alive, and WhatsNew display tracking.
 */
object OverlayPrefs {
    private const val PREFS = "porta_overlay_prefs"
    private const val K_OVERLAY = "overlay_enabled"
    private const val K_SCREEN_CAP = "screen_capture_enabled"
    private const val K_BG_KEEP_ALIVE = "bg_keep_alive_enabled"
    private const val K_SOLVE_PROMPT = "solve_prompt"
    private const val K_BALL_RIGHT = "ball_side_right"
    private const val K_BALL_Y_FRAC = "ball_y_fraction"
    private const val K_WHATS_NEW_BUILD = "last_whats_new_build"
    private const val K_LAST_CROP_RECT = "last_crop_rect"
    private const val K_LAST_PRESET_IDX = "last_crop_preset_idx"
    private const val K_LAST_CHECKIN_DAY = "last_checkin_prompt_day"

    const val QUICK_ANSWER_PROMPT = "请直接看图作答：第一行只写【答案】与最终选项或结果；下面用不超过 3 行精简要点给出核心依据或计算步骤，不要寒暄和废话。"
    const val DEFAULT_SOLVE_PROMPT = "请识别图中的题目，给出清晰的解题思路、关键步骤和最终答案。"
    val DEFAULT_CROP_RECT = floatArrayOf(0.08f, 0.22f, 0.92f, 0.62f)

    private fun sp(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun canDrawOverlays(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    fun isOverlayEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(K_OVERLAY, false)
    fun setOverlayEnabled(ctx: Context, enabled: Boolean) { sp(ctx).edit().putBoolean(K_OVERLAY, enabled).apply() }

    fun isScreenCaptureEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(K_SCREEN_CAP, true)
    fun setScreenCaptureEnabled(ctx: Context, enabled: Boolean) { sp(ctx).edit().putBoolean(K_SCREEN_CAP, enabled).apply() }

    fun isBgKeepAliveEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(K_BG_KEEP_ALIVE, true)
    fun setBgKeepAliveEnabled(ctx: Context, enabled: Boolean) { sp(ctx).edit().putBoolean(K_BG_KEEP_ALIVE, enabled).apply() }

    fun solvePrompt(ctx: Context): String =
        sp(ctx).getString(K_SOLVE_PROMPT, DEFAULT_SOLVE_PROMPT)?.takeIf { it.isNotBlank() } ?: DEFAULT_SOLVE_PROMPT

    fun setSolvePrompt(ctx: Context, prompt: String) {
        val clean = prompt.trim().ifEmpty { DEFAULT_SOLVE_PROMPT }
        sp(ctx).edit().putString(K_SOLVE_PROMPT, clean.take(400)).apply()
    }

    fun isBallSideRight(ctx: Context): Boolean = sp(ctx).getBoolean(K_BALL_RIGHT, true)
    fun ballYFraction(ctx: Context): Float = sp(ctx).getFloat(K_BALL_Y_FRAC, 0.42f).coerceIn(0.10f, 0.85f)

    fun saveBallPosition(ctx: Context, rightSide: Boolean, yFraction: Float) {
        sp(ctx).edit()
            .putBoolean(K_BALL_RIGHT, rightSide)
            .putFloat(K_BALL_Y_FRAC, yFraction.coerceIn(0.10f, 0.85f))
            .apply()
    }

    fun lastWhatsNewBuild(ctx: Context): Int = sp(ctx).getInt(K_WHATS_NEW_BUILD, 0)
    fun markWhatsNewSeen(ctx: Context, buildCode: Int) {
        sp(ctx).edit().putInt(K_WHATS_NEW_BUILD, buildCode).apply()
    }

    fun hasSavedCropRect(ctx: Context): Boolean =
        OverlayMath.decodeCropRect(sp(ctx).getString(K_LAST_CROP_RECT, null)) != null

    fun lastCropRect(ctx: Context): FloatArray =
        OverlayMath.decodeCropRect(sp(ctx).getString(K_LAST_CROP_RECT, null)) ?: DEFAULT_CROP_RECT.copyOf()

    fun saveCropRect(ctx: Context, rect: FloatArray) {
        if (rect.size != 4) return
        sp(ctx).edit().putString(K_LAST_CROP_RECT, OverlayMath.encodeCropRect(rect)).apply()
    }

    fun lastCropPresetIndex(ctx: Context, maxExclusive: Int): Int {
        val cap = maxExclusive.coerceAtLeast(1)
        return sp(ctx).getInt(K_LAST_PRESET_IDX, 0).coerceIn(0, cap - 1)
    }

    fun setLastCropPresetIndex(ctx: Context, index: Int) {
        sp(ctx).edit().putInt(K_LAST_PRESET_IDX, index.coerceAtLeast(0)).apply()
    }

    fun lastCheckInPromptDay(ctx: Context): String =
        sp(ctx).getString(K_LAST_CHECKIN_DAY, "").orEmpty()

    fun markCheckInPromptSeen(ctx: Context, key: String) {
        sp(ctx).edit().putString(K_LAST_CHECKIN_DAY, key).apply()
    }
}

/**
 * Pure geometry and capture-guard helpers unit-tested via OverlayAndFlowSmoke.
 */
object OverlayMath {
    fun snapEdgeX(currentX: Int, screenWidth: Int, viewWidth: Int, marginPx: Int): Pair<Int, Boolean> {
        val maxX = (screenWidth - viewWidth - marginPx).coerceAtLeast(marginPx)
        val center = currentX + viewWidth / 2
        val snapRight = center >= screenWidth / 2
        return (if (snapRight) maxX else marginPx) to snapRight
    }

    fun clampY(y: Int, screenHeight: Int, viewHeight: Int, topInset: Int, bottomInset: Int): Int {
        val minY = topInset.coerceAtLeast(0)
        val maxY = (screenHeight - viewHeight - bottomInset).coerceAtLeast(minY)
        return y.coerceIn(minY, maxY)
    }

    fun clampCropRect(left: Float, top: Float, right: Float, bottom: Float, minSpan: Float = 0.08f): FloatArray {
        val span = minSpan.coerceIn(0.02f, 0.5f)
        var l = left.coerceIn(0f, 1f - span)
        var t = top.coerceIn(0f, 1f - span)
        var r = right.coerceIn(l + span, 1f)
        var b = bottom.coerceIn(t + span, 1f)
        if (r - l < span) l = (r - span).coerceAtLeast(0f)
        if (b - t < span) t = (b - span).coerceAtLeast(0f)
        return floatArrayOf(l, t, r, b)
    }

    fun computeCropPixels(norm: FloatArray, width: Int, height: Int): IntArray {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val c = clampCropRect(norm[0], norm[1], norm[2], norm[3])
        val x = (c[0] * safeW).roundToInt().coerceIn(0, safeW - 1)
        val y = (c[1] * safeH).roundToInt().coerceIn(0, safeH - 1)
        val w = ((c[2] - c[0]) * safeW).roundToInt().coerceIn(1, safeW - x)
        val h = ((c[3] - c[1]) * safeH).roundToInt().coerceIn(1, safeH - y)
        return intArrayOf(x, y, w, h)
    }

    /** Detects black frames produced when target apps set FLAG_SECURE against MediaProjection. */
    fun isLikelyBlackFrame(samplePixels: IntArray): Boolean {
        if (samplePixels.isEmpty()) return false
        var dark = 0
        for (px in samplePixels) {
            if (Color.red(px) <= 8 && Color.green(px) <= 8 && Color.blue(px) <= 8) {
                dark++
            }
        }
        return dark.toFloat() / samplePixels.size.toFloat() >= 0.97f
    }

    fun isFullScreenRect(rect: FloatArray): Boolean =
        rect.size == 4 &&
            rect[0] <= 0.005f &&
            rect[1] <= 0.005f &&
            rect[2] >= 0.995f &&
            rect[3] >= 0.995f

    fun encodeCropRect(rect: FloatArray): String {
        val c = clampCropRect(rect[0], rect[1], rect[2], rect[3])
        return String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", c[0], c[1], c[2], c[3])
    }

    fun decodeCropRect(raw: String?): FloatArray? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(',')
        if (parts.size != 4) return null
        val vals = FloatArray(4)
        for (i in 0..3) {
            val v = parts[i].trim().toFloatOrNull() ?: return null
            if (!v.isFinite()) return null
            vals[i] = v
        }
        return clampCropRect(vals[0], vals[1], vals[2], vals[3])
    }

    /** Computes evenly spaced clockwise orbital centers (starting at 12 o'clock / -90 deg by default). */
    fun radialRingPositions(
        centerX: Float,
        centerY: Float,
        radius: Float,
        count: Int,
        startAngleDeg: Float = -90f,
    ): List<Pair<Float, Float>> {
        if (count <= 0) return emptyList()
        val step = 360.0 / count.toDouble()
        return List(count) { idx ->
            val rad = Math.toRadians(startAngleDeg.toDouble() + step * idx)
            val x = centerX + (radius * cos(rad)).toFloat()
            val y = centerY + (radius * sin(rad)).toFloat()
            x to y
        }
    }

    /** Places the radial ring centered on the orb while clamping all ring items safely inside screen bounds. */
    fun clampRadialMenuOrigin(
        orbCenterX: Int,
        orbCenterY: Int,
        menuWidth: Int,
        menuHeight: Int,
        ringCenterX: Int,
        ringCenterY: Int,
        screenWidth: Int,
        screenHeight: Int,
        marginX: Int,
        topInset: Int,
        bottomInset: Int,
    ): Pair<Int, Int> {
        val minX = marginX.coerceAtLeast(0)
        val maxX = (screenWidth - menuWidth - minX).coerceAtLeast(minX)
        val minY = topInset.coerceAtLeast(0)
        val maxY = (screenHeight - menuHeight - bottomInset).coerceAtLeast(minY)
        val clampedX = (orbCenterX - ringCenterX).coerceIn(minX, maxX)
        val clampedY = (orbCenterY - ringCenterY).coerceIn(minY, maxY)
        return clampedX to clampedY
    }
}
