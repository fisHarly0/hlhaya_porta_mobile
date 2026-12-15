package com.hlhaya.porta;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.InputFilter;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** 统一替代系统原生 AlertDialog 的暖纸卡片弹窗与可检索模型选择面板。 */
final class PortaDialog {

    private static Dialog card(Ui u,View body,int gravity,boolean cancelable) {
        return card(u,body,gravity,cancelable,false);
    }

    private static Dialog card(Ui u,View body,int gravity,boolean cancelable,boolean secure) {
        Dialog d=new Dialog(u);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(cancelable);
        d.setCanceledOnTouchOutside(cancelable);
        FrameLayout wrap=new FrameLayout(u);
        int padX=gravity==Gravity.BOTTOM ? 8 : 20;
        wrap.setPadding(u.dp(padX),u.dp(12),u.dp(padX),u.dp(gravity==Gravity.BOTTOM?10:12));
        wrap.addView(body,new FrameLayout.LayoutParams(-1,-2));
        d.setContentView(wrap);
        Window w=d.getWindow();
        if(secure) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(gravity);
        w.setDimAmount(u.dark ? .54f : .30f);
        w.setWindowAnimations(0);
        int maxW=u.dp(gravity==Gravity.BOTTOM ? 540 : 420);
        w.setLayout(Math.min(maxW,u.getResources().getDisplayMetrics().widthPixels),-2);
        d.show();
        Motion.appear(wrap,0,u.dp(gravity==Gravity.BOTTOM?24:10),200);
        return d;
    }

    static void confirm(Ui u,String title,String detail,String yesLabel,String noLabel,
                        boolean danger,boolean cancelable,Runnable yes,Runnable no) {
        LinearLayout box=u.stack(false);
        box.setBackground(u.card(u.SURFACE,24,u.dark?u.LINE:u.LINE_SOFT));
        u.softShadow(box,6);
        box.setPadding(u.dp(22),u.dp(22),u.dp(22),u.dp(18));
        box.addView(u.label(title,18,u.INK,true));
        if(detail!=null && !detail.isEmpty()) {
            u.gap(box,10);
            TextView body=u.label(detail,14.5f,u.MUTE,false);
            body.setLineSpacing(u.dp(4),1);
            body.setTextIsSelectable(true);
            box.addView(body);
        }
        u.gap(box,22);
        LinearLayout row=u.stack(true);
        final Dialog[] ref={null};
        if(noLabel!=null) {
            TextView cancel=u.centered(noLabel,14.5f,u.INK,true);
            cancel.setMinHeight(u.dp(46));
            u.tapCard(cancel,u.PAPER_ALT,23,u.LINE_SOFT,()->{
                Motion.tick(cancel);
                if(ref[0]!=null) ref[0].dismiss();
                if(no!=null) no.run();
            });
            u.place(row,cancel,0,46,1);
            u.place(row,new Space(u),10,1,0);
        }
        TextView ok=u.centered(yesLabel,14.5f,danger?Color.WHITE:u.ON_ACCENT,true);
        ok.setMinHeight(u.dp(46));
        u.tapCard(ok,danger?u.RED:u.ACCENT,23,0,()->{
            Motion.tap(ok);
            if(ref[0]!=null) ref[0].dismiss();
            if(yes!=null) yes.run();
        });
        u.place(row,ok,0,46,1);
        box.addView(row);
        ref[0]=card(u,box,Gravity.CENTER,cancelable);
    }

    static void confirm(Ui u,String title,String detail,boolean danger,Runnable yes) {
        confirm(u,title,detail,"确认","取消",danger,true,yes,null);
    }

    static void notice(Ui u,String title,String detail,String okLabel) {
        confirm(u,title,detail,okLabel,null,false,true,null,null);
    }

