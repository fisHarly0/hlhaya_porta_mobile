package com.hlhaya.porta;

import org.json.*;
import java.util.List;
import java.util.regex.Pattern;

final class HistoryChecks {
    private static void verify(boolean ok,String detail) {
        if(!ok) throw new AssertionError(detail);
    }
    static void context(ChatBook loaded,JSONArray h) throws Exception {
        for(int i=0;i<12;i++) loaded.complete(0,"q"+i,"a"+i);
        loaded.messages(0).getJSONObject(26).put("title","private");
        JSONObject request=Relay.payload("model",loaded.messages(0),"final",true);
        verify(request.getBoolean("stream") && !request.toString().contains("private"),"metadata");
        verify(request.getJSONArray("messages").length()==21,"window");
        verify(request.getJSONArray("messages").getJSONObject(0).getString("content").equals("q2"),"pairs");
        verify(!Relay.payload("model",h,"one",false).getBoolean("stream"),"stream");
        JSONObject fixture=sample();
        ChatBook book=new ChatBook(fixture);
        book.draft(0,"记录草稿");
        book.togglePin(0);
        book.toggleArchive(0);
        book=new ChatBook(new JSONObject(fixture.toString()));
        verify(book.list(false,null).isEmpty() && book.archiveCount()==1,"archive");
        verify(book.list(false,true,null,24).get(0).index==0 && book.pinned(0),"load");
        Pattern keyword=Pattern.compile("记录");
        List<ChatBook.Hit> hits=book.list(false,keyword);
        verify(hits.size()==41 && hits.get(0).line==-1 && hits.get(1).line==79 &&
            hits.get(40).line==1 && hits.get(1).preview.contains("记录40"),"message links");
        verify(book.list(false,false,keyword,25).size()==25,"bounded results");
        verify(book.list(false,Pattern.compile("private-note")).isEmpty(),"thought leak");
        book.trash(0,true);
        verify(book.list(false,keyword).isEmpty() && book.archiveCount()==0,"trash");
        book.trash(0,false);
        verify(book.archived(0) && book.draft(0).equals("记录草稿"),"restore");
        book.toggleArchive(0);
        verify(book.list(false,null).size()==1 && ChatBook.canContinue(book.messages(0)),"turn 41");
        for(int i=40;i<400;i++) book.complete(0,"q","a");
        verify(!ChatBook.canContinue(book.messages(0)),"turn budget");
        JSONArray huge=new JSONArray();
        JSONObject line=Relay.message("assistant",new String(new char[64000]));
        for(int i=0;i<80;i++) huge.put(line);
        verify(!ChatBook.canContinue(huge),"storage budget");
    }
    private static JSONObject sample() throws Exception {
        JSONObject root=new JSONObject().put("intro",false).put("active",0).put("model","fixture")
            .put("base","https://porta.invalid/v1").put("key","fixture-only");
        ChatBook book=new ChatBook(root);
        for(int i=1;i<=40;i++) book.complete(0,"Q"+i,"记录"+i);
        book.messages(0).getJSONObject(77).put(Thought.SUMMARY,"private-note");
        return root;
    }
    static void run(SmokeTest test,Vault vault) throws Exception {
        vault.save(sample());
        MainActivity app=test.launch();
        test.visible(app,"消息内容");
        test.ui(()->{
            test.edit(app,"消息内容","Q41");
            test.click(app,"发送");
        });
        test.visible(app,"received");
        test.visible(app,"发送");
        JSONArray sent=new JSONObject(SmokeTest.body).getJSONArray("messages");
        verify(SmokeTest.posts==1 && sent.length()==21 && !sent.toString().contains("private-note")
            && sent.getJSONObject(0).getString("content").equals("Q31"),"payload");
        verify(new ChatBook(vault.load()).messages(0).length()==82,"saved");
        test.ui(()->{
            test.click(app,"历史对话");
            test.edit(app,"搜索对话","记录");
            test.click(app,"更多匹配消息");
            test.click(app,"Q1");
        });
        test.visible(app,"记录40");
        test.ui(app::finish);
    }
}
