package com.hlhaya.porta;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import static com.hlhaya.porta.PortaMark.*;

/** 单一时钟驱动首启完整仪式（2750ms）与日常精简快启（980ms）。系统启动画面退出后才推进这一段。 */
final class Opening extends FrameLayout {
    static final int DURATION = 2750;
    static final int REPEAT_DURATION = 980;
    private final Ui ui;
    private final PortaMark logo;
    private final boolean full;
    private final int total, lockMs, flightStart, flightEnd, portaIn, portaFull, portaOut, homeShow;
    private final View stamp, type;
    private boolean sealed, written;
    private final Paint letters = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final float[] charWidths = new float[5];
    private final ValueAnimator clock;
    private final ArrayList<Arrival> parts = new ArrayList<>();
    private final int[] xy = new int[2];
    private final String word = "PORTA";
    private final Runnable onDone;
    private View content, target;
    private boolean complete, started;
    private float ms, endX, endY, endSize;

    private static final class Arrival {
        final View view;
        final int at, dur, lift;
        float previous = -1;
        Arrival(View v, int at, int dur, int lift) { view = v; this.at = at; this.dur = dur; this.lift = lift; }
        void seek(float time) {
            float p = handoffEase((time - at) / dur);
            if (previous == p) return;
            previous = p;
            view.setAlpha(p);
            view.setTranslationY(lift * (1f - p));
        }
    }

    Opening(Ui u) { this(u, true, null); }

