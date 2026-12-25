package com.hlhaya.porta.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)

enum class MotionSpeed(val encoded: Double, val label: String) {
    NORMAL(1.0, "标准"),
    FAST(2.0, "快速"),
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
data class MotionConfig(
    val speed: MotionSpeed,
    val style: MotionStyle = MotionStyle.SPRING,
) {
    val activeSpeed: MotionSpeed
        get() = if (!ValueAnimator.areAnimatorsEnabled()) MotionSpeed.OFF else speed

    val enabled: Boolean get() = activeSpeed != MotionSpeed.OFF
    val isStepStyle: Boolean get() = style == MotionStyle.STEPS

    private fun stepMs(baseMs: Int = 110): Int = if (activeSpeed == MotionSpeed.FAST) (baseMs * 65) / 100 else baseMs

    fun snapBouncy(): AnimationSpec<Float> = when {
        !enabled -> snap()
        isStepStyle -> tween(stepMs(110), easing = LinearEasing)
        activeSpeed == MotionSpeed.FAST -> spring(dampingRatio = 0.96f, stiffness = 1300f)
        else -> spring(dampingRatio = 0.92f, stiffness = 720f)
    }

    fun springSoft(): AnimationSpec<Float> = when {
        !enabled -> snap()
        isStepStyle -> tween(stepMs(110), easing = LinearEasing)
        activeSpeed == MotionSpeed.FAST -> spring(dampingRatio = 0.96f, stiffness = 1100f)
        else -> spring(dampingRatio = 0.92f, stiffness = 420f)
    }

    fun springSnap(): AnimationSpec<Float> = when {
        !enabled -> snap()
        isStepStyle -> tween(stepMs(110), easing = LinearEasing)
        activeSpeed == MotionSpeed.FAST -> spring(dampingRatio = 0.96f, stiffness = 1400f)
        else -> spring(dampingRatio = 0.92f, stiffness = 680f)
    }

    fun springJelly(): AnimationSpec<Float> = springSnap()

    fun <T> enterSpring(): FiniteAnimationSpec<T> = when {
        !enabled -> snap()
        isStepStyle -> tween(stepMs(110), easing = LinearEasing)
        activeSpeed == MotionSpeed.FAST -> spring(dampingRatio = 0.95f, stiffness = 1100f)
        else -> spring(dampingRatio = 0.90f, stiffness = 380f)
    }

    fun <T> pageEnter(forward: Boolean = true): FiniteAnimationSpec<T> = when {
        !enabled -> snap()
        isStepStyle -> tween(stepMs(110), easing = LinearEasing)
        activeSpeed == MotionSpeed.FAST -> tween(if (forward) 180 else 150, easing = EmphasizedDecelerate)
        else -> tween(if (forward) 300 else 250, easing = EmphasizedDecelerate)
    }

    fun <T> fadeThrough(): FiniteAnimationSpec<T> = when {
        !enabled -> snap()
        isStepStyle -> snap()
        activeSpeed == MotionSpeed.FAST -> tween(130, easing = LinearEasing)
        else -> tween(210, easing = EmphasizedDecelerate)
    }

    fun <T> sheetEnter(): FiniteAnimationSpec<T> = when {
        !enabled -> snap()
        isStepStyle -> tween(stepMs(150), easing = LinearEasing)
        activeSpeed == MotionSpeed.FAST -> spring(dampingRatio = 0.95f, stiffness = 900f)
        else -> spring(dampingRatio = 0.90f, stiffness = 380f)
    }

    fun <T> exitTween(baseMs: Int = 180): FiniteAnimationSpec<T> = when {
        !enabled -> snap()
        isStepStyle -> tween(stepMs(110), easing = LinearEasing)
        activeSpeed == MotionSpeed.FAST -> tween(90, easing = FastOutLinearInEasing)
        else -> tween(baseMs, easing = FastOutLinearInEasing)
    }

    companion object {
        fun from(value: Double, style: MotionStyle = MotionStyle.SPRING): MotionConfig =
            MotionConfig(MotionSpeed.from(value), style)
    }
}

val LocalPortaMotion = staticCompositionLocalOf { MotionConfig(MotionSpeed.NORMAL, MotionStyle.SPRING) }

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
