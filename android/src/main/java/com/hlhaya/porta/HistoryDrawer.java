package com.hlhaya.porta;

import android.graphics.Color;
import android.graphics.Typeface;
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
    private final LinearLayout rows, bin, archive;
    private final Actions actions;
    private final TextView heading, count;
    private final EditText query;
    private final ScrollView scroll;
    private final View clear, create, backToList;
    private boolean deleted, archived;
    private int visibleHits=24;
    private final LinearLayout panel;
    private float progress;
    private android.animation.ValueAnimator animation;
    private final Runnable dismiss;

    HistoryDrawer(Ui ui, ChatBook history, int selected, boolean linked, Runnable close, Runnable createChat,
                  Runnable workspace, Runnable personal, Runnable settings, Actions actions) {
        super(ui);
        u=ui; book=history; active=selected; dismiss=close; this.actions=actions;
        setBackgroundColor(0x70000000);
        setOnClickListener(v -> dismiss.run());
        panel = u.stack(false);
        panel.setBackground(u.corners(u.PAPER,0,26,26,0,u.LINE));
        u.softShadow(panel,8);
        panel.setClipToOutline(true);
        panel.setClickable(true);
        panel.setPadding(u.dp(14),u.dp(10),u.dp(14),u.dp(10));
        int width = Math.min(u.dp(344),u.getResources().getDisplayMetrics().widthPixels-u.dp(46));
        addView(panel,new LayoutParams(width,-1,Gravity.START));

        LinearLayout top=u.stack(true);
        top.setPadding(u.dp(4),u.dp(2),0,u.dp(2));
        u.place(top,new PortaMark.Home(u),28,28,0);
        heading=u.label("PORTA",18.5f,u.INK,true);
        heading.setTypeface(Typeface.create(Typeface.MONOSPACE,Typeface.BOLD));
        heading.setLetterSpacing(0.14f);
        heading.setPadding(u.dp(10),u.dp(2),u.dp(8),u.dp(2));
        top.addView(heading);
        top.addView(u.badge(linked ? "hlhaya" : "本机",linked ? u.COPPER : u.ACCENT,linked ? u.COPPER_SOFT : u.ACCENT_SOFT));
        u.place(top,new Space(u),0,1,1);
        u.place(top,u.action("cross","关闭侧栏",u.MUTE,19,dismiss),44,44,0);
        panel.addView(top);
        u.gap(panel,10);

        LinearLayout box=u.stack(true);
        box.setPadding(u.dp(14),0,u.dp(4),0);
        int searchBg = u.dark ? u.PAPER_ALT : u.SURFACE;
        box.setBackground(u.card(searchBg,22,u.LINE));
        u.place(box,u.symbol("search",u.MUTE),17,17,0);
        query=new EditText(u);
        query.setSingleLine(true);
        query.setTextSize(14.5f);
        query.setBackground(null);
        query.setTextColor(u.INK);
        query.setHintTextColor(u.MUTE);
        query.setSaveEnabled(false);
        query.setHint("搜索对话");
        query.setContentDescription("搜索对话");
        query.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        query.setPadding(u.dp(10),0,u.dp(4),0);
        query.setOnFocusChangeListener((v,has)->box.setBackground(u.card(searchBg,22,has?u.ACCENT:u.LINE)));
        u.place(box,query,0,44,1);
        clear=u.action("cross","清空搜索",u.MUTE,16,() -> query.setText(""));
        u.place(box,clear,40,40,0);
        panel.addView(box);
        u.gap(panel,10);

        LinearLayout newRow=u.stack(true);
        newRow.setMinimumHeight(u.dp(48));
        newRow.setPadding(u.dp(12),u.dp(8),u.dp(14),u.dp(8));
        u.tapCard(newRow,u.ACCENT_SOFT,15,u.BUBBLE_LINE,()->{ Motion.tap(newRow); createChat.run(); });
        u.place(newRow,u.symbol("new",u.ACCENT),19,19,0);
        TextView newText=u.label("新对话",15,u.ACCENT,true);
        newText.setPadding(u.dp(12),0,0,0);
        u.place(newRow,newText,0,-2,1);
        create=newRow;
        panel.addView(create);
        u.gap(panel,4);

        scroll=new ScrollView(u);
        scroll.setVerticalScrollBarEnabled(false);
        rows=u.stack(false);
        rows.setPadding(0,u.dp(2),0,u.dp(8));
        scroll.addView(rows);
        u.place(panel,scroll,-1,0,1);

        u.gap(panel,6);
        LinearLayout dock=u.stack(false);
        dock.setBackground(u.card(u.dark ? u.SURFACE : u.PAPER_ALT,18,u.LINE_SOFT));
        dock.setPadding(u.dp(6),u.dp(6),u.dp(6),u.dp(6));

        int projCount=MobileLibrary.projects(book.state).length();
        LinearLayout wsRow=u.stack(true);
        wsRow.setMinimumHeight(u.dp(48));
        wsRow.setPadding(u.dp(8),u.dp(6),u.dp(8),u.dp(6));
        u.tap(wsRow,Color.TRANSPARENT,13,()->{ Motion.tick(wsRow); workspace.run(); });
        u.place(wsRow,u.medallion("folder",u.ACCENT,u.ACCENT_SOFT,34,17),34,34,0);
        LinearLayout wCopy=u.stack(false);
        wCopy.setPadding(u.dp(11),0,u.dp(6),0);
        wCopy.addView(u.single("项目与记忆",14.5f,u.INK));
        TextView wSub=u.single(projCount>0 ? projCount+" 个项目 · 显式记忆与快照" : "工作区设定、记忆与 PORTA3",11.5f,u.MUTE);
        wSub.setTypeface(Typeface.DEFAULT);
        wCopy.addView(wSub);
        u.place(wsRow,wCopy,0,-2,1);
        u.place(wsRow,u.symbol("next",u.FAINT),15,15,0);
        dock.addView(wsRow);
        u.insetLine(dock,10);

        LinearLayout personalRow=u.stack(true);
        personalRow.setMinimumHeight(u.dp(50));
        personalRow.setPadding(u.dp(8),u.dp(6),u.dp(8),u.dp(6));
        u.tap(personalRow,Color.TRANSPARENT,13,()->{ Motion.tick(personalRow); personal.run(); });
        u.place(personalRow,u.medallion("user",linked?u.COPPER:u.ACCENT,linked?u.COPPER_SOFT:u.ACCENT_SOFT,34,17),34,34,0);
        LinearLayout pCopy=u.stack(false);
        pCopy.setPadding(u.dp(11),0,u.dp(6),0);
        pCopy.addView(u.single("个人记录",14.5f,u.INK));
        TextView pSub=u.single(linked ? "hlhaya 官方空间" : "本机活动与官方接入",11.5f,u.MUTE);
        pSub.setTypeface(Typeface.DEFAULT);
        pCopy.addView(pSub);
        u.place(personalRow,pCopy,0,-2,1);
        u.place(personalRow,u.symbol("next",u.FAINT),15,15,0);
        dock.addView(personalRow);
        u.insetLine(dock,10);

        archive=dockRow("archive","已归档",u.INK,()->setFolder(false,true));
        dock.addView(archive);
        bin=dockRow("bin","回收站",u.INK,() -> setBin(true));
        count=u.badge("",u.MUTE,u.SURFACE_HEAD);
        u.place(bin,count,-2,-2,0);
        dock.addView(bin);
        backToList=dockRow("chat","返回对话列表",u.ACCENT,() -> setBin(false));
        dock.addView(backToList);
        dock.addView(dockRow("sliders","设置",u.INK,settings));
        panel.addView(dock);

        query.addTextChangedListener(Ui.changed(value -> {
            visibleHits=24;
            refresh();
            scroll.scrollTo(0,0);
        }));
        setBin(false);
        seek(0);
        settle(true);
    }

    private LinearLayout dockRow(String icon,String title,int color,Runnable click) {
        LinearLayout row=u.stack(true);
        row.setMinimumHeight(u.dp(46));
        row.setPadding(u.dp(8),u.dp(4),u.dp(10),u.dp(4));
        u.tap(row,Color.TRANSPARENT,13,()->{ Motion.tick(row); click.run(); });
        FrameLayout slot=new FrameLayout(u);
        slot.addView(u.symbol(icon,color),new FrameLayout.LayoutParams(u.dp(18),u.dp(18),Gravity.CENTER));
        u.place(row,slot,34,34,0);
        TextView label=u.label(title,14.5f,color,false);
        label.setPadding(u.dp(11),0,0,0);
        u.place(row,label,0,-2,1);
        return row;
    }

    int width() { return panel.getLayoutParams().width; }
    float progress() { return progress; }
    void seek(float fraction) {
        progress=Math.max(0,Math.min(1,fraction));
        float direction=u.getResources().getConfiguration().getLayoutDirection()==LAYOUT_DIRECTION_RTL?1:-1;
        panel.setTranslationX(direction*width()*(1-progress));
        setBackgroundColor(Color.argb(Math.round(88*progress),8,14,13));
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
        if (!deleted && !archived) return false;
        setBin(false);
        return true;
    }
    void setBin(boolean enabled) { setFolder(enabled,false); }
    private void setFolder(boolean trash,boolean folder) {
        deleted=trash; archived=folder;
        boolean enabled=deleted || archived;
        heading.setText(deleted?"回收站":archived?"已归档":"PORTA");
        heading.setLetterSpacing(enabled ? 0f : 0.14f);
        bin.setVisibility(enabled?GONE:VISIBLE);
        backToList.setVisibility(enabled?VISIBLE:GONE);
        query.setText("");
        query.clearFocus();
        if(isAttachedToWindow()) u.hideSoftKeys(this);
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
        Motion.hold(panel);
        ActionSheet menu=new ActionSheet(u,book.title(i));
        if(book.trash(i)) {
            menu.add("back","恢复对话",book.archived(i)?"移回已归档":"移回对话列表",u.ACCENT,u.ACCENT_SOFT,u.INK,()->{
                book.trash(i,false); actions.changed(); refresh();
            });
            menu.add("bin","彻底删除","无法恢复",u.RED,u.RED_SOFT,u.RED,()->actions.remove(i,true));
        } else {
            menu.add("pin",book.pinned(i)?"取消置顶":"置顶",null,u.COPPER,u.COPPER_SOFT,u.INK,()->{
                book.togglePin(i); actions.changed(); refresh();
            });
            menu.add("archive",book.archived(i)?"取消归档":"归档对话",null,u.COPPER,u.COPPER_SOFT,u.INK,()->{
                book.toggleArchive(i); actions.changed(); refresh();
            });
            menu.add("pen","重命名",null,u.ACCENT,u.ACCENT_SOFT,u.INK,()->rename(i));
            if(book.messages(i).length()>0)
                menu.add("file","导出 Markdown","保存已完成问答的明文副本",u.COPPER,u.COPPER_SOFT,u.INK,()->actions.export(i));
            menu.divider();
            menu.add("bin","移入回收站",null,u.RED,u.RED_SOFT,u.RED,()->actions.remove(i,false));
        }
        menu.show();
    }
    private void rename(int i) {
        PortaDialog.input(u,"重命名对话",book.title(i),"留空使用第一条消息",80,s->{
            book.rename(i,s);
            actions.changed(); refresh();
        });
    }
    private static int offset(String value,Pattern p) {
        if(p==null) return 0;
        Matcher m=p.matcher(value);
        return m.find()?m.start():0;
    }
    void refresh() {
        rows.removeAllViews();
        String input=query.getText().toString().trim();
        Pattern p=input.isEmpty()?null:Pattern.compile(Pattern.quote(input),Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
        int trashed=book.trashCount();
        count.setText(trashed==0?"":String.valueOf(trashed));
        count.setVisibility(trashed==0?GONE:VISIBLE);
        clear.setVisibility(query.length()==0?GONE:VISIBLE);
        create.setVisibility(deleted || archived || p!=null ? GONE:VISIBLE);
        archive.setVisibility(!deleted && !archived && book.archiveCount()>0?VISIBLE:GONE);
        String last="";
        if(deleted) u.heading(rows,"保留到你手动彻底删除或清空本机对话");
        int hits=0;
        String unsent=book.draft(book.size());
        if(!deleted && !archived && !unsent.trim().isEmpty() && (p==null || p.matcher(unsent).find())) {
            LinearLayout draft=u.option("pen","草稿 · "+ChatBook.snippet(unsent,offset(unsent,p)),u.ACCENT,
                    ()->actions.open(book.size(),-1));
            TextView line=(TextView)draft.getChildAt(1);
            line.setSingleLine(); line.setEllipsize(TextUtils.TruncateAt.END);
            mark(line,p); rows.addView(draft); hits++;
        }
        int limit=p==null?ChatBook.LIMIT:visibleHits;
        int shown=0;
        for(ChatBook.Hit h:book.list(deleted,archived,p,limit+1)) {
            if(shown++>=limit) {
                rows.addView(u.option("down","更多匹配消息",u.ACCENT,()->{ visibleHits+=24; refresh(); }));
                break;
            }
            int i=h.index;
            String group=deleted?"":p==null?book.group(i):"搜索结果";
            if(!last.equals(group)) { u.heading(rows,group); last=group; }
            boolean current=!deleted && active==i;
            LinearLayout item=u.stack(true);
            Runnable menu=()->manage(i);
            u.tapCard(item,current ? u.ACCENT_SOFT : Color.TRANSPARENT,14,current ? u.BUBBLE_LINE : 0,
                    deleted ? menu : ()->{ Motion.tick(item); actions.open(i,h.line); });
            item.setOnLongClickListener(v -> { menu.run(); return true; });
            if(current) {
                View bar=new View(u);
                bar.setBackground(u.card(u.ACCENT,2,0));
                LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(u.dp(3),u.dp(20));
                blp.setMarginStart(u.dp(5));
                item.addView(bar,blp);
            }
            LinearLayout text=u.stack(false);
            text.setPadding(u.dp(current?10:12),u.dp(10),0,u.dp(10));
            String name=book.title(i);
            LinearLayout titleRow=u.stack(true);
            if(!deleted && book.pinned(i)) {
                u.place(titleRow,u.symbol("pin",u.COPPER),13,13,0);
                u.place(titleRow,new Space(u),5,1,0);
            }
            TextView title=u.single(name,15,current ? u.ACCENT : u.INK);
            if(!current) title.setTypeface(Typeface.DEFAULT);
            mark(title,p);
            u.place(titleRow,title,0,-2,1);
            text.addView(titleRow);
            if(!h.preview.isEmpty()) {
                u.gap(text,3);
                String projTag="";
                try {
                    org.json.JSONObject pj=MobileLibrary.project(book,i);
                    if(pj!=null) projTag="["+pj.optString("name")+"] ";
                } catch(Exception ignored) {}
                TextView preview=u.single(projTag+(p!=null && !archived && book.archived(i)?"已归档 · ":"")+h.preview,12.5f,u.MUTE);
                preview.setTypeface(Typeface.DEFAULT);
                mark(preview,p);
                text.addView(preview);
            }
            u.place(item,text,0,-2,1);
            u.place(item,u.action("more","管理对话 "+name,u.MUTE,18,menu),44,46,0);
            rows.addView(item);
            u.gap(rows,2);
            hits++;
        }
        if(hits==0) u.heading(rows,p!=null?"没有匹配的对话":deleted?"回收站为空":archived?"没有已归档对话":"聊过的内容会出现在这里");
    }
}
