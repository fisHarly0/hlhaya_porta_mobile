package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.Layout;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

/** 全屏沉浸阅读器：支持代码全屏检视（行号/换行/字号）与自由选择文字。 */
final class ReaderSheet {

    private static Dialog fullscreen(Ui u,View content) {
        Dialog d=new Dialog(u,u.dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        d.setContentView(content);
        Window w=d.getWindow();
        if(w!=null) {
            w.setBackgroundDrawable(new ColorDrawable(u.PAPER));
            w.setStatusBarColor(u.PAPER);
            w.setNavigationBarColor(u.PAPER);
            w.getDecorView().setSystemUiVisibility(u.dark ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT);
        }
        d.show();
        Motion.appear(content,0,u.dp(18),200);
        return d;
    }

    static void code(Ui u,String lang,String raw,Consumer<String> copy) {
        LinearLayout root=u.stack(false);
        root.setBackgroundColor(u.PAPER);
        root.setFitsSystemWindows(true);

        final Dialog[] ref={null};
        final float[] size={13.5f};
        final boolean[] wrapped={false};
        final boolean[] numbered={true};

        LinearLayout bar=u.stack(true);
        bar.setBackgroundColor(u.SURFACE_HEAD);
        bar.setPadding(u.dp(8),u.dp(6),u.dp(8),u.dp(6));
        u.place(bar,u.action("back","关闭全屏",()->{ if(ref[0]!=null) ref[0].dismiss(); }),46,46,0);
        View dot=new View(u);
        dot.setBackground(u.card(lang.isEmpty()?u.FAINT:u.COPPER,4,0));
        u.place(bar,dot,7,7,0);
        u.place(bar,new Space(u),7,1,0);
        TextView title=u.single(lang.isEmpty()?"代码":lang,15,u.INK);
        title.setTypeface(Typeface.create(Typeface.MONOSPACE,Typeface.BOLD));
        u.place(bar,title,0,-2,1);

        TextView minus=pill(u,"A-");
        TextView plus=pill(u,"A+");
        TextView lineBtn=pill(u,"行号");
        TextView wrapBtn=pill(u,"换行");
        u.place(bar,minus,-2,34,0); u.place(bar,new Space(u),5,1,0);
        u.place(bar,plus,-2,34,0); u.place(bar,new Space(u),5,1,0);
        u.place(bar,lineBtn,-2,34,0); u.place(bar,new Space(u),5,1,0);
        u.place(bar,wrapBtn,-2,34,0); u.place(bar,new Space(u),2,1,0);
        u.place(bar,u.action("copy","复制代码",u.ACCENT,19,()->copy.accept(raw)),44,44,0);
        root.addView(bar);
        u.line(root);

        String shown=raw.endsWith("\n")?raw.substring(0,raw.length()-1):raw;
        int lineCount=1;
        for(int i=0;i<shown.length();i++) if(shown.charAt(i)=='\n') lineCount++;
        StringBuilder nums=new StringBuilder();
        for(int i=1;i<=lineCount;i++) {
            if(i>1) nums.append('\n');
            nums.append(i);
        }

        ScrollView vScroll=new ScrollView(u);
        vScroll.setFillViewport(true);
        LinearLayout row=u.stack(true);
        row.setGravity(Gravity.TOP);
        row.setBackgroundColor(u.PAPER_ALT);

        TextView gutter=u.label(nums.toString(),size[0],u.FAINT,false);
        gutter.setTypeface(Typeface.MONOSPACE);
        gutter.setGravity(Gravity.END);
        gutter.setLineSpacing(u.dp(6),1);
        gutter.setPadding(u.dp(14),u.dp(16),u.dp(12),u.dp(24));
        gutter.setBackgroundColor(u.SURFACE_HEAD);
        row.addView(gutter,new LinearLayout.LayoutParams(-2,-1));

        View gutterLine=new View(u);
        gutterLine.setBackgroundColor(u.LINE);
        row.addView(gutterLine,new LinearLayout.LayoutParams(1,-1));

        HorizontalScrollView hScroll=new HorizontalScrollView(u);
        hScroll.setFillViewport(true);
        hScroll.setHorizontalScrollBarEnabled(false);

        TextView body=u.label("",size[0],u.INK,false);
        body.setText(CodeColor.style(lang,shown,u.dark));
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        body.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        body.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        body.setLineSpacing(u.dp(6),1);
        body.setPadding(u.dp(16),u.dp(16),u.dp(20),u.dp(24));
        hScroll.addView(body);
        row.addView(hScroll,new LinearLayout.LayoutParams(0,-1,1));
        vScroll.addView(row);
        u.place(root,vScroll,-1,0,1);

        Runnable sync=()->{
            body.setTextSize(size[0]);
            gutter.setTextSize(size[0]);
            boolean showNums=numbered[0] && !wrapped[0];
            gutter.setVisibility(showNums?View.VISIBLE:View.GONE);
            gutterLine.setVisibility(showNums?View.VISIBLE:View.GONE);
            paintPill(u,lineBtn,showNums);
            paintPill(u,wrapBtn,wrapped[0]);
            wrapBtn.setText(wrapped[0]?"横滑":"换行");
            hScroll.scrollTo(0,0);
            body.setMaxWidth(wrapped[0] && hScroll.getWidth()>0 ? hScroll.getWidth() : Integer.MAX_VALUE);
        };
        hScroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(wrapped[0] && r>l && body.getMaxWidth()!=r-l) body.setMaxWidth(r-l);
        });
        u.tapCard(minus,Color.TRANSPARENT,12,u.LINE,()->{
            Motion.tick(minus); size[0]=Math.max(10.5f,size[0]-1.5f); sync.run();
        });
        u.tapCard(plus,Color.TRANSPARENT,12,u.LINE,()->{
            Motion.tick(plus); size[0]=Math.min(20f,size[0]+1.5f); sync.run();
        });
        u.tapCard(lineBtn,u.SURFACE,12,u.BUBBLE_LINE,()->{
            Motion.tick(lineBtn); numbered[0]=!numbered[0];
            if(numbered[0]) wrapped[0]=false;
            sync.run();
        });
        u.tapCard(wrapBtn,Color.TRANSPARENT,12,u.LINE,()->{
            Motion.tick(wrapBtn); wrapped[0]=!wrapped[0]; sync.run();
        });
        sync.run();
        ref[0]=fullscreen(u,root);
    }

    static void selectText(Ui u,String heading,String text,Consumer<String> copy) {
        LinearLayout root=u.stack(false);
        root.setBackgroundColor(u.PAPER);
        root.setFitsSystemWindows(true);

        final Dialog[] ref={null};
        LinearLayout bar=u.stack(true);
        bar.setPadding(u.dp(8),u.dp(6),u.dp(10),u.dp(6));
        u.place(bar,u.action("back","关闭自由选词",()->{ if(ref[0]!=null) ref[0].dismiss(); }),46,46,0);
        LinearLayout head=u.stack(false);
        head.setPadding(u.dp(4),0,u.dp(8),0);
        head.addView(u.single(heading,16.5f,u.INK));
        head.addView(u.label("长按拖动可自由复制任意段落",12,u.MUTE,false));
        u.place(bar,head,0,-2,1);
        ScrollView scroll=new ScrollView(u);
        scroll.setFillViewport(true);
        TextView body=u.label(text,17,u.INK_BODY,false);
        body.setTextIsSelectable(true);
        body.setHighlightColor(u.dark ? 0x553ae8a5 : 0x3d0e6b47);
        body.setLineSpacing(u.dp(8),1);
        body.setPadding(u.dp(22),u.dp(20),u.dp(22),u.dp(32));
        scroll.addView(body);

        if(u instanceof MainActivity && ((MainActivity)u).normal==null) {
            TextView saveMem=u.centered("存为记忆",13,u.COPPER,true);
            saveMem.setPadding(u.dp(11),u.dp(7),u.dp(11),u.dp(7));
            u.tapCard(saveMem,u.COPPER_SOFT,16,u.LINE_SOFT,()->{
                Motion.tick(saveMem);
                int s=body.getSelectionStart(), e=body.getSelectionEnd();
                String pick=(s>=0 && e>=0 && s!=e) ? text.substring(Math.min(s,e),Math.max(s,e)) : text;
                if(ref[0]!=null) ref[0].dismiss();
                MemorySheets.openQuickAdd((MainActivity)u,pick);
            });
            u.place(bar,saveMem,-2,36,0);
            u.place(bar,new Space(u),6,1,0);
        }
        TextView copyAll=u.centered("复制全部",13,u.ACCENT,true);
        copyAll.setPadding(u.dp(12),u.dp(7),u.dp(12),u.dp(7));
        u.tapCard(copyAll,u.ACCENT_SOFT,16,u.BUBBLE_LINE,()->{
            Motion.confirm(copyAll);
            copy.accept(text);
            u.toast("已复制全文");
        });
        u.place(bar,copyAll,-2,36,0);
        root.addView(bar);
        u.line(root);
        u.place(root,scroll,-1,0,1);
        ref[0]=fullscreen(u,root);
    }

    private static TextView pill(Ui u,String text) {
        TextView v=u.centered(text,12,u.MUTE,true);
        v.setPadding(u.dp(9),u.dp(5),u.dp(9),u.dp(5));
        return v;
    }
    private static void paintPill(Ui u,TextView v,boolean active) {
        v.setTextColor(active?u.ACCENT:u.MUTE);
        v.setBackground(u.card(active?u.SURFACE:Color.TRANSPARENT,12,active?u.BUBBLE_LINE:u.LINE));
    }
}