    Opening(Ui u, boolean fullCeremony, Runnable onDone) {
        super(u);
        ui = u;
        full = fullCeremony;
        this.onDone = onDone;
        logo = new PortaMark(u);
        if (full) {
            total = DURATION;
            lockMs = 1780;
            flightStart = 2120;
            flightEnd = 2710;
            portaIn = 1460;
            portaFull = 1850;
            portaOut = 2090;
            homeShow = 2220;
        } else {
            total = REPEAT_DURATION;
            lockMs = 410;
            flightStart = 500;
            flightEnd = 945;
            portaIn = 160;
            portaFull = 380;
            portaOut = 475;
            homeShow = 560;
        }
        letters.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        letters.setTextSize(u.dp(22));
        letters.setColor(u.ACCENT);
        for (int i = 0; i < word.length(); i++) charWidths[i] = letters.measureText(word, i, i + 1);

        stamp = mark(false);
        type = new View(u) {
            @Override public boolean hasOverlappingRendering() { return false; }
            @Override protected void onDraw(Canvas c) { drawWord(c); }
        };
        type.setPivotY(u.dp(32));
        type.setAlpha(0);
        addView(type, new FrameLayout.LayoutParams(u.dp(220), u.dp(60), Gravity.TOP | Gravity.LEFT));
        setContentDescription("跳过开场动画");
        setOnClickListener(v -> finish());

        clock = ValueAnimator.ofFloat(0, total);
        clock.setDuration(total);
        clock.setInterpolator(null);
        clock.addUpdateListener(a -> seek((Float)a.getAnimatedValue()));
        clock.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { finish(); }
        });
    }

    void attach(FrameLayout parent, View page) {
        content = page;
        content.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        content.setAlpha(0);
        if (target != null) target.setAlpha(0);
        parent.addView(this, new FrameLayout.LayoutParams(-1, -1));
    }

    void logoTarget(View v) { target = v; }

    void reveal(View v, int at, int lift) {
        int rel = Math.max(0, at - 965);
        int mapped = full ? homeShow + rel : homeShow + Math.round(rel * 0.65f);
        int dur = full ? 310 : 225;
        parts.add(new Arrival(v, mapped, dur, ui.dp(lift)));
    }

    // start() 只在首帧可见时调用。键盘、旋转、临时退到后台均不会重播。
    private void start() {
        if (started || complete || !isAttachedToWindow() || getWidth() == 0 || !hasWindowFocus()) return;
        started = true;
        ui.refresh.during(total + 100);
        clock.start();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && !started) postOnAnimation(this::start);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (complete) return;
        getLocationInWindow(xy);
        int x = xy[0], y = xy[1];
        if (target != null) {
            target.getLocationInWindow(xy);
            endX = xy[0] - x + target.getWidth() / 2f;
            endY = xy[1] - y + target.getHeight() / 2f;
            endSize = target.getWidth() * 1.26f;
        } else {
            endX = getWidth() / 2f;
            endY = ui.dp(29);
            endSize = ui.dp(30);
        }
        seek(ms);
        if (!started) postOnAnimation(this::start);
    }

    // 主飞行曲线与 iOS 端保持一致；定印呼吸后以长尾减速无重落位。
    static float travel(float time) { return handoffEase((time-2120)/590); }
    static float repeatTravel(float time) { return handoffEase((time-500)/445); }

    private void seek(float time) {
        ms = time;
        float opacity = target == null ? ease((ms - homeShow) / (full ? 320f : 220f)) : (ms >= homeShow ? 1f : 0f);
        if (content.getAlpha() != opacity) content.setAlpha(opacity);
        for (int i = 0; i < parts.size(); i++) parts.get(i).seek(ms);

        float fly = full ? travel(ms) : repeatTravel(ms);
        float lift = ui.dp(16) * handoffEase((ms - portaIn) / (full ? 380f : 220f));
        float x = mix(getWidth() * 0.5f, endX, fly);
        float y = mix(getHeight() * 0.48f - lift, endY, fly);
        float startSize = Math.min(ui.dp(136), Math.min(getHeight() * 0.34f, getWidth() * 0.44f));
        float side = mix(startSize, endSize, fly);

        boolean landed = ms >= flightEnd;
        if (landed && target != null) target.setAlpha(1);
        float handoff = target == null ? ease((ms - (flightStart + 80)) / (flightEnd - flightStart - 80)) : 0f;
        move(stamp, x, y, side, landed ? 0f : (1f - handoff));
        if (!sealed) {
            stamp.invalidate();
            if (full) {
                sealed=ms>=1780;
            } else {
                sealed = ms >= lockMs;
            }
        }

        float pIn = handoffEase((ms - portaIn) / (float)(portaFull - portaIn));
        float pOut = ease((ms - portaOut) / (full ? 250f : 180f));
        float wScale = mix(0.96f, 1.0f, pIn) * (1f - 0.12f * pOut);
        float rise = ui.dp(10) * (1f - pIn) - ui.dp(8) * pOut;
        float base = y + side * 0.49f + ui.dp(36) * wScale + rise;
        type.setTranslationX(x - type.getWidth() * 0.5f);
        type.setTranslationY(base - ui.dp(32));
        type.setScaleX(wScale);
        type.setScaleY(wScale);
        type.setAlpha(ms < portaIn ? 0f : pIn * (1f - pOut));
        if (ms >= portaIn && !written) {
            type.invalidate();
            written = ms >= portaFull;
        }
    }

    private void move(View view, float x, float y, float size, float alpha) {
        view.setAlpha(alpha);
        if (alpha <= 0 || view.getWidth() == 0) return;
        float half = view.getWidth() * 0.5f;
        view.setTranslationX(x - half);
        view.setTranslationY(y - half);
        float scale = size / view.getWidth();
        view.setScaleX(scale);
        view.setScaleY(scale);
    }

    void finish() {
        if (complete) return;
        complete = true;
        ui.refresh.clear();
        if (clock.isStarted()) clock.cancel();
        seek(total);
        if (target != null) target.setAlpha(1);
        content.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (getParent() instanceof ViewGroup) ((ViewGroup)getParent()).removeView(this);
        if (onDone != null) onDone.run();
    }

    @Override protected void onDetachedFromWindow() {
        complete = true;
        clock.cancel();
        super.onDetachedFromWindow();
    }

    private View mark(final boolean docked) {
        View view = new View(ui) {
            @Override protected void onDraw(Canvas c) {
                float center = getWidth() * 0.5f;
                logo.draw(c, center, center, getWidth(),
                        docked ? total : Math.min(ms, lockMs),
                        docked ? 1f : 0f, !full);
            }
        };
        view.setAlpha(0);
        addView(view, new FrameLayout.LayoutParams(ui.dp(136), ui.dp(136), Gravity.TOP | Gravity.LEFT));
        return view;
    }

    private void drawWord(Canvas c) {
        float pIn = handoffEase((ms - portaIn) / (float)(portaFull - portaIn));
        float track = mix(ui.dp(10.5f), ui.dp(6.0f), pIn);
        float totalW = track * (word.length() - 1);
        for (float w : charWidths) totalW += w;
        float cursor = (type.getWidth() - totalW) * 0.5f;
        float baseline = ui.dp(34);
        letters.setAlpha(255);
        for (int i = 0; i < word.length(); i++) {
            c.drawText(word, i, i + 1, cursor, baseline, letters);
            cursor += charWidths[i] + track;
        }
    }
}