    static void input(Ui u,String title,String current,String hint,int maxLen,Consumer<String> save) {
        LinearLayout box=u.stack(false);
        box.setBackground(u.card(u.SURFACE,24,u.dark?u.LINE:u.LINE_SOFT));
        u.softShadow(box,6);
        box.setPadding(u.dp(22),u.dp(22),u.dp(22),u.dp(18));
        box.addView(u.label(title,18,u.INK,true));
        u.gap(box,14);
        EditText edit=new EditText(u);
        edit.setSingleLine(true);
        edit.setSaveEnabled(false);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLen)});
        edit.setTextSize(15.5f); edit.setTextColor(u.INK); edit.setHintTextColor(u.MUTE);
        edit.setBackground(u.card(u.PAPER_ALT,14,u.ACCENT));
        edit.setMinHeight(u.dp(50)); u.pad(edit,14,10);
        edit.setText(current); edit.setHint(hint); edit.selectAll();
        box.addView(edit);
        u.gap(box,20);
        LinearLayout row=u.stack(true);
        final Dialog[] ref={null};
        TextView cancel=u.centered("取消",14.5f,u.INK,true);
        u.tapCard(cancel,u.PAPER_ALT,23,u.LINE_SOFT,()->{ if(ref[0]!=null) ref[0].dismiss(); });
        u.place(row,cancel,0,46,1);
        u.place(row,new Space(u),10,1,0);
        TextView ok=u.centered("保存",14.5f,u.ON_ACCENT,true);
        u.tapCard(ok,u.ACCENT,23,0,()->{
            Motion.confirm(ok);
            if(ref[0]!=null) ref[0].dismiss();
            save.accept(edit.getText().toString());
        });
        u.place(row,ok,0,46,1);
        box.addView(row);
        ref[0]=card(u,box,Gravity.CENTER,true);
        ref[0].getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        u.focusInput(edit);
    }

    static void secretCopy(Ui u,String title,String detail,String code,String yesLabel,Runnable yes,Runnable onCancel) {
        LinearLayout box=u.stack(false);
        box.setBackground(u.card(u.SURFACE,24,u.dark?u.LINE:u.LINE_SOFT));
        u.softShadow(box,6);
        box.setPadding(u.dp(22),u.dp(20),u.dp(22),u.dp(18));
        LinearLayout head=u.stack(true);
        u.place(head,u.medallion("shield",u.COPPER,u.COPPER_SOFT,34,17),34,34,0);
        TextView t=u.label(title,17.5f,u.INK,true);
        t.setPadding(u.dp(10),0,0,0);
        u.place(head,t,0,-2,1);
        box.addView(head);
        u.gap(box,10);
        TextView body=u.label(detail,13.5f,u.MUTE,false);
        body.setLineSpacing(u.dp(4),1);
        box.addView(body);
        u.gap(box,14);
        LinearLayout codeBox=u.stack(true);
        codeBox.setBackground(u.card(u.PAPER_ALT,14,u.LINE));
        codeBox.setPadding(u.dp(14),u.dp(12),u.dp(8),u.dp(12));
        TextView key=u.label(code,13.5f,u.INK,false);
        key.setTypeface(Typeface.MONOSPACE);
        key.setSaveEnabled(false);
        key.setTextIsSelectable(true);
        u.place(codeBox,key,0,-2,1);
        u.place(codeBox,u.action("copy","复制恢复码",u.ACCENT,18,()->{
            u.getSystemService(android.content.ClipboardManager.class)
                    .setPrimaryClip(android.content.ClipData.newPlainText("Porta",code));
            u.toast("已复制恢复码");
        }),40,40,0);
        box.addView(codeBox);
        u.gap(box,18);
        LinearLayout row=u.stack(true);
        final Dialog[] ref={null};
        final boolean[] handled={false};
        TextView cancel=u.centered("取消",14.5f,u.INK,true);
        u.tapCard(cancel,u.PAPER_ALT,23,u.LINE_SOFT,()->{
            handled[0]=true;
            if(ref[0]!=null) ref[0].dismiss();
            if(onCancel!=null) onCancel.run();
        });
        u.place(row,cancel,0,46,1);
        u.place(row,new Space(u),10,1,0);
        TextView ok=u.centered(yesLabel,14.5f,u.ON_ACCENT,true);
        u.tapCard(ok,u.ACCENT,23,0,()->{
            Motion.confirm(ok); handled[0]=true;
            if(ref[0]!=null) ref[0].dismiss();
            if(yes!=null) yes.run();
        });
        u.place(row,ok,0,46,1.3f);
        box.addView(row);
        ref[0]=card(u,box,Gravity.CENTER,true,true);
        ref[0].setOnCancelListener(d->{ if(!handled[0] && onCancel!=null) onCancel.run(); });
    }

    static void secretInput(Ui u,String title,String hint,String yesLabel,Consumer<String> submit,Runnable onCancel) {
        LinearLayout box=u.stack(false);
        box.setBackground(u.card(u.SURFACE,24,u.dark?u.LINE:u.LINE_SOFT));
        u.softShadow(box,6);
        box.setPadding(u.dp(22),u.dp(20),u.dp(22),u.dp(18));
        LinearLayout head=u.stack(true);
        u.place(head,u.medallion("shield",u.ACCENT,u.ACCENT_SOFT,34,17),34,34,0);
        TextView t=u.label(title,17.5f,u.INK,true);
        t.setPadding(u.dp(10),0,0,0);
        u.place(head,t,0,-2,1);
        box.addView(head);
        u.gap(box,14);
        EditText edit=new EditText(u);
        edit.setSingleLine(true);
        edit.setSaveEnabled(false);
        edit.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edit.setTypeface(Typeface.MONOSPACE);
        edit.setTextSize(14.5f); edit.setTextColor(u.INK); edit.setHintTextColor(u.MUTE);
        edit.setBackground(u.card(u.PAPER_ALT,14,u.ACCENT));
        edit.setMinHeight(u.dp(50)); u.pad(edit,14,10);
        edit.setHint(hint);
        box.addView(edit);
        u.gap(box,18);
        LinearLayout row=u.stack(true);
        final Dialog[] ref={null};
        final boolean[] handled={false};
        TextView cancel=u.centered("取消",14.5f,u.INK,true);
        u.tapCard(cancel,u.PAPER_ALT,23,u.LINE_SOFT,()->{
            handled[0]=true;
            if(ref[0]!=null) ref[0].dismiss();
            if(onCancel!=null) onCancel.run();
        });
        u.place(row,cancel,0,46,1);
        u.place(row,new Space(u),10,1,0);
        TextView ok=u.centered(yesLabel,14.5f,u.ON_ACCENT,true);
        u.tapCard(ok,u.ACCENT,23,0,()->{
            Motion.confirm(ok); handled[0]=true;
            if(ref[0]!=null) ref[0].dismiss();
            submit.accept(edit.getText().toString().trim());
        });
        u.place(row,ok,0,46,1);
        box.addView(row);
        ref[0]=card(u,box,Gravity.CENTER,true,true);
        ref[0].setOnCancelListener(d->{ if(!handled[0] && onCancel!=null) onCancel.run(); });
        ref[0].getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        u.focusInput(edit);
    }

    static void models(Ui u,String title,String subtitle,String[] list,int selected,
                       String extraLabel,Runnable extra,IntConsumer pick) {
        LinearLayout root=u.stack(false);
        root.setBackground(u.card(u.SURFACE,26,u.dark?u.LINE:u.LINE_SOFT));
        u.softShadow(root,6);
        root.setPadding(u.dp(14),u.dp(10),u.dp(14),u.dp(16));

        View handle=new View(u);
        handle.setBackground(u.card(u.LINE,2,0));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(u.dp(36),u.dp(4));
        hp.gravity=Gravity.CENTER_HORIZONTAL; hp.bottomMargin=u.dp(8);
        root.addView(handle,hp);

        final Dialog[] ref={null};
        LinearLayout bar=u.stack(true);
        LinearLayout headText=u.stack(false);
        headText.setPadding(u.dp(6),u.dp(2),u.dp(8),u.dp(2));
        LinearLayout titleRow=u.stack(true);
        titleRow.addView(u.single(title,16.5f,u.INK));
        if(list.length>1) {
            u.place(titleRow,new Space(u),8,1,0);
            titleRow.addView(u.badge(list.length+" 个",u.MUTE,u.PAPER_ALT));
        }
        headText.addView(titleRow);
        if(subtitle!=null && !subtitle.isEmpty()) {
            u.gap(headText,3);
            headText.addView(u.label(subtitle,12.5f,u.MUTE,false));
        }
        u.place(bar,headText,0,-2,1);
        u.place(bar,u.action("cross","关闭",u.MUTE,19,()->{ if(ref[0]!=null) ref[0].dismiss(); }),44,44,0);
        root.addView(bar);

        LinearLayout items=u.stack(false);
        Runnable[] renderList={null};
        final String[] filter={""};

        if(list.length>6) {
            u.gap(root,8);
            LinearLayout searchBox=u.stack(true);
            searchBox.setBackground(u.card(u.PAPER_ALT,16,u.LINE_SOFT));
            searchBox.setPadding(u.dp(12),0,u.dp(4),0);
            u.place(searchBox,u.symbol("search",u.MUTE),17,17,0);
            EditText query=new EditText(u);
            query.setSingleLine(true); query.setSaveEnabled(false);
            query.setBackground(null); query.setTextSize(14.5f);
            query.setTextColor(u.INK); query.setHintTextColor(u.MUTE);
            query.setHint("搜索模型名称"); query.setContentDescription("搜索模型");
            query.setPadding(u.dp(8),0,u.dp(4),0);
            query.setOnFocusChangeListener((v,has)->searchBox.setBackground(u.card(u.PAPER_ALT,16,has?u.ACCENT:u.LINE_SOFT)));
            u.place(searchBox,query,0,42,1);
            View clear=u.action("cross","清空筛选",u.MUTE,16,()->query.setText(""));
            clear.setVisibility(View.GONE);
            u.place(searchBox,clear,38,38,0);
            query.addTextChangedListener(Ui.changed(s->{
                filter[0]=s.trim().toLowerCase(Locale.ROOT);
                clear.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);
                if(renderList[0]!=null) renderList[0].run();
            }));
            root.addView(searchBox);
        }

        u.gap(root,8); u.line(root); u.gap(root,8);

        ScrollView scroll=new ScrollView(u);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(items);

        renderList[0]=()->{
            items.removeAllViews();
            String q=filter[0];
            int shown=0;
            for(int i=0;i<list.length;i++) {
                String id=list[i];
                int hit=q.isEmpty() ? -1 : id.toLowerCase(Locale.ROOT).indexOf(q);
                if(!q.isEmpty() && hit<0) continue;
                int idx=i;
                boolean active=i==selected;
                LinearLayout row=u.stack(true);
                row.setMinimumHeight(u.dp(48));
                row.setPadding(u.dp(14),u.dp(10),u.dp(14),u.dp(10));
                u.tapCard(row,active?u.ACCENT_SOFT:Color.TRANSPARENT,14,0,()->{
                    Motion.confirm(row);
                    if(ref[0]!=null) ref[0].dismiss();
                    pick.accept(idx);
                });
                TextView name=u.single(id,14.5f,active?u.ACCENT:u.INK);
                if(!active) name.setTypeface(Typeface.DEFAULT);
                if(hit>=0) {
                    SpannableString sp=new SpannableString(id);
                    sp.setSpan(new ForegroundColorSpan(u.ACCENT),hit,hit+q.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    name.setText(sp);
                }
                u.place(row,name,0,-2,1);
                if(active) u.place(row,u.symbol("check",u.ACCENT),18,18,0);
                items.addView(row);
                shown++;
            }
            if(shown==0) {
                TextView empty=u.centered("没有匹配的模型",14,u.MUTE,false);
                u.pad(empty,12,24);
                items.addView(empty);
            }
        };
        renderList[0].run();

        int maxListH=Math.round(u.getResources().getDisplayMetrics().heightPixels * 0.44f);
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);
        if(list.length>6) slp.height=maxListH;
        root.addView(scroll,slp);

        if(extraLabel!=null && extra!=null) {
            u.gap(root,10); u.line(root); u.gap(root,10);
            TextView btn=u.button(extraLabel,false,()->{
                if(ref[0]!=null) ref[0].dismiss();
                extra.run();
            });
            root.addView(btn);
        }
        ref[0]=card(u,root,Gravity.BOTTOM,true);
    }
}
