package com.hlhaya.porta;

import android.graphics.Color;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;
import java.util.regex.*;

final class HistoryDrawer extends FrameLayout {
    interface Actions {
        void open(int index,int message);
        void changed();
        void remove(int index,boolean permanently);
        void export(int index);
    }
    private final Ui u;
    private final ChatBook book;
    private final int active;
    private final LinearLayout rows, bin;
    private final Actions actions;
    private final TextView heading, count;
    private final EditText query;
    private final ScrollView scroll;
    private final View clear,create,backToList;
    private boolean deleted;
    private final LinearLayout panel;
    private float progress;
    private android.animation.ValueAnimator animation;
    private final Runnable dismiss;

    HistoryDrawer(Ui ui, ChatBook history, int selected, Runnable close, Runnable createChat,
                  Runnable settings, Actions actions) {
        super(ui);
        u=ui; book=history; active=selected; dismiss=close; this.actions=actions;
        setBackgroundColor(0x54080e0d);
        setOnClickListener(v -> dismiss.run());
        panel = u.stack(false);
        panel.setBackgroundColor(u.PAPER);
        panel.setClickable(true);
        u.pad(panel,12,5);
        int width = Math.min(u.dp(350),u.getResources().getDisplayMetrics().widthPixels-u.dp(48));
        addView(panel,new LayoutParams(width,-1,Gravity.START));
        LinearLayout top=u.stack(true);
        u.pad(top,10,0);
        u.place(top,new PortaMark.Home(u),30,30,0);
        heading=u.label("Porta",21,u.INK,true);
        u.pad(heading,9,4);
        u.place(top,heading,0,-2,1);
        u.place(top,u.action("cross","关闭侧栏",dismiss),48,48,0);
        panel.addView(top);
        u.gap(panel,10);
        LinearLayout box=u.stack(true);
        box.setPadding(u.dp(15),0,u.dp(3),0);
        box.setBackground(u.shape(u.ICE,24,false));
        u.place(box,u.symbol("search",u.MUTE),19,19,0);
        query=new EditText(u);
        query.setSingleLine(true);
        query.setTextSize(15);
        query.setBackground(null);
        query.setTextColor(u.INK);
        query.setHintTextColor(u.MUTE);
        query.setSaveEnabled(false);
        query.setHint("搜索对话");
        query.setContentDescription("搜索对话");
        query.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        u.pad(query,10,0);
        u.place(box,query,0,46,1);
        clear=u.action("cross","清空搜索",() -> query.setText(""));
        u.place(box,clear,44,44,0);
        panel.addView(box);
        u.gap(panel,7);
        create=u.option("new","新对话",u.INK,createChat);
        panel.addView(create);
        scroll=new ScrollView(u);
        scroll.setVerticalScrollBarEnabled(false);
        rows=u.stack(false);
        scroll.addView(rows);
        u.place(panel,scroll,-1,0,1);
        u.line(panel);
        bin=u.option("bin","回收站",u.INK,() -> setBin(true));
        count=u.single("",13,u.MUTE);
        u.place(bin,count,-2,-2,0);
        panel.addView(bin);
        backToList=u.option("chat","返回对话列表",u.ACCENT,() -> setBin(false));
        panel.addView(backToList);
        panel.addView(u.option("sliders","设置",u.INK,settings));
        u.gap(panel,4);
        query.addTextChangedListener(Ui.changed(value -> {
            refresh();
            scroll.scrollTo(0,0);
        }));
        setBin(false);
        seek(0);
        settle(true);
    }

