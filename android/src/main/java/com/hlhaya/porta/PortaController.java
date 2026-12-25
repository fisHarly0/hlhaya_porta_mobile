package com.hlhaya.porta;

import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.regex.Pattern;
import org.json.*;

/** Main-thread owner. No page references. All activity results belong to one book and position. */
public final class PortaController implements OfficialAccess.Host,DraftInputs.Host,AccountFlow.Host,AutoCloseable {
    public interface Launch { void start(Intent intent,int code); }
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newFixedThreadPool(4);
    private final AnswerActions.Queue answers=new AnswerActions.Queue(io,main::post);
    private final Context context;
    private volatile Launch launch;
    private final Vault vault;
    private final OfficialAccess official;
    private final OfficialAccount account=new OfficialAccount();
    private final AccountFlow accountFlow;
    private final OfficialCommerceClient commerce; private final PhotoStore photoStore;
    private final PortaTurnExtras extras=new PortaTurnExtras();
    private final DraftInputs inputs=new DraftInputs(this,io);
    private Spaces spaces;
    private ChatBook book,normal;
    private int index,epoch,sendRenewTicket,photoSeq;
    private long bgAtMs,resumeWindowUntilMs,renewAtMs;
    private boolean closed,accountBusy,renewingForSend,pendingHasPhoto;
    private volatile long cachedGroupId;
    private volatile String cachedModel="";
    private Relay request,connectRequest,reportRequest;
    private String event="",stream="",thought="",pendingPrompt="",groups="[]";
    private PhotoData photo;
    private File pendingCameraFile;
    private DraftInputs.Preview preview;
    private Consumer<PortaUiState> observer;
    private final CopyOnWriteArrayList<Consumer<PortaUiState>> extraObservers=new CopyOnWriteArrayList<>();
    private PortaUiState snapshot=new PortaUiState(false,false,"LOCAL","{}","");
    private String pendingUri; private JSONObject activity,activityOwner;
    private JSONObject activitySnapshot(JSONObject owner) throws JSONException { if(activityOwner!=owner||activity==null){ activity=ActivityStats.export(owner,365,Spaces.today()); activityOwner=owner; } return activity; }
    public PortaController(Context context,Launch launch) {
        this.context=context.getApplicationContext(); this.launch=launch;
        vault=new Vault(this.context);
        official=new OfficialAccess(this,io,()->spaces,()->idle() && normal==null,this::persist,this::restore,this::logout);
        accountFlow=new AccountFlow(this.context,this,account,io,main);
        commerce=new OfficialCommerceClient(account,io,main,()->closed,this::logout,this::onAccountBalanceUpdated); photoStore=new PhotoStore(this.context);
        vault.open(io,data->main.post(()->{
            if(closed) return;
            if(data==null){ toast("本机数据无法解密，请退出后重试。"); return; }
            spaces=new Spaces(data); restore();
            if(pendingUri!=null) callback(pendingUri);
            else accountFlow.tryAutoRestore();
        }));
    }
    private boolean generating(){ return !closed && book!=null && (request!=null || answers.busy() || renewingForSend); }
    private boolean idle(){ return !closed && book!=null && request==null && connectRequest==null && !accountBusy && !renewingForSend && !answers.busy(); }
    private void syncSavedMeta(){ cachedGroupId=spaces==null?0L:spaces.group; cachedModel=spaces==null?"":spaces.active.optString("model",""); }
    private void restore(){ restore(true); }
    private void restore(boolean fresh){ normal=null; book=new ChatBook(spaces.active); syncSavedMeta(); move(fresh?book.size():book.active()); }
    public void reasoningEffort(String effort){act(()->{ String clean=ChatPlan.cleanEffort(effort); if(clean.isEmpty()) spaces.active.remove("reasoningEffort"); else spaces.active.put("reasoningEffort",clean); persist(); });}
    private void move(int position){
        epoch++; index=position; preview=null; photo=null; photoSeq++; pendingHasPhoto=false; event=stream=thought=pendingPrompt=""; extras.clearChatTransient();
        if(book!=null&&spaces!=null&&normal==null&&spaces.plaza==null){ JSONObject d=book.details.optJSONObject(position); String saved=d==null?"":d.optString("model",""); if(!saved.isEmpty()&&PortaControllerSupport.containsModel(spaces.active.optJSONArray("models"),saved)){ ChatBook.put(spaces.active,"model",saved); syncSavedMeta(); } }
        publish();
    }
    public PortaUiState state(){ return snapshot; } public void setLaunch(Launch next){ launch=next; }
    public void observe(Consumer<PortaUiState> listener){ observer=listener; if(listener!=null) listener.accept(snapshot); }
    public void addObserver(Consumer<PortaUiState> listener){ if(listener!=null){ extraObservers.addIfAbsent(listener); listener.accept(snapshot); } }
    public void removeObserver(Consumer<PortaUiState> listener){ if(listener!=null) extraObservers.remove(listener); }
    private void emitSnapshot(){ if(observer!=null) observer.accept(snapshot); for(Consumer<PortaUiState> l:extraObservers) l.accept(snapshot); }
    private JSONObject preferences() throws JSONException {
        JSONObject s=PortaControllerSupport.look(spaces);
        return new JSONObject().put("theme",s.optInt("theme",1)).put("contrast",s.optDouble("contrast",1))
            .put("speed",s.optDouble("speed",1)).put("glass",s.optBoolean("glass",true))
            .put("terminalDark",s.optBoolean("terminalDark")).put("intro",s.optBoolean("intro",true))
            .put("introSeen",s.optBoolean("introSeen")).put("stream",spaces.active.optBoolean("stream",true));
    }
    @Override public void publish(){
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
                JSONObject rep=spaces.report!=null?spaces.report:official.plazaReport();
                String bal=Spaces.balance(rep);
                if(account.signedIn() && !account.balanceDisplay().isEmpty() && (rep==null || Spaces.isWalletReport(rep) || "额度暂不可用".equals(bal))) bal=account.balanceDisplay();
                out.put("versions",versions).put("appearance",preferences()).put("index",index).put("draft",book.draft(index))
                   .put("messages",book.messages(index)).put("stream",stream).put("thought",thought)
                   .put("generating",generating()).put("accountBusy",accountBusy || connectRequest!=null)
                   .put("pendingPrompt",pendingPrompt).put("pendingHasPhoto",pendingHasPhoto)
                   .put("hasPhoto",photo!=null).put("photoSeq",photoSeq).put("isPlaza",spaces.plaza!=null).put("model",s.optString("model"))
                   .put("reasoningEffort",ChatPlan.cleanEffort(s.optString("reasoningEffort","")))
                   .put("extended",book.extended(index)).put("groups",new JSONArray(groups))
                   .put("group",spaces.group).put("balance",bal).put("account",account.snapshot())
                   .put("branches",normal==null?book.branchFamily(index):new JSONArray())
                   .put("runtime",extras.toRuntimeJson());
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
        emitSnapshot();
    }
    public void toast(String text){event=text;publish();}
    public void clearEvent(){toast("");}
    public void pause(){ if(!closed){ bgAtMs=System.currentTimeMillis(); if(book!=null) persist(); } }
    private void persist(){
        if(closed || book==null) return;
        activity=null; syncSavedMeta();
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
        PortaControllerSupport.look(spaces).put("globalLook",true).put("theme",theme).put("contrast",contrast).put("speed",speed).put("glass",glass)
            .put("terminalDark",terminalDark).put("intro",intro).put("introSeen",seen); persist();
    });}
    public void draft(String text){act(()->{if(text.length()>DraftMaterial.MAX_DRAFT) throw new IllegalArgumentException();book.draft(index,text);});}
    public void temporary(boolean enable){act(()->{
        if(enable==(normal!=null)) return;
        if(enable){persist(); normal=book; book=new ChatBook(new JSONObject()); ChatBook.put(book.state,"profiles",spaces.active.optJSONObject("profiles"));move(0);}
        else {photoStore.clearTemp(); book=normal; normal=null; move(book.active());}
    });}
    public void newChat(){if(idle()) openChat(book.size());}
    public void openChat(int i){act(()->{regular();if(i<0 || i>book.size() || (i<book.size() && book.trash(i))) return;move(i);persist();});}
    public String search(String term,boolean deleted,boolean archive) throws JSONException {
        JSONArray result=new JSONArray(); if(!idle() || normal!=null) return "[]";
        for(ChatBook.Hit h:book.list(deleted,archive,term.isEmpty()?null:Pattern.compile(Pattern.quote(term),Pattern.CASE_INSENSITIVE),500))
            result.put(new JSONObject().put("index",h.index).put("line",h.line).put("title",book.title(h.index)).put("preview",h.preview).put("updated",book.time(h.index)).put("pinned",book.pinned(h.index)));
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
            i->{move(i);persist();},()->{ stream=""; handleChatDenied(false); },this::persist);
    }
    public void selectVersion(int line,int version){act(()->answer(line).select(version));}
    public void regenerate(int line){act(()->answer(line).regenerate(new AnswerActions.Listener(){
        public void progress(String value){stream=value;publish();}
        public void completed(int value){stream="";publish();}
        public void rejected(AnswerVersions.Issue issue){stream="";if(issue==AnswerVersions.Issue.CANCELLED) publish();else toast(AnswerActions.issueMessage(issue));}
    }));}
    public String markdown(){
        if(!idle() || index>=book.size()) return "";
        return ChatTransfer.markdown(book.title(index),book.messages(index));
    }
    public void send(){act(()->{
        String raw=book.draft(index).trim(); JSONObject s=spaces.active;
        if(raw.isEmpty() && photo==null){ toast("请先输入想发送的内容。"); return; }
        if(s.optString("model").isEmpty() || (spaces.plaza==null && spaces.key().isEmpty())){
            toast("请先登录 hlhaya 或配置模型服务，已为你保留当前输入。"); return;
        }
        if(index>=ChatBook.LIMIT || !ChatBook.canContinue(book.messages(index))) {toast("会话容量已满。");return;}
        if(photo!=null && spaces.plaza!=null) {toast(PhotoCapture.PLAZA_TEXT_ONLY_MSG);return;}
        String text=PhotoCapture.resolvePrompt(raw,photo!=null), shown=PhotoCapture.resolveShown(raw,photo!=null);
        if(spaces.plaza!=null && official.hasNativeSession() && spaces.plaza.needsRenew()){
            int ticket=epoch, renewId=++sendRenewTicket;
            renewingForSend=true; renewAtMs=System.currentTimeMillis(); pendingPrompt=shown; pendingHasPhoto=photo!=null; stream=thought=event=""; publish();
            official.ensureFreshForSend(()->{
                if(renewId!=sendRenewTicket) return;
                renewingForSend=false;
                if(closed || ticket!=epoch || !idle()){ clearPending(); return; }
                try { dispatchSend(text,shown,s); publish(); }
                catch(Exception err){ clearPending(); toast(err instanceof Relay.Problem?err.getMessage():"操作未完成，请检查输入和当前会话。"); }
            },()->{ if(renewId!=sendRenewTicket) return; renewingForSend=false; clearPending(); if(event.isEmpty()) toast("会话续期失败，已为你保留输入，请稍后重试。"); });
            return;
        }
        dispatchSend(text,shown,s);
    });}
    private void clearPending(){ pendingPrompt=""; pendingHasPhoto=false; stream=thought=""; publish(); }
    private boolean sameTurn(Relay call,int ticket,ChatBook targetBook,JSONObject targetSpace,boolean wasTemp){
        return !closed && request==call && epoch==ticket && book==targetBook && spaces.active==targetSpace && (normal!=null)==wasTemp;
    }
    private void dispatchSend(String text,String shown,JSONObject s) throws Exception {
        if(spaces.key().isEmpty()) {pendingPrompt=""; pendingHasPhoto=false; toast("请检查草稿和模型设置。");return;}
        ChatPlan plan=ChatPlan.forChat(book,index,book.messages(index).length(),text,s.getString("model"));
        ActivityStats.guard(s,plan.model,normal!=null);
        JSONObject body=plan.payload(s.optBoolean("stream",true),photo==null?null:photo.url);
        String effort=ChatPlan.cleanEffort(s.optString("reasoningEffort",""));
        if(!effort.isEmpty() && spaces.plaza==null) body.put("reasoning_effort",effort);
        final int ticket=epoch, targetIndex=index; final PhotoData sentPhoto=photo;
        final ChatBook targetBook=book; final JSONObject targetSpace=spaces.active; final boolean wasTemp=normal!=null;
        Relay call=new Relay(wasTemp?null:spaces,this::persist).bind(spaces);
        extras.clearInterrupted(); extras.markTurnStart(); extras.recordEvent("send:start");
        request=call; pendingPrompt=shown; pendingHasPhoto=photo!=null; stream=thought=event="";persist();
        call.dispatch(io,main::post,spaces.base(),spaces.key(),"chat/completions",body,
            value->main.post(()->{if(sameTurn(call,ticket,targetBook,targetSpace,wasTemp)){stream=value;publish();}}),
            note->main.post(()->{if(sameTurn(call,ticket,targetBook,targetSpace,wasTemp)){thought=note.text;publish();}}),
            (data,error)->{
                if(closed || request!=call) return;
                if(!sameTurn(call,ticket,targetBook,targetSpace,wasTemp)){ request=null; clearPending(); return; }
                request=null;
                if(error!=null){
                    call.reject(error);
                    if(!stream.isEmpty()) extras.saveInterrupted(shown,stream,thought,extras.finishTurn()); else extras.finishTurn();
                    extras.pauseQueue(); extras.recordEvent("send:err");
                    pendingPrompt=""; pendingHasPhoto=false; stream=thought="";
                    if(error instanceof Relay.Denied && spaces.linked()){ handleChatDenied(wasTemp); return; }
                    toast(error instanceof Relay.Problem?error.getMessage():"请求失败，请核对用量后再试。"); return;
                }
                call.log.finish(RequestLog.Outcome.COMPLETED);
                extras.recordEvent("send:done:"+extras.finishTurn()+"ms");
                try {
                    targetBook.complete(targetIndex,shown,Relay.answer(data),Thought.read(Relay.responseMessage(data)),sentPhoto==null?null:photoStore.save(sentPhoto,wasTemp));
                    photo=null; photoSeq++; pendingPrompt=""; pendingHasPhoto=false; stream=thought="";
                    if(normal==null) spaces.record(data);
                } catch(Exception invalid){ pendingPrompt=""; pendingHasPhoto=false; stream=thought=""; event="回复处理异常，请核对用量。"; }
                persist();
                String nextQ=extras.pollIfActive();
                if(nextQ!=null && !closed && idle()){ book.draft(index,nextQ); send(); }
            });
    }
    public void retry(){send();}
    public void stop(){ stopChat(true); }
    private void stopChat(boolean notify){
        boolean stoppedRemote=request!=null || answers.busy(), stoppedRenew=renewingForSend;
        if(stoppedRenew){ renewingForSend=false; sendRenewTicket++; }
        if(request!=null){ request.cancelAsync(); request=null; }
        if(answers.busy()) answers.cancel();
        if(!stream.isEmpty()) extras.saveInterrupted(pendingPrompt,stream,thought,extras.finishTurn()); else extras.finishTurn();
        if(stoppedRemote || stoppedRenew) extras.pauseQueue();
        if(stoppedRemote || stoppedRenew || !pendingPrompt.isEmpty() || !stream.isEmpty() || !thought.isEmpty()){
            pendingPrompt=""; pendingHasPhoto=false; stream=thought="";
            if(notify && stoppedRemote) toast(extras.interrupted()!=null?"已停止，已保留已生成内容。":"已停止等待，服务端可能仍会计费。");
            else if(notify && stoppedRenew) toast("已取消发送，原输入已保留。"); else publish();
        }
    }
    public void queueMessage(String text){ if(closed||book==null) return; if(generating()){ if(extras.enqueue(text)){ book.draft(index,""); publish(); } else toast("队列已满或内容过长。"); } else { book.draft(index,text==null?"":text); send(); } }
    public void sendQueuedNow(int idx){ if(idle()){ String q=extras.takeAt(idx); if(q!=null){ book.draft(index,q); send(); } } }
    public void removeQueued(int idx){ if(extras.remove(idx)!=null) publish(); }
    public void clearQueued(){ extras.clearQueue(); publish(); }
    public void resumeQueued(){ if(!idle()) return; extras.resumeQueue(); String q=extras.pollIfActive(); if(q!=null){ book.draft(index,q); send(); } else publish(); }
    public void dismissInterrupted(){ extras.clearInterrupted(); publish(); }
    public void continueInterrupted(){ if(!idle()) return; PortaTurnExtras.Partial p=extras.interrupted(); if(p==null) return; extras.clearInterrupted(); book.draft(index,PortaTurnExtras.continuePrompt(p)); send(); }
    public String diagnosticLines(){ return PortaControllerSupport.diagnosticReport(normal!=null?"TEMPORARY":spaces!=null&&spaces.linked()?"OFFICIAL":"LOCAL",spaces==null?"":spaces.active.optString("model",""),book!=null,generating(),spaces!=null&&spaces.plaza!=null,book==null?0:book.messages(index).length(),extras); }
    public void attachBitmap(Bitmap bmp,String prompt,boolean autoSend){
        if(closed||book==null||bmp==null) return;
        if(spaces.plaza!=null){ toast(PhotoCapture.PLAZA_TEXT_ONLY_MSG); return; }
        final int ticket=epoch; extras.recordEvent("overlay:attach");
        io.execute(()->PortaControllerSupport.decodeBitmap(bmp,d->main.post(()->{
            if(closed||ticket!=epoch) return;
            act(()->{ photo=d; photoSeq++; if(prompt!=null&&!prompt.trim().isEmpty()) book.draft(index,prompt.trim()); });
            if(autoSend && idle()) send();
        }),msg->main.post(()->{ if(!closed&&ticket==epoch) toast(msg); })));
    }
    public void importSharedContent(String text,Uri imageUri){
        if(closed||book==null) return;
        if(text!=null&&!text.trim().isEmpty()) act(()->book.draft(index,PortaControllerSupport.appendDraft(book.draft(index),text)));
        if(imageUri!=null&&"content".equals(imageUri.getScheme())){
            if(spaces.plaza!=null){ toast(PhotoCapture.PLAZA_TEXT_ONLY_MSG); return; }
            final int ticket=epoch; extras.recordEvent("share:image");
            io.execute(()->PortaControllerSupport.decodeSharedImage(context,imageUri,
                d->main.post(()->{ if(!closed&&ticket==epoch) act(()->{ photo=d; photoSeq++; toast("已导入分享图片"); }); }),
                m->main.post(()->{ if(!closed&&ticket==epoch) toast(m); })));
        }
    }
    private void cancelBackgroundRequests(){ if(connectRequest!=null){ connectRequest.cancelAsync(); connectRequest=null; } if(reportRequest!=null){ reportRequest.cancelAsync(); reportRequest=null; } }
    private void detachOfficialKey(String notice){
        cancelBackgroundRequests(); account.setActiveKeyId(0L);
        if(normal!=null || generating()){ accountFlow.persistSession(); toast(notice); accountFlow.refreshAccountQuiet(); return; }
        stopChat(false); spaces.leave(); syncSavedMeta(); accountFlow.persistSession(); restore(); toast(notice); accountFlow.refreshAccountQuiet();
    }
    public void createProject(String n){act(()->library().create(n));} public void configureProject(String id,String n,String p,String b,String m){act(()->library().configure(id,n,p,b,m));}
    public void archiveProject(String id,boolean v){act(()->library().archive(id,v));} public void deleteProject(String id){act(()->library().remove(id));}
    public void moveProject(String id){act(()->library().move(id));} public void startProjectChat(String id){act(()->library().startChat(id));}
    public void mark(int turn,String mode){act(()->library().mark(turn,TurnSelection.Mode.valueOf(mode)));} public void extracts(boolean enabled){act(()->library().extracts(enabled));}
    public void extended(boolean enabled){act(()->{new ChatContext.Control(book,index,this::idle,this::persist).setExtended(enabled);});}
    public void price(String model,double input,double output){act(()->library().price(model,input,output));} public void budgets(double daily,double monthly){act(()->library().budgets(daily,monthly));}
    public void profile(String model,String protocol,int bytes,int maxOutput,String effort){act(()->library().profile(model,new ModelProfile(ModelProfile.Protocol.valueOf(protocol),bytes,maxOutput,effort)));}
    private Memories memories(String scope) throws Exception { return switch(scope){case "global"->library().global();case "session"->library().session();case "project"->library().projectMemory(library().currentProject());default->throw new IllegalArgumentException();}; }
    public void addMemory(String s,String c,String l,String t){act(()->memories(s).add(Memories.Category.valueOf(c),l,t,"用户手动确认"));}
    public void reviseMemory(String s,String id,int rev,String c,String l,String t,boolean en){act(()->memories(s).revise(id,rev,Memories.Category.valueOf(c),l,t,en));}
    public void deleteMemory(String s,String id,int rev){act(()->memories(s).delete(id,rev));}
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
    public void selectModel(String model){act(()->{
        regular(); if(!Relay.validModel(model)) throw new IllegalArgumentException();
        String prevModel=spaces.active.optString("model","");
        if(spaces.plaza!=null){
            official.select(spaces.group,model); syncSavedMeta();
            accountFlow.persistSession();
            if(!model.equals(prevModel) && book.messages(index).length()>0) event="已切换模型，当前对话与上下文已保留";
            persist(); return;
        }
        spaces.active.put("model",model); syncSavedMeta();
        if(index<book.size()){ JSONObject d=book.details.optJSONObject(index); if(d!=null) d.put("model",model); }
        accountFlow.persistSession();
        if(!model.equals(prevModel) && book.messages(index).length()>0) event="已切换模型，当前对话与上下文已保留";
        persist();
    });}
    private void prepareExplicitAuth(){ accountFlow.cancelPending(); accountBusy=false; cancelBackgroundRequests(); if(normal!=null){ photoStore.clearTemp(); book=normal; normal=null; move(book.active()); } }
    public void connectOfficial(String key){
        if(generating()){ toast("当前正在生成回复，请先停止后再连接。"); return; }
        prepareExplicitAuth();
        act(()->{ String cleaned=OfficialHttp.sanitizeInput(key); Relay.checkKey(cleaned); account.setActiveKeyId(0L); connectOfficialKey(cleaned,0L,false); });
    }
    private String captureLocalDraft(){ if(spaces==null||spaces.linked()||normal!=null||book==null) return ""; String d=book.draft(index); if(!d.trim().isEmpty()) book.draft(index,""); return d.trim().isEmpty()?"":d; }
    private void applyCarriedDraft(String carry){ if(carry==null||carry.isEmpty()||book==null) return; if(book.messages(index).length()>0) move(book.size()); if(book.draft(index).isEmpty()) book.draft(index,carry); }
    public void connectOfficialKey(String cleaned,long keyId,boolean silent){
        cancelBackgroundRequests(); official.cancel();
        if(spaces!=null && spaces.plaza!=null) spaces.plaza=null;
        Relay call=new Relay(null,null).bind(spaces);
        connectRequest=call; if(!silent) event="正在连接 hlhaya 官方服务…"; publish();
        call.dispatch(io,main::post,Spaces.BASE,cleaned,"models",null,null,null,(data,error)->{
            if(closed || connectRequest!=call) return;
            connectRequest=null;
            if(silent && (normal!=null || generating())){ publish(); return; }
            if(error!=null){ if(!silent) toast(OfficialHttp.describeNetworkError(error,"无法连接 api.hlhaya.cn，请检查网络或密钥。")); else publish(); return; }
            try {
                String[] ids=Relay.models(data); JSONObject prevActive=spaces.active; String carry=captureLocalDraft(); persist();
                spaces.connect(cleaned,ids,account.accountScopeKey(),account.legacyScopeHints());
                account.setActiveKeyId(keyId); syncSavedMeta();
                boolean sameSpace=(prevActive==spaces.active);
                if(!sameSpace){ restore(); applyCarriedDraft(carry); }
                accountFlow.persistSession(); persist();
                if(!silent) toast(sameSpace?"已切换通道，当前对话与上下文已保留":"已连接 hlhaya 官方账号");
                fetchOfficialReport(cleaned);
            } catch(Exception e){ if(!silent) toast(e instanceof Relay.Problem?e.getMessage():"未能读取官方模型目录。"); else publish(); }
        });
    }
    public void adoptNativePlaza(Plaza plaza,long savedGroupId,String savedModel,boolean silent){
        official.adoptNative(plaza,account::exchangePortaSession,list->{ groups=list.toString(); publish(); });
        if(savedGroupId>0L && savedModel!=null && !savedModel.isEmpty()){
            try { String carry=captureLocalDraft(); official.select(savedGroupId,savedModel); syncSavedMeta(); applyCarriedDraft(carry); persist(); return; }
            catch(Exception ignored){}
        }
        if(!silent) toast("已登录 hlhaya 官方广场，选择分组即可直接对话");
    }
    public void loadLoginAgreement(){ if(!closed && book!=null) accountFlow.loadAgreement(); } public void cancelAccount2FA(){act(account::cancel2FA);}
    public void loginAccount(String email,String password){loginAccount(email,password,"");}
    public void loginAccount(String e,String p,String r){ if(generating()){ toast("当前正在生成回复，请先停止后再登录。"); return; } prepareExplicitAuth(); act(()->accountFlow.login(e,p,r)); }
    public void verifyAccount2FA(String code){ if(generating()){ toast("当前正在生成回复，请先停止后再登录。"); return; } prepareExplicitAuth(); act(()->accountFlow.verify2FA(code)); }
    public void sendRegisterCode(String email,Consumer<Integer> onCountdown){ if(!generating()) prepareExplicitAuth(); act(()->accountFlow.sendRegisterCode(email,onCountdown)); }
    public void registerAccount(String e,String p,String v,String pr,String r){ if(generating()){ toast("当前正在生成回复，请先停止后再登录。"); return; } prepareExplicitAuth(); act(()->accountFlow.register(e,p,v,pr,r)); }
    public void useAccountKey(long id){act(()->{ regular(); OfficialAccount.KeyEntry e=account.findKey(id); if(e==null) toast("未找到该密钥，请刷新后重试。"); else connectOfficialKey(e.rawKey,e.id,false); });}
    public void createAccountKey(String name,long groupId){act(()->{ regular(); accountFlow.createKey(name,groupId); });}
    public void redeemCode(String code){act(()->{ regular(); accountFlow.redeem(code); });} public void loadSiteUsage(int days){ if(!closed&&book!=null&&normal==null) accountFlow.loadSiteUsage(days); }
    public void refreshAccount(){act(()->{ regular(); accountFlow.refreshAccount(()->{ if(spaces.linked() && !spaces.key().isEmpty()) fetchOfficialReport(spaces.key()); else publish(); }); });}
    public OfficialCommerceClient commerce(){ return commerce; } public boolean isClosed(){ return closed; }
    public boolean isBusy(){ return !idle(); } public boolean isGenerating(){ return generating(); } public boolean isTemporary(){ return normal!=null; }
    public void setBusy(boolean busy){ accountBusy=busy; } public long currentGroupId(){ return cachedGroupId; } public String currentModel(){ return cachedModel; }
    public void syncBalanceOnResume(){ if(!closed && book!=null && normal==null && !generating()) accountFlow.ensureRestoredOrSync(15000L); if(bgAtMs>0L){ resumeWindowUntilMs=System.currentTimeMillis()+12000L; bgAtMs=0L; } reconcileStalledTurn(); main.postDelayed(this::reconcileStalledTurn,3500L); main.postDelayed(this::reconcileStalledTurn,7500L); } public void clearAccountAndLogout(){ logout(); }
    // A turn or pre-send renew whose socket froze while backgrounded must clear promptly instead of leaving a stuck stop button.
    private void reconcileStalledTurn(){
        if(closed || !generating()) return;
        long now=System.currentTimeMillis(), limit=now<=resumeWindowUntilMs?BG_STALL_MS:STALL_MS;
        boolean renewStalled=renewingForSend && renewAtMs>0L && (now-renewAtMs)>=(now<=resumeWindowUntilMs?8000L:20000L);
        boolean streamStalled=(request!=null && request.idleMs()>=limit) || (answers.busy() && answers.idleMs()>=limit);
        if(!renewStalled && !streamStalled) return;
        stopChat(false);
        toast(extras.interrupted()!=null?"后台期间连接已中断，已保留生成内容，可点「继续生成」。":"后台期间连接已中断，输入已保留，请重新发送。");
    }
    private static final long STALL_MS=30000L, BG_STALL_MS=12000L;
    private void handleChatDenied(boolean wasTemp){
        if(wasTemp){ toast("当前会话凭证已失效，请检查通道设置。"); return; }
        if(account.signedIn() && spaces.plaza==null){ detachOfficialKey("当前通道密钥已失效，请在「账号与通道」切换或新建通道。"); return; }
        if(spaces.plaza!=null && official.hasNativeSession()){ official.recoverFromChatDenied(); toast("会话凭证已自动续期，请重试刚刚的操作。"); return; }
        logout(); toast("登录凭证已失效，请重新登录。");
    }
    public void onAccountBalanceUpdated(){
        if(spaces!=null && Spaces.isWalletReport(spaces.report)) spaces.report=null;
        publish();
        if(spaces!=null && spaces.linked() && spaces.plaza==null && !spaces.key().isEmpty()) fetchOfficialReport(spaces.key());
    }
    private void handleReportDenied(String acctMsg,String rawMsg){
        if(account.signedIn()) detachOfficialKey(acctMsg);
        else if(normal==null){ logout(); toast(rawMsg); } else toast(rawMsg);
    }
    private void fetchOfficialReport(String key){
        if(closed || spaces==null || !spaces.linked() || spaces.plaza!=null) return;
        if(reportRequest!=null){ reportRequest.cancelAsync(); reportRequest=null; }
        Relay call=new Relay(null,null).bind(spaces);
        reportRequest=call;
        call.dispatch(io,main::post,Spaces.BASE,key,Spaces.route(Spaces.today()),null,null,null,(data,error)->{
            if(closed || reportRequest!=call) return;
            reportRequest=null;
            if(error!=null){ if(error instanceof Relay.Denied) handleReportDenied("当前通道密钥已失效，请在「账号与通道」切换或新建通道。","官方密钥已失效，请重新登录。"); return; }
            if(Spaces.denied(data)){ handleReportDenied("当前通道密钥状态异常，请在「账号与通道」切换或新建通道。","官方密钥状态异常，请重新登录。"); return; }
            spaces.report=data; spaces.end=Spaces.today(); publish();
        });
    }
    public void login(){act(()->official.login(list->{groups=list.toString();publish();}));}
    public void callback(String uri){if(book==null) pendingUri=uri;else if(uri!=null) official.callback(uri);}
    public void selectGroup(long group,String model){act(()->{
        regular();
        JSONObject prevActive=spaces.active;
        String carry=captureLocalDraft();
        official.select(group,model); syncSavedMeta();
        boolean sameSpace=(prevActive==spaces.active);
        if(!sameSpace) applyCarriedDraft(carry);
        accountFlow.persistSession();
        if(sameSpace && book.messages(index).length()>0) event="已切换分组与模型，当前对话与上下文已保留";
        persist();
    });}
    public void refresh(){act(()->{
        if(spaces.plaza!=null || official.hasNativeSession()){ official.refresh(); accountFlow.loadSiteUsage(30); return; }
        if(account.signedIn()){ accountFlow.refreshAccount(()->{ if(spaces.linked() && !spaces.key().isEmpty()) fetchOfficialReport(spaces.key()); else publish(); }); return; }
        if(spaces.linked() && !spaces.key().isEmpty()){ fetchOfficialReport(spaces.key()); }
    });}
    public void logout(){if(book==null) return;accountFlow.cancelPending();account.logout(io);accountFlow.clearPersistedSession();accountBusy=false;cancelBackgroundRequests();stopChat(false);official.cancel();spaces.leave();syncSavedMeta();groups="[]";restore();}
    public void startActivity(Intent intent){ Launch l=launch; if(l!=null) l.start(intent,0); else { intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(intent); } }
    public void runOnUiThread(Runnable action){main.post(action);} public boolean isDestroyed(){return closed;} public boolean isFinishing(){return closed;}
    public ContentResolver getContentResolver(){return context.getContentResolver();}
    private int pendingCode,pendingEpoch; private String projectId,passphrase; private boolean includeMemory;
    public void startActivityForResult(Intent intent,int code){ Launch l=launch; if(l==null){ toast("请先回到主界面后再执行该操作。"); return; } if(pendingCode!=0) throw new IllegalStateException(); pendingCode=code; pendingEpoch=epoch; try {l.start(intent,code);} catch(RuntimeException failed){pendingCode=0;throw failed;} }
    private DraftInputs.Target target(){ int ticket=epoch; return new DraftInputs.Target(){ public boolean isEnabled(){return idle();} public boolean isAttachedToWindow(){return ticket==epoch;} public String getText(){return book.draft(index);} public void setText(String text){book.draft(index,text);persist();} }; }
    private final DraftInputs.Listener listener=new DraftInputs.Listener(){ public void ready(DraftInputs.Preview value){preview=value;publish();} public void failed(DraftInputs.Issue issue){toast(issue.name());} };
    public void document(){act(()->inputs.document(target(),listener));} public void dictate(){act(()->inputs.dictate(target(),listener));}
    public void insert(int page,int start,int end){act(()->{if(preview!=null && preview.insert(page,start,end)) preview=null;});}
    public Bitmap photoPreview(){ return photo==null?null:photo.preview; } public Bitmap sentPhoto(String id){ return photoStore.load(id); }
    public void pickPhoto(){act(()->{if(spaces.plaza!=null){toast(PhotoCapture.PLAZA_TEXT_ONLY_MSG);return;}startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),78);});}
    public void capturePhoto(){act(()->{if(spaces.plaza!=null){toast(PhotoCapture.PLAZA_TEXT_ONLY_MSG);return;}PhotoCapture.deleteQuietly(pendingCameraFile);pendingCameraFile=null;File f=PhotoCapture.createTempFile(context);pendingCameraFile=f;try{startActivityForResult(PhotoCapture.createCameraIntent(context,f),81);}catch(ActivityNotFoundException e){PhotoCapture.deleteQuietly(f);pendingCameraFile=null;toast("未找到可用的系统相机应用。");}});}
    public void removePhoto(){act(()->{photo=null;photoSeq++;});} public String recoveryCode(){return ChatArchive.code();}
    public void exportProject(String id,boolean memory,String code){act(()->{ regular();startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"project.porta"),79); projectId=id;includeMemory=memory;passphrase=code; });}
    public void importProject(String code){act(()->{ regular();startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),80);passphrase=code; });}
    public void result(int status,Intent data){
        int code=pendingCode,ticket=pendingEpoch;pendingCode=0;
        String secret=passphrase;passphrase=null;
        if(code==76 || code==77){inputs.result(code,status,data);return;}
        if(code==81){File cam=pendingCameraFile;pendingCameraFile=null;if(status!=-1||!idle()||epoch!=ticket||cam==null||!cam.isFile()||cam.length()<=0L){PhotoCapture.deleteQuietly(cam);return;}io.execute(()->PortaControllerSupport.decodeCameraFile(cam,d->main.post(()->{if(ticket==epoch)act(()->{photo=d;photoSeq++;});}),m->main.post(()->{if(ticket==epoch)toast(m);}),null));return;}
        if(code==0 || !idle() || epoch!=ticket || status!=-1 || data==null) return;
        Uri uri=data.getData();if(uri==null || !"content".equals(uri.getScheme())) return;
        act(()->{ MobileLibrary lib=code==78?null:library(); JSONObject copy=code==79?lib.projectSnapshot(projectId,includeMemory):null; String scope=code==80?lib.backupScope():null;
            io.execute(()->PortaControllerSupport.handleUriResult(context,code,uri,copy,scope,secret,
                d->main.post(()->{if(ticket==epoch)act(()->{photo=d;photoSeq++;});}),
                item->main.post(()->{if(ticket==epoch)act(()->lib.restore(item));}),
                m->main.post(()->{if(ticket==epoch)toast(m);}),
                m->main.post(()->{if(ticket==epoch)toast(m);}))); });
    }
    public void close(){observer=null;pause();closed=true;epoch++;photoStore.clearTemp();PhotoCapture.deleteQuietly(pendingCameraFile);pendingCameraFile=null;renewingForSend=false;sendRenewTicket++;accountFlow.close();accountBusy=false;cancelBackgroundRequests();stopChat(false);official.cancel();account.logout(null);io.shutdown();}
}
