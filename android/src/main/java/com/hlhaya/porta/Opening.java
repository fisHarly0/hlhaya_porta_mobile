package com.hlhaya.porta;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import static com.hlhaya.porta.PortaMark.*;

/** 单一时钟驱动徽标、字标和实际聊天控件。系统启动画面退出后才推进这一段。 */
final class Opening extends View {
    static final int DURATION = 1720;
    private final Ui ui;
    private final PortaMark logo;
    private final Paint letters = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final ValueAnimator clock = ValueAnimator.ofFloat(0,DURATION);
    private final ArrayList<Arrival> parts = new ArrayList<>();
    private final int[] xy = new int[2];
    private final String word = "Porta";
    private final float wordSize, wordWidth;
    private View content, target;
    private boolean complete, started;
    private float ms, endX, endY, endSize;

    private static final class Arrival {
        final View view;
        final int at, lift;
        Arrival(View v,int at,int lift) { view=v; this.at=at; this.lift=lift; }
        void seek(float time) {
            float p=out((time-at)/305);
            view.setAlpha(p);
            view.setTranslationY(lift*(1-p));
        }
    }

    Opening(Ui u) {
        super(u);
        ui = u;
        logo = new PortaMark(u);
        wordSize = u.dp(34);
        letters.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        letters.setTextSize(wordSize);
        letters.setColor(u.INK);
        wordWidth = letters.measureText(word);
        setContentDescription("跳过开场动画");
        setOnClickListener(v -> finish());
        clock.setDuration(DURATION);
        clock.setInterpolator(null);
        clock.addUpdateListener(a -> seek((Float)a.getAnimatedValue()));
        clock.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { finish(); }
        });
    }

    void attach(FrameLayout parent,View page) {
        content = page;
        parent.setBackgroundColor(ui.PAPER);
        content.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        content.setAlpha(0);
        if (target!=null) target.setAlpha(0);
        parent.addView(this,new FrameLayout.LayoutParams(-1,-1));
    }

    void logoTarget(View v) { target = v; }
    void reveal(View v,int at,int lift) { parts.add(new Arrival(v,at,ui.dp(lift))); }

    // start() 只在首帧可见时调用。键盘、旋转、临时退到后台均不会重播。
    private void start() {
        if (started || complete || !isAttachedToWindow() || getWidth()==0 || !hasWindowFocus()) return;
        started=true;
        clock.start();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) postOnAnimation(this::start);
    }

    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        super.onLayout(changed,l,t,r,b);
        if (complete) return;
        getLocationInWindow(xy);
        int x=xy[0], y=xy[1];
        if (target!=null) {
            target.getLocationInWindow(xy);
            endX=xy[0]-x+target.getWidth()/2f;
            endY=xy[1]-y+target.getHeight()/2f;
            endSize=target.getWidth()*1.26f;
        } else {
            endX=getWidth()/2f;
            endY=ui.dp(29);
            endSize=ui.dp(30);
        }
        if (!started) postOnAnimation(this::start);
    }

    private void seek(float time) {
        ms = time;
        // 空页面的子控件各自入场，避免整页再合成一层。历史页等标志淡出后才显示。
        content.setAlpha(target==null ? ease((ms-1220)/285) : ms>=1040 ? 1 : 0);
        for(int i=0;i<parts.size();i++) parts.get(i).seek(ms);
        invalidate();
    }

    void finish() {
        if (complete) return;
        complete=true;
        if (clock.isStarted()) clock.cancel();
        seek(DURATION);
        if (target!=null) target.setAlpha(1);
        content.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (getParent() instanceof ViewGroup) ((ViewGroup)getParent()).removeView(this);
    }

    @Override protected void onDetachedFromWindow() {
        complete=true;
        clock.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas c) {
        float fly = ease((ms-910)/445);
        float center=getWidth()*.5f;
        float size=Math.min(ui.dp(122),Math.min(getHeight()*.34f,getWidth()*.42f));
        float y=getHeight()*.5f-ui.dp(31)*out(ms/470);
        float xNow=mix(center,endX,fly), yNow=mix(y,endY,fly);
        float side=mix(size,endSize,fly);
        // 字标始终跟随图标的下沿，先让出空间，再由首页标题接上。
        if (target!=null || ms<1220) {
            if (target==null && ms>955) {
                float half=side*.55f;
                c.saveLayerAlpha(xNow-half,yNow-half,xNow+half,yNow+half,
                        Math.round(255*(1-ease((ms-955)/265))));
            }
            logo.draw(c,xNow,yNow,side,ms,ease((ms-970)/342));
            if (target==null && ms>955) c.restore();
        }
        if (ms<365 || ms>=1185) return;
        float fade=ease((ms-905)/280);
        float scale=1-.19f*fade;
        c.save();
        c.translate(center-wordWidth*.5f*scale,yNow+side*.5f+ui.dp(38)*scale);
        c.scale(scale,scale);
        if (ms<765) {
            for (int i=0;i<word.length();i++) {
                float t=out((ms-365-i*35)/260);
                letters.setAlpha(Math.round(255*t));
                c.drawText(word,i,i+1,letters.measureText(word,0,i),ui.dp(16)*(1-t),letters);
            }
        } else {
            letters.setAlpha(Math.round(255*(1-fade)));
            c.drawText(word,0,0,letters);
        }
        c.restore();
    }
}
