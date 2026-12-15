package com.hlhaya.porta;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Ui {
    private Vault vault;
    JSONObject state;
    Spaces spaces;
    int position;
    private int tab, lastTab, match=-1, parent=MainActivity.HOME;
    private LinearLayout screen;
    private EditText composer;
    private String draft = "", notice = "", usage = "";
    private Relay request;
    private TextView busyStatus;
    ChatBook book, normal;
    private BackupFiles backups;
    private Transcript transcript;
    private ChatPage chat;
    ChatFiles files;
    private boolean dirty;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable saveDraft=this::persist;
    private Opening opening;
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AnswerActions.Queue answers=new AnswerActions.Queue(worker,this::runOnUiThread);
    final OfficialAccess official=new OfficialAccess(this,worker,()->spaces,
            ()->spaces!=null && request==null && normal==null && !answers.busy() && !isDestroyed() && !isFinishing(),
            ()->{ persist(); },()->switchSpace(HOME),this::logout);
    void chooseDocument(DraftInputs.Listener listener) { files.inputs.document(composer,listener); }
    void dictate(DraftInputs.Listener listener) { files.inputs.dictate(composer,listener); }
    MobileLibrary library() {
        return new MobileLibrary(book,position,(b,i)->b==book && i==position && normal==null && request==null && !answers.busy()
                && !files.loading && files.photo==null && !isFinishing() && !isDestroyed(),this::persist,this::openChat,spaces);
    }
    JSONArray requestDays() { return normal==null?RequestLog.days(state):new JSONArray(); }
    void backupAllVersions() { if(tab==SETTINGS && normal==null && backups!=null) backups.start(true,spaces,book,true); }
    ChatContext.Control contextControl() {
        EditText field=composer;
        return new ChatContext.Control(book,position,()->field!=null && field==composer && request==null &&
                !answers.busy() && !isFinishing() && !isDestroyed(),this::persist);
    }
    AnswerActions answerAt(int line) throws AnswerVersions.Rejected {
        EditText field=composer;
        if(field==null || request!=null || files.loading || files.photo!=null)
            throw new AnswerVersions.Rejected(AnswerVersions.Issue.BUSY);
        return new AnswerActions(answers,book,position,line,normal!=null,spaces,
                ()->field==composer && request==null && files.photo==null && !files.loading && !isFinishing() && !isDestroyed(),
                index->openChat(index,line),this::logout,this::persist);
    }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        appearance(1);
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
            fullEntrance=entrance && !state.optBoolean("introSeen",false);
            book=new ChatBook(state);
            position=book.active(); draft=book.draft(position);
            render();
        }));
    }
    private void locked() {
        PortaDialog.confirm(this,"本机数据无法解密",
                "可以退出后重试。重置会删除这台手机保存的密钥和会话。",
                "确认重置","退出",true,false,this::reset,this::finish);
    }
    private void reset() {
        try {
            handler.removeCallbacks(saveDraft); dirty=false;
            official.cancel(); files.clearPhoto(); vault.clear(); spaces=new Spaces(new JSONObject()); state=spaces.active; book=new ChatBook(state); usage = ""; position = 0;
            draft = ""; notice = ""; tab = HOME; appearance(1); render();
        } catch (Exception e) { toast("清除失败，请检查系统存储后重试。"); }
    }
    private void set(String key,Object value) { ChatBook.put(state,key,value); }
    private void persist() {
        handler.removeCallbacks(saveDraft);
        dirty=false;
        if(normal!=null) return;
        set("active",position);
        vault.enqueue(spaces.local,()->runOnUiThread(()->{
            if(!isDestroyed()) toast("本机加密保存失败。更改可能无法保留，请检查设备存储。");
        }));
    }
    private String get(String key) { return state.optString(key, ""); }
    private JSONArray history() { return book.messages(position); }
    private void hideKeys() { hideSoftKeys(null); }
    private static final int HOME = 0, MODELS = 1, COMPUTER = 2, SETTINGS = 3, PERSONAL = 4;
    private FrameLayout root;
    private HistoryDrawer drawer;
    private boolean canNavigate() {
        if (request == null && !answers.busy()) return true;
        toast("请先等待回复或停止当前请求。");
        return false;
    }
    private void change(int target) {
        if (!canNavigate()) return;
        if (composer != null) draft = composer.getText().toString();
        if (target==MODELS && spaces.linked()) target=PERSONAL;
        if (target == MODELS || target == COMPUTER || target==PERSONAL) parent = tab==PERSONAL?SETTINGS:tab;
        hideKeys(); lastTab = tab; tab = target; notice = ""; render();
    }
    @Override public void onBackPressed() {
        if (opening != null && opening.isAttachedToWindow()) { opening.finish(); return; }
        if (drawer != null) { if(!drawer.back()) closeDrawer(); return; }
        if(answers.busy()) { answers.cancel(); return; }
        if (request != null) { cancel(); return; }
        if(normal!=null) { temporary(); return; }
        if (tab == HOME) super.onBackPressed();
        else change(tab == SETTINGS ? HOME : parent);
    }
    private void temporary() {
        if(!canNavigate()) return;
        if(normal!=null) {
            confirm("结束临时对话？","此处的对话和草稿将消失。服务方仍可能留存及计费。",()->{
                handler.removeCallbacks(saveDraft); dirty=false;
                files.clearPhoto(); book=normal; normal=null;
                position=book.active(); draft=book.draft(position); notice=""; render();
            });
            return;
        }
        if(get("model").isEmpty() || spaces.key().isEmpty()) { change(MODELS); return; }
        persist(); normal=book; book=new ChatBook(new JSONObject());
        ChatBook.put(book.state,"profiles",state.optJSONObject("profiles"));
        position=0; draft=""; notice=""; files.clearPhoto(); render();
    }
    private void newChat() {
        if(normal!=null) { temporary(); return; }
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
    void openChat(int index,int line) {
        if(!canNavigate()) return;
        hideKeys();
        files.clearPhoto(); position=index;
        draft=book.draft(index);
        notice=""; lastTab=tab; tab=HOME; match=line;
        persist(); render();
    }
    private void forgetChats() {
        files.clearPhoto(); book.clearHistory(false);
        book=new ChatBook(state);
        position=0; draft="";
        persist(); change(HOME);
    }
    private void drop(int i,boolean permanent) {
        files.clearPhoto();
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
        if(normal!=null) { temporary(); return; }
        if (!canNavigate() || drawer != null) return;
        hideKeys();
        drawer = new HistoryDrawer(this,book,position,spaces.linked(),this::closeDrawer,this::newChat,
                ()->{ closeDrawer(); WorkspaceSheets.open(this); },
                ()->change(PERSONAL),()->change(SETTINGS),new HistoryDrawer.Actions(){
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
        if(normal!=null) { toast("临时对话不创建历史分支。"); return; }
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
        boolean danger=title.contains("删除") || title.contains("清空") || title.contains("清除");
        PortaDialog.confirm(this,title,detail,danger,yes);
    }
    private void render() {
        backups=null;
        composer = null;
        drawer = null;
        root = tab==HOME ? new SwipeRoot(this,()->{
            if(request!=null || answers.busy() || normal!=null) return null;
            showDrawer();
            return drawer;
        }) : new FrameLayout(this);
        screen = stack(false);
        screen.setFocusableInTouchMode(true);
        root.addView(screen);
        opening = tab == HOME && entrance ? new Opening(this,fullEntrance,
                fullEntrance ? ()->{ set("introSeen",true); persist(); } : null) : null;
        chat = tab == HOME ? new ChatPage(this,opening,files) : null;
        if (chat != null) {
            ChatSheets.wire(this,chat,normal==null,position<book.size(),this::temporary,()->draft);
            screen.addView(normal==null
                    ? chat.bar(get("model"),spaces.linked(),this::showDrawer,this::pickModel,this::newChat)
                    : chat.tempBar(get("model"),this::temporary));
        } else {
            LinearLayout bar = stack(true);
            bar.setPadding(dp(8),dp(6),dp(14),dp(6));
            place(bar,action("back","返回",this::onBackPressed),48,48,0);
            String title = tab == PERSONAL ? "个人记录" : tab == SETTINGS ? "设置" : tab == MODELS ? "模型服务" : "连接电脑";
            TextView tv = single(title,18.5f,INK);
            tv.setPadding(dp(6),0,0,0);
            place(bar,tv,0,-2,1);
            screen.addView(bar);
            line(screen);
        }
        if (chat != null) {
            boolean waiting=request!=null;
            transcript=new Transcript(this,new Transcript.Actions(){
                public void edit(int q) { editQuestion(q); }
                public void quote(String text) { quoteReply(text); }
                public void versions(int line) { ChatSheets.openVersions(MainActivity.this,line); }
            });
            place(screen,transcript,-1,0,1);
            if(history().length()==0 && !waiting) chat.welcome(transcript.page());
            else transcript.build(history(),waiting?(files.photo==null?draft:"[图片] "+draft):null,match);
            match=-1;
            if (!notice.isEmpty()) screen.addView(chat.noticeCard(notice,()->notice=""));
            composer=chat.composer(screen,draft,waiting,waiting?this::cancel:this::send);
            trackComposer();
        } else {
            transcript=null;
            ScrollView scroll=new ScrollView(this);
            scroll.setFillViewport(true);
            scroll.setVerticalScrollBarEnabled(false);
            LinearLayout page=stack(false);
            pad(page,16,12);
            scroll.addView(page); place(screen,scroll,-1,0,1);
            if(tab==MODELS) showModels(page);
            else if(tab==COMPUTER) Companion.show(this,page,get("bot"),bot->{set("bot",bot);persist();});
            else if(tab==PERSONAL) personal(page);
            else showPreferences(page);
            int dir = lastTab == tab ? 0 : (lastTab == HOME || lastTab == SETTINGS ? 1 : -1);
            if(dir == 0) Motion.appear(page,0,dp(6),180);
            else Motion.slideX(page,dp(dir * 18),195);
        }
        if (opening != null) opening.attach(root,screen);
        Keyboard.attach(root);
        setContentView(root);
        entrance = false; fullEntrance = false;
    }
    private int mode() {
        int selected = state.optInt("theme",1);
        return selected >= 0 && selected < MODES.length ? selected : 1;
    }
    private void switchSpace(int next) {
        hideKeys(); handler.removeCallbacks(saveDraft);
        normal=null; dirty=false; state=spaces.active;
        files=new ChatFiles(this,worker,this::toast);
        book=new ChatBook(state); position=book.active(); draft=book.draft(position);
        usage=notice=""; match=-1; parent=SETTINGS; lastTab=tab; tab=next;
        appearance(mode()); persist(); render();
    }
    private void logout() {
        if(request!=null) cancel();
        answers.cancel(); official.cancel();
        spaces.leave(); switchSpace(HOME);
    }
    private void personal(LinearLayout page) {
        PersonalPage view=new PersonalPage(this,page,spaces,new PersonalPage.Actions(){
            public void authorize(EditText field,TextView status) {
                String key=field.getText().toString().trim();
                try { Relay.checkKey(key); } catch(Relay.Problem e) { status.setText(e.getMessage()); return; }
                hideKeys(); field.setText(""); if(!state.has("theme")) set("theme",1); catalog(key,status);
            }
            public void refresh(TextView status) { catalog(spaces.key(),status); }
            public void logout() { MainActivity.this.logout(); }
            public void pick() { pickModel(); }
            public void openActivity() { StatsSheets.openActivity(MainActivity.this); }
            public void openBudgets() { StatsSheets.openBudgets(MainActivity.this,()->{ if(tab==PERSONAL) render(); }); }
            public void openPlaza() {
                if(spaces.plaza!=null) official.refresh();
                else if(PlazaSheet.LOGIN_ENABLED) official.login(g->{ if(tab==PERSONAL) render(); PlazaSheet.show(MainActivity.this,g); });
            }
        });
        TextView status=view.show();
        if(spaces.linked() && spaces.end==null) catalog(spaces.key(),status);
    }
    private void catalog(String key,TextView status) {
        if(request!=null) return;
        if(spaces.plaza!=null) { official.refresh(); return; }
        official.cancel();
        OfficialAccess.legacy(key,status,spaces,this::fetch,()->switchSpace(PERSONAL),this::toast);
    }
    @Override protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        if(android.content.Intent.ACTION_VIEW.equals(intent.getAction())) official.callback(intent.getDataString());
    }
    private void showPreferences(LinearLayout page) {
        backups=new BackupFiles(this,worker,()->tab==SETTINGS && page.isAttachedToWindow() && request==null,
                additions->{
                    position=ChatArchive.append(book,additions,position);
                    persist(); change(HOME); showDrawer();
                });
        SettingsPage.preferences(this,page,spaces.linked(),mode(),"开场动画",state.optBoolean("intro",true),
                "流式回复",state.optBoolean("stream",true),get("model"),new SettingsPage.PrefActions(){
            public void openPersonal() { change(PERSONAL); }
            public void logout() { MainActivity.this.logout(); }
            public void theme(int index) { set("theme",index); persist(); appearance(index); lastTab=tab; render(); }
            public void intro(boolean on) { set("intro",on); persist(); }
            public void replay() {
                if (!Motion.enabled()) { toast("系统已关闭动画。"); return; }
                entrance = true; fullEntrance = true; change(HOME);
            }
            public void stream(boolean on) { set("stream",on); persist(); }
            public void openModels() { change(MODELS); }
            public void openComputer() { change(COMPUTER); }
            public void backup(boolean save) { if(save) ChatSheets.backupMode(MainActivity.this,()->backups.start(true,spaces,book),MainActivity.this::backupAllVersions); else backups.start(false,spaces,book); }
            public void clearChats() {
                confirm("清空本机对话和草稿？","包括回收站中的对话，删除后无法恢复。模型设置和密钥会保留。",MainActivity.this::forgetChats);
            }
            public void resetAll() {
                confirm("清除本机数据？","将删除本机及所有官方空间的对话、密钥和电脑连接设置，无法恢复。",MainActivity.this::reset);
            }
        });
    }
    private void showModels(LinearLayout page) {
        SettingsPage.models(this,page,get("base"),!get("key").isEmpty(),get("model"),usage,new SettingsPage.ModelActions(){
            public void configure(EditText url,EditText key,EditText model,boolean discover,TextView status) { MainActivity.this.configure(url,key,model,discover,status); }
            public void checkUsage(EditText url,EditText key,TextView status,TextView balance) {
                if (get("key").isEmpty()) { toast("请先保存模型设置。"); return; }
                if (!url.getText().toString().equals(get("base")) || key.length() != 0) { toast("地址或密钥有改动，请先保存。"); return; }
                fetch("usage",get("base"),get("key"),null,status,data -> { usage = Relay.usage(data); balance.setText(usage); balance.setTextColor(INK); });
            }
            public void configureProtocol(String model,Runnable onSaved) { ModelSheets.open(MainActivity.this,model,onSaved); }
        });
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
        PortaDialog.models(this,"选择模型",spaces.linked()?"hlhaya 官方空间":"本机自定义服务",
                list,selected,"模型设置",() -> change(MODELS),i -> {
                    set("model",list[i]); persist(); change(HOME);
                });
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
                        PortaDialog.models(this,"选择并保存对话模型",base,list,-1,null,null,
                            i -> save(base,key,list[i],new JSONArray(java.util.Arrays.asList(list)),changed));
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
            if (!get("key").isEmpty()) { files.clearPhoto(); draft = ""; }
            book.clearHistory(true);
            position=0; usage=""; book=new ChatBook(state); book.draft(0,draft);
        }
        set("base",base); set("key",key); set("model",id); set("models",list);
        persist(); change(HOME);
    }
    private void send() {
        if (request != null || answers.busy()) return;
        draft = composer.getText().toString().trim();
        if (draft.isEmpty()) { toast("请先输入消息。"); return; }
        if (spaces.key().isEmpty() || get("model").isEmpty()) { change(MODELS); return; }
        if (position >= book.size() && book.size() >= ChatBook.LIMIT) {
            toast("本机已有 100 个会话，含回收站。请先彻底删除不需要的对话。"); return;
        }
        if (!ChatBook.canContinue(history())) { toast("本机单条对话已满，草稿已保留。请新建对话。"); return; }
        if(files.loading) { toast("请等待图片处理完成。"); return; }
        final String text = draft;
        final String photo=files.photo==null?null:files.photo.url;
        if(photo!=null && spaces.plaza!=null) { toast("当前官方分组仅支持文字，请移除图片后再发送。"); return; }
        final String shown=photo==null?text:"[图片] "+text;
        try {
            ChatPlan plan=ChatPlan.forChat(book,position,history().length(),text,get("model"));
            ActivityStats.guard(state,plan.model,normal!=null);
            JSONObject payload=plan.payload(state.optBoolean("stream",true),photo);
            book.draft(position,text); persist();
            boolean append=history().length()>0 && transcript.canAppend() && notice.isEmpty();
            hideKeys(); notice = "";
            fetch("chat/completions",spaces.base(),spaces.key(),payload,null,data -> {
                String reply = Relay.answer(data);
                Thought thought=Thought.read(Relay.responseMessage(data));
                book.complete(position,shown,reply,thought);
                files.clearPhoto();
                if(normal==null) spaces.record(data);
                draft=""; persist();
                transcript.finish(reply,thought);
                replaceComposer(false);
            });
            if(append) { transcript.begin(history(),shown); replaceComposer(true); }
            else render();
        } catch (Exception e) { toast(e instanceof Relay.Problem?e.getMessage():"消息生成失败，请检查项目状态和内容。"); }
    }
    private void replaceComposer(boolean busy) {
        chat.detach(screen);
        chat=new ChatPage(this,null,files);
        ChatSheets.wire(this,chat,normal==null,position<book.size(),this::temporary,()->draft);
        composer=chat.composer(screen,draft,busy,busy?this::cancel:this::send);
        trackComposer();
    }
    private void interrupted() {
        if(!transcript.interrupted()) { render(); return; }
        screen.addView(chat.noticeCard(notice,()->notice=""));
        replaceComposer(false);
    }
    private boolean current(Relay active) { return request==active && !isDestroyed() && !isFinishing() && transcript!=null; }
    interface Completion { void accept(JSONObject data) throws Exception; }
    private void fetch(String route,String base,String key,JSONObject body,TextView status,Completion done) {
        fetch(route,base,key,body,status,done,null);
    }
    private void fetch(String route,String base,String key,JSONObject body,TextView status,Completion done,Runnable unavailable) {
        if (request != null) { toast("请求进行中。"); return; }
        Relay active=new Relay(body!=null && normal==null ? spaces:null,this::persist).bind(spaces);
        request=active; busyStatus=status;
        if(status!=null) { status.setTextColor(INK); status.setText("正在连接…"); }
        active.dispatch(worker,this::runOnUiThread,base,key,route,body,
                Transcript.coalesced(handler,s->{ if(current(active)) transcript.update(s); }),
                Transcript.coalesced(handler,t->{ if(current(active)) transcript.thinking(t); }),(data,error)->{
            if(request != active || isDestroyed() || isFinishing()) return;
            request=null; busyStatus=null;
            if(error!=null) {
                active.reject(error);
                if(unavailable!=null && !(error instanceof Relay.Denied)) unavailable.run();
                else fail(status,error);
                return;
            }
            if(status!=null) { status.setText(""); status.setTextColor(RED); }
            active.log.finish(RequestLog.Outcome.COMPLETED);
            try { done.accept(data); } catch(Exception e) { fail(status,e); }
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
            notice = msg + (files.photo==null?" 草稿已保留，请先核对用量。":" 图片仍在，请确认模型支持图片，或移除后再试。");
            interrupted();
        } else { status.setTextColor(RED); status.setText(msg); }
    }
    private void cancel() {
        if(request!=null) request.cancelAsync();
        request=null;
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
        if(backups!=null) backups.result(code,status,data);
        files.result(code,status,data);
    }
    @Override protected void onPause() {
        if (opening != null && opening.isAttachedToWindow()) opening.finish();
        refresh.clear();
        if(dirty) persist();
        super.onPause();
    }
    @Override protected void onDestroy() {
        answers.cancel();
        if (request != null) { Relay old = request; request = null; busyStatus = null; old.cancelAsync(); }
        handler.removeCallbacks(saveDraft);
        official.cancel(); worker.shutdownNow(); super.onDestroy();
    }
}
