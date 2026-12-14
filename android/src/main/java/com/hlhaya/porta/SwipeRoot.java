package com.hlhaya.porta;

import android.view.*;
import android.widget.*;
import java.util.function.Supplier;

/** 判明方向才接手本次触摸。横向内容、输入框、长按选择和系统返回优先。 */
final class SwipeRoot extends FrameLayout {
    private final Ui u;
    private final Supplier<HistoryDrawer> show;
    private final int slop;
    private boolean eligible,dragging,opening,swallow;
    private float x,y,sign;
    private long down;
    private HistoryDrawer panel;
    private VelocityTracker velocity;

    SwipeRoot(Ui ui,Supplier<HistoryDrawer> open) {
        super(ui); u=ui; show=open;
        slop=ViewConfiguration.get(ui).getScaledTouchSlop();
    }
    static boolean horizontal(float dx,float dy,float threshold) {
        return dx>threshold && dx>Math.abs(dy)*1.35f;
    }
    static boolean commit(float fraction,float speed) {
        return fraction>.25f || (fraction>.055f && speed>610f);
    }
    private boolean excluded(View child,float px,float py) {
        if(child instanceof EditText || child instanceof HorizontalScrollView) return true;
        if(child instanceof TextView && ((TextView)child).hasSelection()) return true;
        if(child instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)child;
            for(int i=g.getChildCount()-1;i>=0;i--) {
                View v=g.getChildAt(i);
                float localX=px+g.getScrollX()-v.getX(),localY=py+g.getScrollY()-v.getY();
                if(v.getVisibility()==VISIBLE && localX>=0 && localY>=0 &&
                        localX<v.getWidth() && localY<v.getHeight())
                    return excluded(v,localX,localY);
            }
        }
        return false;
    }
    private void reset() {
        eligible=dragging=swallow=false; panel=null;
        if(velocity!=null){ velocity.recycle(); velocity=null; }
    }
    private void release(boolean cancelled) {
        float amount=panel.progress();
        velocity.computeCurrentVelocity(1000);
        float speed=sign*velocity.getXVelocity()/getResources().getDisplayMetrics().density;
        boolean changed=!cancelled && commit(opening?amount:1-amount,speed);
        panel.settle(opening==changed);
        dragging=false;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN) {
            reset();
            View top=getChildAt(getChildCount()-1);
            x=e.getX(); y=e.getY(); down=e.getEventTime();
            opening=!(top instanceof HistoryDrawer);
            sign=(getLayoutDirection()==LAYOUT_DIRECTION_RTL?-1:1)*(opening?1:-1);
            boolean selectable=getFocusedChild()!=null && findFocus() instanceof TextView &&
                    ((TextView)findFocus()).hasSelection() && !(findFocus() instanceof EditText);
            eligible=!(top instanceof Opening) && !selectable && !excluded(this,x,y) &&
                    !u.getSystemService(android.view.accessibility.AccessibilityManager.class).isTouchExplorationEnabled();
            if(eligible) {
                if(!opening) panel=(HistoryDrawer)top;
                velocity=VelocityTracker.obtain();
            }
        }
        if(eligible) {
            velocity.addMovement(e);
            float dx=(e.getX()-x)*sign,dy=e.getY()-y;
            if(e.getPointerCount()>1 || action==MotionEvent.ACTION_CANCEL) {
                if(dragging) release(true);
                eligible=false;
            } else if(action==MotionEvent.ACTION_MOVE) {
                if(!dragging && (Math.abs(dx)>slop || Math.abs(dy)>slop)) {
                    if(!horizontal(dx,dy,slop) || e.getEventTime()-down>=ViewConfiguration.getLongPressTimeout()) {
                        eligible=false;
                    } else {
                        if(opening) panel=show.get();
                        if(panel==null) eligible=false;
                        else {
                            MotionEvent cancel=MotionEvent.obtain(e);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel); cancel.recycle();
                            dragging=swallow=true;
                            panel.grab(); u.refresh.during(900);
                        }
                    }
                }
                if(dragging) {
                    float progress=Math.max(0,dx-slop)/Math.max(1,panel.width());
                    panel.seek(opening?progress:1-progress);
                }
            } else if(action==MotionEvent.ACTION_UP && dragging) release(false);
        }
        boolean consumed=swallow || super.dispatchTouchEvent(e);
        if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) reset();
        return consumed || eligible;
    }
    @Override protected void onDetachedFromWindow() { reset(); super.onDetachedFromWindow(); }
}
