package com.hlhaya.porta;

import android.view.View;
import android.widget.ScrollView;

/** 只处理自动跟随。每次换行只更新目标，手指接触屏幕时马上停止。 */
final class ScrollFollow implements Runnable {
    private final ScrollView viewport;
    private final View page;
    private long previous;
    private boolean posted;
    ScrollFollow(ScrollView viewport, View page) { this.viewport=viewport; this.page=page; }

    boolean moving() {return posted;}
    void stop() {
        if(posted) viewport.removeCallbacks(this);
        posted=false;
        previous=0;
    }
    void toBottom(boolean smooth) {
        int delta=page.getHeight()-viewport.getHeight()-viewport.getScrollY();
        if(!smooth || !Motion.enabled() || delta<=1 || !viewport.isAttachedToWindow()) {
            stop();
            viewport.scrollTo(0,page.getHeight());
        } else if(!posted) {
            posted=true;
            viewport.postOnAnimation(this);
        }
    }
    // 用经过的时间决定本帧前进的距离，90/120 Hz 下跟随速度与 60 Hz 一致。
    static int step(int distance,long elapsed) {
        if(distance<=1 || elapsed>=180) return distance;
        return Math.min(distance,Math.max(1,(int)Math.round(distance * -Math.expm1(-elapsed/48.0))));
    }
    @Override public void run() {
        posted=false;
        if(!viewport.isAttachedToWindow()) { stop(); return; }
        long now=android.os.SystemClock.uptimeMillis();
        int delta=page.getHeight()-viewport.getHeight()-viewport.getScrollY();
        if(delta<=1 || !Motion.enabled()) {toBottom(false);return;}
        long elapsed=previous==0 ? 12 : Math.max(1,now-previous);
        previous=now;
        int dy=step(delta,elapsed);
        viewport.scrollBy(0,dy);
        if(dy<delta) toBottom(true);
        else previous=0;
    }
}
