package com.hlhaya.porta;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** A single project with optional current memory. Never serialize a vault or a provider configuration. */
final class ProjectArchive {
    private static final byte[] MAGIC="PORTA3".getBytes(StandardCharsets.US_ASCII);
    private static JSONArray selected(JSONObject item) throws Exception {
        JSONArray result=new JSONArray(), records=Memories.rows(item);
        for(int i=0;i<records.length();i++)
            result.put(new JSONObject(records.getJSONObject(i),new String[]{"label","category","text","enabled"}));
        return result;
    }
    private static void load(JSONObject dest,JSONArray records) throws Exception {
        if(records==null) return;
        Memories memory=new Memories(dest,()->true,()->{});
        for(int i=0;i<records.length();i++) {
            JSONObject row=records.getJSONObject(i);
            if(!(row.get("enabled") instanceof Boolean)) throw new IOException();
            memory.add(Memories.Category.valueOf(row.getString("category")),row.getString("label"),row.getString("text"),"restored");
            Memories.rows(dest).getJSONObject(i).put("enabled",row.getBoolean("enabled"));
        }
    }
    static JSONObject snapshot(ChatBook book,String id,String scope,boolean includeMemory) throws Exception {
        JSONObject source=MobileLibrary.projects(book.state).getJSONObject(id);
        JSONObject project=new JSONObject(source,new String[]{"name","prompt","background","model"});
        if(includeMemory) project.put("memory",selected(source));
        JSONArray rows=ChatArchive.entries(book,true,id);
        int row=0;
        for(int i=0;i<book.size();i++) {
            JSONObject info=book.details.getJSONObject(i);
            if(!id.equals(info.opt("project")) || book.trash(i) || book.messages(i).length()==0) continue;
            JSONObject entry=rows.getJSONObject(row++);
            if(includeMemory) entry.put("memory",selected(info));
            TurnSelection.inheritExclusions(info,entry,book.messages(i).length()/2);
        }
        return new JSONObject().put("scope",scope).put("project",project).put("chats",rows);
    }
    static byte[] seal(JSONObject snapshot,String code) throws Exception {
        return ChatArchive.seal(snapshot,code,MAGIC);
    }
    static final class Import {
        private final ChatBook additions;
        private final JSONObject project;
        private final String scope;
        private Import(ChatBook additions,JSONObject project,String scope) {
            this.additions=additions; this.project=project; this.scope=scope;
        }
        int count() { return additions.size(); }
        String name() { return project.optString("name"); }
        int apply(ChatBook book,String expectedScope,int index) throws Exception {
            if(!scope.equals(expectedScope)) throw new ChatArchive.DifferentSpace();
            JSONObject map=MobileLibrary.projects(book.state);
            if(map.length()>=MobileLibrary.MAX_PROJECTS || book.size()+count()>ChatBook.LIMIT) throw new ChatArchive.Limit();
            for(Iterator<String> it=map.keys();it.hasNext();)
                if(project.getString("origin").equals(map.getJSONObject(it.next()).opt("origin")))
                    throw new IllegalStateException("Already restored");
            map.put(project.getString("id"),project);
            book.state.put("projects",map);
            return ChatArchive.append(book,additions,index);
        }
    }
    static Import read(byte[] file,String scope,String code) throws Exception {
        JSONObject snapshot=ChatArchive.unseal(file,scope,code,MAGIC);
        JSONObject source=snapshot.getJSONObject("project");
        String id=UUID.randomUUID().toString();
        JSONObject project=MobileLibrary.settings(source.getString("name"),source.getString("prompt"),
                source.getString("background"),source.getString("model")).put("archived",true)
                .put("id",id).put("origin",Plaza.hash(snapshot.toString()));
        load(project,source.optJSONArray("memory"));
        JSONArray rows=snapshot.getJSONArray("chats");
        ChatBook additions=ChatArchive.decode(rows,new ChatBook(new JSONObject()),true);
        for(int i=0;i<additions.size();i++) {
            JSONObject entry=rows.getJSONObject(i),dest=additions.details.getJSONObject(i);
            dest.put("project",id);
            load(dest,entry.optJSONArray("memory"));
            TurnSelection.inheritExclusions(entry,dest,additions.messages(i).length()/2);
        }
        return new Import(additions,project,scope);
    }
}
