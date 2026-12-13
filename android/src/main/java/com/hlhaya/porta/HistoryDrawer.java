package com.hlhaya.porta;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import java.util.function.IntConsumer;
import org.json.*;


final class HistoryDrawer extends FrameLayout {
    private final Ui u;
    private final JSONArray chats;
    private final int active;
    private final LinearLayout rows;
    private final IntConsumer open, remove;

    HistoryDrawer(Ui ui, JSONArray history, int selected, Runnable dismiss, Runnable create,
                  Runnable settings, IntConsumer choose, IntConsumer delete) {
        super(ui);
        u = ui;
        chats = history;
        active = selected;
        open = choose;
        remove = delete;
        setBackgroundColor(0x52000000);
        setOnClickListener(v -> dismiss.run());
        LinearLayout panel = u.stack(false);
        panel.setBackgroundColor(u.PAPER);
        panel.setClickable(true);
        u.pad(panel,12,5);
        int width = Math.min(u.dp(350),u.getResources().getDisplayMetrics().widthPixels-u.dp(48));
        addView(panel,new LayoutParams(width,-1,Gravity.START));
        LinearLayout top = u.stack(true);
        TextView title = u.label("Porta",22,u.INK,true);
        u.pad(title,12,4);
        u.place(top,title,0,-2,1);
        u.place(top,u.action("cross","关闭侧栏",dismiss),48,48,0);
        panel.addView(top);
        u.gap(panel,10);
        LinearLayout box = u.stack(true);
        u.pad(box,14,0);
        box.setBackground(u.shape(u.ICE,24,false));
        u.place(box,u.symbol("search",u.MUTE),19,19,0);
        EditText query = new EditText(u);
        query.setSingleLine(true);
        query.setTextSize(15);
        query.setBackground(null);
        query.setTextColor(u.INK);
        query.setHintTextColor(u.MUTE);
        query.setSaveEnabled(false);
        query.setHint("搜索对话");
        query.setContentDescription("搜索对话");
        u.pad(query,10,0);
        u.place(box,query,0,46,1);
        panel.addView(box);
        u.gap(panel,8);
        panel.addView(u.option("new","新对话",u.INK,create));
        u.heading(panel,"最近对话");
        ScrollView scroll = new ScrollView(u);
        rows = u.stack(false);
        scroll.addView(rows);
        u.place(panel,scroll,-1,0,1);
        u.line(panel);
        panel.addView(u.option("sliders","设置",u.INK,settings));
        u.gap(panel,5);
        filter("");
        query.addTextChangedListener(Ui.changed(value -> {
            filter(value.trim().toLowerCase(Locale.ROOT));
            scroll.scrollTo(0,0);
        }));
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        panel.setTranslationX(-width);
        panel.animate().translationX(0).setDuration(220).start();
    }

    private void filter(String query) {
        rows.removeAllViews();
        for(int i=chats.length()-1;i>=0;i--) {
            JSONArray h = chats.optJSONArray(i);
            if (h == null || h.length() == 0) continue;
            String first = h.optJSONObject(0).optString("content").replace('\n',' ');
            boolean match = query.isEmpty();
            for(int j=0;!match && j<h.length();j++) {
                String content = h.optJSONObject(j).optString("content");
                match = content.toLowerCase(Locale.ROOT).contains(query);
            }
            if (!match) continue;
            int index = i;
            LinearLayout item = u.stack(true);
            u.tap(item,active == i ? u.ICE : Color.TRANSPARENT,14,() -> open.accept(index));
            TextView title = u.single(first,15,u.INK);
            u.pad(title,12,0);
            u.place(item,title,0,-2,1);
            u.place(item,u.action("more","管理对话 "+first.substring(0,Math.min(16,first.length())),
                    () -> remove.accept(index)),48,48,0);
            rows.addView(item);
        }
        if (rows.getChildCount()==0)
            u.heading(rows,query.isEmpty() ? "聊过的内容会出现在这里" : "没有匹配的对话");
    }
}
