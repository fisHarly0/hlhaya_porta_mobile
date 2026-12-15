package com.hlhaya.porta;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.json.*;

public final class ArchiveChecks {
    private static int count;
    interface Action { void run() throws Exception; }
    static void check(boolean good) {
        if(!good) throw new AssertionError("archive check "+count);
        count++;
    }
    static void denied(Action action) throws Exception {
        try { action.run(); throw new AssertionError("invalid input accepted"); }
        catch(IOException | GeneralSecurityException | JSONException | IllegalArgumentException expected) { count++; }
    }
    public static void main(String[] args) throws Exception {
        run();
        System.out.println("PASS "+count+" mobile archive and photo checks");
    }
    static void run() throws Exception {
        String id=ChatArchive.scope(false,"https://porta.invalid/v1/","fake-secret");
        // 由独立实现生成的虚构样本，参数见 shared/transfer.json。
        byte[] sample=Base64.getDecoder().decode(
                "UE9SVEExGBgYGBgYGBgYGBgYPS4By41+iwVc6OFn5EdcwrHaZJwuFoWckvk477nOQGobbhwug895AttLbcgMHOOQ7WTXjSsw40rlQxzZwW5Xa4lRXSvdk0vcM8G0zduGVmJSq3FqgNGmuPNT3jXjp/QrvramuOwtxepD1wS4x28nJncqboLfItGov7/JqEzW2qn5pIzOnRz24WwSzETg/ZsljyHVnlSv2j7sXE5gGNcaNACMY/21+i1oRigfvw==");
        ChatBook imported=ChatArchive.restore(sample,id,"DQ0NDQ0NDQ0NDQ0NDQ0NDQ0NDQ0NDQ0NDQ0NDQ0NDQ0=",new ChatBook(new JSONObject()));
        check(imported.size()==1 && imported.title(0).equals("春天") && imported.archived(0));
        check(imported.body(0,1).equals("二") && imported.time(0)==1725955409000L);
        String key=ChatArchive.code();
        JSONObject state=new JSONObject().put("key","fake-secret").put("ledger","private-ledger");
        ChatBook book=new ChatBook(state);
        denied(()->ChatArchive.export(book,id,key));
        book.complete(0,"[图片] 你好","答案");
        book.messages(0).getJSONObject(1).put("thinking","private-note");
        book.draft(0,"hidden-draft");
        book.rename(0,"标题");
        book.toggleArchive(0); book.togglePin(0);
        book.complete(1,"deleted-question","deleted-answer"); book.trash(1,true);
        String jpeg="data:image/jpeg;base64,YWJj";
        JSONArray messages=Relay.payload("demo",book.messages(0),"看图",true,jpeg).getJSONArray("messages");
        check(messages.length()==3 && !messages.toString().contains("private-note"));
        JSONArray parts=messages.getJSONObject(2).getJSONArray("content");
        check(parts.getJSONObject(0).getString("text").equals("看图"));
        check(parts.getJSONObject(1).getJSONObject("image_url").getString("url").equals(jpeg));
        check(!Relay.payload("demo",book.messages(0),"继续",false).toString().contains("image_url"));
        check(!state.toString().contains("base64"));
        byte[] bytes=ChatArchive.export(book,id,key);
        check(!Arrays.equals(bytes,ChatArchive.export(book,id,key)));
        // 独立解析公共封装，防止读写端同时改错仍能往返。
        Cipher decrypt=Cipher.getInstance("AES/GCM/NoPadding");
        decrypt.init(Cipher.DECRYPT_MODE,new SecretKeySpec(Base64.getDecoder().decode(key),"AES"),
                new GCMParameterSpec(128,Arrays.copyOfRange(bytes,6,18)));
        decrypt.updateAAD("PORTA1".getBytes(StandardCharsets.US_ASCII));
        String plain=new String(decrypt.doFinal(bytes,18,bytes.length-18),StandardCharsets.UTF_8);
        for(String hidden:new String[]{"fake-secret","private-","hidden-","deleted-","base64"}) check(!plain.contains(hidden));
        check(new JSONObject(plain).getJSONArray("chats").getJSONObject(0).getJSONArray("lines").length()==2);
        byte[] changed=bytes.clone(); changed[changed.length-1]^=1;
        ChatBook target=new ChatBook(new JSONObject());
        target.draft(0,"未发");
        denied(()->ChatArchive.restore(changed,id,key,target));
        denied(()->ChatArchive.restore(bytes,id,ChatArchive.code(),target));
        denied(()->ChatArchive.restore(bytes,ChatArchive.scope(true,"https://porta.invalid/v1","fake-secret"),key,target));
        denied(()->ChatArchive.restore(bytes,ChatArchive.scope(false,"https://porta.invalid/v1","different"),key,target));
        denied(()->ChatArchive.restore(Arrays.copyOf(bytes,18),id,key,target));
        denied(()->PhotoData.bytes(new ByteArrayInputStream(bytes),bytes.length-1));
        ChatBook plan=ChatArchive.restore(bytes,id,key,target);
        check(target.size()==0 && plan.size()==1);
        int selected=ChatArchive.append(target,plan,0);
        check(selected==1 && target.draft(1).equals("未发") && target.draft(0).isEmpty());
        check(target.pinned(0) && target.archived(0) && target.title(0).equals("标题"));
        check(target.body(0,0).equals("[图片] 你好") && target.body(0,1).equals("答案"));
        check(ChatArchive.restore(bytes,id,key,target).size()==0);
        ChatBook full=new ChatBook(new JSONObject());
        for(int i=0;i<ChatBook.LIMIT;i++) full.complete(i,"other"+i,"ok");
        denied(()->ChatArchive.restore(bytes,id,key,full));
        check(full.size()==ChatBook.LIMIT);
        fullArchive(id);
    }