    int width() { return panel.getLayoutParams().width; }
    float progress() { return progress; }
    void seek(float fraction) {
        progress=Math.max(0,Math.min(1,fraction));
        float direction=u.getResources().getConfiguration().getLayoutDirection()==LAYOUT_DIRECTION_RTL?1:-1;
        panel.setTranslationX(direction*width()*(1-progress));
        setBackgroundColor(Color.argb(Math.round(84*progress),8,14,13));
    }
    void grab() {
        if(animation!=null) {
            android.animation.ValueAnimator old=animation;
            animation=null;
            old.cancel();
        }
    }
    void settle(boolean opened) {
        grab();
        float dest=opened?1:0;
        if(!Motion.enabled() || Math.abs(progress-dest)<.003f) {
            seek(dest);
            if(!opened) dismiss.run();
            return;
        }
        animation=android.animation.ValueAnimator.ofFloat(progress,dest);
        animation.setDuration(105+Math.round(Math.abs(progress-dest)*125));
        animation.setInterpolator(new android.view.animation.PathInterpolator(.18f,.82f,.17f,1f));
        animation.addUpdateListener(a->seek((Float)a.getAnimatedValue()));
        animation.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if(animation!=a) return;
                animation=null; seek(dest);
                if(!opened && isAttachedToWindow()) dismiss.run();
            }
        });
        animation.start();
    }
    @Override protected void onDetachedFromWindow() { grab(); super.onDetachedFromWindow(); }
    boolean back() {
        if (!deleted) return false;
        setBin(false);
        return true;
    }
    void setBin(boolean enabled) {
        deleted=enabled;
        heading.setText(enabled?"回收站":"Porta");
        bin.setVisibility(enabled?GONE:VISIBLE);
        backToList.setVisibility(enabled?VISIBLE:GONE);
        query.setText("");
        query.clearFocus();
        if(isAttachedToWindow()) u.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(),0);
        scroll.scrollTo(0,0);
    }
    private void mark(TextView v,Pattern pattern) {
        if(pattern==null) return;
        SpannableString text=new SpannableString(v.getText());
        Matcher m=pattern.matcher(text);
        if(m.find()) text.setSpan(new ForegroundColorSpan(u.ACCENT),m.start(),m.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        v.setText(text);
    }
    private void manage(int i) {
        ActionSheet menu=new ActionSheet(u,book.title(i));
        if(book.trash(i)) {
            menu.add("back","恢复对话",()->{
                book.trash(i,false); actions.changed(); refresh();
            });
            menu.add("bin","彻底删除",()->actions.remove(i,true));
        } else {
            menu.add("pin",book.pinned(i)?"取消置顶":"置顶",()->{
                book.togglePin(i); actions.changed(); refresh();
            });
            menu.add("pen","重命名",()->rename(i));
            if(book.messages(i).length()>0) menu.add("file","导出 Markdown",()->actions.export(i));
            menu.add("bin","移入回收站",()->actions.remove(i,false));
        }
        menu.show();
    }
    private void rename(int i) {
        EditText edit=new EditText(u);
        edit.setSingleLine(); edit.setSaveEnabled(false);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        edit.setText(book.title(i)); edit.selectAll();
        edit.setHint("留空使用第一条消息");
        FrameLayout wrap=new FrameLayout(u);
        u.pad(wrap,20,6); wrap.addView(edit);
        new android.app.AlertDialog.Builder(u).setTitle("重命名对话").setView(wrap)
                .setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{
                    book.rename(i,edit.getText().toString());
                    actions.changed(); refresh();
                }).show();
    }
    void refresh() {
        rows.removeAllViews();
        String input=query.getText().toString().trim();
        Pattern p=input.isEmpty()?null:Pattern.compile(Pattern.quote(input),Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
        count.setText(book.trashCount()==0?"":String.valueOf(book.trashCount()));
        clear.setVisibility(query.length()==0?GONE:VISIBLE);
        create.setVisibility(deleted || p!=null ? GONE:VISIBLE);
        String last="";
        if(deleted) u.heading(rows,"保留到你手动彻底删除或清空本机对话");
        int hits=0;
        String unsent=book.draft(book.size());
        if(!deleted && !unsent.trim().isEmpty() && (p==null || p.matcher(unsent).find())) {
            LinearLayout draft=u.option("pen","草稿 · "+ChatBook.snippet(unsent,0),u.ACCENT,
                    ()->actions.open(book.size(),-1));
            TextView line=(TextView)draft.getChildAt(1);
            line.setSingleLine(); line.setEllipsize(TextUtils.TruncateAt.END);
            mark(line,p); rows.addView(draft); hits++;
        }
        for(ChatBook.Hit h:book.list(deleted,p)) {
            int i=h.index;
            String group=deleted?"":p==null?book.group(i):"搜索结果";
            if(!last.equals(group)) { u.heading(rows,group); last=group; }
            LinearLayout item=u.stack(true);
            Runnable menu=()->manage(i);
            u.tap(item,active==i ? u.BUBBLE : Color.TRANSPARENT,16,
                    deleted ? menu : ()->actions.open(i,h.line));
            item.setOnLongClickListener(v -> {menu.run();return true;});
            LinearLayout text=u.stack(false);
            text.setPadding(u.dp(12),u.dp(10),0,u.dp(10));
            String name=book.title(i);
            TextView title=u.single(name,16,u.INK);
            mark(title,p);
            text.addView(title);
            if(!h.preview.isEmpty()) {
                u.gap(text,4);
                TextView preview=u.single(h.preview,13,u.MUTE);
                preview.setTypeface(android.graphics.Typeface.DEFAULT);
                mark(preview,p);
                text.addView(preview);
            }
            u.place(item,text,0,-2,1);
            u.place(item,u.action("more","管理对话 "+name,menu),48,48,0);
            rows.addView(item);
            hits++;
        }
        if(hits==0) u.heading(rows,p!=null?"没有匹配的对话":deleted?"回收站为空":"聊过的内容会出现在这里");
    }
}
