package com.hlhaya.porta;

import android.content.*;
import android.graphics.Color;
import android.text.Layout;
import android.view.*;
import android.widget.*;
import java.util.regex.*;
import org.json.*;

/** 接收增量时只更新末尾的文本。拖动后保留阅读位置。 */
final class Transcript extends FrameLayout {
    interface Actions {
        void edit(int question);
        void quote(String text);
    }
    private final Ui u;
    private final ScrollView scroll;
    private final LinearLayout page;
    private final View jump;
    private final Actions actions;
    private boolean follow=true, touching;
    private float finger;
    private TextView live;
    private LinearLayout wait;
    private JSONArray history;
    private int first, pendingIndex;
    private String partial="";

    Transcript(Ui ui,Actions actions) {
        super(ui);
        u=ui; this.actions=actions;
        scroll=new ScrollView(u);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        page=u.stack(false);
        page.setPadding(u.dp(19),u.dp(12),u.dp(19),u.dp(8));
        scroll.addView(page);
        addView(scroll);
        jump=u.action("latest","回到最新",()->{
            follow=true;
            if(Motion.enabled()) scroll.smoothScrollTo(0,page.getHeight());
            else bottom();
        });
        jump.setBackground(u.shape(u.SURFACE,24,true));
        jump.setElevation(u.dp(3));
        jump.setVisibility(INVISIBLE);
        LayoutParams lp=new LayoutParams(u.dp(44),u.dp(44),Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
        lp.bottomMargin=u.dp(6);
        addView(jump,lp);
        scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{
            if(y<oy && touching) follow=false;
            if(y>oy && nearEnd()) follow=true;
            updateJump();
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: touching=true; finger=e.getY(); break;
            case MotionEvent.ACTION_MOVE:
                if(e.getY()-finger>u.dp(6) && scroll.canScrollVertically(-1)) follow=false;
                break;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: touching=false; break;
        }
        return super.dispatchTouchEvent(e);
    }
    private boolean nearEnd() {
        return page.getHeight()-scroll.getHeight()-scroll.getScrollY()<u.dp(24);
    }
    private void updateJump() {
        jump.setVisibility(!follow && !nearEnd()?VISIBLE:INVISIBLE);
    }
    private void bottom() { scroll.scrollTo(0,page.getHeight()); }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        super.onLayout(changed,l,t,r,b);
        if(follow && !touching && history!=null) bottom();
        updateJump();
    }
    LinearLayout page() { return page; }

