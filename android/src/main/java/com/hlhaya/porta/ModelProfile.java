package com.hlhaya.porta;

import java.util.*;
import org.json.*;

/** Explicit per-model dialect. Never probe other endpoints after a billable request. */
final class ModelProfile {
    enum Protocol { CHAT, RESPONSES, ANTHROPIC, GEMINI, DEEPSEEK }
    final Protocol protocol;
    final int contextBytes,maxOutput;
    final String effort;
    static final ModelProfile DEFAULT=new ModelProfile(Protocol.CHAT,ChatContext.TEXT_BYTES,0,"");
    ModelProfile(Protocol protocol,int contextBytes,int maxOutput,String effort) {
        if(protocol==null || contextBytes<1024 || contextBytes>ChatContext.TEXT_BYTES || maxOutput<0 || maxOutput>65536 ||
           (protocol==Protocol.ANTHROPIC && maxOutput==0) || effort==null ||
           (!effort.isEmpty() && (protocol!=Protocol.RESPONSES || !effort.matches("low|medium|high"))))
            throw new IllegalArgumentException("Unsupported profile");
        this.protocol=protocol; this.contextBytes=contextBytes; this.maxOutput=maxOutput; this.effort=effort;
    }
    JSONObject settings() throws JSONException {
        return new JSONObject().put("protocol",protocol.name()).put("contextBytes",contextBytes)
                .put("maxOutput",maxOutput).put("effort",effort);
    }
    static ModelProfile read(JSONObject profiles,String model) throws JSONException {
        if(profiles==null || !profiles.has(model)) return DEFAULT;
        JSONObject p=profiles.getJSONObject(model);
        return new ModelProfile(Protocol.valueOf(p.getString("protocol")),p.getInt("contextBytes"),
                p.getInt("maxOutput"),p.getString("effort"));
    }
    static final class Request {
        final String url;
        final JSONObject body;
        final Map<String,String> headers=new LinkedHashMap<>();
        Request(String url,JSONObject body,String key) {
            this.url=url; this.body=body;
            headers.put("Authorization","Bearer "+key);
        }
    }
    boolean chat() { return protocol==Protocol.CHAT || protocol==Protocol.DEEPSEEK; }
    Request prepare(String endpoint,String key,JSONObject canonical) throws Exception {
        if(canonical==null || this==DEFAULT) return new Request(endpoint,canonical,key);
        String model=canonical.getString("model");
        boolean stream=canonical.getBoolean("stream");
        JSONArray source=canonical.getJSONArray("messages"), history=new JSONArray();
        String system=null;
        for(int i=0;i<source.length();i++) {
            JSONObject line=source.getJSONObject(i);
            if(!(line.opt("content") instanceof String) && protocol!=Protocol.CHAT)
                throw new Relay.Problem("当前协议只支持文字，请移除图片或切换模型。");
            if("system".equals(line.opt("role"))) system=line.getString("content");
            else history.put(line);
        }
        if(chat()) {
            if(maxOutput>0) canonical.put(protocol==Protocol.DEEPSEEK?"max_tokens":"max_completion_tokens",maxOutput);
            if(stream && protocol==Protocol.DEEPSEEK) canonical.put("stream_options",new JSONObject().put("include_usage",true));
            return new Request(endpoint,canonical,key);
        }
        String base=endpoint.substring(0,endpoint.length()-"/chat/completions".length());
        JSONObject body=new JSONObject().put("model",model).put("stream",stream);
        switch(protocol) {
            case RESPONSES:
                body.put("store",false).put("input",history).put("instructions",system);
                String wireEffort=canonical.optString("reasoning_effort","");
                if(wireEffort.isEmpty()) wireEffort=effort;
                if(!wireEffort.isEmpty() && !"none".equals(wireEffort)) {
                    body.put("reasoning",new JSONObject().put("effort","xhigh".equals(wireEffort)?"high":wireEffort));
                }
                if(maxOutput>0) body.put("max_output_tokens",maxOutput);
                return new Request(base+"/responses",body,key);
            case ANTHROPIC:
                body.put("system",system).put("messages",history).put("max_tokens",maxOutput);
                Request claude=new Request(base+"/messages",body,key);
                claude.headers.clear();
                claude.headers.put("anthropic-version","2023-06-01");
                claude.headers.put("x-api-key",key);
                return claude;
            case GEMINI:
                if(!model.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,159}")) throw new Relay.Problem("请使用不含路径的模型 ID。");
                String root=base.substring(0,base.length()-3);
                if(!root.endsWith("/v1beta")) root+="/v1beta";
                String route=root+"/models/"+model+(stream?":streamGenerateContent?alt=sse":":generateContent");
                JSONArray contents=new JSONArray();
                for(int i=0;i<history.length();i++) {
                    JSONObject row=history.getJSONObject(i);
                    String role="assistant".equals(row.getString("role"))?"model":"user";
                    contents.put(parts(row.getString("content")).put("role",role));
                }
                JSONObject data=new JSONObject().put("contents",contents);
                if(system!=null) data.put("systemInstruction",parts(system));
                if(maxOutput>0) data.put("generationConfig",new JSONObject().put("maxOutputTokens",maxOutput));
                Request google=new Request(route,data,key);
                google.headers.clear(); google.headers.put("x-goog-api-key",key);
                return google;
            default: throw new IllegalArgumentException();
        }
    }
    private static JSONObject parts(String text) throws JSONException {
        return new JSONObject().put("parts",new JSONArray().put(new JSONObject().put("text",text)));
    }
}
