package com.hlhaya.porta;

import android.graphics.Color;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;


final class ChatPage {
    private final Ui u;
    private final EditText input;
    private LinearLayout holder;
    private static final String[] TITLES = {"写点东西","总结内容","找找灵感","翻译文字"};
    private static final String[] PROMPTS = {"帮我写一段","请帮我总结下面这段内容，提炼出要点。\n",
            "围绕这个主题，给我几个不同的创意方向。\n","请把下面的文字翻译成自然的中文。\n"};
    private static final String[] ICONS = {"pen","file","idea","translate"};
    private static final int[] COLORS = {0xff19966e,0xff3d79c9,0xffd58416,0xff8654bf};

    private static final int[] DARK = {0xff83d7bc,0xff89baff,0xfff4bd77,0xffc2a4fb};

    private final Opening opening;
    private final ChatFiles files;

    ChatPage(Ui ui,Opening first,ChatFiles files) {
        this.files=files;
        opening = first;
        u = ui;
        input = new EditText(ui);
    }

    LinearLayout bar(String model, Runnable drawer, Runnable select, Runnable create) {
        LinearLayout bar = u.stack(true);
        u.pad(bar,6,4);
        u.place(bar,u.action("menu","历史对话",drawer),48,48,0);
        LinearLayout picker = u.stack(true);
        picker.setContentDescription("选择模型");
        u.tap(picker,Color.TRANSPARENT,24,select);
        u.pad(picker,8,0);
        TextView title = u.single(model.isEmpty() ? "Porta" : model,18,u.INK);
        title.setMaxWidth(Math.max(u.dp(68),Math.min(u.dp(195),u.getResources().getDisplayMetrics().widthPixels-u.dp(170))));
        u.place(picker,title,-2,-2,0);
        u.place(picker,new Space(u),5,1,0);
        u.place(picker,u.symbol("down",u.MUTE),15,15,0);
        u.place(bar,new Space(u),0,1,1);
        u.place(bar,picker,-2,48,0);
        u.place(bar,new Space(u),0,1,1);
        u.place(bar,u.action("new","新建对话",create),48,48,0);
        if (opening!=null) opening.reveal(bar,985,-7);
        return bar;
    }

