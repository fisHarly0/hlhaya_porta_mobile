package com.hlhaya.porta;

import android.icu.text.BreakIterator;
import java.util.Locale;

/** 等待显示帧期间只保留最新累计值。收尾直接落位，不为逐字效果延迟完成。 */
final class ReplyFlow implements Runnable {
    private final ReplyBody view;
    private final BreakIterator boundaries=BreakIterator.getCharacterInstance(Locale.ROOT);
    private String latest="";
    private int shown;
    private long lastFrame,lastPaint;
    private boolean scheduled,closed;

    ReplyFlow(ReplyBody view) { this.view=view; }

    static long interval(int length) {
        return length<4096 ? 32000000L : length<16000 ? 48000000L : 64000000L;
    }
    static int next(String source,int displayed,BreakIterator boundaries) {
        int n=source.length(), delta=n-displayed;
        if(delta<4 || delta>160 || n>8192) return n;
        // 大段网络突发最多分成几次呈现。避开代码、公式、链接及组合字符的内部。
        for(int i=displayed;i<n;i++) if("\n\r`$\\*[]|_~".indexOf(source.charAt(i))>=0) return n;
        boundaries.setText(source);
        int at=boundaries.following(displayed+delta/2-1);
        return at==BreakIterator.DONE?n:at;
    }
    void offer(String text) {
        if(closed) return;
        latest=text;
        if(shown==0 || !Motion.enabled()) {
            view.display(text,false); shown=text.length();
        } else schedule();
    }
    private void schedule() {
        if(!scheduled) { scheduled=true; view.postOnAnimation(this); }
    }
    @Override public void run() {
        scheduled=false;
        if(closed || !view.isAttachedToWindow() || shown==latest.length()) return;
        long now=android.os.SystemClock.uptimeMillis();
        // 长尾段连续收到细碎增量时合并相邻帧，滚动仍可逐帧进行。
        if(latest.length()>256 && now-lastPaint<26) { schedule(); return; }
        lastPaint=now;
        // 前一帧排队太久就直接追上，避免慢机一边积压一边拆字。
        boolean slow=lastFrame!=0 && now-lastFrame>38;
        lastFrame=now;
        shown=!slow && latest.length()<=256 && Motion.enabled()?next(latest,shown,boundaries):latest.length();
        view.display(latest.substring(0,shown),false);
        if(shown<latest.length()) schedule();
        else lastFrame=0;
    }
    void end(String text) {
        closed=true;
        view.removeCallbacks(this);
        view.display(text,true);
        latest="";
    }
}
