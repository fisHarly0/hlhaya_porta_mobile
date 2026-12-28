package com.hlhaya.porta;

import java.io.*;
import java.util.function.Consumer;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class Relay {
    static class Problem extends Exception {
        Problem(String message) { super(message); }
    }

    static String base(String input) throws Problem {
        try {
            URI u = new URI(input.trim());
            if ("https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null &&
                    u.getRawUserInfo() == null && u.getRawQuery() == null &&
                    u.getRawFragment() == null && u.getPort() != 0 && u.getPort() <= 65535 &&
                    u.getRawPath().matches("(/[a-zA-Z0-9_-]+)*/?")) {
                String url = u.toASCIIString().replaceFirst("/$", "");
                return url.endsWith("/v1") ? url : url + "/v1";
            }
        } catch (Exception ignored) { }
        throw new Problem("请输入 HTTPS 服务地址，可包含 /v1，不能含账号、参数或片段。");
    }

    static void checkKey(String key) throws Problem {
        if (!key.matches("[!-~]{1,1024}")) throw new Problem("请填写有效的 API Key，不要包含空格。");
    }

    static String[] models(JSONObject data) throws Problem {
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        JSONArray rows = data.optJSONArray("data");
        if (rows != null) for (int i = 0; i < rows.length() && ids.size() < 500; i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || !(row.opt("id") instanceof String)) continue;
            String id = row.optString("id").trim();
            if (validModel(id)) ids.add(id);
        }
        if (ids.isEmpty()) throw new Problem("未返回可用模型。可手动填写模型 ID 后保存。");
        return ids.toArray(new String[0]);
    }

    static boolean validModel(String value) {
        return !value.isEmpty() && value.length() <= 160 && !value.matches("(?s).*\\p{Cntrl}.*");
    }

    static String usage(JSONObject data) throws Problem {
        boolean wallet = data.opt("balance") instanceof Number;
        Object value = data.opt(wallet ? "balance" : "remaining");
        if (!(value instanceof Number)) throw new Problem("此密钥没有可显示的余额或剩余额度。");
        if (!wallet && "unrestricted".equals(data.optString("mode")) &&
                ((Number) value).doubleValue() == -1) return "订阅额度不限";
        String unit = data.optString("unit", "");
        return (wallet ? "钱包余额  " : "剩余额度  ") + value +
                (unit.matches("[A-Z]{3}") ? " " + unit : "");
    }

    // [DONE] 只说明传输结束。长度上限、过滤和待执行的工具调用都不是完整的文字回答。
    enum End {
        UNSPECIFIED, STOP, LIMIT, FILTERED, TOOL, INVALID;
        static End read(JSONObject choice,JSONObject message) {
            if(message!=null && (!message.isNull("function_call") || !message.isNull("tool_calls") &&
                    (message.optJSONArray("tool_calls")==null || message.optJSONArray("tool_calls").length()!=0)))
                return TOOL;
            if(choice==null || choice.isNull("finish_reason")) return UNSPECIFIED;
            switch(choice.optString("finish_reason","").trim().toLowerCase(java.util.Locale.ROOT)) {
                case "stop": case "completed": case "end_turn": case "stop_sequence": return STOP;
                case "length": case "max_tokens": case "max_output_tokens": return LIMIT;
                case "content_filter": case "safety": case "refusal": return FILTERED;
                case "tool_calls": case "function_call": case "tool_use": return TOOL;
                default: return INVALID;
            }
        }
        void check() throws Incomplete {
            if(this!=STOP && this!=UNSPECIFIED) throw new Incomplete(this);
        }
    }

    static final class Incomplete extends Problem {
        final End reason;
        Incomplete(End reason) {
            super(reason==End.LIMIT?"回复达到长度上限，未写入历史。":
                  reason==End.FILTERED?"服务未提供完整回复，未写入历史。":
                  reason==End.TOOL?"模型请求调用工具，本次未执行，也未写入历史。":
                  "回复异常结束，未写入历史。");
            this.reason=reason;
        }
    }
    private static JSONObject primary(JSONObject data) {
        JSONArray choices=data.optJSONArray("choices");
        if(choices==null) return null;
        for(int i=0;i<choices.length();i++) {
            JSONObject choice=choices.optJSONObject(i);
            if(choice==null) continue;
            Object index=choice.opt("index");
            if(choice.isNull("index") ? i==0 : index instanceof Number && ((Number)index).doubleValue()==0) return choice;
        }
        return null;
    }
    static JSONObject responseMessage(JSONObject data) {
        JSONObject choice=primary(data);
        return choice==null?null:choice.optJSONObject("message");
    }

    static String answer(JSONObject data) throws Problem {
        return answer(data,null);
    }
    static String answer(JSONObject data,Consumer<String> progress) throws Problem {
        if(!data.isNull("error")) throw new Incomplete(End.INVALID);
        JSONObject msg=responseMessage(data);
        End reason=End.read(primary(data),msg);
        if(reason==End.LIMIT && progress!=null && msg!=null && msg.opt("content") instanceof String) {
            String value=msg.optString("content","");
            if(!value.trim().isEmpty() && value.length()<=64000) progress.accept(value);
        }
        reason.check();
        Object content = msg == null ? null : msg.opt("content");
        if (!(content instanceof String) || ((String) content).trim().isEmpty())
            throw new Problem("模型没有返回文本。请核对模型及协议，再决定是否重发。");
        if (((String) content).length() > 64000) throw new Problem("回复太长，请缩小提问范围。");
        return (String) content;
    }

    static JSONObject payload(String model, JSONArray history, String prompt, boolean stream) throws JSONException {
        return payload(model,history,prompt,stream,(String)null);
    }
    static JSONObject payload(String model,JSONArray history,String prompt,boolean stream,String photo) throws JSONException {
        return payload(model,history,prompt,stream,photo,ChatContext.plan(history,history.length(),prompt,false));
    }
    static JSONObject payload(String model,JSONArray history,String prompt,boolean stream,String photo,
                              ChatContext context) throws JSONException {
        java.util.List<String> list=photo==null||photo.isEmpty()?java.util.Collections.emptyList():java.util.Collections.singletonList(photo);
        return payloadPhotos(model,history,prompt,stream,list,context);
    }
    static JSONObject payloadPhotos(String model,JSONArray history,String prompt,boolean stream,java.util.List<String> photos,
                                    ChatContext context) throws JSONException {
        JSONArray messages = new JSONArray();
        for(int i=context.first;i<context.end;i++) {
            JSONObject line=history.getJSONObject(i);
            messages.put(message(line.getString("role"),line.getString("content")));
        }
        JSONObject current=message("user",prompt);
        if(photos!=null && !photos.isEmpty()) {
            JSONArray parts=new JSONArray().put(new JSONObject().put("type","text").put("text",prompt));
            for(String url:photos) {
                if(url!=null && !url.isEmpty()) {
                    parts.put(new JSONObject().put("type","image_url").put("image_url",new JSONObject().put("url",url)));
                }
            }
            if(parts.length()>1) current.put("content",parts);
        }
        messages.put(current);
        return new JSONObject().put("model", model).put("stream", stream).put("messages", messages);
    }

    static JSONObject message(String role, String text) throws JSONException {
        return new JSONObject().put("role", role).put("content", text);
    }

    static final class Denied extends Problem {
        Denied() { super("密钥无效或没有访问权限，请核对模型设置。"); }
    }
    static Problem status(int code) {
        if (code == 401 || code == 403) return new Denied();
        if (code == 402) return new Problem("可用余额不足，请向服务商核对。");
        if (code == 404) return new Problem("服务未提供该接口。请核对地址、模型和协议。");
        if (code == 429) return new Problem("请求太频繁或额度已用完，请稍后再试。");
        if (code >= 300 && code < 400) return new Problem("已阻止跳转，请直接填写最终的 HTTPS 地址。");
        return new Problem("服务返回 HTTP " + code + "，请检查设置。");
    }

    private JSONObject profiles;
    private ProviderDecoder decoder;
    Relay decode(ModelProfile profile) {
        decoder=profile.chat()?null:new ProviderDecoder(profile.protocol);
        return this;
    }
    private Plaza plaza;
    private long group;
    Relay bind(Spaces spaces) {
        plaza=spaces.plaza; group=spaces.group;
        profiles=spaces.linked()?null:spaces.active.optJSONObject("profiles");
        return this;
    }
    String endpoint(String address,String key,String route,JSONObject body) throws Exception {
        if(plaza==null) return base(address)+"/"+route;
        if(!Spaces.BASE.equals(address) || !key.equals(plaza.token()) || key.isEmpty() ||
                !"chat/completions".equals(route) || body==null || body.has("group_id")) throw new Denied();
        plaza.models(group,body.getString("model"));
        JSONArray rows=body.getJSONArray("messages");
        for(int i=0;i<rows.length();i++) if(!(rows.getJSONObject(i).opt("content") instanceof String))
            throw new Problem("当前官方分组仅支持文字。");
        body.put("group_id",group);
        return Plaza.API+"/chat/completions";
    }
    final RequestLog log;
    Relay() { this(null,null); }
    Relay(Spaces spaces,Runnable save) { log=new RequestLog(spaces,save); }
    void reject(Exception error) {
        log.finish(error instanceof Incomplete || receivedStream ? RequestLog.Outcome.INTERRUPTED : RequestLog.Outcome.FAILED);
    }
    void cancelAsync() {
        cancelled=true;
        log.finish(RequestLog.Outcome.CANCELLED);
        new Thread(this::stop).start();
    }
    void dispatch(java.util.concurrent.Executor worker,java.util.concurrent.Executor main,
                  String base,String key,String route,JSONObject body,Consumer<String> progress,
                  Consumer<Thought> notes,java.util.function.BiConsumer<JSONObject,Exception> done) {
        worker.execute(()->{
            JSONObject data;
            try { data=call(base,key,route,body,progress,notes); }
            catch(Exception e) { main.execute(()->done.accept(null,e)); return; }
            main.execute(()->done.accept(data,null));
        });
    }
    private volatile boolean receivedStream;
    private volatile HttpsURLConnection active;
    private volatile boolean cancelled;
    // Wall-clock so HyperOS screen-off deep sleep and UID freezes still count as idle time.
    private volatile long lastActivityMs=System.currentTimeMillis();
    long idleMs() { return Math.max(0L,System.currentTimeMillis()-lastActivityMs); }
    private void touch() { lastActivityMs=System.currentTimeMillis(); }
    void stop() {
        cancelled = true;
        HttpsURLConnection c = active;
        if (c != null) c.disconnect();
    }

    JSONObject call(String address, String key, String route, JSONObject body) throws Exception {
        return call(address,key,route,body,null,null);
    }
    JSONObject call(String address,String key,String route,JSONObject body,
                    Consumer<String> progress,Consumer<Thought> thinking) throws Exception {
        checkKey(key);
        if(body!=null) log.model(body.optString("model",""));
        String endpoint=endpoint(address,key,route,body);
        ModelProfile profile=body==null?ModelProfile.DEFAULT:ModelProfile.read(profiles,body.optString("model"));
        decode(profile);
        ModelProfile.Request wire=profile.prepare(endpoint,key,body);
        URL url = new URL(wire.url);
        HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
        active = c;
        try {
            if (cancelled) throw new InterruptedException();
            c.setConnectTimeout(12000);
            c.setReadTimeout(body == null ? 20000 : 90000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            for(String header:wire.headers.keySet()) c.setRequestProperty(header,wire.headers.get(header));
            boolean stream=body!=null && body.optBoolean("stream");
            c.setRequestProperty("Accept", stream ? "text/event-stream, application/json" : "application/json");
            if (body != null) {
                byte[] bytes = wire.body.toString().getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(bytes.length);
                if (cancelled) throw new InterruptedException();
                log.sending();
                try (OutputStream out = c.getOutputStream()) {
                    if(cancelled) throw new InterruptedException();
                    out.write(bytes);
                }
            }
            int code = c.getResponseCode();
            touch();
            if (code < 200 || code >= 300) throw status(code);
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream buf = new ByteArrayOutputStream()) {
                String type=c.getContentType();
                if (stream && type!=null && type.toLowerCase(java.util.Locale.ROOT).startsWith("text/event-stream")) {
                    receivedStream=true;
                    JSONObject data=events(in,progress,thinking);
                    answer(data);
                    return data;
                }
                byte[] block = new byte[8192];
                for (int n; (n = in.read(block)) != -1;) {
                    touch();
                    if (cancelled) throw new InterruptedException();
                    if (buf.size() + n > 2097152) throw new Problem("服务响应超过 2 MiB。");
                    buf.write(block, 0, n);
                }
                JSONObject data=new JSONObject(StandardCharsets.UTF_8.newDecoder()
                        .decode(java.nio.ByteBuffer.wrap(buf.toByteArray())).toString());
                if(body!=null && route.equals("chat/completions")) {
                    if(decoder!=null) data=decoder.parse(data,false);
                    log.observe(data.optJSONObject("usage"));
                    answer(data,progress);
                    log.text();
                }
                return data;
            }
        } finally {
            active = null;
            c.disconnect();
        }
    }

    // 按 SSE 空行分帧。只提交正常结束的文本，连接中断不能伪装成完整回答。
    JSONObject events(InputStream source, Consumer<String> progress) throws Exception {
        return events(source,progress,null);
    }
    JSONObject events(InputStream source,Consumer<String> progress,Consumer<Thought> thinking) throws Exception {
        Thought.Buffer notes=new Thought.Buffer();
        InputStream limited=new FilterInputStream(source) {
            int remaining=2097152;
            @Override public int read(byte[] b,int off,int len) throws IOException {
                if (cancelled) throw new InterruptedIOException();
                int n=super.read(b,off,Math.min(len,remaining+1));
                if(n>remaining) throw new IOException("SSE size");
                if(n>0) remaining-=n;
                return n;
            }
        };
        BufferedReader r=new BufferedReader(new InputStreamReader(limited,StandardCharsets.UTF_8.newDecoder()));
        StringBuilder text=new StringBuilder(), frame=new StringBuilder();
        boolean ended=false, first=true;
        JSONObject usage=null;
        long last=0;
        int emitted=0;
        try {
            for(String line;(line=r.readLine())!=null;) {
                touch();
                if(cancelled) throw new InterruptedException();
                if(first && line.startsWith("\ufeff")) line=line.substring(1);
                first=false;
                if(line.startsWith("data:")) {
                    if(frame.length()>0) frame.append('\n');
                    frame.append(line.startsWith("data: ")?line.substring(6):line.substring(5));
                }
                if(!line.isEmpty() || frame.length()==0) continue;
                String raw=frame.toString().trim(); frame.setLength(0);
                if(raw.equals("[DONE]")) {
                    if(decoder!=null && !ended) throw new Incomplete(End.INVALID);
                    ended=true; break;
                }
                if(raw.isEmpty()) continue;
                JSONObject part=new JSONObject(raw);
                if(decoder!=null) {
                    part=decoder.parse(part,true);
                    if(part==null) continue;
                }
                if(!part.isNull("error")) throw new Incomplete(End.INVALID);
                if(part.optJSONObject("usage")!=null) {
                    usage=part.optJSONObject("usage");
                    log.observe(usage);
                }
                JSONObject choice=primary(part);
                if(choice==null) continue;
                JSONObject delta=choice.optJSONObject("delta");
                End reason=End.read(choice,delta);
                if(reason!=End.LIMIT) reason.check();
                String piece=delta!=null && delta.opt("content") instanceof String ? delta.getString("content") : "";
                if(ended && !piece.isEmpty()) throw new Incomplete(End.INVALID);
                if(reason==End.STOP) ended=true;
                if(delta!=null) notes.add(delta,text.length()==0?thinking:null);
                if(!piece.isEmpty() && text.length()==0) { log.text(); notes.flush(thinking); }
                if(text.length()+piece.length()>64000) throw new Problem("回复太长，请缩小提问范围。");
                text.append(piece);
                reason.check();
                if(piece.isEmpty()) continue;
                long now=System.nanoTime();
                if(progress!=null && text.length()>0 && (last==0 || now-last>=ChatTransfer.interval(text.length()))) {
                    emitted=text.length();
                    progress.accept(text.toString());
                    last=now;
                }
            }
            if(!ended) throw new Incomplete(End.INVALID);
        } catch(Exception failure) {
            // 断流时补发上一次节流后累积的正文。主动取消与思考字段都不回放。
            if(!cancelled && progress!=null && text.length()>emitted) progress.accept(text.toString());
            throw failure;
        }
        JSONObject message=message("assistant",text.toString());
        Thought thought=notes.value();
        if(thought!=null) thought.save(message);
        return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",message))).put("usage",usage);
    }
}
