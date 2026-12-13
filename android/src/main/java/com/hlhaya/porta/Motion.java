package com.hlhaya.porta;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.PathInterpolator;

final class Motion {
    private static final PathInterpolator EASE = new PathInterpolator(.20f,.78f,.18f,1f);

    static boolean enabled() { return ValueAnimator.areAnimatorsEnabled(); }

    static void appear(View view, long delay, int travel, int duration) {
        if (!enabled()) return;
        view.setAlpha(.02f);
        view.setTranslationY(travel);
        view.animate().alpha(1f).translationY(0).setStartDelay(delay).setDuration(duration)
                .setInterpolator(EASE).start();
    }
}