    private void copy(String text) {
        u.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Porta",text));
        if(android.os.Build.VERSION.SDK_INT<33) Toast.makeText(u,"已复制",Toast.LENGTH_SHORT).show();
    }
    private void share(String text) {
        Intent i=new Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT,text).setType("text/plain");
        try { u.startActivity(Intent.createChooser(i,"分享这条回复")); }
        catch (ActivityNotFoundException e) { Toast.makeText(u,"没有可用的分享应用",Toast.LENGTH_SHORT).show(); }
    }
    private View small(String icon,String name,Runnable run) {
        FrameLayout hit=new FrameLayout(u);
        hit.setContentDescription(name);
        hit.addView(u.symbol(icon,u.MUTE),new LayoutParams(u.dp(18),u.dp(18),Gravity.CENTER));
        u.tap(hit,Color.TRANSPARENT,21,run);
        return hit;
    }
    private TextView prose(String text,boolean formatted) {
        TextView v=u.label("",16,u.INK,false);
        v.setText(formatted?ReplyText.format(text):text);
        v.setTextIsSelectable(true);
        v.setLineSpacing(u.dp(6),1);
        v.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        return v;
    }
    private static final Pattern CODE=Pattern.compile("(?m)^```([^\\n`]{0,50})\\n([\\s\\S]*?)^```[ \\t]*$");
    private void blocks(LinearLayout box,String value) {
        String text=value.replace("\r\n","\n");
        Matcher m=CODE.matcher(text);
        int offset=0, total=0;
        while(total<16 && m.find()) {
            if(m.start()>offset) {
                String body=text.substring(offset,m.start()).trim();
                if(!body.isEmpty()) { box.addView(prose(body,true)); u.gap(box,12); }
            }
            String language=m.group(1).trim();
            String code=m.group(2);
            LinearLayout block=u.stack(false);
            block.setBackground(u.shape(u.ICE,16,false));
            LinearLayout head=u.stack(true);
            head.setPadding(u.dp(14),0,u.dp(3),0);
            u.place(head,u.single(language.isEmpty()?"代码":language,13,u.MUTE),0,-2,1);
            u.place(head,small("copy","复制代码",()->copy(code)),44,44,0);
            block.addView(head);
            u.line(block);
            HorizontalScrollView pan=new HorizontalScrollView(u);
            pan.setHorizontalScrollBarEnabled(false);
            pan.setHorizontalFadingEdgeEnabled(true);
            pan.setFadingEdgeLength(u.dp(12));
            TextView c=prose(code.endsWith("\n")?code.substring(0,code.length()-1):code,false);
            c.setTypeface(android.graphics.Typeface.MONOSPACE);
            c.setTextSize(14);
            u.pad(c,14,12);
            pan.addView(c); block.addView(pan); box.addView(block);
            offset=m.end(); total++;
            if(offset<text.length()) u.gap(box,12);
        }
        String tail=text.substring(offset);
        if(offset==0 || !tail.trim().isEmpty()) box.addView(prose(offset==0?text:tail.trim(),true));
    }

    private View question(LinearLayout parent,String value) {
        TextView t=prose(value,false);
        t.setLineSpacing(u.dp(4),1);
        t.setBackground(u.shape(u.BUBBLE,21,false));
        u.pad(t,16,11);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
        lp.gravity=Gravity.END;
        lp.setMarginStart(u.dp(40));
        parent.addView(t,lp);
        u.gap(parent,18);
        return t;
    }
    private View answer(LinearLayout parent,String value,int index) {
        LinearLayout box=u.stack(false);
        blocks(box,value);
        LinearLayout tools=u.stack(true);
        u.place(tools,small("copy","复制回复",()->copy(value)),44,46,0);
        u.place(tools,small("share","分享回复",()->share(value)),44,46,0);
        u.place(tools,small("quote","引用回复",()->actions.quote(value)),44,46,0);
        u.place(tools,small("branch","编辑提问并新开分支",()->actions.edit(index-1)),44,46,0);
        tools.setTranslationX(-u.dp(11));
        box.setClipChildren(false);
        box.addView(tools);
        u.gap(box,9); parent.addView(box);
        return box;
    }
    private View turn(LinearLayout parent,int i) {
        JSONObject m=history.optJSONObject(i);
        return i%2==0?question(parent,m.optString("content")):answer(parent,m.optString("content"),i);
    }
    private void older() {
        if(first==0) return;
        TextView button=u.button("查看更早的消息",false,()->{
            View anchor=page.getChildAt(1);
            int before=anchor.getTop()-scroll.getScrollY();
            follow=false;
            page.removeViewAt(0);
            LinearLayout group=u.stack(false);
            int start=Math.max(0,first-16);
            for(int i=start;i<first;i++) turn(group,i);
            first=start;
            page.addView(group,0);
            older();
            page.post(()->scroll.scrollTo(0,anchor.getTop()-before));
        });
        page.addView(button,0);
    }
    void build(JSONArray data,String pending,int match) {
        history=data;
        pendingIndex=data.length();
        first=Math.max(0,data.length()-16);
        if(match>=0) first=Math.min(first,match/2*2);
        for(int i=first;i<data.length();i++) {
            View row=turn(page,i);
            if(i==match) {
                follow=false;
                row.post(()->{
                    scroll.scrollTo(0,row.getTop()-u.dp(14));
                    if(Motion.enabled()) Motion.appear(row,0,u.dp(5),250);
                    updateJump();
                });
            }
        }
        older();
        if(pending!=null) begin(data,pending);
    }
    void begin(JSONArray data,String pending) {
        history=data;
        pendingIndex=data.length();
        partial="";
        follow=true;
        View ask=question(page,pending);
        Motion.appear(ask,0,u.dp(8),190);
        wait=u.stack(true);
        u.place(wait,new PortaMark.Home(u),23,23,0);
        u.place(wait,new Space(u),8,1,0);
        TextView thinking=u.label("正在回复…",15,u.MUTE,false);
        thinking.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        wait.addView(thinking);
        page.addView(wait);
        live=prose("",false);
        live.setTextIsSelectable(false);
        live.setVisibility(GONE);
        page.addView(live);
    }

    void update(String text) {
        if(live==null) return;
        partial=text;
        if(live.getVisibility()==GONE) {
            wait.setVisibility(GONE);
            live.setVisibility(VISIBLE);
            Motion.appear(live,0,u.dp(4),135);
        }
        live.setText(text.length()<=4096 ? ReplyText.format(text) : text);
    }
    boolean interrupted() {
        if(partial.isEmpty() || live==null) return false;
        page.removeView(wait);
        live.setTextIsSelectable(true);
        String raw=partial;
        LinearLayout row=u.stack(true);
        u.place(row,small("copy","复制未完成的回复",()->copy(raw)),44,44,0);
        row.addView(u.label("未完成 · 仅本次显示",13,u.MUTE,false));
        page.addView(row);
        live=null;
        return true;
    }
    void finish(String value) {
        boolean streamed=live.getVisibility()==VISIBLE;
        partial="";
        page.removeView(wait); page.removeView(live);
        live=null; wait=null;
        View row=answer(page,value,pendingIndex+1);
        if(!streamed && follow) {
            follow=false;
            row.post(()->{
                scroll.scrollTo(0,row.getTop()-u.dp(12));
                follow=nearEnd();
                updateJump();
            });
            Motion.appear(row,0,u.dp(5),165);
        }
    }
}
