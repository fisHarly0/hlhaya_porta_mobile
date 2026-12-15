package com.hlhaya.porta;

import java.util.*;
import java.util.function.*;
import java.util.regex.Pattern;
import org.json.*;

/** 只在主线程使用。每次读取和写入都复核书库与页面，列表交给界面的是副本。 */
final class MobileLibrary {
    static final int MAX_PROJECTS=40;
    private final ChatBook book;
    private final int index;
    private final JSONObject chat;
    private final BiPredicate<ChatBook,Integer> valid;
    private final IntConsumer open;
    private final Spaces spaces;
    private final Runnable save;
    MobileLibrary(ChatBook book,int index,BiPredicate<ChatBook,Integer> valid,Runnable save,IntConsumer open,Spaces spaces) {
        this.open=open; this.spaces=spaces;
        this.book=book; this.index=index; this.valid=valid; this.save=save;
        chat=book.details.optJSONObject(index);
    }
    private boolean current() {
        return valid.test(book,index) && book.details.optJSONObject(index)==chat && (chat==null || !book.trash(index));
    }
    void check() {
        if(!current()) throw new IllegalStateException("Stale library");
    }
    private JSONObject saved() {
        check();
        if(chat==null) throw new IllegalStateException("Save a conversation first");
        return chat;
    }
    static JSONObject projects(JSONObject state) {
        JSONObject map=state.optJSONObject("projects");
        return map==null?new JSONObject():map;
    }
    static JSONObject project(ChatBook b,int position) throws JSONException {
        JSONObject item=b.details.optJSONObject(position);
        if(item==null || !item.has("project")) return null;
        return projects(b.state).getJSONObject(item.getString("project"));
    }
    private JSONObject lookup(String id) throws JSONException {
        check();
        return projects(book.state).getJSONObject(id);
    }
    String currentProject() { check(); return chat==null?"":chat.optString("project",""); }
    JSONArray list() throws JSONException {
        check();
        JSONObject map=projects(book.state);
        JSONArray result=new JSONArray();
        for(Iterator<String> it=map.keys();it.hasNext();) {
            JSONObject project=map.getJSONObject(it.next());
            result.put(new JSONObject(project,new String[]{"id","name","model","prompt","background","archived"}));
        }
        return result;
    }
    static JSONObject settings(String name,String prompt,String background,String model) throws JSONException {
        model=Memories.clean(model,160,true);
        if(!model.isEmpty() && !Relay.validModel(model)) throw new IllegalArgumentException("Invalid model");
        return new JSONObject().put("name",Memories.clean(name,96,false)).put("model",model)
                .put("prompt",Memories.clean(prompt,2048,true)).put("background",Memories.clean(background,4096,true));
    }
    String create(String name) throws JSONException {
        check();
        JSONObject map=projects(book.state);
        if(map.length()>=MAX_PROJECTS) throw new IllegalStateException("Project limit");
        String id=UUID.randomUUID().toString();
        map.put(id,settings(name,"","","").put("id",id).put("archived",false));
        book.state.put("projects",map);
        save.run();
        return id;
    }
    void configure(String id,String name,String prompt,String background,String model) throws JSONException {
        JSONObject project=lookup(id);
        JSONObject next=settings(name,prompt,background,model);
        for(Iterator<String> it=next.keys();it.hasNext();) {
            String key=it.next();
            project.put(key,next.get(key));
        }
        save.run();
    }
    void archive(String id,boolean archived) throws JSONException {
        lookup(id).put("archived",archived);
        save.run();
    }
    // 删除项目不能顺带删除会话。存档中的对话也要解除归属，防止日后恢复时串到其他项目。
    void remove(String id) throws JSONException {
        lookup(id);
        for(int i=0;i<book.size();i++) {
            JSONObject row=book.details.getJSONObject(i);
            if(id.equals(row.opt("project"))) detach(row);
        }
        projects(book.state).remove(id);
        save.run();
    }
    private static void detach(JSONObject row) {
        row.remove("project");
        row.remove("extendedContext");
        row.remove("digest");
        JSONObject kept=new JSONObject();
        TurnSelection.inheritExclusions(row,kept,400);
        ChatBook.put(row,"pins",kept.opt("pins"));
        row.remove("extract");
    }
    int startChat(String id) throws JSONException {
        if(lookup(id).getBoolean("archived") || book.size()>=ChatBook.LIMIT) throw new IllegalStateException();
        JSONObject detail=new JSONObject().put("project",id).put("updated",System.currentTimeMillis());
        book.chats.put(new JSONArray());
        book.details.put(detail);
        open.accept(book.size()-1);
        return book.size()-1;
    }
    void move(String id) throws JSONException {
        JSONObject row=saved();
        if(id.equals(currentProject())) return;
        if(!id.isEmpty() && lookup(id).getBoolean("archived")) throw new IllegalStateException("Archived project");
        detach(row);
        if(!id.isEmpty()) row.put("project",id);
        save.run();
    }
    List<ChatBook.Hit> search(String id,String term) throws JSONException {
        lookup(id);
        Pattern query=term.trim().isEmpty()?null:Pattern.compile(Pattern.quote(term.trim()),Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
        return book.list(false,false,query,200,id);
    }
    void mark(int turn,TurnSelection.Mode mode) throws Exception {
        JSONObject row=saved();
        if(turn<0 || turn>=book.messages(index).length()/2 || mode==null) throw new IllegalArgumentException();
        JSONObject flags=row.optJSONObject("pins");
        if(flags==null) flags=new JSONObject();
        flags.put(Integer.toString(turn),mode==TurnSelection.Mode.NORMAL?null:mode.name());
        row.put("pins",flags);
        save.run();
    }
    void extracts(boolean enabled) throws Exception {
        saved().put("extract",enabled);
        save.run();
    }
    void price(String model,double inputPerMillion,double outputPerMillion) throws Exception {
        check(); ActivityStats.price(book.state,model,inputPerMillion,outputPerMillion); save.run();
    }
    void budgets(double dailyUSD,double monthlyUSD) throws Exception {
        check(); ActivityStats.limits(book.state,dailyUSD,monthlyUSD); save.run();
    }
    JSONObject activity(int days) throws JSONException {
        check(); return ActivityStats.export(book.state,days,Spaces.today());
    }
    void profile(String model,ModelProfile value) throws Exception {
        check();
        if(spaces.linked() || !Relay.validModel(model) || !model.trim().equals(model)) throw new IllegalArgumentException();
        JSONObject profiles=book.state.optJSONObject("profiles");
        if(profiles==null) profiles=new JSONObject();
        if(value!=null && profiles.length()>=100 && !profiles.has(model)) throw new IllegalStateException();
        profiles.put(model,value==null?null:value.settings());
        book.state.put("profiles",profiles);
        save.run();
    }
    ModelProfile profile(String model) throws Exception {
        check(); return ModelProfile.read(book.state.optJSONObject("profiles"),model);
    }
    String backupScope() throws Exception { check(); return spaces.backupScope(); }
    JSONObject projectSnapshot(String id,boolean includeMemory) throws Exception {
        return ProjectArchive.snapshot(book,id,backupScope(),includeMemory);
    }
    void restore(ProjectArchive.Import item) throws Exception {
        int selected=item.apply(book,backupScope(),index);
        if(selected!=index) open.accept(selected); else save.run();
    }
    Memories global() {
        check();
        return new Memories(book.state,this::current,save);
    }
    Memories projectMemory(String id) throws JSONException {
        JSONObject project=lookup(id);
        return new Memories(project,()->current() && projects(book.state).opt(id)==project,save);
    }
    Memories session() {
        JSONObject row=saved();
        String id=currentProject();
        return new Memories(row,()->current() && id.equals(currentProject()),save);
    }
    ChatPlan preview(String prompt) throws Exception {
        check();
        return ChatPlan.forChat(book,index,book.messages(index).length(),prompt.trim(),book.state.optString("model",""));
    }
}
