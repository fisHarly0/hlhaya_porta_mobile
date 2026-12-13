package com.hlhaya.porta;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.View;
import android.view.animation.PathInterpolator;

/** 用实际视图构建开场。没有遮罩、等待网络的步骤或单独的启动 Activity。 */
final class Motion {
    private static final PathInterpolator EASE = new PathInterpolator(.20f,.78f,.18f,1f);

    static void appear(View view, long delay, int travel, int duration) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        view.setAlpha(.02f);
        view.setTranslationY(travel);
        view.animate().alpha(1f).translationY(0).setStartDelay(delay).setDuration(duration)
                .setInterpolator(EASE).start();
    }

    static void arrive(Ui u, View v, long delay, int distance) {
        if (u.entrance) appear(v,delay,u.dp(distance),410);
    }

    static final class Mark extends View {
        private final Path fold = new Path();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors;
        private float progress = 1;
        private ValueAnimator animator;

        Mark(Ui u) {
            super(u);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            colors = u.dark ? new int[]{0xff8cdbc2,0xff5ca696,0xffd8b788,0xffafeddb}
                    : new int[]{0xff166b5c,0xff56a18a,0xffc79662,0xff146859};
            // Porta 图标的三片折面从各自的方向合拢，落点与静态标记相同。
            // 每片正好覆盖 120°，接缝留出相同的间隙，避免深色下叠出细边。
            fold.moveTo(55.6f,83.8f); fold.lineTo(128,42); fold.lineTo(200.4f,83.8f);
            fold.lineTo(175.9f,97.95f); fold.lineTo(128,70.3f); fold.lineTo(80.1f,97.95f);
            fold.close();
            if (u.entrance && ValueAnimator.areAnimatorsEnabled()) {
                progress = 0;
                animator = ValueAnimator.ofFloat(0,1);
                animator.setInterpolator(null);
                animator.setDuration(890);
                animator.addUpdateListener(a -> { progress = (float)a.getAnimatedValue(); invalidate(); });
            }
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (animator != null) animator.start();
        }
        @Override protected void onDetachedFromWindow() {
            if (animator != null) { animator.cancel(); animator = null; progress = 1; }
            super.onDetachedFromWindow();
        }
        private float part(float start, float length) {
            return EASE.getInterpolation(Math.min(1,Math.max(0,(progress-start)/length)));
        }
        @Override protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(),getHeight())/202f;
            c.translate(getWidth()/2f,getHeight()/2f);
            c.scale(s,s);
            for (int i=0;i<3;i++) {
                float t = part(i*.10f,.62f);
                c.save();
                c.rotate(i*120-25*(1-t));
                c.translate(-128,-128-37*(1-t));
                paint.setColor(colors[i]);
                paint.setAlpha(Math.round(t*255));
                c.drawPath(fold,paint);
                c.restore();
            }
            float t = part(.43f,.55f);
            paint.setColor(colors[3]);
            c.drawCircle(0,0,12*t,paint);
        }
    }
}
