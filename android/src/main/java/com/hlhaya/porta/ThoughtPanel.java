package com.hlhaya.porta;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.os.SystemClock;
import android.text.Layout;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

/** 等待和思考共用一个徽章胶囊。活跃期轻呼吸反馈，折叠时不排版正文。 */
final class ThoughtPanel extends LinearLayout {
    private final Ui u;
    private final LinearLayout header;
    private final View mark;
    private final TextView title, elapsed;
    private final View arrow;
    private final Runnable onExpand;
    private final long started=SystemClock.elapsedRealtime();
    private Thought note;
    private LinearLayout detail;
    private TextView body;
    private boolean active=true, expanded, touched;
    private ValueAnimator folding, pulse;
    private float reveal=1;
    private final Runnable tick=this::tick;

    ThoughtPanel(Ui ui,Runnable onExpand) {
        super(ui);
        u=ui;
        this.onExpand=onExpand;
        setOrientation(VERTICAL);
        header=u.stack(true);
        header.setMinimumHeight(u.dp(40));
        header.setBackground(u.card(u.PAPER_ALT,14,u.LINE_SOFT));
        header.setPadding(u.dp(11),u.dp(7),u.dp(12),u.dp(7));
        mark=new PortaMark.Home(u);
        u.place(header,mark,19,19,0);
        u.place(header,new Space(u),8,1,0);
        title=u.label("正在回复…",13.5f,u.MUTE,true);
        title.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        header.addView(title);
        elapsed=u.label("",12.5f,u.FAINT,false);
        elapsed.setFontFeatureSettings("tnum");
        header.addView(elapsed);
        arrow=u.symbol("next",u.MUTE);
        arrow.setVisibility(GONE);
        u.place(header,arrow,15,15,0);
        ((LayoutParams)arrow.getLayoutParams()).setMarginStart(u.dp(5));
        LayoutParams hlp=new LayoutParams(-2,-2);
        hlp.bottomMargin=u.dp(10);
        addView(header,hlp);
    }

    private void startPulse() {
        if(!active || !Motion.enabled() || pulse!=null || !isAttachedToWindow()) return;
        pulse=ValueAnimator.ofFloat(0f,1f);
        pulse.setDuration(1550);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.addUpdateListener(a->{
            float p=(float)a.getAnimatedValue();
            mark.setAlpha(0.56f + 0.44f*p);
            float s=0.93f + 0.08f*p;
            mark.setScaleX(s); mark.setScaleY(s);
        });
        pulse.start();
    }

    private void stopPulse() {
        if(pulse!=null) { pulse.cancel(); pulse=null; }
        mark.setAlpha(1f); mark.setScaleX(1f); mark.setScaleY(1f);
    }

    private void tick() {
        if(!active || !isAttachedToWindow()) return;
        long ms=SystemClock.elapsedRealtime()-started;
        if(ms>=1000) elapsed.setText("  ·  已等待 "+ms/1000+" 秒");
        postDelayed(tick,1000-ms%1000);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        tick();
        startPulse();
    }
    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        stopPulse();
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
        u.tapCard(header,active?u.ACCENT_SOFT:u.PAPER_ALT,14,active?u.BUBBLE_LINE:u.LINE_SOFT,this::toggle);
    }
    private void toggle() {
        Motion.tick(header);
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
            detail.setGravity(Gravity.FILL_VERTICAL);
            detail.setBackground(u.card(u.PAPER_ALT,14,u.LINE_SOFT));
            detail.setPadding(u.dp(12),u.dp(11),u.dp(14),u.dp(11));
            View rule=new View(u);
            rule.setBackground(u.card(u.COPPER,2,0));
            rule.setAlpha(0.65f);
            LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(u.dp(2),-1);
            rlp.topMargin=u.dp(2); rlp.bottomMargin=u.dp(2);
            detail.addView(rule,rlp);
            body=u.label("",13.5f,u.MUTE,false);
            body.setPadding(u.dp(12),0,0,0);
            body.setLineSpacing(u.dp(5),1);
            body.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
            u.place(detail,body,0,-2,1);
            LayoutParams dlp=new LayoutParams(-1,-2);
            dlp.bottomMargin=u.dp(12);
            addView(detail,dlp);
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
        stopPulse();
        long secs=(SystemClock.elapsedRealtime()-started)/1000;
        if(value!=null) note=value;
        if(note==null) { elapsed.setVisibility(GONE); setVisibility(GONE); return; }
        if(first && secs>=1) {
            elapsed.setText("  ·  "+secs+" 秒");
            elapsed.setVisibility(VISIBLE);
        } else {
            elapsed.setVisibility(GONE);
        }
        setVisibility(VISIBLE);
        header();
        if(expanded) showBody();
        else if(first && folding==null) transition(false);
    }
}
