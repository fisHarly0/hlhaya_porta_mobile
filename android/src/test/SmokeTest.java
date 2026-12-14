package com.hlhaya.porta;

import android.app.Instrumentation;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.io.*;
import java.net.*;
import java.security.cert.Certificate;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONObject;

/** 独立测试包内拦截 HTTPS，既不访问公网，也不在可交付包留下测试入口。 */
public final class SmokeTest extends Instrumentation {
    private String step;
    private int checks;
    private boolean preview;
    private int reading;
    private static volatile boolean playback;
    private static volatile String body;
    private static volatile int posts;

    @Override public void onCreate(Bundle b) { super.onCreate(b); preview = b != null && "1".equals(b.getString("preview")); reading=b==null?0:Integer.parseInt(b.getString("reader","0")); start(); }
    private static class Local extends HttpsURLConnection {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Local(URL url){ super(url); }
        @Override public void connect(){}
        private volatile boolean closed;
        @Override public void disconnect(){ closed=true; }
        @Override public boolean usingProxy(){ return false; }
        @Override public String getCipherSuite(){return "fixture";}
        @Override public Certificate[] getLocalCertificates(){return null;}
        @Override public Certificate[] getServerCertificates(){return null;}
        @Override public OutputStream getOutputStream(){return bytes;}
        @Override public int getResponseCode(){
            if("api.hlhaya.cn".equals(url.getHost()) && !getInstanceFollowRedirects()) {
                if(!getRequestProperty("Authorization").matches("Bearer mock-[ABCD]")) return 401;
                if(url.getPath().endsWith("/usage") && getRequestProperty("Authorization").endsWith("-C")) return 503;
                if(url.getPath().endsWith("/usage") && getRequestProperty("Authorization").endsWith("-D")) return 403;
                if(url.getPath().endsWith("/usage") && !url.getQuery().contains("days=90")) return 400;
                if(url.getPath().endsWith("/completions")) { posts++; body=bytes.toString(); }
                return 200;
            }
            if (!"porta.invalid".equals(url.getHost()) || getInstanceFollowRedirects() ||
                    !"Bearer fixture-only".equals(getRequestProperty("Authorization"))) return 401;
            if (url.getPath().equals("/v1/chat/completions")) {
                posts++;
                body = bytes.toString();
                if (body.contains("fail-case")) return 429;
            }
            return 200;
        }
        @Override public String getContentType() {
            return url.getPath().equals("/v1/chat/completions") && (playback || body.contains("second")) ?
                    "text/event-stream; charset=utf-8" : "application/json";
        }
        @Override public InputStream getInputStream() throws IOException {
            String data;
            switch(url.getPath()) {
                case "/v1/models": data = "{\"data\":[{\"id\":\"test-a\"},{\"id\":\"test-a\"}]}"; break;
                case "/v1/usage": data = "{\"balance\":12.5,\"unit\":\"USD\"}"; break;
                case "/v1/chat/completions": data = "{\"choices\":[{\"message\":{\"reasoning_content\":\"fixture detail\",\"content\":\"received\"}}]}"; break;
                default: throw new IOException();
            }
            if("api.hlhaya.cn".equals(url.getHost()) && url.getPath().endsWith("/usage")) {
                try {
                    boolean a=getRequestProperty("Authorization").equals("Bearer mock-A");
                    JSONArray days=new JSONArray();
                    int sum=0;
                    for(int i=0;i<90;i++) {
                        int n=(i*13+9)%23;
                        if(n<8) continue;
                        sum+=n;
                        days.put(new JSONObject().put("date",Spaces.today().minusDays(i).toString())
                            .put("requests",n).put("total_tokens",n*524).put("actual_cost",n*0.01));
                    }
                    JSONObject total=new JSONObject().put("requests",sum).put("total_tokens",sum*524)
                            .put("actual_cost",sum*0.01).put("model","test-a");
                    data=a?new JSONObject().put("balance",18.5).put("mode","unrestricted")
                            .put("daily_usage",days).put("usage",new JSONObject().put("total",total))
                            .put("model_stats",new JSONArray().put(total)).toString():
                            "{\"mode\":\"quota_limited\",\"remaining\":0,\"status\":\"active\"}";
                } catch(Exception e) { throw new IOException(); }
            }
            if(playback && url.getPath().endsWith("/completions")) return ThoughtChecks.replayStream();
            if(url.getPath().endsWith("/completions") && (body.contains("stop-case") || body.contains("note-case"))) {
                String part=body.contains("note-case")?
                        delta("未完成摘要").replace("\"content\"","\"reasoning_summary\""):delta("partial text");
                return new ByteArrayInputStream(part.getBytes("UTF-8")) {
                    @Override public int read(byte[] b,int off,int len) {
                        if(available()==0) {
                            for(int i=0;i<400 && !closed;i++) {
                                try {Thread.sleep(35);} catch(InterruptedException e) {return -1;}
                            }
                            return -1;
                        }
                        return super.read(b,off,len);
                    }
                };
            }
            if(getContentType().startsWith("text/event-stream"))
                data=delta("stream ")+delta("received")+"data: [DONE]\n\n";
            return new ByteArrayInputStream(data.getBytes("UTF-8"));
        }
    }

