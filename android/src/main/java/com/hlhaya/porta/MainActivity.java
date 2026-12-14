package com.hlhaya.porta;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Ui {
    private Vault vault;
    private JSONObject state;
    private Spaces spaces;
    private int tab;
    private LinearLayout screen;
    private EditText composer;
    private String draft = "", notice = "", usage = "";
    private int position;
    private Relay request;
    private TextView busyStatus;
    private ChatBook book;
    private Transcript transcript;
    private ChatPage chat;
    private ChatFiles files;
    private int match=-1;
    private boolean dirty;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable saveDraft=this::persist;
    private Opening opening;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        appearance(0);
        if(android.os.Build.VERSION.SDK_INT>=30) getWindow().setDecorFitsSystemWindows(false);
        vault = new Vault(this);
        files = new ChatFiles(this,worker,this::toast);
        if (android.os.Build.VERSION.SDK_INT>=31)
            getSplashScreen().setOnExitAnimationListener(splash->splash.remove());
        View seed=new View(this);
        seed.setBackgroundResource(getResources().getIdentifier("launch_window","drawable",getPackageName()));
        setContentView(seed);
        vault.open(worker,data->runOnUiThread(()->{
            if(isDestroyed() || isFinishing()) return;
            if(data==null) { locked(); return; }
            spaces=new Spaces(data); state=data;
            appearance(mode());
            entrance=b==null && state.optBoolean("intro",true) && Motion.enabled();
            book=new ChatBook(state);
            position=book.active(); draft=book.draft(position);
            render();
        }));
    }
    private void locked() {
        new AlertDialog.Builder(this).setTitle("本机数据无法解密")
                .setMessage("可以退出后重试。重置会删除这台手机保存的密钥和会话。")
                .setCancelable(false).setNegativeButton("退出",(d,w) -> finish())
                .setPositiveButton("确认重置",(d,w) -> reset()).show();
    }
    private void reset() {
        try {
            handler.removeCallbacks(saveDraft); dirty=false;
            vault.clear(); spaces=new Spaces(new JSONObject()); state=spaces.active; book=new ChatBook(state); usage = ""; position = 0;
            draft = ""; notice = ""; tab = HOME; appearance(0); render();
        } catch (Exception e) { toast("清除失败，请检查系统存储后重试。"); }
    }
    private void set(String key, Object value) {
        try { state.put(key,value); } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    private void persist() {
        handler.removeCallbacks(saveDraft);
        dirty=false;
        set("active",position);
        vault.enqueue(spaces.local,()->runOnUiThread(()->{
            if(!isDestroyed()) toast("本机加密保存失败。更改可能无法保留，请检查设备存储。");
        }));
    }
    private String get(String key) { return state.optString(key, ""); }
    private JSONArray history() { return book.messages(position); }
    private void hideKeys() {
        View v = getCurrentFocus();
        if (v != null) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(),0);
    }
    private static final int HOME = 0, MODELS = 1, COMPUTER = 2, SETTINGS = 3, PERSONAL = 4;
    private int parent = HOME;
    private FrameLayout root;
    private HistoryDrawer drawer;
    private boolean canNavigate() {
        if (request == null) return true;
        toast("请先等待回复或停止当前请求。");
        return false;
    }
    private void change(int target) {
        if (!canNavigate()) return;
        if (composer != null) draft = composer.getText().toString();
        if (target==MODELS && spaces.linked()) target=PERSONAL;
        if (target == MODELS || target == COMPUTER || target==PERSONAL) parent = tab==PERSONAL?SETTINGS:tab;
        hideKeys(); tab = target; notice = ""; render();
    }
    @Override public void onBackPressed() {
        if (opening != null && opening.isAttachedToWindow()) { opening.finish(); return; }
        if (drawer != null) { if(!drawer.back()) closeDrawer(); return; }
        if (request != null) { cancel(); return; }
        if (tab == HOME) super.onBackPressed();
        else change(tab == SETTINGS ? HOME : parent);
    }
    private void newChat() {
        if (!canNavigate()) return;
        openChat(book.size());
        focusInput(composer);
    }
    private void trackComposer() {
        if (request != null) return;
        EditText target=composer;
        target.addTextChangedListener(Ui.changed(value -> {
            if(target!=composer || request!=null) return;
            draft=value;
            book.draft(position,value);
            handler.removeCallbacks(saveDraft);
            handler.postDelayed(saveDraft,550);
            dirty=true;
        }));
    }
    private void openChat(int index) { openChat(index,-1); }
    private void openChat(int index,int line) {
        if(!canNavigate()) return;
        hideKeys();
        position=index;
        draft=book.draft(index);
        notice=""; tab=HOME; match=line;
        persist(); render();
    }
    private void forgetChats() {
        set("chats",new JSONArray()); set("details",new JSONArray()); set("compose",null); set("ledger",null);
        book=new ChatBook(state);
        position=0; draft="";
        persist(); change(HOME);
    }
    private void drop(int i,boolean permanent) {
        if(permanent) position=book.erase(i,position);
        else {
            book.trash(i,true);
            if(position==i) position=book.size();
        }
        draft=book.draft(position);
        notice="";
        persist(); render(); showDrawer();
        if(permanent) drawer.setBin(true);
    }
    private void showDrawer() {
        if (!canNavigate() || drawer != null) return;
        hideKeys();
        drawer = new HistoryDrawer(this,book,position,this::closeDrawer,this::newChat,
                ()->change(SETTINGS),new HistoryDrawer.Actions(){
                    public void open(int i,int line) { openChat(i,line); }
                    public void changed() { persist(); }
                    public void remove(int i,boolean erase) {
                        if(erase) confirm("彻底删除对话？","这条对话及草稿将无法恢复。",()->drop(i,true));
                        else drop(i,false);
                    }
                    public void export(int i) {
                        confirm("导出这条对话？","将以明文保存标题和所有已完成的问答，不包含未发送草稿或连接设置。请妥善选择保存位置。",
                                ()->files.export(book.title(i),book.messages(i)));
                    }
                });
        screen.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.addView(drawer);
    }
    private void editQuestion(int question) {
        if(!canNavigate()) return;
        confirm("从这里重新提问？","在新对话中保留之前的上下文，原对话和草稿不变。编辑后点发送才会请求模型。",()->{
            int index=book.branch(position,question);
            if(index<0) { toast("对话已满，请先清理回收站。"); return; }
            openChat(index);
            composer.setSelection(composer.length());
            focusInput(composer);
        });
    }
    private void quoteReply(String value) {
        if(!canNavigate()) return;
        String quote="> "+value.replace("\n","\n> ")+"\n\n";
        if(quote.length()+composer.length()>8000) {
            toast("引用太长。可以长按选择部分文字后复制。"); return;
        }
        composer.getText().insert(0,quote);
        composer.setSelection(composer.length());
        focusInput(composer);
    }
    private void closeDrawer() {
        hideKeys();
        root.removeView(drawer);
        drawer = null;
        screen.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    private void confirm(String title,String detail,Runnable yes) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(detail)
                .setNegativeButton("取消",null).setPositiveButton("确认",(d,w) -> yes.run()).show();
    }
    private void render() {
        composer = null;
        drawer = null;
        root = tab==HOME ? new SwipeRoot(this,()->{
            if(request!=null) return null;
            showDrawer();
            return drawer;
        }) : new FrameLayout(this);
        screen = stack(false);
        screen.setFocusableInTouchMode(true);
        root.addView(screen);
        opening = tab == HOME && entrance ? new Opening(this) : null;
        chat = tab == HOME ? new ChatPage(this,opening,files) : null;
        if (chat != null) {
            screen.addView(chat.bar(get("model"),this::showDrawer,this::pickModel,this::newChat));
        } else {
            LinearLayout bar = stack(true);
            pad(bar,6,4);
            place(bar,action("back","返回",this::onBackPressed),48,48,0);
            String title = tab == PERSONAL ? "个人记录" : tab == SETTINGS ? "设置" : tab == MODELS ? "模型服务" : "连接电脑";
            place(bar,single(title,19,INK),0,-2,1);
            screen.addView(bar);
        }
        if (chat != null) {
            boolean waiting=request!=null;
            transcript=new Transcript(this,new Transcript.Actions(){
                public void edit(int q) { editQuestion(q); }
                public void quote(String text) { quoteReply(text); }
            });
            place(screen,transcript,-1,0,1);
            if(history().length()==0 && !waiting) chat.welcome(transcript.page());
            else transcript.build(history(),waiting?draft:null,match);
            match=-1;
            if (!notice.isEmpty()) {
                TextView t=label(notice,14,RED,false);
                t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
                pad(t,16,5); screen.addView(t);
            }
            composer=chat.composer(screen,draft,waiting,waiting?this::cancel:this::send);
            trackComposer();
        } else {
            transcript=null;
            ScrollView scroll=new ScrollView(this);
            scroll.setFillViewport(true);
            LinearLayout page=stack(false);
            pad(page,tab==SETTINGS?12:20,16);
            scroll.addView(page); place(screen,scroll,-1,0,1);
            if(tab==MODELS) settings(page);
            else if(tab==COMPUTER) Companion.show(this,page,get("bot"),bot->{set("bot",bot);persist();});
            else if(tab==PERSONAL) personal(page);
            else preferences(page);
            Motion.appear(page,0,dp(6),190);
        }
        if (opening != null) opening.attach(root,screen);
        Keyboard.attach(root);
        setContentView(root);
        entrance = false;
    }
    private int mode() {
        int selected = state.optInt("theme",0);
        return selected >= 0 && selected < MODES.length ? selected : 0;
    }
    private void switchSpace(int next) {
        hideKeys(); handler.removeCallbacks(saveDraft);
        dirty=false; state=spaces.active;
        files=new ChatFiles(this,worker,this::toast);
        book=new ChatBook(state); position=book.active(); draft=book.draft(position);
        usage=notice=""; match=-1; parent=SETTINGS; tab=next;
        appearance(mode()); persist(); render();
    }
    private void logout() {
        if(request!=null) cancel();
        spaces.leave(); switchSpace(HOME);
    }
    private void personal(LinearLayout page) {
        PersonalPage view=new PersonalPage(this,page,spaces,new PersonalPage.Actions(){
            public void authorize(EditText field,TextView status) {
                String key=field.getText().toString().trim();
                try { Relay.checkKey(key); }
                catch(Relay.Problem e) { status.setText(e.getMessage()); return; }
                hideKeys(); field.setText("");
                catalog(key,status);
            }
            public void refresh(TextView status) { catalog(spaces.key(),status); }
            public void logout() { MainActivity.this.logout(); }
            public void pick() { pickModel(); }
        });
        TextView status=view.show();
        if(spaces.linked() && spaces.end==null) catalog(spaces.key(),status);
    }
    private void catalog(String key,TextView status) {
        if(request!=null) return;
        fetch("models",Spaces.BASE,key,null,status,models->{
            String[] ids=Relay.models(models);
            java.time.LocalDate end=Spaces.today();
            fetch(Spaces.route(end),Spaces.BASE,key,null,status,data->{
                if(Spaces.denied(data)) throw new Relay.Denied();
                spaces.connect(key,ids);
                spaces.report=data; spaces.end=end;
                switchSpace(PERSONAL);
            }, ()->{
                try {
                    spaces.connect(key,ids);
                    spaces.end=end;
                    switchSpace(PERSONAL);
                    toast("模型已连接，用量暂不可用。");
                }
                catch(Exception e) { status.setText("连接失败，请重试。"); }
            });
        });
    }
    private void preferences(LinearLayout page) {
        LinearLayout account=option("chat","个人记录",INK,()->change(PERSONAL));
        place(account,single(spaces.linked()?"hlhaya":"本机",14,ACCENT),-2,-2,0);
        place(account,symbol("next",MUTE),18,18,0);
        page.addView(account);
        if(spaces.linked()) page.addView(option("back","退出授权",RED,this::logout));
        heading(page,"外观");
        modePicker(page,mode(),index->{
            set("theme",index); persist(); appearance(index); render();
        });
        gap(page,6);
        Switch intro = new Switch(this);
        intro.setText("开场动画");
        intro.setTextColor(INK);
        intro.setTextSize(16);
        intro.setChecked(state.optBoolean("intro",true));
        intro.setOnCheckedChangeListener((v,on) -> { set("intro",on); persist(); });
        pad(intro,12,12);
        place(page,intro,-1,-2,0);
        TextView replay = button("重播开场",false,() -> {
            if (!Motion.enabled()) { toast("系统已关闭动画。"); return; }
            entrance = true;
            change(HOME);
        });
        replay.setTextColor(ACCENT);
        page.addView(replay);
        gap(page,10); line(page); gap(page,10);
        heading(page,"对话");
        Switch stream=new Switch(this);
        stream.setText("流式回复"); stream.setTextColor(INK); stream.setTextSize(16);
        stream.setChecked(state.optBoolean("stream",true));
        stream.setOnCheckedChangeListener((v,on)->{set("stream",on);persist();});
        pad(stream,12,10); page.addView(stream);
        TextView hint=label("边生成边显示。服务不支持时可关闭。",13,MUTE,false);
        pad(hint,12,3); page.addView(hint);
        LinearLayout models = option("sliders","模型服务",INK,() -> change(MODELS));
        TextView model = single(get("model").isEmpty() ? "未设置" : get("model"),14,MUTE);
        model.setMaxWidth(dp(125));
        place(models,model,-2,-2,0);
        place(models,symbol("next",MUTE),18,18,0);
        page.addView(models);
        if(!spaces.linked()) {
        LinearLayout computer = option("computer","连接电脑",INK,() -> change(COMPUTER));
        place(computer,symbol("next",MUTE),18,18,0);
        page.addView(computer);
        }
        gap(page,14); line(page); gap(page,12);
        heading(page,spaces.linked()?"当前空间":"本机数据");
        page.addView(option("chat","清空历史对话",INK,() ->
                confirm("清空本机对话和草稿？","包括回收站中的对话，删除后无法恢复。模型设置和密钥会保留。",this::forgetChats)));
        if(!spaces.linked()) page.addView(option("bin","清除本机数据",RED,() ->
                confirm("清除本机数据？","将删除本机及所有官方空间的对话、密钥和电脑连接设置，无法恢复。",this::reset)));
    }
    private void pickModel() {
        if (!canNavigate()) return;
        JSONArray ids = state.optJSONArray("models");
        if (get("model").isEmpty()) { change(MODELS); return; }
        if (ids == null || ids.length() == 0) ids = new JSONArray().put(get("model"));
        String[] list = new String[ids.length()];
        int selected = -1;
        for(int i=0;i<list.length;i++) {
            list[i] = ids.optString(i);
            if (get("model").equals(list[i])) selected = i;
        }
        new AlertDialog.Builder(this).setTitle("选择模型").setSingleChoiceItems(list,selected,(d,i) -> {
            d.dismiss();
            set("model",list[i]); persist(); change(HOME);
        }).setNeutralButton("模型设置",(d,w) -> change(MODELS)).show();
    }
    private void settings(LinearLayout page) {
        page.addView(label(get("key").isEmpty() ? "选择一个模型后，就可以开始对话。你的草稿会保留。" :
                "切换模型会保留当前对话。密钥加密保存在这台手机上。",15,MUTE,false));
        EditText url = field(page,"服务地址","https://example.com/v1",get("base"),false);
        EditText key = field(page,"API Key",get("key").isEmpty() ? "输入密钥" : "已保存，留空保留原密钥","",true);
        EditText model = field(page,"模型 ID","可手动填写，或从列表选择",get("model"),false);
        gap(page,8);
        page.addView(label("支持兼容 OpenAI Chat Completions 的服务。发送时，问题和最近的对话会交给你选择的服务处理。",13,MUTE,false));
        gap(page,12);
        TextView status = label("",14,RED,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(status);
        page.addView(button("获取模型并选择",true,() -> configure(url,key,model,true,status)));
        gap(page,10);
        page.addView(button("保存并返回对话",false,() -> configure(url,key,model,false,status)));
        gap(page,20); line(page); gap(page,18);
        TextView balance = label(usage.isEmpty() ? "部分服务支持查看账户余额和用量。" : usage,14,MUTE,false);
        page.addView(balance); gap(page,10);
        page.addView(button("查询余额和用量",false,() -> {
            if (get("key").isEmpty()) { toast("请先保存模型设置。"); return; }
            if (!url.getText().toString().equals(get("base")) || key.length() != 0) {
                toast("地址或密钥有改动，请先保存。"); return;
            }
            fetch("usage",get("base"),get("key"),null,status,data -> {
                usage = Relay.usage(data); balance.setText(usage);
            });
        }));
    }
    private void configure(EditText url, EditText input, EditText model, boolean discover, TextView status) {
        if (request != null) return;
        try {
            String base = Relay.base(url.getText().toString());
            String supplied = input.getText().toString().trim();
            if (!base.equals(get("base")) && supplied.isEmpty() && !get("key").isEmpty())
                throw new Relay.Problem("更换地址必须重新填写密钥。");
            String key = supplied.isEmpty() ? get("key") : supplied;
            Relay.checkKey(key);
            String id = model.getText().toString().trim();
            if (!discover && !Relay.validModel(id)) throw new Relay.Problem("请填写模型 ID 或先获取模型。");
            boolean changed = !base.equals(get("base")) || !key.equals(get("key"));
            Runnable next = () -> {
                hideKeys();
                if (discover) {
                    fetch("models",base,key,null,status,data -> {
                        String[] list = Relay.models(data);
                        new AlertDialog.Builder(this).setTitle("选择并保存对话模型")
                            .setItems(list,(d,i) -> save(base,key,list[i],new JSONArray(java.util.Arrays.asList(list)),changed))
                            .setNegativeButton("取消",null).show();
                    });
                } else save(base,key,id,changed ? new JSONArray() : state.optJSONArray("models"),changed);
            };
            if (changed && !get("key").isEmpty())
                confirm("切换服务或账号？","成功保存新配置后，将清空本机旧会话和草稿，避免发给新账号。",next);
            else next.run();
        } catch (Relay.Problem e) { status.setText(e.getMessage()); }
    }

    private void save(String base,String key,String id,JSONArray list,boolean changed) {
        if (changed) {
            if (!get("key").isEmpty()) draft = "";
            set("ledger",null); set("compose",null);
            position=0; usage=""; set("chats",new JSONArray()); set("details",new JSONArray());
            book=new ChatBook(state); book.draft(0,draft);
        }
        set("base",base); set("key",key); set("model",id); set("models",list);
        persist(); change(HOME);
    }
    private void send() {
        if (request != null) return;
        draft = composer.getText().toString().trim();
        if (draft.isEmpty()) { toast("请先输入消息。"); return; }
        if (spaces.key().isEmpty() || get("model").isEmpty()) { change(MODELS); return; }
        if (position >= book.size() && book.size() >= ChatBook.LIMIT) {
            toast("本机已有 100 个会话，含回收站。请先彻底删除不需要的对话。"); return;
        }
        if (history().length() >= 80) { toast("该会话已完成 40 轮，请新建会话。"); return; }
        final String text = draft;
        try {
            JSONObject payload = Relay.payload(get("model"),history(),text,state.optBoolean("stream",true));
            book.draft(position,text); persist();
            boolean append=history().length()>0 && !transcript.hasNewer() && notice.isEmpty();
            hideKeys(); notice = "";
            fetch("chat/completions",spaces.base(),spaces.key(),payload,null,data -> {
                String reply = Relay.answer(data);
                Thought thought=Thought.read(Relay.responseMessage(data));
                book.complete(position,text,reply,thought);
                spaces.record(data);
                draft=""; persist();
                transcript.finish(reply,thought);
                replaceComposer(false);
            });
            if(append) { transcript.begin(history(),text); replaceComposer(true); }
            else render();
        } catch (Exception e) { toast("消息生成失败，请缩短内容。"); }
    }
    private void replaceComposer(boolean busy) {
        chat.detach(screen);
        chat=new ChatPage(this,null,files);
        composer=chat.composer(screen,draft,busy,busy?this::cancel:this::send);
        trackComposer();
    }
    private void interrupted() {
        if(!transcript.interrupted()) { render(); return; }
        TextView t=label(notice,14,RED,false);
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        pad(t,16,5); screen.addView(t);
        replaceComposer(false);
    }
    private boolean current(Relay active) {
        return request==active && !isDestroyed() && !isFinishing() && transcript!=null;
    }
    interface Completion { void accept(JSONObject data) throws Exception; }
    private void fetch(String route,String base,String key,JSONObject body,TextView status,Completion done) {
        fetch(route,base,key,body,status,done,null);
    }
    private void fetch(String route,String base,String key,JSONObject body,TextView status,Completion done,Runnable unavailable) {
        if (request != null) { toast("请求进行中。"); return; }
        Relay active = new Relay(); request = active; busyStatus = status;
        if (status != null) { status.setTextColor(INK); status.setText("正在连接…"); }
        worker.execute(() -> {
            try {
                JSONObject data = active.call(base,key,route,body,
                    Transcript.coalesced(handler,s->{ if(current(active)) transcript.update(s); }),
                    Transcript.coalesced(handler,t->{ if(current(active)) transcript.thinking(t); }));
                runOnUiThread(() -> {
                    if (request != active || isDestroyed() || isFinishing()) return;
                    request = null; busyStatus = null;
                    if (status != null) { status.setText(""); status.setTextColor(RED); }
                    try { done.accept(data); } catch (Exception e) { fail(status,e); }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (request != active || isDestroyed() || isFinishing()) return;
                    request = null; busyStatus = null;
                    if(unavailable!=null && !(e instanceof Relay.Denied)) unavailable.run();
                    else fail(status,e);
                });
            }
        });
    }
    private void fail(TextView status, Exception e) {
        String msg = e instanceof Relay.Problem ? e.getMessage() :
                e instanceof JSONException ? "响应格式不兼容，请检查模型服务和设置。" :
                "无法完成请求，请检查网络、证书和地址。";
        if(spaces.linked() && tab==PERSONAL && status!=null && !(e instanceof Relay.Denied)) {
            spaces.report=null; spaces.end=Spaces.today(); render(); toast(msg); return;
        }
        if(e instanceof Relay.Denied && spaces.linked()) { logout(); toast(msg); return; }
        if (status == null) {
            notice = msg + " 草稿已保留，请先核对用量。"; interrupted();
        } else { status.setTextColor(RED); status.setText(msg); }
    }
    private void cancel() {
        Relay old = request; request = null;
        if (old != null) new Thread(old::stop).start();
        if (busyStatus != null) {
            busyStatus.setText("查询已停止。");
            busyStatus.setTextColor(MUTE);
            busyStatus = null;
            return;
        }
        notice = "已停止等待，服务端可能仍会计费。";
        interrupted();
    }
    @Override protected void onActivityResult(int code,int status,android.content.Intent data) {
        super.onActivityResult(code,status,data);
        files.result(code,status,data);
    }
    @Override protected void onPause() {
        if (opening != null && opening.isAttachedToWindow()) opening.finish();
        refresh.clear();
        if(dirty) persist();
        super.onPause();
    }
    @Override protected void onDestroy() {
        if (request != null) { Relay old = request; request = null; busyStatus = null; new Thread(old::stop).start(); }
        handler.removeCallbacks(saveDraft);
        worker.shutdownNow(); super.onDestroy();
    }
}
