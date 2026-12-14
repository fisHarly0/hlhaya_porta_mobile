package com.hlhaya.porta;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.os.SystemClock;
import android.text.Layout;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

/** 等待和思考共用一个标志。折叠时不排版正文，展开状态由读者决定。 */
final class ThoughtPanel extends LinearLayout {
    private final Ui u;
    private final LinearLayout header;
    private final TextView title, elapsed;
    private final View arrow;
    private final Runnable onExpand;
    private final long started=SystemClock.elapsedRealtime();
    private Thought note;
    private LinearLayout detail;
    private TextView body;
    private boolean active=true, expanded, touched;
    private ValueAnimator folding;
    private float reveal=1;
    private final Runnable tick=this::tick;

    ThoughtPanel(Ui ui,Runnable onExpand) {
        super(ui);
        u=ui;
        this.onExpand=onExpand;
        setOrientation(VERTICAL);
        header=u.stack(true);
        header.setMinimumHeight(u.dp(44));
        u.place(header,new PortaMark.Home(u),21,21,0);
        u.place(header,new Space(u),8,1,0);
        title=u.label("正在回复…",14,u.MUTE,true);
        title.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        header.addView(title);
        elapsed=u.label("",13,u.MUTE,false);
        header.addView(elapsed);
        arrow=u.symbol("next",u.MUTE);
        arrow.setVisibility(GONE);
        u.place(header,arrow,18,18,0);
        ((LayoutParams)arrow.getLayoutParams()).setMarginStart(u.dp(4));
        addView(header,new LayoutParams(-2,-2));
    }

    private void tick() {
        if(!active || !isAttachedToWindow()) return;
        long ms=SystemClock.elapsedRealtime()-started;
        if(ms>=1000) elapsed.setText("  ·  已等待 "+ms/1000+" 秒  ");
        postDelayed(tick,1000-ms%1000);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        tick();
    }
    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        if(folding!=null) folding.end();
        super.onDetachedFromWindow();
    }

    void receive(Thought value) {
        if(!active) return;
        note=value;
        if(arrow.getVisibility()!=VISIBLE) {
            header();
            if(Motion.enabled()) Motion.appear(arrow,0,u.dp(2),130);
        }
        if(!touched || expanded) showBody();
    }
    private void header() {
        title.setText(active?"思考中":note.title());
        title.setTextColor(active?u.ACCENT:u.MUTE);
        arrow.setVisibility(VISIBLE);
        header.setContentDescription((expanded?"收起":"展开")+note.title());
        u.tap(header,Color.TRANSPARENT,14,this::toggle);
    }
    private void toggle() {
        if(folding!=null) folding.end();
        touched=true;
        expanded=!expanded;
        header.setContentDescription((expanded?"收起":"展开")+note.title());
        float angle=expanded?90:0;
        if(Motion.enabled()) arrow.animate().rotation(angle).setDuration(155).start();
        else arrow.setRotation(angle);
        if(expanded) {
            onExpand.run();
            boolean preview=detail!=null && detail.getVisibility()==VISIBLE;
            showBody();
            if(!preview && getWidth()>0 && Motion.enabled()) {
                detail.measure(MeasureSpec.makeMeasureSpec(getWidth(),MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
                transition(true);
            }
        } else transition(false);
    }

    private void showBody() {
        if(body==null) {
            detail=u.stack(true);
            detail.setPadding(u.dp(10),0,0,u.dp(12));
            View rule=new View(u);
            rule.setBackgroundColor(u.LINE);
            u.place(detail,rule,2,-1,0);
            body=u.label("",14,u.MUTE,false);
            body.setPadding(u.dp(16),0,0,0);
            body.setLineSpacing(u.dp(4),1);
            body.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
            u.place(detail,body,0,-2,1);
            addView(detail,new LayoutParams(-1,-2));
        }
        detail.setVisibility(VISIBLE);
        body.setTextIsSelectable(expanded && !active);
        body.setMaxLines(expanded?Integer.MAX_VALUE:3);
        body.setText(expanded?note.text:preview(note.text));
    }
    static String preview(String s) {
        int start=Math.max(0,s.length()-52);
        if(start>0 && Character.isLowSurrogate(s.charAt(start))) start++;
        return (start>0?"…":"")+s.substring(start).replace('\n',' ').trim();
    }

    // 只裁切已排好的文字。长文直接切换，避免动画跨过几屏。
    @Override protected void onMeasure(int w,int h) {
        super.onMeasure(w,h);
        if(reveal<1 && detail!=null) {
            int hidden=Math.round((1-reveal)*detail.getMeasuredHeight());
            setMeasuredDimension(getMeasuredWidth(),getMeasuredHeight()-hidden);
        }
    }
    private void transition(boolean opening) {
        if(detail==null || detail.getVisibility()!=VISIBLE) return;
        if(!Motion.enabled() || detail.getMeasuredHeight()==0 || detail.getMeasuredHeight()>u.dp(220)) {
            if(!opening) detail.setVisibility(GONE);
            return;
        }
        folding=ValueAnimator.ofFloat(opening?0:1,opening?1:0);
        folding.setDuration(175);
        folding.addUpdateListener(a->{
            reveal=(float)a.getAnimatedValue();
            detail.setAlpha(reveal);
            requestLayout();
        });
        folding.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if(!opening) detail.setVisibility(GONE);
                reveal=1;
                detail.setAlpha(1);
                folding=null;
            }
        });
        folding.start();
    }

    void finish(Thought value) {
        if(!active && value==null) return;
        boolean first=active;
        active=false;
        removeCallbacks(tick);
        elapsed.setVisibility(GONE);
        if(value!=null) note=value;
        if(note==null) { setVisibility(GONE); return; }
        setVisibility(VISIBLE);
        header();
        if(expanded) showBody();
        else if(first && folding==null) transition(false);
    }
}
