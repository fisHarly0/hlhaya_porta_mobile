package com.hlhaya.porta;

import android.content.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.regex.Pattern;
import org.json.*;

/** Main-thread owner. No page references. All activity results belong to one book and position. */
public final class PortaController implements OfficialAccess.Host,DraftInputs.Host,AutoCloseable {
    public interface Launch { void start(Intent intent,int code); }
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final AnswerActions.Queue answers=new AnswerActions.Queue(io,main::post);
    private final Context context;
    private final Launch launch;
    private final Vault vault;
    private final OfficialAccess official;
    private final DraftInputs inputs=new DraftInputs(this,io);
    private Spaces spaces;
    private ChatBook book,normal;
    private int index,epoch;
    private boolean closed;
    private Relay request;
    private String event="",stream="",thought="",groups="[]",photo;
    private DraftInputs.Preview preview;
    private Consumer<PortaUiState> observer;
    private PortaUiState snapshot=new PortaUiState(false,false,"LOCAL","{}","");
    private String pendingUri;
    private JSONObject activity;
    private JSONObject activityOwner;
    private JSONObject activitySnapshot(JSONObject owner) throws JSONException {
        if(activityOwner!=owner || activity==null){
            activity=ActivityStats.export(owner,365,Spaces.today());activityOwner=owner;
        }
        return activity;
    }
    public PortaController(Context context,Launch launch) {
        this.context=context.getApplicationContext(); this.launch=launch;
        vault=new Vault(this.context);
        official=new OfficialAccess(this,io,()->spaces,()->idle() && normal==null,this::persist,this::restore,this::logout);
        vault.open(io,data->main.post(()->{
            if(closed) return;
            if(data==null){ toast("本机数据无法解密，请退出后重试。"); return; }
            spaces=new Spaces(data); restore();
            if(pendingUri!=null) callback(pendingUri);
        }));
    }
    private boolean idle(){ return !closed && book!=null && request==null && !answers.busy(); }
    private void restore(){ normal=null; book=new ChatBook(spaces.active); move(book.active()); }
    private void move(int position){
        epoch++; index=position; preview=null; photo=null; event=stream=thought=""; publish();
    }
    public PortaUiState state(){ return snapshot; }
    public void observe(Consumer<PortaUiState> listener){ observer=listener; if(listener!=null) listener.accept(snapshot); }
    private JSONObject preferences() throws JSONException {
        JSONObject s=spaces.active;
        return new JSONObject().put("theme",s.optInt("theme",1)).put("contrast",s.optDouble("contrast",1))
            .put("speed",s.optDouble("speed",1)).put("glass",s.optBoolean("glass",true))
            .put("terminalDark",s.optBoolean("terminalDark")).put("intro",s.optBoolean("intro",true))
            .put("introSeen",s.optBoolean("introSeen")).put("stream",s.optBoolean("stream",true));
    }
    private void publish(){
        if(closed) return;
        JSONObject out=new JSONObject();
        try {
            if(book!=null){
                JSONObject s=spaces.active;
                JSONObject meta=book.details.optJSONObject(index);
                JSONArray versions=new JSONArray();
                JSONArray history=book.messages(index);
                for(int i=1;i<history.length();i+=2){
                    JSONObject row=history.getJSONObject(i);
                    JSONArray others=row.optJSONArray("otherAnswers");
                    versions.put(new JSONObject().put("line",i).put("count",1+(others==null?0:others.length())).put("selected",row.optInt("answerIndex")));
                }
                out.put("versions",versions).put("appearance",preferences()).put("index",index).put("draft",book.draft(index))
                   .put("messages",book.messages(index)).put("stream",stream).put("thought",thought)
                   .put("hasPhoto",photo!=null).put("model",s.optString("model"))
                   .put("extended",book.extended(index)).put("groups",new JSONArray(groups))
                   .put("group",spaces.group).put("balance",Spaces.balance(spaces.report));
                if(meta!=null) out.put("extract",meta.optBoolean("extract")).put("pins",meta.optJSONObject("pins")).put("project",meta.optString("project"));
                if(preview!=null) out.put("preview",new JSONArray(preview.material.pages));
                if(normal==null){
                    for(String key:new String[]{"profiles","prices","limits","models"}) out.put(key,s.opt(key));
                    out.put("activity",activitySnapshot(s));
                    MobileLibrary lib=new MobileLibrary(book,index,(b,i)->b==book && i==index,()->{},i->{},spaces);
                    out.put("projects",lib.list()).put("globalMemory",lib.global().search(""));
                    if(meta!=null){
                        out.put("sessionMemory",lib.session().search(""));
                        if(!lib.currentProject().isEmpty()) out.put("projectMemory",lib.projectMemory(lib.currentProject()).search(""));
                    }
                }
            }
        } catch(Exception invalid){ event="暂时无法读取部分资料。"; }
        snapshot=new PortaUiState(book!=null,book!=null && !idle(),normal!=null?"TEMPORARY":spaces!=null && spaces.linked()?"OFFICIAL":"LOCAL",out.toString(),event);
        if(observer!=null) observer.accept(snapshot);
    }
    public void toast(String text){event=text;publish();}
    public void clearEvent(){toast("");}
    public void pause(){ if(!closed && book!=null) persist(); }
    private void persist(){
        if(closed || book==null) return;
        activity=null;
        if(normal==null){
            ChatBook.put(spaces.active,"active",index);
            vault.enqueue(spaces.local,()->main.post(()->toast("本机加密保存失败。")));
        }
        publish();
    }
    private interface Action { void run() throws Exception; }
    private void act(Action action){
        if(!idle()) return;
        try {action.run();publish();} catch(Exception error){toast(error instanceof Relay.Problem?error.getMessage():"操作未完成，请检查输入和当前会话。");}
    }
    private void regular(){if(normal!=null) throw new IllegalStateException();}
    private MobileLibrary library(){
        regular();
        return new MobileLibrary(book,index,(b,i)->b==book && i==index && idle() && photo==null,this::persist,this::openChat,spaces);
    }
    public void appearance(int theme,double contrast,double speed,boolean glass,boolean terminalDark,boolean intro,boolean seen){act(()->{
        regular(); if(theme<0 || theme>2 || !(contrast>0 && speed>0)) throw new IllegalArgumentException();
        spaces.active.put("theme",theme).put("contrast",contrast).put("speed",speed).put("glass",glass)
            .put("terminalDark",terminalDark).put("intro",intro).put("introSeen",seen); persist();
    });}
    public void draft(String text){act(()->{if(text.length()>DraftMaterial.MAX_DRAFT) throw new IllegalArgumentException();book.draft(index,text);});}
    public void temporary(boolean enable){act(()->{
        if(enable==(normal!=null)) return;
        if(enable){persist(); normal=book; book=new ChatBook(new JSONObject()); ChatBook.put(book.state,"profiles",spaces.active.optJSONObject("profiles"));move(0);}
        else {book=normal; normal=null; move(book.active());}
    });}
    public void newChat(){if(idle()) openChat(book.size());}
    public void openChat(int i){act(()->{regular();if(i<0 || i>book.size() || (i<book.size() && book.trash(i))) return;move(i);persist();});}
    public String search(String term,boolean deleted,boolean archive) throws JSONException {
        JSONArray result=new JSONArray(); if(!idle() || normal!=null) return "[]";
        for(ChatBook.Hit h:book.list(deleted,archive,term.isEmpty()?null:Pattern.compile(Pattern.quote(term),Pattern.CASE_INSENSITIVE),500))
            result.put(new JSONObject().put("index",h.index).put("line",h.line).put("title",book.title(h.index)).put("preview",h.preview));
        return result.toString();
    }
    public void history(int i,String action,String title){act(()->{
        regular(); if(i<0 || i>=book.size()) return;
        switch(action){
            case "archive" -> book.toggleArchive(i);
            case "pin" -> book.togglePin(i);
            case "rename" -> book.rename(i,title);
            case "trash" -> { book.trash(i,true);if(i==index) move(book.size()); }
            case "restore" -> book.trash(i,false);
            case "erase" -> {if(book.trash(i)) move(book.erase(i,index));}
            default -> throw new IllegalArgumentException();
        } persist();
    });}
    public void branch(int question){act(()->{regular();int next=book.branch(index,question);if(next<0) throw new IllegalArgumentException();openChat(next);});}
    public void editQuestion(int question,String text){act(()->{regular(); if(text.length()>DraftMaterial.MAX_DRAFT) return;int next=book.branch(index,question);if(next<0) return;book.draft(next,text);openChat(next);});}
    private AnswerActions answer(int line) throws Exception {
        int ticket=epoch;
        if(photo!=null) throw new IllegalStateException();
        return new AnswerActions(answers,book,index,line,normal!=null,spaces,()->ticket==epoch && !closed && request==null,
            i->{move(i);persist();},this::logout,this::persist);
    }
    public void selectVersion(int line,int version){act(()->answer(line).select(version));}
    public void regenerate(int line){act(()->answer(line).regenerate(new AnswerActions.Listener(){
        public void progress(String value){stream=value;publish();}
        public void completed(int value){stream="";publish();}
        public void rejected(AnswerVersions.Issue issue){stream="";toast(issue.name());}
    }));}
    public String markdown(){
        if(!idle() || index>=book.size()) return "";
        return ChatTransfer.markdown(book.title(index),book.messages(index));
    }
    public void send(){act(()->{
        String text=book.draft(index).trim(); JSONObject s=spaces.active;
        if(text.isEmpty() || spaces.key().isEmpty() || s.optString("model").isEmpty()) {toast("请检查草稿和模型设置。");return;}
        if(index>=ChatBook.LIMIT || !ChatBook.canContinue(book.messages(index))) {toast("会话容量已满。");return;}
        if(photo!=null && spaces.plaza!=null) {toast("当前官方分组仅支持文字。");return;}
        ChatPlan plan=ChatPlan.forChat(book,index,book.messages(index).length(),text,s.getString("model"));
        ActivityStats.guard(s,plan.model,normal!=null);
        JSONObject body=plan.payload(s.optBoolean("stream",true),photo);
        String shown=photo==null?text:"[图片] "+text;
        Relay call=new Relay(normal==null?spaces:null,this::persist).bind(spaces);
        request=call; stream=thought=event="";persist();
        call.dispatch(io,main::post,spaces.base(),spaces.key(),"chat/completions",body,
            value->main.post(()->{if(request==call){stream=value;publish();}}),
            note->main.post(()->{if(request==call){thought=note.text;publish();}}),
            (data,error)->{
                if(closed || request!=call) return;
                request=null;
                if(error!=null){call.reject(error);if(error instanceof Relay.Denied && spaces.linked()) logout();toast("请求失败，请核对用量后再试。");return;}
                call.log.finish(RequestLog.Outcome.COMPLETED);
                try {
                    book.complete(index,shown,Relay.answer(data),Thought.read(Relay.responseMessage(data)));
                    photo=null;stream=thought="";
                    if(normal==null) spaces.record(data);
                } catch(Exception invalid){event="回复处理异常，请核对用量。";}
                persist();
            });
    });}
    public void retry(){send();}
    public void stop(){if(request!=null){request.cancelAsync();request=null;toast("已停止等待，服务端可能仍会计费。");} answers.cancel();}
    public void createProject(String name){act(()->library().create(name));}
    public void configureProject(String id,String name,String prompt,String background,String model){act(()->library().configure(id,name,prompt,background,model));}
    public void archiveProject(String id,boolean value){act(()->library().archive(id,value));}
    public void deleteProject(String id){act(()->library().remove(id));}
    public void moveProject(String id){act(()->library().move(id));}
    public void startProjectChat(String id){act(()->library().startChat(id));}
    public void mark(int turn,String mode){act(()->library().mark(turn,TurnSelection.Mode.valueOf(mode)));}
    public void extracts(boolean enabled){act(()->library().extracts(enabled));}
    public void extended(boolean enabled){act(()->{new ChatContext.Control(book,index,this::idle,this::persist).setExtended(enabled);});}
    public void price(String model,double input,double output){act(()->library().price(model,input,output));}
    public void budgets(double daily,double monthly){act(()->library().budgets(daily,monthly));}
    public void profile(String model,String protocol,int bytes,int maxOutput,String effort){act(()->library().profile(model,new ModelProfile(ModelProfile.Protocol.valueOf(protocol),bytes,maxOutput,effort)));}
    private Memories memories(String scope) throws Exception {
        return switch(scope){case "global" -> library().global(); case "session" -> library().session(); case "project" -> library().projectMemory(library().currentProject());default -> throw new IllegalArgumentException();};
    }
    public void addMemory(String scope,String category,String label,String text){act(()->memories(scope).add(Memories.Category.valueOf(category),label,text,"用户手动确认"));}
    public void reviseMemory(String scope,String id,int revision,String category,String label,String text,boolean enabled){act(()->memories(scope).revise(id,revision,Memories.Category.valueOf(category),label,text,enabled));}
    public void deleteMemory(String scope,String id,int revision){act(()->memories(scope).delete(id,revision));}
    public void configure(String url,String key,String model,boolean confirmed){act(()->{
        regular(); if(spaces.linked()) return;
        String base=Relay.base(url);Relay.checkKey(key);if(!Relay.validModel(model)) throw new IllegalArgumentException();
        JSONObject s=spaces.local;
        if(!base.equals(s.optString("base")) || !key.equals(s.optString("key"))){
            if(!confirmed && !s.optString("key").isEmpty()){toast("请确认切换账号并清除旧会话。");return;}
            String firstDraft=s.optString("key").isEmpty()?book.draft(index):"";
            book.clearHistory(true);s.remove("models");
            // clearHistory removes the JSON keys, but the old book retains both arrays.
            book=new ChatBook(s);book.draft(0,firstDraft);move(0);
        }
        s.put("base",base).put("key",key).put("model",model);persist();
    });}
    public void login(){act(()->official.login(list->{groups=list.toString();publish();}));}
    public void callback(String uri){if(book==null) pendingUri=uri;else if(uri!=null) official.callback(uri);}
    public void selectGroup(long group,String model){act(()->{regular();official.select(group,model);persist();});}
    public void refresh(){act(official::refresh);}
    public void logout(){if(book==null) return;stop();official.cancel();spaces.leave();groups="[]";restore();}
    public void startActivity(Intent intent){launch.start(intent,0);}
    public void runOnUiThread(Runnable action){main.post(action);}
    public boolean isDestroyed(){return closed;}
    public boolean isFinishing(){return closed;}
    public ContentResolver getContentResolver(){return context.getContentResolver();}
    private int pendingCode,pendingEpoch;
    private String projectId,passphrase;
    private boolean includeMemory;
    public void startActivityForResult(Intent intent,int code){
        if(pendingCode!=0) throw new IllegalStateException();
        pendingCode=code; pendingEpoch=epoch;
        try {launch.start(intent,code);} catch(RuntimeException failed){pendingCode=0;throw failed;}
    }
    private DraftInputs.Target target(){
        int ticket=epoch;
        return new DraftInputs.Target(){
            public boolean isEnabled(){return idle();}
            public boolean isAttachedToWindow(){return ticket==epoch;}
            public String getText(){return book.draft(index);}
            public void setText(String text){book.draft(index,text);persist();}
        };
    }
    private final DraftInputs.Listener listener=new DraftInputs.Listener(){
        public void ready(DraftInputs.Preview value){preview=value;publish();}
        public void failed(DraftInputs.Issue issue){toast(issue.name());}
    };
    public void document(){act(()->inputs.document(target(),listener));}
    public void dictate(){act(()->inputs.dictate(target(),listener));}
    public void insert(int page,int start,int end){act(()->{if(preview!=null && preview.insert(page,start,end)) preview=null;});}
    public void pickPhoto(){act(()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),78));}
    public void removePhoto(){act(()->photo=null);}
    public String recoveryCode(){return ChatArchive.code();}
    public void exportProject(String id,boolean memory,String code){act(()->{
        regular();startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"project.porta"),79);
        projectId=id;includeMemory=memory;passphrase=code;
    });}
    public void importProject(String code){act(()->{
        regular();startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),80);passphrase=code;
    });}
    public void result(int status,Intent data){
        int code=pendingCode,ticket=pendingEpoch;pendingCode=0;
        String secret=passphrase;passphrase=null;
        if(code==76 || code==77){inputs.result(code,status,data);return;}
        if(code==0 || !idle() || epoch!=ticket || status!=-1 || data==null) return;
        Uri uri=data.getData();if(uri==null || !"content".equals(uri.getScheme())) return;
        act(()->{
            MobileLibrary lib=code==78?null:library();
            JSONObject copy=code==79?lib.projectSnapshot(projectId,includeMemory):null;
            String scope=code==80?lib.backupScope():null;
            io.execute(()->{
                try {
                    if(code==79){
                        byte[] bytes=ProjectArchive.seal(copy,secret);
                        try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){out.write(bytes);}
                        main.post(()->{if(ticket==epoch) toast("项目已导出。");});
                    } else try(InputStream in=getContentResolver().openInputStream(uri)){
                        if(code==78){String url=PhotoData.read(in).url;main.post(()->{if(ticket==epoch) act(()->photo=url);});}
                        else {ProjectArchive.Import item=ProjectArchive.read(PhotoData.bytes(in,32*1024*1024),scope,secret);
                            main.post(()->{if(ticket==epoch) act(()->lib.restore(item));});}
                    }
                }catch(Exception error){main.post(()->{if(ticket==epoch)toast("文件处理失败。");});}
            });
        });
    }
    public void close(){observer=null;pause();closed=true;epoch++;stop();official.cancel();io.shutdown();}
}
