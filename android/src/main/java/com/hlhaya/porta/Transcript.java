package com.hlhaya.porta;

import android.content.*;
import android.graphics.Color;
import android.text.Layout;
import android.view.*;
import android.widget.*;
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
    private final ScrollFollow glide;
    private boolean manual, settling, deferred;
    private int viewportHeight;
    private final View jump;
    private final Actions actions;
    private boolean follow=true, touching;
    private float finger;
    private ReplyBody live;
    private ReplyFlow flow;
    private ThoughtPanel wait;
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
        glide=new ScrollFollow(scroll,page);
        addView(scroll);
        jump=u.action("latest","回到最新",()->{
            follow=true; manual=false;
            resumeTail();
            if(hasNewer()) {
                page.removeAllViews(); newer=null;
                build(history,null,-1);
                return;
            }
            updateJump();
            glide.toBottom(true);
        });
        jump.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(u.BUBBLE),u.shape(u.SURFACE,24,true),null));
        jump.setElevation(u.dp(3));
        jump.setVisibility(INVISIBLE);
        LayoutParams lp=new LayoutParams(u.dp(44),u.dp(44),Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
        lp.bottomMargin=u.dp(6);
        addView(jump,lp);
        scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{
            if(y<oy && touching) follow=false;
            if(y>oy && manual && nearEnd() && !hasNewer()) {follow=true; manual=false;}
            if(deferred && (follow || tailNear())) resumeTail();
            updateJump();
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching=true; finger=e.getY(); manual=false; glide.stop(); break;
            case MotionEvent.ACTION_MOVE:
                if(Math.abs(e.getY()-finger)>u.dp(6)) manual=true;
                if(e.getY()-finger>u.dp(6) && scroll.canScrollVertically(-1)) follow=false;
                break;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                touching=false;
                if(follow && !manual && history!=null && !hasNewer()) glide.toBottom(true);
                break;
        }
        return super.dispatchTouchEvent(e);
    }
    private boolean nearEnd() {
        return page.getHeight()-scroll.getHeight()-scroll.getScrollY()<u.dp(24);
    }
    private void updateJump() {
        boolean visible=hasNewer() || (!follow && !nearEnd());
        if(visible==(jump.getVisibility()==VISIBLE)) return;
        jump.setVisibility(visible ? VISIBLE : INVISIBLE);
        if(visible) Motion.appear(jump,0,u.dp(5),135);
    }
    @Override protected void onDetachedFromWindow() {
        glide.stop();
        super.onDetachedFromWindow();
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        super.onLayout(changed,l,t,r,b);
        boolean resized=viewportHeight!=scroll.getHeight();
        viewportHeight=scroll.getHeight();
        if(follow && !touching && history!=null && !hasNewer()) {
            boolean generating=live!=null && (live.getVisibility()==VISIBLE || wait.getChildCount()>1);
            glide.toBottom(!resized && (generating || settling || glide.moving()));
        }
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
        FrameLayout hit=new Motion.Pressable(u);
        hit.setContentDescription(name);
        hit.addView(u.symbol(icon,u.MUTE),new LayoutParams(u.dp(18),u.dp(18),Gravity.CENTER));
        u.iconTap(hit,21,run);
        return hit;
    }
    private TextView prose(String text) {
        TextView v=u.label("",16,u.INK,false);
        v.setText(text);
        v.setTextIsSelectable(true);
        v.setLineSpacing(u.dp(6),1);
        v.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        return v;
    }
    private View question(LinearLayout parent,String value) {
        TextView t=prose(value);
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
    private ThoughtPanel panel() {
        return new ThoughtPanel(u,()->{
            follow=false;
            manual=false;
            glide.stop();
            updateJump();
        });
    }
    private View answer(LinearLayout parent,String value,int index,Thought thought) {
        LinearLayout box=u.stack(false);
        if(thought!=null) {
            ThoughtPanel notes=panel();
            notes.finish(thought);
            box.addView(notes);
        }
        ReplyBody body=new ReplyBody(u,this::copy);
        body.display(value,true);
        box.addView(body);
        actions(box,value,index);
        parent.addView(box);
        return box;
    }
    private void actions(LinearLayout box,String value,int index) {
        LinearLayout tools=u.stack(true);
        u.place(tools,small("copy","复制回复",()->copy(value)),44,46,0);
        u.place(tools,small("share","分享回复",()->share(value)),44,46,0);
        u.place(tools,small("quote","引用回复",()->actions.quote(value)),44,46,0);
        u.place(tools,small("branch","编辑提问并新开分支",()->actions.edit(index-1)),44,46,0);
        tools.setTranslationX(-u.dp(11));
        box.setClipChildren(false);
        box.addView(tools);
        u.gap(box,9);
    }
    private View turn(LinearLayout parent,int i) {
        JSONObject m=history.optJSONObject(i);
        return i%2==0?question(parent,m.optString("content")):answer(parent,m.optString("content"),i,Thought.read(m));
    }
    private int end;
    private View newer;

    private int batch(int at,boolean forward) {
        int total=0, index=at;
        // 轮数与正文长度同时限流。首个长回答始终完整可读。
        for(int count=0;count<8;count++) {
            int i=forward?index:index-2;
            if(i<0 || i+1>=history.length()) break;
            int cost=history.optJSONObject(i).optString("content").length()
                    +history.optJSONObject(i+1).optString("content").length();
            if(count>0 && total+cost>20000) break;
            total+=cost; index+=forward?2:-2;
        }
        return index;
    }

    private void older() {
        if(first==0) return;
        TextView button=u.button("查看更早的消息",false,()->prepend(batch(first,false)));
        page.addView(button,0);
    }

    // 逐轮向前补齐，保持原来正在读的那一行在屏幕上的位置。
    private void prepend(int start) {
        TextView button=(TextView)page.getChildAt(0);
        button.setEnabled(false);
        button.setText("正在载入…");
        follow=manual=false;
        glide.stop();
        View anchor=page.getChildAt(1);
        LinearLayout group=u.stack(false);
        page.addView(group,1);
        boolean paced=page.isAttachedToWindow();
        new Runnable() {
            @Override public void run() {
                if(group.getParent()!=page || anchor.getParent()!=page) return;
                int before=anchor.getTop()-scroll.getScrollY();
                do {
                    first-=2;
                    LinearLayout pair=u.stack(false);
                    turn(pair,first); turn(pair,first+1);
                    group.addView(pair,0);
                } while(!paced && first>start);
                boolean next=first>start;
                if(!next) {page.removeView(button); older();}
                afterLayout(()->{
                    if(anchor.getParent()!=page) return;
                    if(!follow) scroll.scrollTo(0,anchor.getTop()-before);
                    if(next) group.postOnAnimation(this);
                });
            }
        }.run();
    }

    private void afterLayout(Runnable action) {
        page.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            public boolean onPreDraw() {
                if(page.getViewTreeObserver().isAlive()) page.getViewTreeObserver().removeOnPreDrawListener(this);
                action.run();
                updateJump();
                return true;
            }
        });
    }

    private void more() {
        if(end>=history.length()) return;
        newer=u.button("查看之后的消息",false,()->{
            follow=false;
            page.removeView(newer); newer=null;
            int stop=batch(end,true);
            for(int i=end;i<stop;i++) turn(page,i);
            end=stop;
            more();
        });
        page.addView(newer);
    }
    boolean hasNewer() { return newer!=null; }

    void build(JSONArray data,String pending,int match) {
        history=data;
        pendingIndex=data.length();
        boolean searching=match>=0 && match<data.length();
        first=searching ? match/2*2 : batch(data.length(),false);
        end=searching ? batch(first,true) : data.length();
        manual=false; glide.stop();
        follow=!searching;
        for(int i=first;i<end;i++) {
            View row=turn(page,i);
            if(i==match) afterLayout(()->{
                scroll.scrollTo(0,row.getTop()-u.dp(14));
                if(Motion.enabled()) Motion.appear(row,0,u.dp(5),250);
            });
        }
        older();
        more();
        if(pending!=null) begin(data,pending);
    }

    void begin(JSONArray data,String pending) {
        history=data;
        pendingIndex=data.length();
        partial=""; deferred=false;
        manual=false; glide.stop();
        follow=true;
        View ask=question(page,pending);
        Motion.appear(ask,0,u.dp(8),190);
        wait=panel();
        page.addView(wait);
        live=new ReplyBody(u,this::copy);
        flow=new ReplyFlow(live);
        live.setVisibility(GONE);
        page.addView(live);
    }

    // 慢帧期间仅排队一个更新。每个请求单独持有缓冲，不能把旧流带进下一次发送。
    static <T> java.util.function.Consumer<T> coalesced(android.os.Handler main,
            java.util.function.Consumer<T> receive) {
        java.util.concurrent.atomic.AtomicReference<T> latest=new java.util.concurrent.atomic.AtomicReference<>();
        return text->{
            if(latest.getAndSet(text)==null) main.post(()->receive.accept(latest.getAndSet(null)));
        };
    }
    // 读旧消息时，屏幕下方两屏以外的尾部只记最新值，不反复触发布局。
    private boolean tailNear() {
        int height=scroll.getHeight();
        return height==0 || page.getHeight()-scroll.getScrollY()<=height*3;
    }
    private void resumeTail() {
        if(!deferred || flow==null) return;
        deferred=false;
        ReplyFlow active=flow;
        postOnAnimation(()->{
            if(flow!=active || partial.isEmpty()) return;
            deferred=!follow && !tailNear();
            if(!deferred) active.offer(partial);
        });
    }
    void thinking(Thought note) {
        if(wait!=null && live!=null) wait.receive(note);
    }
    void update(String text) {
        if(live==null) return;
        partial=text;
        if(live.getVisibility()==GONE) {
            wait.finish(null);
            live.setVisibility(VISIBLE);
            Motion.appear(live,0,u.dp(4),135);
        }
        deferred=!follow && !tailNear();
        if(!deferred) flow.offer(text);
    }
    boolean interrupted() {
        if(partial.isEmpty() || live==null) return false;
        page.removeView(wait);
        String raw=partial;
        deferred=false;
        flow.end(raw);
        settleTail();
        flow=null;
        LinearLayout row=u.stack(true);
        u.place(row,small("copy","复制未完成的回复",()->copy(raw)),44,44,0);
        row.addView(u.label("未完成 · 仅本次显示",13,u.MUTE,false));
        page.addView(row);
        live=null;
        return true;
    }
    private void settleTail() {
        if(!follow || touching) return;
        settling=true;
        afterLayout(()->{
            settling=false;
            if(follow && !touching) glide.toBottom(true);
        });
    }
    void finish(String value) { finish(value,null); }
    void finish(String value,Thought thought) {
        deferred=false;
        boolean streamed=live.getVisibility()==VISIBLE;
        partial="";
        if(streamed) {
            wait.finish(thought);
            if(wait.getVisibility()==GONE) page.removeView(wait);
            flow.end(value);
            settleTail();
            flow=null;
            actions(page,value,pendingIndex+1);
            live=null; wait=null;
            return;
        }
        flow=null;
        page.removeView(wait);
        page.removeView(live);
        live=null; wait=null;
        View row=answer(page,value,pendingIndex+1,thought);
        if(follow) {
            follow=false;
            afterLayout(()->{
                scroll.scrollTo(0,row.getTop()-u.dp(12));
                follow=nearEnd();
                updateJump();
            });
            Motion.appear(row,0,u.dp(5),165);
        }
    }
}