    private void suggest(int index) {
        if (!input.isEnabled()) return;
        input.getText().insert(0,PROMPTS[index]);
        input.setSelection(input.length());
        input.requestFocus();
        input.post(() -> {
            if (input.isAttachedToWindow() && input.hasFocus())
                u.getSystemService(InputMethodManager.class).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private View shortcut(int index) {
        LinearLayout pill = u.stack(true);
        pill.setGravity(Gravity.CENTER);
        u.tap(pill,Color.TRANSPARENT,26,() -> suggest(index));
        pill.setForeground(u.shape(Color.TRANSPARENT,26,true));
        u.pad(pill,13,9);
        pill.setMinimumHeight(u.dp(46));
        u.place(pill,u.symbol(ICONS[index],u.dark ? DARK[index] : COLORS[index]),19,19,0);
        u.place(pill,new Space(u),8,1,0);
        pill.addView(u.centered(TITLES[index],14,u.INK,false));
        if (opening!=null) opening.reveal(pill,1270+index*42,12);
        return pill;
    }

    void welcome(LinearLayout page) {
        page.setGravity(Gravity.CENTER);
        PortaMark.Home mark = new PortaMark.Home(u);
        u.place(page,mark,61,61,0);
        if (opening!=null) opening.logoTarget(mark);
        u.gap(page,17);
        TextView title = u.centered("今天想聊点什么？",25,u.INK,true);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        page.addView(title);
        if (opening!=null) opening.reveal(title,1180,11);
        u.gap(page,27);
        for(int i=0;i<4;i+=2) {
            LinearLayout row = u.stack(true);
            row.setGravity(Gravity.CENTER);
            row.addView(shortcut(i));
            u.place(row,new Space(u),10,1,0);
            row.addView(shortcut(i+1));
            page.addView(row);
            u.gap(page,10);
        }
        u.gap(page,32);
    }

    private void tools() {
        ActionSheet menu=new ActionSheet(u,"添加到消息");
        menu.add("file","插入文本文件",()->files.insert(input));
        for(int i=0;i<TITLES.length;i++) {
            int item=i;
            menu.add(ICONS[i],TITLES[i],()->suggest(item));
        }
        menu.show();
    }

    void detach(LinearLayout screen) { screen.removeView(holder); }

    EditText composer(LinearLayout screen,String draft,boolean busy,Runnable submit) {
        holder = u.stack(true);
        holder.setGravity(Gravity.BOTTOM);
        holder.setClipToPadding(false);
        holder.setClipChildren(false);
        holder.setPadding(u.dp(13),u.dp(9),u.dp(13),u.dp(13));
        FrameLayout plus = new Motion.Pressable(u);
        plus.addView(u.symbol("add",u.ACCENT),new FrameLayout.LayoutParams(u.dp(24),u.dp(24),Gravity.CENTER));
        plus.setContentDescription("写作工具");
        u.iconTap(plus,26,this::tools);
        plus.setEnabled(!busy);
        plus.setAlpha(busy ? .45f : 1f);

        LinearLayout row = u.stack(true);
        row.setGravity(Gravity.BOTTOM);
        row.setBackground(u.shape(u.SURFACE,29,true));
        row.setElevation(u.dp(2));
        u.pad(row,4,4);
        u.place(row,plus,46,48,0);
        input.setBackground(null);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setTextSize(16);
        input.setTextColor(u.INK);
        input.setHighlightColor(u.dark ? 0x6659bb99 : 0x5536957b);
        input.setHintTextColor(u.MUTE);
        input.setHint(busy?"正在生成回复…":"给 Porta 发消息");
        input.setMaxLines(5);
        input.setMinHeight(u.dp(48));
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setSaveEnabled(false);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI |
                android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        input.setOnKeyListener((v,key,event)->{
            if(key!=KeyEvent.KEYCODE_ENTER || !event.isCtrlPressed() || busy) return false;
            if(event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0 && input.isEnabled())
                submit.run();
            return true;
        });
        input.setContentDescription("消息内容");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8000)});
        input.setEnabled(!busy);
        input.setPadding(u.dp(2),u.dp(11),u.dp(3),u.dp(11));
        u.place(row,input,0,-2,1);
        // 也接住输入框上下的 4 dp 内边距。文字、工具和发送按钮仍优先处理点击。
        if(!busy) {
            row.setOnClickListener(v->u.focusInput(input));
            row.setFocusable(false);
            row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        FrameLayout hit = new Motion.Pressable(u);
        FrameLayout circle = new FrameLayout(u);
        circle.setBackground(u.shape(u.ACCENT,20,false));
        circle.addView(u.symbol(busy ? "stop" : "send",u.ON_ACCENT),
                new FrameLayout.LayoutParams(u.dp(21),u.dp(21),Gravity.CENTER));
        hit.addView(circle,new FrameLayout.LayoutParams(u.dp(40),u.dp(40),Gravity.CENTER));
        hit.setContentDescription(busy ? "停止" : "发送");
        u.iconTap(hit,25,submit);
        input.addTextChangedListener(Ui.changed(text -> {
            boolean enabled = busy || !text.trim().isEmpty();
            float a=enabled?1f:.32f;
            if(hit.isAttachedToWindow() && Motion.enabled() && enabled!=hit.isEnabled()) {
                float size=enabled?1f:.93f;
                circle.animate().alpha(a).scaleX(size).scaleY(size).setDuration(150).start();
            } else if(!hit.isAttachedToWindow() || !Motion.enabled()) {
                circle.setAlpha(a);
                float size=enabled || !Motion.enabled()?1f:.93f;
                circle.setScaleX(size); circle.setScaleY(size);
            }
            hit.setEnabled(enabled);
        }));
        input.setText(busy ? "" : draft);
        input.setSelection(input.length());
        u.place(row,hit,48,48,0);
        u.place(holder,row,0,-2,1);
        screen.addView(holder);
        if (opening!=null) opening.reveal(holder,1080,12);
        return input;
    }
}
