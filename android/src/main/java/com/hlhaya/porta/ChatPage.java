package com.hlhaya.porta;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;


final class ChatPage {
    private final Ui u;
    private final EditText input;
    private static final String[] TITLES = {"写点东西","总结内容","找找灵感","翻译文字"};
    private static final String[] PROMPTS = {"帮我写一段","请帮我总结下面这段内容，提炼出要点。\n",
            "围绕这个主题，给我几个不同的创意方向。\n","请把下面的文字翻译成自然的中文。\n"};
    private static final String[] ICONS = {"pen","file","idea","translate"};
    private static final int[] COLORS = {0xff19966e,0xff3d79c9,0xffd58416,0xff8654bf};

    private static final int[] DARK = {0xff83d7bc,0xff89baff,0xfff4bd77,0xffc2a4fb};

    private final Opening opening;

    ChatPage(Ui ui,Opening first) {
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
        TextView title = u.single(model.isEmpty() ? "Porta" : model,19,u.INK);
        title.setMaxWidth(u.dp(172));
        u.place(picker,title,-2,-2,0);
        u.place(picker,new Space(u),5,1,0);
        u.place(picker,u.symbol("down",u.MUTE),15,15,0);
        u.place(bar,picker,-2,48,0);
        u.place(bar,new Space(u),0,1,1);
        u.place(bar,u.action("new","新建对话",create),48,48,0);
        if (opening!=null) opening.reveal(bar,1060,-8);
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
        u.tap(pill,u.SURFACE,26,() -> suggest(index));
        pill.setForeground(u.shape(Color.TRANSPARENT,26,true));
        u.pad(pill,16,9);
        pill.setMinimumHeight(u.dp(46));
        u.place(pill,u.symbol(ICONS[index],u.dark ? DARK[index] : COLORS[index]),19,19,0);
        u.place(pill,new Space(u),8,1,0);
        pill.addView(u.centered(TITLES[index],14,u.INK,false));
        if (opening!=null) opening.reveal(pill,1315+index*33,14);
        return pill;
    }

    private void welcome(LinearLayout page) {
        page.setGravity(Gravity.CENTER);
        PortaMark.Home mark = new PortaMark.Home(u);
        u.place(page,mark,54,54,0);
        if (opening!=null) opening.logoTarget(mark);
        u.gap(page,14);
        TextView title = u.centered("今天想聊点什么？",25,u.INK,true);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        page.addView(title);
        if (opening!=null) opening.reveal(title,1290,13);
        u.gap(page,24);
        for(int i=0;i<4;i+=2) {
            LinearLayout row = u.stack(true);
            row.setGravity(Gravity.CENTER);
            row.addView(shortcut(i));
            u.place(row,new Space(u),10,1,0);
            row.addView(shortcut(i+1));
            page.addView(row);
            u.gap(page,10);
        }
        u.gap(page,68);
    }

