package com.hlhaya.porta;

import android.content.Intent;
import android.net.Uri;
import android.os.*;

import java.util.*;
import java.util.concurrent.Executor;
import java.util.function.*;
import org.json.*;

/** Activity-scoped. Manages both PKCE and native JWT-exchanged Porta Plaza sessions. */
final class OfficialAccess {
    interface Host {
        void startActivity(Intent intent);
        void toast(String message);
        void runOnUiThread(Runnable action);
    }
    interface NativeGrant { OfficialAccount.PortaGrant fetch() throws Exception; }

    private final Host host;
    private final Executor io;
    private final Supplier<Spaces> spaces;
    private final BooleanSupplier ready;
    private final Runnable before,after,logout;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Plaza.Login pending;
    private Plaza session;
    private NativeGrant nativeGrant;
    private int generation;
    private boolean refreshing,renewing;
    private Consumer<JSONArray> display;
    private final List<Consumer<Boolean>> renewWaiters=new ArrayList<>();

    void exit() {
        if(session!=null && spaces.get().plaza==session) logout.run(); else cancel();
    }

    OfficialAccess(Host host,Executor io,Supplier<Spaces> spaces,BooleanSupplier ready,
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
                    nativeGrant=null;
                    handler.postDelayed(()->expire(result),result.remaining());
                    show();
                });
            } catch(Exception error) {
                handler.post(()->{ if(ticket==generation) { cancel(); host.toast("登录未完成，请重试。"); } });
            }
        });
    }

    void adoptNative(Plaza result,NativeGrant grant,Consumer<JSONArray> listener) {
        if(!ready.getAsBoolean() || spaces.get().linked()) { revoke(result); return; }
        cancel();
        session=result;
        nativeGrant=grant;
        display=listener;
        scheduleNativeRenew(result);
        show();
    }

    boolean hasNativeSession() { return session!=null && nativeGrant!=null; }
    JSONObject plazaReport() { return session==null?null:session.report; }
    void recoverFromChatDenied() {
        Plaza target=session;
        if(target!=null && nativeGrant!=null) renewNative(target,false,null);
    }

    void ensureFreshForSend(Runnable onReady,Runnable onFailed) {
        Plaza target=session;
        if(target==null || spaces.get().plaza!=target) { onReady.run(); return; }
        if(nativeGrant==null) {
            if(target.token().isEmpty()) { expire(target); onFailed.run(); }
            else onReady.run();
            return;
        }
        if(!renewing && !target.needsRenew()) { onReady.run(); return; }
        renewNative(target,false,ok->{ if(ok) onReady.run(); else onFailed.run(); });
    }

    private void scheduleNativeRenew(Plaza target) {
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(()->renewNative(target,false,null),target.renewDelayMs());
    }

    private void renewNative(Plaza target,boolean alsoRefresh,Consumer<Boolean> waiter) {
        if(session!=target || nativeGrant==null) {
            if(waiter!=null) waiter.accept(false);
            return;
        }
        if(waiter!=null) renewWaiters.add(waiter);
        if(renewing) return;
        renewing=true;
        NativeGrant fetcher=nativeGrant;
        int ticket=generation;
        io.execute(()->{
            try {
                OfficialAccount.PortaGrant grant=fetcher.fetch();
                target.replaceGrant(grant.json,grant.startNanos);
                if(alsoRefresh) target.refresh();
                handler.post(()->{
                    if(ticket!=generation || session!=target) { drainWaiters(false); return; }
                    renewing=false;
                    refreshing=false;
                    scheduleNativeRenew(target);
                    if(alsoRefresh) syncActiveSpace(target);
                    drainWaiters(true);
                });
            } catch(Exception err) {
                handler.post(()->{
                    if(ticket!=generation || session!=target) { drainWaiters(false); return; }
                    renewing=false;
                    refreshing=false;
                    drainWaiters(false);
                    if(err instanceof OfficialAccount.SessionExpired || (nativeGrant==null && err instanceof Relay.Denied)) {
                        expire(target);
                        host.toast(err instanceof OfficialAccount.SessionExpired?err.getMessage():"登录授权已失效，请重新登录。");
                    } else {
                        long retryMs=target.remaining()>15000L?Math.min(15000L,target.remaining()/2):30000L;
                        handler.removeCallbacksAndMessages(null);
                        handler.postDelayed(()->renewNative(target,false,null),retryMs);
                        if(alsoRefresh && err instanceof Relay.Problem) host.toast(err.getMessage());
                    }
                });
            }
        });
    }

    private void drainWaiters(boolean ok) {
        if(renewWaiters.isEmpty()) return;
        List<Consumer<Boolean>> copy=new ArrayList<>(renewWaiters);
        renewWaiters.clear();
        for(Consumer<Boolean> cb:copy) cb.accept(ok);
    }

    private void syncActiveSpace(Plaza target) {
        Spaces s=spaces.get();
        if(s.plaza==target) {
            try {
                JSONArray models=target.models(s.group,s.active.optString("model",""));
                s.active.put("models",models); s.report=target.report; s.end=Spaces.today();
            } catch(Exception modelChanged) {
                String fallback=target.firstModelInGroup(s.group);
                if(!fallback.isEmpty()) {
                    try {
                        JSONArray models=target.models(s.group,fallback);
                        s.active.put("model",fallback).put("models",models);
                        s.report=target.report; s.end=Spaces.today();
                    } catch(Exception ignored) { s.leave(); }
                } else {
                    s.leave();
                    host.toast("原模型分组已更新，请重新选择分组。");
                }
            }
        }
        show();
    }

    private void show() {
        try { if(display!=null) display.accept(session.list()); }
        catch(Exception invalid) { host.toast("暂时无法展示模型广场。"); }
    }

    void refresh() {
        if(session==null || refreshing || renewing || !ready.getAsBoolean()) return;
        Plaza target=session;
        refreshing=true;
        io.execute(()->{
            try {
                target.refresh();
                handler.post(()->{
                    if(target!=session) return;
                    refreshing=false;
                    syncActiveSpace(target);
                });
            } catch(Exception failed) {
                handler.post(()->{
                    if(target!=session) return;
                    if(nativeGrant!=null && failed instanceof Relay.Denied) {
                        // Read-only GET encountering invalid_token re-exchanges once and retries once.
                        renewNative(target,true,null);
                    } else if(nativeGrant==null && failed instanceof Relay.Denied) {
                        refreshing=false;
                        expire(target);
                    } else {
                        refreshing=false;
                        host.toast(OfficialHttp.describeNetworkError(failed,"刷新模型目录暂未成功，请稍后重试。"));
                    }
                });
            }
        });
    }

    void select(long group,String model) throws Exception {
        if(!ready.getAsBoolean() || refreshing || renewing || session==null) throw new IllegalStateException();
        Spaces s=spaces.get();
        if(s.linked() && s.plaza!=session && nativeGrant==null) throw new IllegalStateException();
        JSONObject previous=s.active;
        before.run(); s.select(session,group,model);
        if(previous!=s.active) after.run();
    }

    private void expire(Plaza target) {
        if(session!=target) return;
        if(spaces.get().plaza==target || nativeGrant!=null) logout.run(); else cancel();
    }

    private static void revoke(Plaza target) { new Thread(target::revoke).start(); }

    void cancel() {
        generation++;
        handler.removeCallbacksAndMessages(null);
        if(session!=null) revoke(session);
        session=null; nativeGrant=null; display=null; pending=null; refreshing=false; renewing=false;
        drainWaiters(false);
    }
}