    private static void fullArchive(String scope) throws Exception {
        String sampleCode="JycnJycnJycnJycnJycnJycnJycnJycnJycnJycnJyc=";
        byte[] fixture=Base64.getDecoder().decode("UE9SVEEyTU1NTU1NTU1NTU1Ni1AhU7Sli2AFM1JfnnW1l0lnVZI/m0P6YHiVKwfO7zXOfON43aaDV39LgFWfUP8IUNyxVioVwKVwId6r9AO8joZNwlShDylgE4t43o5IHEgr6lFFecf+HM1FtJ5humKgBYxTuJKEBbU8T49y/A8I7KaDCVnLoN8f8RUGtHMHqjvEavnn5zCKPcgAJPRZU9byEJOfM6y3tsaboIG0Sgo8vdORAwOVLHv9sTM9uoDvz74wNV5mRsCDlN2n+kqCEFF8gCGXt94GyZBNqETOoa9WXYeCacHCDxzbmkMZCM5dcpcDXfusI2tY");
        ChatBook empty=new ChatBook(new JSONObject());
        ChatBook sample=ChatArchive.restore(fixture,scope,sampleCode,empty);
        AnswerVersions versions=new AnswerVersions(sample,0,1,false);
        check(versions.selected==1 && sample.body(0,1).equals("中间") && versions.answers.size()==3);
        check(versions.answers.get(0).text.equals("初答") && versions.answers.get(2).text.equals("末答🌱"));
        versions.select(2);
        check(sample.body(0,1).equals("末答🌱"));
        sample.draft(0,"hidden-draft");
        sample.extended(0,true);
        sample.messages(0).getJSONObject(1).put(Thought.SUMMARY,"hidden-note");
        sample.messages(0).getJSONObject(1).getJSONArray("otherAnswers").getJSONObject(0).put(Thought.DETAIL,"hidden-reason");
        sample.complete(0,"后续问题","后续回答");
        for(int i=0;i<2;i++) new AnswerVersions(sample,0,1,false).select(0);
        sample.complete(3,"deleted","deleted"); sample.trash(3,true);
        String code=ChatArchive.code();
        byte[] full=ChatArchive.export(sample,scope,code,true);
        check(new String(full,0,6,StandardCharsets.US_ASCII).equals("PORTA2"));
        check(!Arrays.equals(full,ChatArchive.export(sample,scope,code,true)));
        Cipher decrypt=Cipher.getInstance("AES/GCM/NoPadding");
        decrypt.init(Cipher.DECRYPT_MODE,new SecretKeySpec(Base64.getDecoder().decode(code),"AES"),
                new GCMParameterSpec(128,Arrays.copyOfRange(full,6,18)));
        decrypt.updateAAD("PORTA2".getBytes(StandardCharsets.US_ASCII));
        String clear=new String(decrypt.doFinal(full,18,full.length-18),StandardCharsets.UTF_8);
        check(!clear.contains("hidden-") && !clear.contains("deleted") && !clear.contains("extendedContext"));
        ChatBook migrated=ChatArchive.restore(full,scope,code,empty);
        check(migrated.size()==3 && !migrated.extended(0) && migrated.draft(0).isEmpty());
        check(new AnswerVersions(migrated,0,1,false).selected==2 && migrated.body(0,3).equals("后续回答"));
        check(migrated.messages(1).length()==2 && migrated.body(1,1).equals("初答") && migrated.body(2,1).equals("初答"));
        check(ChatArchive.restore(full,scope,code,migrated).size()==0);
        ChatBook v1=ChatArchive.restore(ChatArchive.export(sample,scope,code),scope,code,empty);
        check(new AnswerVersions(v1,0,1,false).answers.size()==1 && v1.size()==2);
        check(ChatArchive.restore(full,scope,code,v1).size()==3);
        denied(()->ChatArchive.restore(full,"wrong",code,empty));
        denied(()->ChatArchive.restore(full,scope,ChatArchive.code(),empty));
        byte[] switched=full.clone(); switched[5]='1';
        denied(()->ChatArchive.restore(switched,scope,code,empty));
        // 身份验证通过也要逐行校验，不能只检查文件头或只校验待追加的新对话。
        for(Object index:new Object[]{-1,3,"1",1.5,true}) {
            JSONObject corrupt=new JSONObject(clear);
            corrupt.getJSONArray("chats").getJSONObject(1).getJSONArray("versions").getJSONObject(0).put("selected",index);
            Cipher encrypt=Cipher.getInstance("AES/GCM/NoPadding");
            encrypt.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(Base64.getDecoder().decode(code),"AES"));
            encrypt.updateAAD("PORTA2".getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream file=new ByteArrayOutputStream();
            file.write("PORTA2".getBytes(StandardCharsets.US_ASCII)); file.write(encrypt.getIV());
            file.write(encrypt.doFinal(corrupt.toString().getBytes(StandardCharsets.UTF_8)));
            denied(()->ChatArchive.restore(file.toByteArray(),scope,code,migrated));
        }
        check(migrated.size()==3 && empty.size()==0);
        sample.messages(0).getJSONObject(1).put("answerIndex",4);
        denied(()->ChatArchive.export(sample,scope,code,true));
    }
}