    private void message(LinearLayout page, boolean user, String value) {
        TextView t = u.label(value,16,u.INK,false);
        if (!user) t.setText(ReplyText.format(value));
        t.setTextIsSelectable(true);
        t.setLineSpacing(u.dp(5),1);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2,-2);
        if (user) {
            lp.gravity = Gravity.END;
            lp.setMarginStart(u.dp(42));
            t.setBackground(u.shape(u.BUBBLE,21,false));
            u.pad(t,15,11);
        }
        page.addView(t,lp);
        if (!user) {
            FrameLayout copy = new FrameLayout(u);
            copy.setContentDescription("复制回复");
            copy.addView(u.symbol("copy",u.MUTE),
                    new FrameLayout.LayoutParams(u.dp(17),u.dp(17),Gravity.CENTER_VERTICAL));
            u.tap(copy,Color.TRANSPARENT,14,() -> {
                u.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Porta",value));
                if (android.os.Build.VERSION.SDK_INT < 33)
                    Toast.makeText(u,"已复制",Toast.LENGTH_SHORT).show();
            });
            u.place(page,copy,48,46,0);
        }
        u.gap(page,user ? 20 : 8);
    }

    void messages(LinearLayout page, ScrollView scroll, JSONArray history, String pending, boolean fresh) {
        if (history.length() == 0 && pending == null) { welcome(page); return; }
        int start = 0;
        for(int i=0;i<history.length();i++) {
            if (i==history.length()-1) start = page.getChildCount();
            JSONObject m = history.optJSONObject(i);
            int child = page.getChildCount();
            message(page,"user".equals(m.optString("role")),m.optString("content"));
            if (fresh && i == history.length()-1) Motion.appear(page.getChildAt(child),0,u.dp(8),225);
            else if (opening!=null && i>=history.length()-2)
                opening.reveal(page.getChildAt(child),i==history.length()-1 ? 1200 : 1120,9);
        }
        if (pending != null) {
            int last = page.getChildCount();
            message(page,true,pending);
            Motion.appear(page.getChildAt(last),0,u.dp(11),205);
            TextView wait = u.label("正在回复…",15,u.MUTE,false);
            wait.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            page.addView(wait);
            Motion.appear(wait,130,u.dp(5),230);
        }
        View answer = pending == null ? page.getChildAt(start) : null;
        // 长回复先露出开头，短回复保持最后一轮可见。
        scroll.post(() -> scroll.scrollTo(0,answer == null ? page.getHeight() : answer.getTop()-u.dp(12)));
    }

    private void tools(View anchor) {
        PopupMenu popup = new PopupMenu(u,anchor);
        for(int i=0;i<TITLES.length;i++) popup.getMenu().add(0,i,0,TITLES[i]);
        popup.setOnMenuItemClickListener(item -> { suggest(item.getItemId()); return true; });
        popup.show();
    }

    EditText composer(LinearLayout screen,String draft,boolean busy,Runnable submit) {
        LinearLayout holder = u.stack(true);
        holder.setGravity(Gravity.BOTTOM);
        holder.setClipToPadding(false);
        holder.setClipChildren(false);
        u.pad(holder,14,12);
        FrameLayout plus = new FrameLayout(u);
        plus.addView(u.symbol("add",u.ACCENT),new FrameLayout.LayoutParams(u.dp(24),u.dp(24),Gravity.CENTER));
        plus.setContentDescription("写作工具");
        u.tap(plus,u.BUBBLE,26,() -> tools(plus));
        plus.setEnabled(!busy);
        plus.setAlpha(busy ? .45f : 1f);
        u.place(holder,plus,50,50,0);
        u.place(holder,new Space(u),10,1,0);
        LinearLayout row = u.stack(true);
        row.setGravity(Gravity.BOTTOM);
        row.setBackground(u.shape(u.SURFACE,26,true));
        row.setElevation(u.dp(1.5f));
        u.pad(row,2,1);
        input.setBackground(null);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setTextSize(16);
        input.setTextColor(u.INK);
        input.setHighlightColor(u.dark ? 0x6659bb99 : 0x5536957b);
        input.setHintTextColor(u.MUTE);
        input.setHint("给 Porta 发消息");
        input.setMaxLines(5);
        input.setMinHeight(u.dp(48));
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setSaveEnabled(false);
        input.setContentDescription("消息内容");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8000)});
        input.setEnabled(!busy);
        input.setPadding(u.dp(15),u.dp(10),u.dp(3),u.dp(10));
        u.place(row,input,0,-2,1);
        FrameLayout hit = new FrameLayout(u);
        FrameLayout circle = new FrameLayout(u);
        circle.setBackground(u.shape(u.ACCENT,20,false));
        circle.addView(u.symbol(busy ? "stop" : "send",u.ON_ACCENT),
                new FrameLayout.LayoutParams(u.dp(21),u.dp(21),Gravity.CENTER));
        hit.addView(circle,new FrameLayout.LayoutParams(u.dp(37),u.dp(37),Gravity.CENTER));
        hit.setContentDescription(busy ? "停止" : "发送");
        u.tap(hit,Color.TRANSPARENT,25,submit);
        input.addTextChangedListener(Ui.changed(text -> {
            boolean enabled = busy || !text.trim().isEmpty();
            circle.setAlpha(enabled ? 1f : .32f);
            hit.setEnabled(enabled);
        }));
        input.setText(busy ? "" : draft);
        input.setSelection(input.length());
        u.place(row,hit,48,48,0);
        u.place(holder,row,0,-2,1);
        screen.addView(holder);
        if (opening!=null) opening.reveal(holder,1150,14);
        return input;
    }
}
