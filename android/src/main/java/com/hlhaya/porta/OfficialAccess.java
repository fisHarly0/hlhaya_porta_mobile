package com.hlhaya.porta;

import android.content.Intent;
import android.net.Uri;
import android.os.*;
import android.widget.TextView;
import java.util.concurrent.Executor;
import java.util.function.*;
import org.json.*;

/** Activity-scoped. The caller receives only a sanitized directory, never the browser exchange. */
final class OfficialAccess {
    private final MainActivity host;
    private final Executor io;
    private final Supplier<Spaces> spaces;
    private final BooleanSupplier ready;
    private final Runnable before,after,logout;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Plaza.Login pending;
    private Plaza session;
    private int generation;
    private boolean refreshing;
    private Consumer<JSONArray> display;
    void exit() {
        if(session!=null && spaces.get().plaza==session) logout.run(); else cancel();
    }

    OfficialAccess(MainActivity host,Executor io,Supplier<Spaces> spaces,BooleanSupplier ready,
                   Runnable before,Runnable after,Runnable logout) {
        this.host=host; this.io=io; this.spaces=spaces; this.ready=ready;
        this.before=before; this.after=after; this.logout=logout;
    }
    void login(Consumer<JSONArray> listener) {
        if(!ready.getAsBoolean() || spaces.get().linked()) throw new IllegalStateException();
        cancel();
        display=listener;
        pending=new Plaza.Login();
        try {
            host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(pending.url())).addCategory(Intent.CATEGORY_BROWSABLE));
            handler.postDelayed(this::cancel,300000);
        } catch(Exception unavailable) { cancel(); host.toast("无法打开登录页。"); }
    }
    void callback(String uri) {
        if(pending==null) return;
        final String form;
        try { form=pending.consume(uri); }
        catch(Exception ignored) { return; }
        pending=null;
        int ticket=generation;
        io.execute(()->{
            try {
                Plaza result=Plaza.exchange(Plaza.HTTPS,form);
                host.runOnUiThread(()->{
                    if(ticket!=generation || !ready.getAsBoolean() || spaces.get().linked()) {
                        revoke(result); return;
                    }
                    handler.removeCallbacksAndMessages(null);
                    session=result;
                    handler.postDelayed(()->expire(result),result.remaining());
                    show();
                });
            } catch(Exception error) {
                handler.post(()->{ if(ticket==generation) { cancel(); host.toast("登录未完成，请重试。"); } });
            }
        });
    }
    private void show() {
        try { if(display!=null) display.accept(session.list()); }
        catch(Exception invalid) { host.toast("暂时无法展示模型广场。"); }
    }
    void refresh() {
        if(session==null || refreshing || !ready.getAsBoolean()) return;
        Plaza target=session;
        refreshing=true;
        io.execute(()->{
            try {
                target.refresh();
                handler.post(()->{
                    if(target!=session) return;
                    refreshing=false;
                    Spaces s=spaces.get();
                    if(s.plaza==target) {
                        try {
                            JSONArray models=target.models(s.group,s.active.getString("model"));
                            s.active.put("models",models); s.report=target.report; s.end=Spaces.today();
                        } catch(Exception revoked) { expire(target); return; }
                    }
                    show();
                });
            } catch(Exception failed) { handler.post(()->expire(target)); }
        });
    }
    void select(long group,String model) throws Exception {
        if(!ready.getAsBoolean() || refreshing || session==null) throw new IllegalStateException();
        Spaces s=spaces.get();
        if(s.linked() && s.plaza!=session) throw new IllegalStateException();
        before.run(); s.select(session,group,model); after.run();
    }
    private void expire(Plaza target) {
        if(session!=target) return;
        if(spaces.get().plaza==target) logout.run(); else cancel();
    }
    private static void revoke(Plaza target) { new Thread(target::revoke).start(); }
    void cancel() {
        generation++;
        handler.removeCallbacksAndMessages(null);
        if(session!=null) revoke(session);
        session=null; display=null; pending=null; refreshing=false;
    }
    interface Fetch {
        void load(String route,String base,String key,JSONObject body,TextView status,MainActivity.Completion done,Runnable fallback);
    }
    static void legacy(String key,TextView status,Spaces spaces,Fetch fetch,Runnable switched,Consumer<String> toast) {
        fetch.load("models",Spaces.BASE,key,null,status,models->{
            String[] ids=Relay.models(models);
            java.time.LocalDate end=Spaces.today();
            fetch.load(Spaces.route(end),Spaces.BASE,key,null,status,data->{
                if(Spaces.denied(data)) throw new Relay.Denied();
                spaces.connect(key,ids);
                spaces.report=data; spaces.end=end;
                switched.run();
            }, ()->{
                try {
                    spaces.connect(key,ids);
                    spaces.end=end;
                    switched.run();
                    toast.accept("模型已连接，用量暂不可用。");
                }
                catch(Exception e) { status.setText("连接失败，请重试。"); }
            });
        },null);
    }
}
