package com.hlhaya.porta;

import android.os.*;
import android.view.*;

/** 只在正在运动时提示系统，保留节电策略和用户配置。 */
final class RefreshHint {
    private final Ui u;
    private float requested;
    private final Runnable idle=this::clear;
    RefreshHint(Ui u) {this.u=u;}

    static float choose(float now,float[] seamless) {
        float best=now;
        for(float rate:seamless) if(rate>best && rate<=120.1f) best=rate;
        return best>now+1 && best>=89 ? best : 0;
    }
    void during(int millis) {
        if(Build.VERSION.SDK_INT<31 || !Motion.enabled()) return;
        Window w=u.getWindow();
        View decor=w.getDecorView();
        if(requested==0) {
            Display display=decor.getDisplay();
            WindowManager.LayoutParams lp=w.getAttributes();
            if(display==null || lp.preferredDisplayModeId!=0 || lp.preferredRefreshRate!=0 ||
                    u.getSystemService(PowerManager.class).isPowerSaveMode()) return;
            Display.Mode mode=display.getMode();
            requested=choose(mode.getRefreshRate(),mode.getAlternativeRefreshRates());
            if(requested==0) return;
            lp.preferredRefreshRate=requested;
            w.setAttributes(lp);
        }
        decor.removeCallbacks(idle);
        decor.postDelayed(idle,millis);
    }
    void clear() {
        if(requested==0) return;
        Window w=u.getWindow();
        w.getDecorView().removeCallbacks(idle);
        WindowManager.LayoutParams lp=w.getAttributes();
        if(lp.preferredRefreshRate==requested) {
            lp.preferredRefreshRate=0;
            w.setAttributes(lp);
        }
        requested=0;
    }
}
