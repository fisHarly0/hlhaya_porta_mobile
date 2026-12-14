package com.hlhaya.porta;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.PathInterpolator;

final class Motion {
    private static final PathInterpolator EASE = new PathInterpolator(.20f,.78f,.18f,1f);

    static boolean enabled() { return ValueAnimator.areAnimatorsEnabled(); }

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
}
