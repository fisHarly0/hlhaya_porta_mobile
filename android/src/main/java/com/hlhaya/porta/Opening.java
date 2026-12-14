package com.hlhaya.porta;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import static com.hlhaya.porta.PortaMark.*;

/** 单一时钟驱动徽标、字标和实际聊天控件。系统启动画面退出后才推进这一段。 */
final class Opening extends FrameLayout {
    static final int DURATION = 1720;
    private final Ui ui;
    private final PortaMark logo;
    private final View stamp,color,type;
    private boolean sealed,written;
    private final float[] positions=new float[5];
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
        float previous=-1;
        Arrival(View v,int at,int lift) { view=v; this.at=at; this.lift=lift; }
        void seek(float time) {
            float p=out((time-at)/305);
            if (previous==p) return;
            previous=p;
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
        for(int i=1;i<positions.length;i++) positions[i]=letters.measureText(word,0,i);
        stamp=mark(false);
        color=mark(true);
        type=new View(u) {
            @Override public boolean hasOverlappingRendering() { return false; }
            @Override protected void onDraw(Canvas c) { drawWord(c); }
        };
        type.setPivotY(u.dp(40));
        type.setAlpha(0);
        addView(type,new FrameLayout.LayoutParams(u.dp(152),u.dp(70),Gravity.TOP|Gravity.LEFT));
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
        ui.refresh.during(DURATION+100);
        clock.start();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && !started) postOnAnimation(this::start);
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
        seek(ms);
        if (!started) postOnAnimation(this::start);
    }

    // 最后一片折面仍在收拢时就开始轻微移动，避免在交接前停一拍。
    static float travel(float time) { return ease((time-716)/639); }

    private void seek(float time) {
        ms = time;
        // 空页面的子控件各自入场，避免整页再合成一层。历史页与标志短暂交叠，避免中间出现空白帧。
        float opacity=target==null ? ease((ms-1080)/340) : ms>=965 ? 1 : 0;
        if(content.getAlpha()!=opacity) content.setAlpha(opacity);
        for(int i=0;i<parts.size();i++) parts.get(i).seek(ms);
        float fly=travel(ms);
        float x=mix(getWidth()*.5f,endX,fly);
        float y=mix(getHeight()*.5f-ui.dp(31)*out(ms/625),endY,fly);
        float size=Math.min(ui.dp(122),Math.min(getHeight()*.34f,getWidth()*.42f));
        float side=mix(size,endSize,fly);
        float dock=target==null ? ease((ms-878)/377) : ease((ms-862)/465);
        boolean landed=ms>=(target==null?1255:1355);
        if(landed && target!=null) target.setAlpha(1);
        // 组装完成后两个图层的路径不再变化。合成器只需要移动、缩放并交接颜色。
        move(stamp,x,y,side,landed?0:1-dock);
        if(target!=null) move(color,x,y,side,landed?0:dock);
        if(!sealed) {
            stamp.invalidate();
            sealed=ms>=790;
        }
        float fade=ease((ms-786)/305);
        float scale=1-.19f*fade;
        float base=y+side*.5f+ui.dp(38)*scale;
        type.setTranslationX(x-type.getWidth()*.5f);
        type.setTranslationY(base-ui.dp(40));
        type.setScaleX(scale); type.setScaleY(scale);
        type.setAlpha(ms<365?0:1-fade);
        if(ms>=365 && !written) {
            type.invalidate();
            written=ms>=765;
        }
    }

    private void move(View view,float x,float y,float size,float alpha) {
        view.setAlpha(alpha);
        if(alpha<=0 || view.getWidth()==0) return;
        float half=view.getWidth()*.5f;
        view.setTranslationX(x-half); view.setTranslationY(y-half);
        float scale=size/view.getWidth();
        view.setScaleX(scale); view.setScaleY(scale);
    }

    void finish() {
        if (complete) return;
        complete=true;
        ui.refresh.clear();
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

    private View mark(final boolean docked) {
        View view=new View(ui) {
            @Override protected void onDraw(Canvas c) {
                float center=getWidth()*.5f;
                logo.draw(c,center,center,getWidth(),docked?DURATION:Math.min(ms,790),docked?1:0);
            }
        };
        view.setAlpha(0);
        addView(view,new FrameLayout.LayoutParams(ui.dp(122),ui.dp(122),Gravity.TOP|Gravity.LEFT));
        return view;
    }

    private void drawWord(Canvas c) {
        float left=(type.getWidth()-wordWidth)*.5f;
        if(ms>=765) {
            letters.setAlpha(255);
            c.drawText(word,left,ui.dp(40),letters);
            return;
        }
        for(int i=0;i<word.length();i++) {
            float t=out((ms-365-i*35)/260);
            letters.setAlpha(Math.round(255*t));
            c.drawText(word,i,i+1,left+positions[i],ui.dp(40)+ui.dp(16)*(1-t),letters);
        }
    }
}
