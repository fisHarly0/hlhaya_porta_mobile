package com.hlhaya.porta;
import org.json.*;
final class HistoryViewChecks {
    private static void verify(boolean ok,String detail) { if(!ok) throw new AssertionError(detail); }
    static void run(SmokeTest test,Vault vault) throws Exception {
        vault.save(HistoryChecks.sample());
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
