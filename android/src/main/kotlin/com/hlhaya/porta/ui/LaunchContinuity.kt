package com.hlhaya.porta.ui

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.DecelerateInterpolator
import androidx.compose.ui.graphics.toArgb
import androidx.core.animation.doOnEnd
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.theme.AppearancePrefs
import com.hlhaya.porta.ui.theme.PortaThemeStore
import com.hlhaya.porta.ui.theme.buildCustomThemeSpec

/**
 * Keeps the cold-start sequence visually continuous:
 * system splash -> (held until the encrypted vault is ready) -> opening overlay frame 0 -> home.
 * The cached appearance lets the first Compose frame and window background use the user's real
 * theme instead of flashing the default light palette before the vault decrypts.
 */
object LaunchContinuity {
    private const val PREFS = "porta_launch_appearance"
    private const val MAX_SPLASH_HOLD_MS = 1600L

    fun loadAppearance(ctx: Context): AppearancePrefs {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!sp.contains("theme")) return AppearancePrefs()
        return AppearancePrefs(
            theme = sp.getInt("theme", 1).coerceIn(0, 2),
            contrast = sp.getFloat("contrast", 1f).toDouble(),
            speed = sp.getFloat("speed", 1f).toDouble(),
            glass = sp.getBoolean("glass", true),
            terminalDark = sp.getBoolean("terminalDark", false),
            intro = sp.getBoolean("intro", true),
        )
    }

    fun saveAppearance(ctx: Context, p: AppearancePrefs) {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (sp.getInt("theme", -1) == p.theme && sp.getFloat("contrast", -1f) == p.contrast.toFloat() &&
            sp.getFloat("speed", -1f) == p.speed.toFloat() && sp.getBoolean("terminalDark", !p.terminalDark) == p.terminalDark &&
            sp.getBoolean("intro", !p.intro) == p.intro && sp.getBoolean("glass", !p.glass) == p.glass
        ) return
        sp.edit()
            .putInt("theme", p.theme)
            .putFloat("contrast", p.contrast.toFloat())
            .putFloat("speed", p.speed.toFloat())
            .putBoolean("glass", p.glass)
            .putBoolean("terminalDark", p.terminalDark)
            .putBoolean("intro", p.intro)
            .apply()
    }

    private fun isDark(activity: Activity, p: AppearancePrefs): Boolean {
        val systemDark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return when (p.theme) { 2 -> true; 1 -> false; else -> systemDark }
    }

    private fun windowBg(activity: Activity, p: AppearancePrefs): Int {
        val extra = PortaThemeStore.ensureLoaded(activity)
        val dark = isDark(activity, p)
        return when {
            p.terminalDark && dark -> 0xFF000000.toInt()
            p.terminalDark && !dark -> 0xFFF5F2E9.toInt()
            extra.customEnabled -> buildCustomThemeSpec(extra.customHex, extra.customDark).colors.bg.toArgb()
            dark -> 0xFF131416.toInt()
            else -> 0xFFF5F2E9.toInt()
        }
    }

    /** Persists a matching splash theme for the next cold start (API 33+), so splash and first frame agree. */
    fun syncSplashTheme(activity: Activity, p: AppearancePrefs) {
        if (Build.VERSION.SDK_INT < 33) return
        val extra = PortaThemeStore.ensureLoaded(activity)
        val dark = isDark(activity, p)
        val styleRes = when {
            p.terminalDark && dark -> com.hlhaya.porta.R.style.PortaSplashTerminalNight
            p.terminalDark && !dark -> com.hlhaya.porta.R.style.PortaSplashTerminalDay
            extra.customEnabled -> if (extra.customDark) com.hlhaya.porta.R.style.PortaSplashDark else com.hlhaya.porta.R.style.PortaSplashTerminalDay
            dark -> com.hlhaya.porta.R.style.PortaSplashDark
            else -> com.hlhaya.porta.R.style.PortaSplashTerminalDay
        }
        runCatching { activity.splashScreen.setSplashScreenTheme(styleRes) }
    }

    /** Call before setContent. Replaces the dotted launch drawable and holds the splash until data is ready. */
    fun install(activity: Activity, controller: PortaController) {
        activity.window.setBackgroundDrawable(ColorDrawable(windowBg(activity, loadAppearance(activity))))
        val content = activity.findViewById<View>(android.R.id.content)
        val start = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val ready = controller.state().ready || SystemClock.uptimeMillis() - start > MAX_SPLASH_HOLD_MS
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this)
                return ready
            }
        })
        if (Build.VERSION.SDK_INT >= 31) {
            activity.splashScreen.setOnExitAnimationListener { splashView ->
                ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f).apply {
                    duration = 220L
                    interpolator = DecelerateInterpolator()
                    doOnEnd { splashView.remove() }
                    start()
                }
            }
        }
    }
}