    private static String delta(String piece) {
        return "data: {\"choices\":[{\"delta\":{\"content\":"+JSONObject.quote(piece)+"}}]}\r\n\r\n";
    }
    private static ByteArrayInputStream bytes(String text) throws Exception {
        return new ByteArrayInputStream(text.getBytes("UTF-8"));
    }
    private void libraryAndStreams() throws Exception {
        step="legacy history";
        JSONObject legacy=new JSONObject();
        JSONArray h=new JSONArray().put(Relay.message("user","start")).put(Relay.message("assistant","reply"));
        legacy.put("chats",new JSONArray().put(h));
        ChatBook book=new ChatBook(legacy);
        check(book.active()==0 && book.title(0).equals("start") && book.time(0)==0);
        book.draft(0,"unsent");
        book.complete(1,"晴天","今天来散步");
        book.complete(1,"second","go");
        book.draft(1,"on hold");
        book.draft(2,"new chat draft");
        check(book.list(false,null).get(0).index==1);
        book.togglePin(0); book.rename(0,"收藏");
        check(book.list(false,null).get(0).index==0 && book.group(0).equals("置顶"));
        check(book.list(false,java.util.regex.Pattern.compile("收藏")).size()==1);
        check(book.list(false,java.util.regex.Pattern.compile("散步")).get(0).line==1);
        book.trash(0,true);
        check(book.trashCount()==1 && book.active()==book.size());
        check(book.list(false,java.util.regex.Pattern.compile("unsent")).isEmpty());
        check(book.list(true,null).get(0).index==0);
        book.trash(0,false);
        ChatBook loaded=new ChatBook(new JSONObject(legacy.toString()));
        check(loaded.pinned(0) && loaded.draft(0).equals("unsent") && loaded.title(0).equals("收藏"));
        int branch=loaded.branch(1,2);
        check(loaded.messages(branch).length()==2 && loaded.draft(branch).equals("second"));
        check(loaded.messages(1).length()==4 && loaded.draft(1).equals("on hold"));
        check(loaded.draft(loaded.size()).equals("new chat draft"));
        check(loaded.erase(0,branch)==1 && loaded.draft(1).equals("second") && loaded.draft(0).equals("on hold"));
        check(loaded.draft(loaded.size()).equals("new chat draft"));
        step="context boundary";
        for(int i=0;i<12;i++) loaded.complete(0,"q"+i,"a"+i);
        loaded.messages(0).getJSONObject(26).put("title","private");
        JSONObject request=Relay.payload("model",loaded.messages(0),"final",true);
        check(request.getBoolean("stream") && !request.toString().contains("private"));
        check(request.getJSONArray("messages").length()==21);
        check(request.getJSONArray("messages").getJSONObject(0).getString("content").equals("q2"));
        check(!Relay.payload("model",h,"one",false).getBoolean("stream"));
        step="safe local files";
        check(ChatFiles.read(bytes("\ufeff台北\n散步")).equals("台北\n散步"));
        for(String bad:new String[]{"\0abc","  ",new String(new char[8001]).replace('\0','a')}) {
            try{ChatFiles.read(bytes(bad));check(false);} catch(IOException expected){checks++;}
        }
        String md=ChatFiles.markdown("文档",loaded.messages(0));
        check(md.contains("## 我\n\n晴天") && md.contains("## Porta\n\n今天来散步"));
        check(!md.contains("private") && !md.contains("on hold"));
        loaded.complete(0,"question","**important**");
        check(loaded.list(false,java.util.regex.Pattern.compile("important")).get(0).preview.equals("important"));
        step="event stream";
        StringBuilder visible=new StringBuilder();
        String events="\ufeff: connected\r\n\r\n"+delta("你")+delta("好🌱")+
            "data: {\"choices\":[]}\n\ndata: [DONE]\n\n";
        Relay session=new Relay();
        JSONObject result=session.events(bytes(events),visible::append);
        check(visible.toString().startsWith("你"));
        check(Relay.answer(result).equals("你好🌱"));
        check(Relay.answer(session.events(bytes(delta("ok")+"data: {\"choices\":[{\"finish_reason\":\"stop\"}]}\n\n"),null)).equals("ok"));
        for(String broken : new String[]{delta("cut"),delta("cut")+"data: {\"error\":{}}\n\n","data: [DONE]\n\n"}) {
            try { Relay.answer(session.events(bytes(broken),null)); check(false); } catch(Relay.Problem expected) {checks++;}
        }
        session.stop();
        try { session.events(bytes(events),null); check(false); }
        catch(InterruptedIOException|InterruptedException expected) {checks++;}
    }

