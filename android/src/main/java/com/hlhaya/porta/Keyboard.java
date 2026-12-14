package com.hlhaya.porta;

import android.graphics.Insets;
import android.os.Build;
import android.view.*;
import java.util.List;

/** 一个根容器同时接收键盘与系统栏，避免把手势栏高度重复加到输入框下方。 */
final class Keyboard {
    static void attach(View root) {
        if(Build.VERSION.SDK_INT>=30) new Sync(root);
    }

    private static final class Sync extends WindowInsetsAnimation.Callback {
        private final View root;
        private WindowInsetsAnimation active;
        private WindowInsets target;

        Sync(View v) {
            super(DISPATCH_MODE_STOP);
            root=v;
            v.setWindowInsetsAnimationCallback(this);
            v.setOnApplyWindowInsetsListener((view,insets)->{
                target=insets;
                // onPrepare 和 onStart 之间收到的已是终点，提前应用会让输入框先跳再回弹。
                if(active==null) apply(insets);
                return insets;
            });
        }
        private void apply(WindowInsets insets) {
            Insets pad=insets.getInsets(WindowInsets.Type.systemBars() |
                    WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            if(root.getPaddingBottom()!=pad.bottom || root.getPaddingTop()!=pad.top ||
                    root.getPaddingLeft()!=pad.left || root.getPaddingRight()!=pad.right)
                root.setPadding(pad.left,pad.top,pad.right,pad.bottom);
        }
        @Override public void onPrepare(WindowInsetsAnimation a) {
            if(Motion.enabled() && (a.getTypeMask() & WindowInsets.Type.ime())!=0) active=a;
        }
        @Override public WindowInsets onProgress(WindowInsets insets,List<WindowInsetsAnimation> running) {
            if(active!=null && running.contains(active)) apply(insets);
            return insets;
        }
        @Override public void onEnd(WindowInsetsAnimation a) {
            if(a==active) {
                active=null;
                if(target!=null) apply(target);
            }
        }
    }
}
