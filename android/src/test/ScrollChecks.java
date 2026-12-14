package com.hlhaya.porta;

import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import org.json.JSONArray;

/** 在真实窗口测回读、补页与生成时的锚点，避免仅在未 attach 的控件上检查。 */
final class ScrollChecks {
    private final Instrumentation test;
    private final MainActivity app;
    private Transcript thread;
    private ScrollView scroll;
    private LinearLayout page;
    private View first;
    private int before,hold,held;
    private MotionEvent down;
    private final int[] position=new int[2];

    ScrollChecks(Instrumentation t, MainActivity a) { test=t; app=a; }
    private boolean atEnd() { return page.getHeight()-scroll.getHeight()-scroll.getScrollY()<=2; }
    private int top(View v) { v.getLocationInWindow(position); return position[1]; }
    private void ui(Runnable action) {
        Throwable[] fail={null};
        test.runOnMainSync(()->{
            try { action.run(); } catch(Throwable t) {fail[0]=t;}
        });
        if(fail[0]!=null) throw new AssertionError(fail[0]);
    }
    private void await(java.util.function.BooleanSupplier condition) throws Exception {
        boolean[] ok={false};
        for(int i=0;i<100;i++){
            ui(()->ok[0]=condition.getAsBoolean());
            if(ok[0]) return;
            Thread.sleep(55);
        }
        throw new AssertionError("timeout");
    }
    private boolean visibleTail(String suffix) {
        View tail=page.getChildAt(page.getChildCount()-1);
        if(!(tail instanceof ReplyBody)) return false;
        View prose=((ReplyBody)tail).getChildAt(0);
        return prose instanceof TextView && ((TextView)prose).getText().toString().endsWith(suffix);
    }
    private void press() {
        long now=SystemClock.uptimeMillis();
        down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,scroll.getWidth()*.5f,scroll.getHeight()*.42f,0);
        thread.dispatchTouchEvent(down);
    }
    private void release() {
        down.setAction(MotionEvent.ACTION_CANCEL);
        thread.dispatchTouchEvent(down);
        down.recycle();
    }
    String run() throws Exception {
        JSONArray data=new ChatBook(ReaderChecks.sample(1)).messages(2);
        ui(()->{
            thread=new Transcript(app,new Transcript.Actions(){
                public void edit(int i) {}
                public void quote(String s) {}
            });
            page=thread.page();
            scroll=(ScrollView)thread.getChildAt(0);
            thread.build(data,null,-1);
            app.setContentView(thread);
        });
        await(()->scroll.getScrollY()>0 && atEnd());
        ui(()->{
            press();
            scroll.scrollTo(0,0);
            release();
            first=page.getChildAt(1);
            before=top(first);
            page.getChildAt(0).performClick();
        });
        await(()->page.getChildAt(0).isEnabled() && first.getTop()>scroll.getHeight());
        ui(()->{
            if(Math.abs(top(first)-before)>1) throw new AssertionError("anchor");
            thread.begin(data,"继续");
            thread.update("沿着河边");
        });
        Thread.sleep(600);
        await(this::atEnd);
        StringBuilder part=new StringBuilder();
        for(int i=0;i<80;i++) part.append("沿着河边往前走，经过街角的书店。");
        ui(()->{
            press();
            hold=scroll.getScrollY();
            thread.update(part.toString());
        });
        Thread.sleep(310);
        ui(()->{
            if(hold!=scroll.getScrollY()) throw new AssertionError("finger");
            scroll.scrollTo(0,app.dp(100));
            held=scroll.getScrollY();
            release();
            thread.update(part+"然后向左转。");
        });
        Thread.sleep(420);
        ui(()->{
            if(held!=scroll.getScrollY() || thread.getChildAt(1).getVisibility()!=View.VISIBLE)
                throw new AssertionError("backread");
            if(visibleTail("然后向左转。")) throw new AssertionError("offscreen tail");
            thread.getChildAt(1).performClick();
        });
        await(()->visibleTail("然后向左转。") && atEnd());
        ui(()->thread.finish(part+"然后向左转。"));
        Thread.sleep(600);
        await(this::atEnd);
        return "SCROLL PASS anchor="+before+" hold="+hold+" reading="+held;
    }
}
