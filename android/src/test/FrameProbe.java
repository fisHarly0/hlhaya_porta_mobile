package com.hlhaya.porta;

import android.animation.ValueAnimator;
import android.app.Instrumentation;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import org.json.JSONArray;

/** 仅在隔离包运行。帧时间来自同一窗口，每帧只记数值，批量输出时不在动画中。 */
final class FrameProbe {
    private final MainActivity app;
    private final Instrumentation test;
    private final HandlerThread collector=new HandlerThread("frame-samples");
    private final ArrayList<long[]> rows=new ArrayList<>();
    private final Window.OnFrameMetricsAvailableListener listener=(window,m,dropped)->{
        long[] sample={m.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP),m.getMetric(FrameMetrics.VSYNC_TIMESTAMP),
                m.getMetric(FrameMetrics.TOTAL_DURATION),m.getMetric(FrameMetrics.ANIMATION_DURATION),
                m.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION),m.getMetric(FrameMetrics.DRAW_DURATION),
                m.getMetric(FrameMetrics.SYNC_DURATION),m.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION),
                m.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION),
                Build.VERSION.SDK_INT>=31?m.getMetric(FrameMetrics.DEADLINE):-1,dropped};
        synchronized(rows){ rows.add(sample); }
    };
    FrameProbe(MainActivity app,Instrumentation test){this.app=app;this.test=test;}

    private static void animate(int duration,ValueAnimator.AnimatorUpdateListener frame) {
        ValueAnimator clock=ValueAnimator.ofFloat(0,1);
        clock.setDuration(duration);
        clock.setInterpolator(null);
        clock.addUpdateListener(frame);
        clock.start();
    }
    private void control() {
        FrameLayout surface=new FrameLayout(app);
        View dot=new View(app);
        dot.setBackground(app.shape(app.ACCENT,7,false));
        surface.addView(dot,new FrameLayout.LayoutParams(app.dp(14),app.dp(14),Gravity.CENTER));
        app.setContentView(surface);
        dot.postOnAnimation(()->animate(Opening.DURATION,a->
                dot.setTranslationY(-app.dp(120)*a.getAnimatedFraction())));
    }
    private void opening() {
        // 复用设置里的重播路径，包含真实的快捷操作、标题和输入框。
        app.entrance=true;
        try {
            java.lang.reflect.Method render=MainActivity.class.getDeclaredMethod("render");
            render.setAccessible(true);
            render.invoke(app);
        } catch(ReflectiveOperationException e) {throw new AssertionError(e);}
    }
    private void chat(boolean stream) {
        Transcript view=new Transcript(app,new Transcript.Actions(){
            public void edit(int i) {}
            public void quote(String text) {}
        });
        JSONArray messages=new JSONArray();
        try {
            for(int i=0;i<40;i++) {
                messages.put(Relay.message("user","记录 "+i));
                messages.put(Relay.message("assistant",ReaderChecks.ANSWER));
            }
        } catch(org.json.JSONException e) { throw new AssertionError(e); }
        view.build(messages,stream?"请继续说明":null,-1);
        app.setContentView(view);
        view.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            public boolean onPreDraw(){
                view.getViewTreeObserver().removeOnPreDrawListener(this);
                view.postOnAnimation(()->runChat(view,stream));
                return true;
            }
        });
    }
    private void runChat(Transcript view,boolean stream) {
        ScrollView scroll=(ScrollView)view.getChildAt(0);
        int distance=Math.max(0,view.page().getHeight()-scroll.getHeight());
        if(stream) {
            StringBuilder paragraph=new StringBuilder();
            for(int i=0;i<36;i++) paragraph.append("沿着河边往北，先到**老街**，再经过图书馆和咖啡店。");
            String text=paragraph.toString();
            animate(2400,a->{
                float t=a.getAnimatedFraction();
                if(t<1) view.update(text.substring(0,Math.max(1,(int)(text.length()*t))));
                else view.finish(text);
            });
        } else {
            animate(2400,a->scroll.scrollTo(0,Math.round(distance*(1-a.getAnimatedFraction()))));
        }
    }
    private void scene(String kind,int round) throws Exception {
        synchronized(rows){rows.clear();}
        long[] start={0};
        test.runOnMainSync(()->{
            start[0]=System.nanoTime();
            if(kind.equals("control")) control();
            else if(kind.equals("opening")) opening();
            else chat(kind.equals("stream"));
        });
        boolean chat=kind.equals("scroll") || kind.equals("stream");
        Thread.sleep(chat?3250:2450);
        StringBuilder out=new StringBuilder();
        int count=0;
        synchronized(rows){
            for(long[] r:rows) {
                if(r[1]<start[0] || r[2]<=0) continue;
                out.append("\nPORTA_FRAME,").append(kind).append(',').append(round);
                for(int k=0;k<r.length;k++) out.append(',').append(k<2?(r[k]-start[0])/1000:k==10?r[k]:r[k]/1000);
                count++;
            }
        }
        if(count<8) throw new AssertionError(kind);
        Bundle progress=new Bundle();
        progress.putString(Instrumentation.REPORT_KEY_STREAMRESULT,out.append('\n').toString());
        test.sendStatus(1,progress);
    }
    void run(boolean reading) throws Exception {
        if(!Motion.enabled()) throw new AssertionError("motion disabled");
        collector.start();
        Window window=app.getWindow();
        test.runOnMainSync(()->window.addOnFrameMetricsAvailableListener(listener,new Handler(collector.getLooper())));
        try {
            String a=reading?"scroll":"control", b=reading?"stream":"opening";
            for(int i=1;i<=4;i++){
                scene(i%2==1?a:b,i);
                scene(i%2==1?b:a,i);
            }
        } finally {
            test.runOnMainSync(()->window.removeOnFrameMetricsAvailableListener(listener));
            collector.quitSafely();
        }
    }
}
