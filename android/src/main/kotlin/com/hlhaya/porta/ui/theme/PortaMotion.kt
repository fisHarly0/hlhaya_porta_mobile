package com.hlhaya.porta.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

enum class MotionSpeed(val encoded: Double, val label: String) {
    NORMAL(1.0, "标准"),
    FAST(2.0, "极速"),
    OFF(0.01, "关闭");

    companion object {
        fun from(value: Double): MotionSpeed = when {
            value <= 0.15 -> OFF
            value >= 1.5 -> FAST
            else -> NORMAL
        }
    }
}

@Immutable
data class MotionConfig(val speed: MotionSpeed) {
    val activeSpeed: MotionSpeed
        get() = if (!ValueAnimator.areAnimatorsEnabled()) MotionSpeed.OFF else speed

    val enabled: Boolean get() = activeSpeed != MotionSpeed.OFF

    fun snapBouncy(): AnimationSpec<Float> = when (activeSpeed) {
        MotionSpeed.NORMAL -> spring(dampingRatio = 0.88f, stiffness = 780f)
        MotionSpeed.FAST -> spring(dampingRatio = 0.94f, stiffness = 1400f)
        MotionSpeed.OFF -> snap()
    }

    fun springSoft(): AnimationSpec<Float> = when (activeSpeed) {
        MotionSpeed.NORMAL -> spring(dampingRatio = 0.92f, stiffness = 420f)
        MotionSpeed.FAST -> spring(dampingRatio = 0.96f, stiffness = 1100f)
        MotionSpeed.OFF -> snap()
    }

    fun springSnap(): AnimationSpec<Float> = when (activeSpeed) {
        MotionSpeed.NORMAL -> spring(dampingRatio = 0.92f, stiffness = 680f)
        MotionSpeed.FAST -> spring(dampingRatio = 0.96f, stiffness = 1500f)
        MotionSpeed.OFF -> snap()
    }

    fun springJelly(): AnimationSpec<Float> = when (activeSpeed) {
        MotionSpeed.NORMAL -> spring(dampingRatio = 0.84f, stiffness = 560f)
        MotionSpeed.FAST -> spring(dampingRatio = 0.92f, stiffness = 1200f)
        MotionSpeed.OFF -> snap()
    }

    fun <T> enterSpring(): FiniteAnimationSpec<T> = when (activeSpeed) {
        MotionSpeed.NORMAL -> spring(dampingRatio = 0.90f, stiffness = 460f)
        MotionSpeed.FAST -> spring(dampingRatio = 0.95f, stiffness = 1200f)
        MotionSpeed.OFF -> snap()
    }

    fun <T> exitTween(baseMs: Int = 160): FiniteAnimationSpec<T> = when (activeSpeed) {
        MotionSpeed.NORMAL -> tween(baseMs, easing = FastOutLinearInEasing)
        MotionSpeed.FAST -> tween(75, easing = FastOutLinearInEasing)
        MotionSpeed.OFF -> snap()
    }

    companion object {
        fun from(value: Double): MotionConfig = MotionConfig(MotionSpeed.from(value))
    }
}

val LocalPortaMotion = staticCompositionLocalOf { MotionConfig(MotionSpeed.NORMAL) }

object PortaHaptics {
    fun tick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun tap(view: View) {
        val code = if (Build.VERSION.SDK_INT >= 34) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun confirm(view: View) {
        val code = if (Build.VERSION.SDK_INT >= 30) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun hold(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}
