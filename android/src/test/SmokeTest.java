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
    private static volatile String body;
    private static volatile int posts;

    @Override public void onCreate(Bundle b) { super.onCreate(b); preview = b != null && "1".equals(b.getString("preview")); start(); }
    private static class Local extends HttpsURLConnection {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Local(URL url){ super(url); }
        @Override public void connect(){}
        @Override public void disconnect(){}
        @Override public boolean usingProxy(){ return false; }
        @Override public String getCipherSuite(){return "fixture";}
        @Override public Certificate[] getLocalCertificates(){return null;}
        @Override public Certificate[] getServerCertificates(){return null;}
        @Override public OutputStream getOutputStream(){return bytes;}
        @Override public int getResponseCode(){
            if (!"porta.invalid".equals(url.getHost()) || getInstanceFollowRedirects() ||
                    !"Bearer fixture-only".equals(getRequestProperty("Authorization"))) return 401;
            if (url.getPath().equals("/v1/chat/completions")) {
                posts++;
                body = bytes.toString();
                if (body.contains("fail-case")) return 429;
            }
            return 200;
        }
        @Override public InputStream getInputStream() throws IOException {
            String data;
            switch(url.getPath()) {
                case "/v1/models": data = "{\"data\":[{\"id\":\"test-a\"},{\"id\":\"test-a\"}]}"; break;
                case "/v1/usage": data = "{\"balance\":12.5,\"unit\":\"USD\"}"; break;
                case "/v1/chat/completions": data = "{\"choices\":[{\"message\":{\"content\":\"received\"}}]}"; break;
                default: throw new IOException();
            }
            return new ByteArrayInputStream(data.getBytes("UTF-8"));
        }
    }

    private void check(boolean ok) {
        if (!ok) throw new AssertionError(step);
        checks++;
    }
    private View find(View root,String id) {
        if (id.contentEquals(root.getContentDescription() == null ? "" : root.getContentDescription()) ||
                root instanceof TextView && !id.equals("API Key") && !id.equals("服务地址") &&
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

    private void checkMark(MainActivity app) {
        android.graphics.Bitmap image = android.graphics.Bitmap.createBitmap(256,256,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(image);
        PortaMark mark = new PortaMark(app);
        mark.draw(c,128,128,256,0,0);
        step="seed";
        check(image.getPixel(128,128)!=0 && image.getPixel(128,52)==0);
        image.eraseColor(0);
        mark.draw(c,128,128,256,900,0);
        step="three faces";
        check(image.getPixel(128,52)==0xfff8fafc);
        check(image.getPixel(186,130)==0xff94a3b8);
        check(image.getPixel(116,192)==0xff334155);
        step="core";
        check(image.getPixel(128,128)==0xfff1f5f9);
        check(image.getPixel(27,128)!=0);
        image.eraseColor(0);
        mark.draw(c,128,128,256,Opening.DURATION,1);
        check(image.getPixel(27,128)==0 && image.getPixel(128,52)!=0);
        image.recycle();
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
            step = "readability";
            check(ReplyText.format("## 标题\n- **重点**").toString().equals("标题\n•  重点"));
            check(ReplyText.format("2 * 3 = 6").toString().equals("2 * 3 = 6"));
            check(ReplyText.format("```java\n**literal**\n```").toString().equals("**literal**"));
            step = "start";
            Vault vault = new Vault(getTargetContext());
            vault.clear();
            if (preview) {
                // 使用独立包内的虚构内容验收排版，不写入用户安装的应用。
                JSONArray h = new JSONArray()
                    .put(Relay.message("user","周末想在台北散步，帮我挑一条轻松的路线。"))
                    .put(Relay.message("assistant","可以从**双连站**出发，沿着赤峰街慢慢走到**中山站**。这段路不长，巷子里有不少小店，累了也容易找到地方坐。\n\n如果你喜欢拍照，可以选傍晚出门，顺路到心中山线形公园看街灯亮起来。"))
                    .put(Relay.message("user","如果下雨呢？"))
                    .put(Relay.message("assistant","那就从中山站进**地下书街**，一路逛到双连。带一本想读的书，找家咖啡店歇一会儿，雨停了再去逛小巷。"));
                vault.save(new JSONObject().put("chats",new JSONArray().put(h)).put("model","Porta"));
                result.putString("result","PREVIEW");
                finish(Activity.RESULT_OK,result);
                return;
            }
            MainActivity app = launch();
            visible(app,"今天想聊点什么？");
            step = "launch handoff";
            settle(app);
            ui(() -> checkMark(app));
            step = "chat first";
            ui(() -> {
                View root = app.getWindow().getDecorView();
                for (String hidden : new String[]{"模型服务","API Key","连接电脑","服务地址","设置"})
                    check(find(root,hidden)==null);
                click(app,"写点东西");
                EditText input = (EditText)find(root,"消息内容");
                check(input.getText().toString().startsWith("帮我写") && posts==0);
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
            });
            visible(app,"received");
            step = "history";
            ui(() -> {edit(app,"消息内容","second"); click(app,"发送");});
            visible(app,"second");
            visible(app,"发送");
            check(new JSONObject(body).getJSONArray("messages").length() == 3);
            check(posts == 2);
            step = "failure";
            ui(() -> {edit(app,"消息内容","fail-case"); click(app,"发送");});
            visible(app,Relay.status(429).getMessage()+" 草稿已保留，请先核对用量。");
            check(posts == 3);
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
                click(second,"设置");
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
            check(vault.load().getInt("theme")==1 && !vault.load().getBoolean("intro"));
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
            ui(() -> {
                check(find(third.getWindow().getDecorView(),"跳过开场动画")==null);
                check(find(third.getWindow().getDecorView(),"消息内容")!=null);
                third.finish();
            });
            check(posts==3);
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
