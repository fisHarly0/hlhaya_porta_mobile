package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;

/** 底部操作面板：贴合导航栏、带手柄与图标徽章，大字体和横屏时允许滚动。 */
final class ActionSheet {
    private final Ui u;
    private final Dialog dialog;
    private final LinearLayout sheet;
    private final FrameLayout gutter;

    ActionSheet(Ui u,String title) { this(u,title,null); }
    ActionSheet(Ui u,String title,String subtitle) {
        this.u=u;
        dialog=new Dialog(u);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        gutter=new FrameLayout(u);
        gutter.setPadding(u.dp(8),u.dp(12),u.dp(8),u.dp(10));
        ScrollView scroll=new ScrollView(u);
        scroll.setBackground(u.card(u.SURFACE,26,u.dark?u.LINE:u.LINE_SOFT));
        scroll.setClipToOutline(true);
        scroll.setVerticalScrollBarEnabled(false);
        u.softShadow(scroll,6);
        sheet=u.stack(false);
        sheet.setPadding(u.dp(14),u.dp(10),u.dp(14),u.dp(16));

        View handle=new View(u);
        handle.setBackground(u.card(u.LINE,2,0));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(u.dp(36),u.dp(4));
        hp.gravity=Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin=u.dp(8);
        sheet.addView(handle,hp);

        LinearLayout bar=u.stack(true);
        LinearLayout headText=u.stack(false);
        headText.setPadding(u.dp(6),u.dp(2),u.dp(8),u.dp(2));
        headText.addView(u.single(title,16.5f,u.INK));
        if(subtitle!=null && !subtitle.isEmpty()) {
            u.gap(headText,2);
            headText.addView(u.label(subtitle,12.5f,u.MUTE,false));
        }
        u.place(bar,headText,0,-2,1);
        u.place(bar,u.action("cross","关闭",u.MUTE,19,dialog::dismiss),44,44,0);
        sheet.addView(bar);
        u.gap(sheet,6); u.line(sheet); u.gap(sheet,8);
        scroll.addView(sheet);
        gutter.addView(scroll,new FrameLayout.LayoutParams(-1,-2));
        dialog.setContentView(gutter);
    }

    void section(String heading) {
        u.gap(sheet,6);
        TextView t=u.label(heading,12,u.MUTE,true);
        t.setPadding(u.dp(8),u.dp(4),u.dp(8),u.dp(4));
        sheet.addView(t);
    }

    void divider() {
        u.gap(sheet,6); u.line(sheet); u.gap(sheet,6);
    }

    void add(String icon,String text,Runnable run) {
        boolean danger=icon.equals("bin");
        add(icon,text,null,danger?u.RED:u.ACCENT,danger?u.RED_SOFT:u.ACCENT_SOFT,danger?u.RED:u.INK,run);
    }

    void add(String icon,String text,String hint,int iconTint,int wellBg,int textColor,Runnable run) {
        LinearLayout row=u.stack(true);
        u.tap(row,Color.TRANSPARENT,16,()->{
            dialog.dismiss();
            run.run();
        });
        row.setMinimumHeight(u.dp(54));
        row.setPadding(u.dp(8),u.dp(8),u.dp(10),u.dp(8));
        u.place(row,u.medallion(icon,iconTint,wellBg,36,18),36,36,0);
        LinearLayout col=u.stack(false);
        col.setPadding(u.dp(13),0,0,0);
        col.addView(u.label(text,15.5f,textColor,false));
        if(hint!=null && !hint.isEmpty()) {
            u.gap(col,2);
            col.addView(u.label(hint,12.5f,u.MUTE,false));
        }
        u.place(row,col,0,-2,1);
        sheet.addView(row);
    }

    void show() {
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setDimAmount(u.dark ? .52f : .28f);
        w.setWindowAnimations(0);
        int width=Math.min(u.dp(540),u.getResources().getDisplayMetrics().widthPixels);
        w.setLayout(width,-2);
        dialog.show();
        Motion.appear(gutter,0,u.dp(24),210);
    }
}
