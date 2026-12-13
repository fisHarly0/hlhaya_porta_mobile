package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;

/** 历史和输入工具复用同一张操作面板，大字体和横屏时允许滚动。 */
final class ActionSheet {
    private final Ui u;
    private final Dialog dialog;
    private final LinearLayout sheet;
    private final FrameLayout gutter;

    ActionSheet(Ui u,String title) {
        this.u=u;
        dialog=new Dialog(u);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        gutter=new FrameLayout(u);
        u.pad(gutter,10,10);
        ScrollView scroll=new ScrollView(u);
        scroll.setBackground(u.shape(u.SURFACE,26,false));
        scroll.setClipToOutline(true);
        scroll.setVerticalScrollBarEnabled(false);
        sheet=u.stack(false);
        sheet.setPadding(u.dp(10),u.dp(6),u.dp(10),u.dp(12));
        LinearLayout bar=u.stack(true);
        TextView name=u.single(title,16,u.INK);
        name.setPadding(u.dp(13),0,u.dp(5),0);
        u.place(bar,name,0,-2,1);
        u.place(bar,u.action("cross","关闭",dialog::dismiss),46,46,0);
        sheet.addView(bar);
        u.line(sheet); u.gap(sheet,5);
        scroll.addView(sheet);
        gutter.addView(scroll,new FrameLayout.LayoutParams(-1,-2));
        dialog.setContentView(gutter);
    }
    void add(String icon,String text,Runnable run) {
        int color=icon.equals("bin")?u.RED:u.INK;
        sheet.addView(u.option(icon,text,color,()->{
            dialog.dismiss();
            run.run();
        }));
    }
    void show() {
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setDimAmount(.32f);
        w.setWindowAnimations(0);
        w.setLayout(Math.min(u.dp(540),u.getResources().getDisplayMetrics().widthPixels),-2);
        dialog.show();
        Motion.appear(gutter,0,u.dp(26),220);
    }
}
