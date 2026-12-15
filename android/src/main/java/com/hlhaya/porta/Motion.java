package com.hlhaya.porta;

import android.animation.ValueAnimator;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.PathInterpolator;

final class Motion {
    static final PathInterpolator EASE = new PathInterpolator(.20f,.78f,.18f,1f);

    static boolean enabled() { return ValueAnimator.areAnimatorsEnabled(); }

    /** 克制的系统级触觉反馈，遵循设备全局触感开关，不申请震动权限。 */
    static void tick(View v) {
        if (v != null) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }
    static void tap(View v) {
        if (v != null) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }
    static void confirm(View v) {
        if (v == null) return;
        v.performHapticFeedback(Build.VERSION.SDK_INT >= 30
                ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.CONTEXT_CLICK);
    }
    static void hold(View v) {
        if (v != null) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    /** 长记录里有数十个图标，实际按下时再创建动效。 */
    static final class Pressable extends android.widget.FrameLayout {
        Pressable(Ui ui) { super(ui); }
        @Override public void setPressed(boolean pressed) {
            boolean changed=pressed!=isPressed();
            super.setPressed(pressed);
            if(!changed || !isAttachedToWindow()) return;
            if(!enabled()) { setScaleX(1); setScaleY(1); return; }
            float size=pressed?.93f:1f;
            animate().scaleX(size).scaleY(size).setDuration(pressed?80:165).setInterpolator(EASE).start();
        }
    }

    static void appear(View view, long delay, int travel, int duration) {
        if (!enabled()) return;
        view.setAlpha(.02f);
        view.setTranslationY(travel);
        view.animate().alpha(1f).translationY(0).setStartDelay(delay).setDuration(duration)
                .setInterpolator(EASE).start();
    }

    static void slideX(View view, int travel, int duration) {
        if (!enabled()) return;
        view.setAlpha(.08f);
        view.setTranslationX(travel);
        view.animate().alpha(1f).translationX(0).setDuration(duration)
                .setInterpolator(EASE).start();
    }
}
