package com.hlhaya.porta;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.json.*;

/** 仅保存用户确认的短条目。存放位置决定作用域，调用者不能在条目上指定其他空间。 */
final class Memories {
    enum Category { PREFERENCE, PERSONAL, BACKGROUND, CONSTRAINT, DECISION }
    static final String KEY="remembered";
    static final int MAX=64, MAX_BYTES=8192;
    private final JSONObject owner;
    private final BooleanSupplier valid;
    private final Runnable save;
    Memories(JSONObject owner,BooleanSupplier valid,Runnable save) {
        this.owner=owner; this.valid=valid; this.save=save;
    }
    private void check() {
        if(!valid.getAsBoolean()) throw new IllegalStateException("Stale memory scope");
    }
    static String clean(String raw,int limit,boolean optional) {
        if(raw==null) throw new IllegalArgumentException();
        String value=raw.trim();
        if(value.length()>limit || (!optional && value.isEmpty()) || value.indexOf('\0')>=0 ||
                !StandardCharsets.UTF_8.newEncoder().canEncode(value)) throw new IllegalArgumentException("Invalid text");
        return value;
    }
    private static String folded(String value) {
        return Normalizer.normalize(value,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").trim();
    }
    static JSONArray rows(JSONObject owner) {
        JSONArray list=owner.optJSONArray(KEY);
        return list==null?new JSONArray():list;
    }
    JSONArray search(String term) throws JSONException {
        check();
        String q=folded(term);
        JSONArray list=rows(owner), result=new JSONArray();
        for(int i=list.length()-1;i>=0;i--) {
            JSONObject item=list.getJSONObject(i);
            if(q.isEmpty() || folded(item.getString("label")+" "+item.getString("text")).contains(q))
                result.put(new JSONObject(item.toString()));
        }
        return result;
    }
    private int find(String id) throws JSONException {
        check();
        JSONArray list=rows(owner);
        for(int i=0;i<list.length();i++) if(list.getJSONObject(i).getString("id").equals(id)) return i;
        throw new IllegalArgumentException("Unknown memory");
    }
    private void unique(String id,String label,String text) throws JSONException {
        JSONArray list=rows(owner);
        String key=folded(label),value=folded(text);
        for(int i=0;i<list.length();i++) {
            JSONObject row=list.getJSONObject(i);
            if(row.getString("id").equals(id)) continue;
            if(folded(row.getString("text")).equals(value)) throw new IllegalArgumentException("Duplicate memory");
            if(folded(row.getString("label")).equals(key)) throw new IllegalArgumentException("Conflicting label");
        }
    }
    String add(Category category,String label,String text,String source) throws JSONException {
        check();
        JSONArray list=rows(owner);
        if(list.length()>=MAX) throw new IllegalStateException("Memory limit");
        label=clean(label,64,false); text=clean(text,1024,false);
        unique("",label,text);
        String id=UUID.randomUUID().toString();
        list.put(new JSONObject().put("id",id).put("category",category.name()).put("label",label).put("text",text)
                .put("source",clean(source,128,false)).put("created",System.currentTimeMillis())
                .put("revision",1).put("enabled",true));
        owner.put(KEY,list);
        save.run();
        return id;
    }
    void revise(String id,int revision,Category category,String label,String text,boolean enabled) throws JSONException {
        int index=find(id);
        JSONObject old=rows(owner).getJSONObject(index);
        if(old.getInt("revision")!=revision) throw new IllegalStateException("Stale revision");
        label=clean(label,64,false); text=clean(text,1024,false);
        unique(id,label,text);
        JSONObject next=new JSONObject(old.toString());
        JSONArray history=next.optJSONArray("revisions");
        if(history==null) history=new JSONArray();
        history.put(new JSONObject(old,new String[]{"revision","category","label","text","enabled","updated"}));
        while(history.length()>5) history.remove(0);
        next.put("category",category.name()).put("label",label).put("text",text).put("enabled",enabled)
                .put("revision",revision+1).put("updated",System.currentTimeMillis()).put("revisions",history);
        rows(owner).put(index,next);
        save.run();
    }
    void delete(String id,int revision) throws JSONException {
        int index=find(id);
        if(rows(owner).getJSONObject(index).getInt("revision")!=revision) throw new IllegalStateException("Stale revision");
        rows(owner).remove(index);
        save.run();
    }

    static final class Selection {
        private final Set<String> labels=new HashSet<>();
        final JSONArray used=new JSONArray();
        final StringBuilder data=new StringBuilder();
        int bytes, skipped;
        void include(JSONObject owner,String scope) throws JSONException {
            JSONArray entries=rows(owner);
            for(int i=entries.length()-1;i>=0;i--) {
                JSONObject row=entries.getJSONObject(i);
                if(!row.getBoolean("enabled")) continue;
                String label=row.getString("label");
                // 同名时优先范围更小的偏好，即便该条超出预算也不能恢复被遮蔽的旧值。
                if(!labels.add(folded(label))) { skipped++; continue; }
                String line=new JSONObject(row,new String[]{"category","label","text"}).toString()+"\n";
                int n=line.getBytes(StandardCharsets.UTF_8).length;
                if(n>MAX_BYTES-bytes) { skipped++; continue; }
                bytes+=n; data.append(line);
                used.put(new JSONObject(row,new String[]{"id","label","revision"}).put("scope",scope));
            }
        }
    }
}
