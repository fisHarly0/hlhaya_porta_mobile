package com.hlhaya.porta;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import org.json.*;

/** 默认 PORTA1，仅在明确选择全部回答后写 PORTA2。两种格式都按白名单构造。 */
final class ChatArchive {
    static final int MAX=4194304;
    private static final byte[] MAGIC="PORTA1".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] FULL="PORTA2".getBytes(StandardCharsets.US_ASCII);
    private static final SecureRandom RNG=new SecureRandom();
    private static String b64(byte[] bytes) { return Base64.getEncoder().encodeToString(bytes); }
    static String code() {
        byte[] key=new byte[32];
        RNG.nextBytes(key);
        return b64(key);
    }
    static String scope(boolean official,String base,String key) throws Exception {
        if(key.isEmpty() || base.isEmpty()) throw new IOException();
        String id=(official?"official":"local")+"\n"+base.replaceFirst("/+$","")+"\n"+key;
        return b64(MessageDigest.getInstance("SHA-256").digest(id.getBytes(StandardCharsets.UTF_8)));
    }
    private static Cipher cipher(String code,byte[] nonce,int mode,byte[] magic) throws Exception {
        if(code.length()!=44) throw new IOException();
        byte[] key=Base64.getDecoder().decode(code);
        if(key.length!=32 || !b64(key).equals(code)) throw new IOException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));
        c.updateAAD(magic);
        return c;
    }
    private static JSONArray lines(ChatBook book,int i) {
        JSONArray out=new JSONArray();
        for(int j=0;j<book.messages(i).length();j++) out.put(book.body(i,j));
        return out;
    }
    static final class Limit extends IOException {}
    static final class Empty extends IOException {}
    static final class DifferentSpace extends IOException {}
    private static String string(Object obj,int max) throws IOException {
        if(!(obj instanceof String) || ((String)obj).length()>max) throw new IOException();
        return (String)obj;
    }
    private static void validate(JSONArray lines) throws IOException {
        if(lines.length()==0 || lines.length()>800 || lines.length()%2!=0) throw new IOException();
        for(int i=0;i<lines.length();i++) {
            if(string(lines.opt(i),i%2==0?16100:128000).trim().isEmpty()) throw new IOException();
        }
    }
    // 每个助手位置放一条旁表记录，当前显示的正文仅保留在 lines 中。
    private static JSONArray variants(JSONArray messages) throws Exception {
        JSONArray result=new JSONArray();
        for(int j=1;j<messages.length();j+=2) {
            JSONObject current=messages.getJSONObject(j);
            JSONArray rest=current.has("otherAnswers")?current.getJSONArray("otherAnswers"):new JSONArray();
            JSONArray texts=new JSONArray();
            for(int n=0;n<rest.length();n++) texts.put(string(rest.getJSONObject(n).get("content"),128000));
            result.put(new JSONObject().put("selected",current.has("answerIndex")?current.get("answerIndex"):0)
                    .put("others",texts));
        }
        return result;
    }
    private static long checkVariants(JSONArray versions,int pairs) throws Exception {
        if(versions.length()!=pairs) throw new IOException();
        long size=0;
        for(int i=0;i<pairs;i++) {
            JSONObject variant=versions.getJSONObject(i);
            JSONArray rest=variant.getJSONArray("others");
            Object index=variant.get("selected");
            if(!(index instanceof Number) || ((Number)index).doubleValue()!=((Number)index).intValue() ||
                    ((Number)index).intValue()<0 || ((Number)index).intValue()>rest.length() ||
                    rest.length()>=AnswerVersions.LIMIT) throw new IOException();
            for(int n=0;n<rest.length();n++) {
                String value=string(rest.get(n),128000);
                if(value.trim().isEmpty()) throw new IOException();
                size+=value.length();
            }
        }
        return size;
    }
    private static void apply(JSONObject message,JSONObject variant) throws Exception {
        JSONArray texts=variant.getJSONArray("others");
        if(texts.length()==0) return;
        JSONArray other=new JSONArray();
        for(int i=0;i<texts.length();i++) other.put(Relay.message("assistant",texts.getString(i)));
        message.put("otherAnswers",other).put("answerIndex",variant.getInt("selected"));
    }
    private static String identity(JSONArray lines,JSONArray versions,String title) throws JSONException {
        if(versions==null) return lines.toString();
        JSONArray key=new JSONArray().put(title).put(lines);
        for(int i=0;i<versions.length();i++) {
            JSONObject row=versions.getJSONObject(i);
            key.put(row.getInt("selected")).put(row.getJSONArray("others"));
        }
        return key.toString();
    }
    static byte[] export(ChatBook book,String scope,String code) throws Exception {
        return export(book,scope,code,false);
    }
    static byte[] export(ChatBook book,String scope,String code,boolean allVersions) throws Exception {
        JSONObject root=new JSONObject().put("scope",scope).put("chats",entries(book,allVersions,null));
        return seal(root,code,allVersions?FULL:MAGIC);
    }
    static JSONArray entries(ChatBook book,boolean allVersions,String project) throws Exception {
        JSONArray entries=new JSONArray();
        int count=0;
        long chars=0;
        for(int i=0;i<book.size();i++) {
            if(project!=null && !project.equals(book.details.getJSONObject(i).opt("project"))) continue;
            if(book.trash(i) || book.messages(i).length()==0) continue;
            JSONArray lines=lines(book,i);
            validate(lines);
            for(int j=0;j<lines.length();j++) {
                String role=j%2==0?"user":"assistant";
                if(!role.equals(book.messages(i).getJSONObject(j).get("role"))) throw new IOException();
            }
            for(int j=0;j<lines.length();j++) chars+=lines.getString(j).length();
            JSONArray versions=allVersions?variants(book.messages(i)):null;
            if(allVersions) chars+=checkVariants(versions,lines.length()/2);
            count+=lines.length();
            if(chars>MAX || count>20000 || entries.length()>=ChatBook.LIMIT) throw new Limit();
            String name=string(book.details.getJSONObject(i).optString("name",""),1024);
            entries.put(new JSONObject().put("versions",versions).put("lines",lines).put("title",name).put("pin",book.pinned(i))
                    .put("archived",book.archived(i)).put("time",book.time(i)));
        }
        if(entries.length()==0) throw new Empty();
        return entries;
    }
    static byte[] seal(JSONObject root,String code,byte[] magic) throws Exception {
        byte[] data=root.toString().getBytes(StandardCharsets.UTF_8);
        if(data.length>MAX-34) throw new Limit();
        byte[] nonce=new byte[12];
        RNG.nextBytes(nonce);
        byte[] sealed=cipher(code,nonce,Cipher.ENCRYPT_MODE,magic).doFinal(data);
        return ByteBuffer.allocate(data.length+34).put(magic).put(nonce).put(sealed).array();
    }
    static ChatBook restore(byte[] file,String scope,String code,ChatBook existing) throws Exception {
        if(file.length<=34 || file.length>MAX) throw new IOException();
        byte[] magic=Arrays.copyOf(file,6);
        boolean allVersions=Arrays.equals(FULL,magic);
        if(!allVersions && !Arrays.equals(MAGIC,magic)) throw new IOException();
        return decode(unseal(file,scope,code,magic).getJSONArray("chats"),existing,allVersions);
    }
    static JSONObject unseal(byte[] file,String scope,String code,byte[] magic) throws Exception {
        if(file.length<=34 || file.length>MAX || !Arrays.equals(magic,Arrays.copyOf(file,6))) throw new IOException();
        byte[] clear=cipher(code,Arrays.copyOfRange(file,6,18),Cipher.DECRYPT_MODE,magic).doFinal(file,18,file.length-18);
        JSONObject root=new JSONObject(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(clear)).toString());
        if(!scope.equals(root.get("scope"))) throw new DifferentSpace();
        return root;
    }
    static ChatBook decode(JSONArray rows,ChatBook existing,boolean allVersions) throws Exception {
        if(rows.length()==0 || rows.length()>ChatBook.LIMIT) throw new IOException();
        Map<String,Integer> known=new HashMap<>();
        for(int i=0;i<existing.size();i++) {
            String key=identity(lines(existing,i),allVersions?variants(existing.messages(i)):null,
                    existing.details.getJSONObject(i).optString("name",""));
            known.put(key,known.getOrDefault(key,0)+1);
        }
        ChatBook additions=new ChatBook(new JSONObject());
        int count=0;
        for(int i=0;i<rows.length();i++) {
            JSONObject row=rows.getJSONObject(i);
            JSONArray lines=row.getJSONArray("lines");
            validate(lines);
            count+=lines.length();
            if(count>20000) throw new Limit();
            String name=string(row.get("title"),1024);
            Object time=row.get("time");
            if(!(time instanceof Number) || ((Number)time).doubleValue()!=((Number)time).longValue() ||
                    ((Number)time).longValue()<0 || ((Number)time).longValue()>253402300799999L ||
                    !(row.get("pin") instanceof Boolean) || !(row.get("archived") instanceof Boolean)) throw new IOException();
            if(!allVersions && row.has("versions")) throw new IOException();
            JSONArray versions=allVersions?row.getJSONArray("versions"):null;
            if(allVersions) checkVariants(versions,lines.length()/2);
            // PORTA2 保存同名同文分支的数量。重复导入不增加副本。
            String key=identity(lines,versions,name);
            int copies=known.getOrDefault(key,0);
            if(copies>0) {
                if(allVersions) known.put(key,copies-1);
                continue;
            }
            if(!allVersions) known.put(key,1);
            JSONArray messages=new JSONArray();
            for(int j=0;j<lines.length();j++) {
                JSONObject message=Relay.message(j%2==0?"user":"assistant",lines.getString(j));
                if(allVersions && j%2==1) apply(message,versions.getJSONObject(j/2));
                messages.put(message);
            }
            additions.chats.put(messages);
            additions.details.put(new JSONObject().put("name",name).put("pin",row.getBoolean("pin"))
                    .put("archived",row.getBoolean("archived")).put("updated",row.getLong("time")));
        }
        if(existing.size()+additions.size()>ChatBook.LIMIT) throw new Limit();
        return additions;
    }

    static int append(ChatBook target,ChatBook additions,int selected) {
        boolean blank=selected==target.size();
        if(target.size()+additions.size()>ChatBook.LIMIT) throw new IllegalStateException();
        for(int i=0;i<additions.size();i++) {
            target.chats.put(additions.messages(i));
            target.details.put(additions.details.optJSONObject(i));
        }
        return blank?target.size():selected;
    }
}