    private void check(boolean ok) {
        if (!ok) throw new AssertionError(step);
        checks++;
    }
    private View find(View root,String id) {
        if (id.contentEquals(root.getContentDescription() == null ? "" : root.getContentDescription()) ||
                root instanceof TextView && !id.equals("个人密钥") && !id.equals("API Key") && !id.equals("服务地址") &&
                !id.equals("模型 ID") && id.contentEquals(((TextView) root).getText())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i=0;i<g.getChildCount();i++) {
                View result = find(g.getChildAt(i),id);
                if (result != null) return result;
            }
        }
        return null;
    }
    private MainActivity launch() {
        Intent intent = new Intent(getTargetContext(),MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return (MainActivity) startActivitySync(intent);
    }
    private void click(MainActivity app, String value) {
        View v = find(app.getWindow().getDecorView(),value);
        while(v != null && !v.isClickable()) v = (View) v.getParent();
        check(v != null);
        v.performClick();
    }
    private void edit(MainActivity app, String name, String value) {
        ((EditText) find(app.getWindow().getDecorView(),name)).setText(value);
    }
    private void ui(Runnable action) {
        Throwable[] issue = {null};
        runOnMainSync(() -> { try { action.run(); } catch(Throwable t) { issue[0]=t; } });
        if(issue[0] != null) throw new AssertionError(issue[0]);
    }
    private void visible(MainActivity app, String value) throws Exception {
        boolean[] found = {false};
        for(int i=0;i<100;i++) {
            ui(() -> found[0] = find(app.getWindow().getDecorView(),value)!=null);
            if(found[0]) break;
            Thread.sleep(100);
        }
        check(found[0]);
    }

    private void settle(MainActivity app) throws InterruptedException {
        boolean[] ready = {false};
        for (int i=0;i<120 && !ready[0];i++) {
            ui(() -> ready[0] = find(app.getWindow().getDecorView(),"跳过开场动画")==null);
            if (!ready[0]) Thread.sleep(60);
        }
        check(ready[0]);
        ui(() -> check(find(app.getWindow().getDecorView(),"消息内容").isShown()));
    }

    private void connect(MainActivity app,String id) {
        ui(()->{
            click(app,"历史对话"); click(app,"设置"); click(app,"个人记录");
            edit(app,"个人密钥","mock-"+id); click(app,"授权并查看");
        });
    }
    private void home(MainActivity app) {
        ui(()->{ click(app,"返回"); click(app,"返回"); });
    }
    private void exitSpace(MainActivity app) {
        ui(()->{ click(app,"历史对话"); click(app,"设置"); click(app,"退出授权"); });
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            step = "transport";
            URL.setURLStreamHandlerFactory(protocol -> !"https".equals(protocol) ? null : new URLStreamHandler(){
                protected URLConnection openConnection(URL url){return new Local(url);}
            });
            check(Relay.base("https://porta.invalid/v1/").equals("https://porta.invalid/v1"));
            for(String bad : new String[]{"http://porta.invalid","https://u:p@porta.invalid","https://porta.invalid/?token=x","file:///tmp"}) {
                try { Relay.base(bad); check(false); } catch (Relay.Problem e) { checks++; }
            }
            Relay relay = new Relay();
            check(Relay.models(relay.call("https://porta.invalid","fixture-only","models",null)).length == 1);
            check(Relay.usage(relay.call("https://porta.invalid","fixture-only","usage",null)).contains("12.5 USD"));
            check(Relay.usage(new JSONObject("{\"remaining\":0,\"mode\":\"quota_limited\"}")).contains("0"));
            check(Companion.command("approve","item-1","123456").equals("/approve item-1 123456"));
            try { Companion.command("pair","","12345"); check(false); } catch(Relay.Problem e) { checks++; }
            libraryAndStreams();
            step="thought fields";
            checks+=new ThoughtChecks().run();
            step = "readability";
            check(ReplyText.format("## 标题\n- **重点**").toString().equals("标题\n•  重点"));
            check(ReplyText.format("2 * 3 = 6").toString().equals("2 * 3 = 6"));
            check(ReplyText.format("```java\n**literal**\n```").toString().equals("**literal**"));
            step = "start";
            Vault vault = new Vault(getTargetContext());
            vault.clear();
            if(reading==9) {
                vault.save(new JSONObject().put("intro",false));
                MainActivity demo=launch(); visible(demo,"消息内容");
                connect(demo,"A"); visible(demo,"钱包余额  18.50 USD");
                Thread.sleep(45000); ui(demo::finish); finish(Activity.RESULT_OK,result); return;
            }
            if(reading>=6 && reading<=8) {
                step="frame probe";
                vault.save(new JSONObject().put("intro",false));
                MainActivity demo=launch();
                visible(demo,"消息内容");
                if(reading==8) result.putString("result",new ScrollChecks(this,demo).run());
                else {
                    Thread.sleep(650);
                    new FrameProbe(demo,this).run(reading==7);
                    result.putString("result","FRAMES PASS");
                }
                finish(Activity.RESULT_OK,result);
                return;
            }
            if(reading==5) {
                playback=true;
                JSONObject state=ReaderChecks.sample(1).put("key","fixture-only").put("base","https://porta.invalid/v1")
                        .put("active",3).put("compose",ReaderChecks.QUESTION);
                vault.save(state);
                MainActivity demo=launch();
                visible(demo,"发送"); Thread.sleep(1800);
                ui(()->click(demo,"发送"));
                visible(demo,"思考中");
                visible(demo,"复制公式"); visible(demo,"复制代码"); visible(demo,"发送");
                JSONObject saved=vault.load();
                check(posts==1 && new ChatBook(saved).body(3,1).equals(ReaderChecks.ANSWER));
                check(Thought.read(new ChatBook(saved).messages(3).getJSONObject(1)).text.equals(ThoughtChecks.SUMMARY));
                visible(demo,"展开思考摘要");
                Thread.sleep(1100);
                ui(()->click(demo,"展开思考摘要"));
                visible(demo,ThoughtChecks.SUMMARY);
                Thread.sleep(2400);
                ui(()->click(demo,"收起思考摘要"));
                Thread.sleep(1400);
                result.putString("result","PLAYBACK PASS");
                finish(Activity.RESULT_OK,result);
                return;
            }
            if(reading>0) {
                vault.save(ReaderChecks.sample(reading));
                result.putString("result","READER");
                finish(Activity.RESULT_OK,result);
                return;
            }
            if (preview) {
                // 使用独立包内的虚构内容验收排版，不写入用户安装的应用。
                JSONArray h = new JSONArray()
                    .put(Relay.message("user","周末想在台北散步，帮我挑一条轻松的路线。"))
                    .put(Relay.message("assistant","可以从**双连站**出发，沿着赤峰街慢慢走到**中山站**。这段路不长，巷子里有不少小店，累了也容易找到地方坐。\n\n如果你喜欢拍照，可以选傍晚出门，顺路到心中山线形公园看街灯亮起来。"))
                    .put(Relay.message("user","如果下雨呢？"))
                    .put(Relay.message("assistant","那就从中山站进**地下书街**，一路逛到双连。带一本想读的书，找家咖啡店歇一会儿，雨停了再去逛小巷。"));
                JSONObject fixture=new JSONObject().put("chats",new JSONArray().put(h)).put("model","Porta");
                ChatBook book=new ChatBook(fixture);
                long now=System.currentTimeMillis();
                book.rename(0,"台北散步，雨天也能走的路线");
                book.details.getJSONObject(0).put("updated",now);
                book.complete(1,"帮我写一封给未来的信","可以试着从今天的一个小瞬间写起。\n\n**给三年后的我**\n\n今晚下过一场雨，窗边那株薄荷终于长出了新的叶子。我在想，三年后的你，还会为这样的小事停下来吗？");
                book.rename(1,"给三年后的自己");
                book.togglePin(1);
                book.complete(2,"怎么用 Python 读取文本文件？","## 读取文本\n用 `pathlib` 可以直接拿到字符串。\n\n```python\nfrom pathlib import Path\n\nnotes = Path('notes.txt')\nprint(notes.read_text(encoding='utf-8'))\n```\n\n**注意**，编码需要与文件本身一致。如果只想逐行读取，可以用 `open()`。");
                book.rename(2,"Python 读取文本文件");
                book.details.getJSONObject(2).put("updated",now-86400000L);
                book.complete(3,"雨天适合听的歌","你喜欢器乐，还是有人声的歌？");
                book.rename(3,"雨天歌单");
                book.details.getJSONObject(3).put("updated",now-86400001L);
                book.draft(3,"我想听一些轻快的爵士乐");
                book.complete(4,"周末做一顿早午餐","试试蘑菇炒蛋和烤面包，配一杯手冲咖啡。");
                book.details.getJSONObject(4).put("updated",now-4*86400000L);
                book.complete(5,"整理过去一个月的笔记","先按主题归类，再挑出值得继续的想法。");
                book.trash(5,true);
                vault.save(fixture);
                result.putString("result","PREVIEW");
                finish(Activity.RESULT_OK,result);
                return;
            }
            MainActivity app = launch();
            visible(app,"今天想聊点什么？");
            step = "launch handoff";
            settle(app);
            step="mark";
            ui(() -> checks+=new ReaderChecks().checkMark(app));
            step = "chat first";
            ui(() -> {
                View root = app.getWindow().getDecorView();
                for (String hidden : new String[]{"模型服务","API Key","连接电脑","服务地址","设置"})
                    check(find(root,hidden)==null);
                click(app,"写点东西");
                EditText input = (EditText)find(root,"消息内容");
                check(input.getText().toString().startsWith("帮我写") && posts==0);
                View row=(View)input.getParent();
                input.clearFocus();
                check(row.performClick() && input.hasFocus() && posts==0);
                edit(app,"消息内容","first");
                click(app,"发送");
                check(posts==0);
                click(app,"返回");
                check(find(root,"first") instanceof EditText);
                click(app,"选择模型");
            });
            step = "settings";
            ui(() -> {
                edit(app,"服务地址","https://porta.invalid"); edit(app,"API Key","fixture-only");
                edit(app,"模型 ID","test-a"); click(app,"保存并返回对话");
            });
            step = "send";
            ui(() -> {
                check(find(app.getWindow().getDecorView(),"first") instanceof EditText && posts==0);
                click(app,"发送");
                check(find(app.getWindow().getDecorView(),"停止")!=null);
                check(!((View)find(app.getWindow().getDecorView(),"消息内容").getParent()).isClickable());
            });
            visible(app,"received");
            visible(app,"展开思考过程");
            ui(()->click(app,"展开思考过程"));
            visible(app,"fixture detail");
            ui(()->click(app,"收起思考过程"));
            step = "history";
            ui(() -> {edit(app,"消息内容","second"); click(app,"发送");});
            visible(app,"second");
            visible(app,"发送");
            check(new JSONObject(body).getJSONArray("messages").length() == 3);
            check(posts == 2 && !body.contains("reasoning_") && !body.contains("fixture detail"));
            visible(app,"stream received");
            check(new JSONObject(body).getBoolean("stream"));
            step = "stop mid stream";
            ui(()->{edit(app,"消息内容","stop-case"); click(app,"发送");});
            visible(app,"partial text");
            ui(()->{
                click(app,"停止");
                check(find(app.getWindow().getDecorView(),"复制未完成的回复")!=null);
                check(find(app.getWindow().getDecorView(),"stop-case")!=null);
                check(((EditText)find(app.getWindow().getDecorView(),"消息内容")).getText().toString().equals("stop-case"));
            });
            check(vault.load().getJSONArray("chats").getJSONArray(0).length()==4 && posts==3);
            step = "stop during thought";
            ui(()->{edit(app,"消息内容","note-case"); click(app,"发送");});
            visible(app,"思考中");
            ui(()->{
                click(app,"展开思考摘要");
                check(find(app.getWindow().getDecorView(),"未完成摘要").isShown());
                click(app,"停止");
                check(find(app.getWindow().getDecorView(),"思考中")==null);
                check(find(app.getWindow().getDecorView(),"未完成摘要")==null);
                check(((EditText)find(app.getWindow().getDecorView(),"消息内容")).getText().toString().equals("note-case"));
            });
            check(posts==4 && !vault.load().toString().contains("未完成摘要"));
            step = "failure";
            ui(() -> {edit(app,"消息内容","fail-case"); click(app,"发送");});
            visible(app,Relay.status(429).getMessage()+" 草稿已保留，请先核对用量。");
            check(posts == 5 && !body.contains("note-case") && !body.contains("stop-case") && !body.contains("partial text"));
            step = "keystore";
            check(vault.load().getJSONArray("chats").getJSONArray(0).length() == 4);
            String prefs = getTargetContext().getSharedPreferences("private",0).getString("state","");
            check(!prefs.isEmpty() && !prefs.contains("fixture-only") && !prefs.contains("received"));
            step = "restart";
            ui(app::finish);
            waitForIdleSync();
            MainActivity second = launch();
            visible(second,"second");
            settle(second);
            step = "restored draft";
            ui(()->{
                check(find(second.getWindow().getDecorView(),"fail-case") instanceof EditText);
                click(second,"引用回复");
                check(((EditText)find(second.getWindow().getDecorView(),"消息内容")).getText().toString().equals("> received\n\nfail-case"));
                check(find(second.getWindow().getDecorView(),"分享回复")!=null);
                check(find(second.getWindow().getDecorView(),"编辑提问并新开分支")!=null);
                edit(second,"消息内容","fail-case");
            });
            step="code blocks";
            ui(()->{
                Transcript content=new Transcript(second,new Transcript.Actions() {
                    public void edit(int i){}
                    public void quote(String text){}
                });
                try {
                    JSONArray history=new JSONArray().put(Relay.message("user","example"))
                        .put(Relay.message("assistant","示例\n```js\nconst x = 1;\n```\n完成"));
                    content.build(history,null,-1);
                    check(find(content,"复制代码")!=null && find(content,"const x = 1;")!=null);
                } catch(Exception e) { throw new AssertionError(e); }
            });
            step = "long reading";
            ui(()->checks+=new ReaderChecks().run(second));
            step = "drawer";
            ui(() -> {
                click(second,"新建对话");
                edit(second,"消息内容","draft two");
                click(second,"历史对话");
                edit(second,"搜索对话","absent");
                check(find(second.getWindow().getDecorView(),"没有匹配的对话") != null);
                edit(second,"搜索对话","received");
                check(find(second.getWindow().getDecorView(),"first") != null);
                edit(second,"搜索对话","FIRST");
                click(second,"first");
                check(find(second.getWindow().getDecorView(),"second")!=null);
                click(second,"新建对话");
                check(find(second.getWindow().getDecorView(),"draft two") instanceof EditText);
                click(second,"历史对话");
                click(second,"回收站");
                check(find(second.getWindow().getDecorView(),"回收站为空")!=null);
                click(second,"返回对话列表");
                click(second,"设置");
                click(second,"流式回复");
                click(second,"深色");
                check(second.dark);
                click(second,"浅色");
                check(!second.dark);
                click(second,"开场动画");
                if (Motion.enabled()) {
                    click(second,"重播开场");
                    click(second,"跳过开场动画");
                    check(find(second.getWindow().getDecorView(),"draft two") instanceof EditText);
                    click(second,"历史对话");
                    click(second,"设置");
                }
                click(second,"连接电脑");
                check(find(second.getWindow().getDecorView(),"前往 Telegram 配对")!=null);
                click(second,"返回");
                click(second,"模型服务");
                click(second,"查询余额和用量");
            });
            visible(second,"钱包余额  12.5 USD");
            check(vault.load().getInt("theme")==1 && !vault.load().getBoolean("intro") && !vault.load().getBoolean("stream"));
            step = "switch";
            ui(() -> {
                edit(second,"服务地址","https://another.invalid");
                click(second,"保存并返回对话");
            });
            visible(second,"更换地址必须重新填写密钥。");
            ui(second::finish);
            waitForIdleSync();
            step = "intro disabled";
            MainActivity third = launch();
            visible(third,"消息内容");
            ui(() -> {
                check(find(third.getWindow().getDecorView(),"跳过开场动画")==null);
                check(find(third.getWindow().getDecorView(),"消息内容")!=null);
                check(find(third.getWindow().getDecorView(),"draft two") instanceof EditText);
            });
            check(posts==5);
            step="official isolation";
            check(Spaces.denied(new JSONObject().put("status","expired").put("isValid",true)));
            check(Spaces.balance(new JSONObject().put("mode","unrestricted").put("remaining",-1)).equals("订阅额度不限"));
            connect(third,"bad");
            visible(third,"密钥无效或没有访问权限，请核对模型设置。");
            ui(()->{edit(third,"个人密钥","mock-A"); click(third,"授权并查看");});
            visible(third,"钱包余额  18.50 USD");
            home(third);
            ui(()->{
                check(find(third.getWindow().getDecorView(),"draft two")==null);
                edit(third,"消息内容","A-only"); click(third,"发送");
            });
            visible(third,"received");
            check(!body.contains("first") && body.contains("A-only") && posts==6);
            ui(()->edit(third,"消息内容","private-draft"));
            exitSpace(third); visible(third,"draft two");
            connect(third,"B"); visible(third,"密钥剩余额度  0.00 USD");
            ui(()->check(find(third.getWindow().getDecorView(),"钱包余额  18.50 USD")==null));
            home(third);
            ui(()->{
                check(find(third.getWindow().getDecorView(),"A-only")==null);
                check(find(third.getWindow().getDecorView(),"private-draft")==null);
            });
            exitSpace(third); connect(third,"A"); visible(third,"钱包余额  18.50 USD");
            home(third); visible(third,"private-draft"); visible(third,"A-only");
            exitSpace(third); visible(third,"draft two");
            connect(third,"C"); visible(third,"额度暂不可用");
            ui(()->click(third,"退出授权")); visible(third,"draft two");
            connect(third,"D"); visible(third,"密钥无效或没有访问权限，请核对模型设置。");
            check(vault.load().getJSONObject("official").length()==3);
            check(!vault.load().toString().contains("mock-"));
            ui(third::finish);
            vault.clear();
            check(vault.load().length()==0);
            result.putString("result","PASS checks="+checks+" mockPOSTs="+posts);
            finish(Activity.RESULT_OK,result);
        } catch(Throwable t) {
            while(t.getCause()!=null) t=t.getCause();
            result.putString("result","FAIL "+step+" after="+checks+" "+t.getClass().getSimpleName()+" "+t.getStackTrace()[0]);
            finish(Activity.RESULT_CANCELED,result);
        }
    }
}
