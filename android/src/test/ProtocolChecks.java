package com.hlhaya.porta;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.json.*;
import static com.hlhaya.porta.CoreChecks.check;
import static com.hlhaya.porta.PlazaChecks.denied;
import static com.hlhaya.porta.ModelProfile.Protocol.*;

final class ProtocolChecks {
    private static final String URL="https://example.org/v1/chat/completions", KEY="test-only-grant";
    private static ModelProfile profile(ModelProfile.Protocol p) {
        return new ModelProfile(p,2048,640,p==RESPONSES?"medium":"");
    }
    private static JSONObject payload(String model) throws Exception {
        JSONArray lines=new JSONArray().put(Relay.message("system","rule")).put(Relay.message("user","hi"))
                .put(Relay.message("assistant","reply")).put(Relay.message("user","next"));
        return new JSONObject().put("model",model).put("stream",true).put("messages",lines);
    }
    private static JSONObject stream(ModelProfile.Protocol p,String... frames) throws Exception {
        StringBuilder events=new StringBuilder();
        for(String frame:frames) events.append("data: ").append(frame).append("\n\n");
        return new Relay().decode(profile(p)).events(new ByteArrayInputStream(events.toString().getBytes(StandardCharsets.UTF_8)),null);
    }
    private static String one(ModelProfile.Protocol p,String json) throws Exception {
        return Relay.answer(new ProviderDecoder(p).parse(new JSONObject(json),false));
    }
    static void run() throws Exception {
        for(ModelProfile.Protocol p:ModelProfile.Protocol.values()) {
            ModelProfile.Request r=profile(p).prepare(URL,KEY,payload("test"));
            check(!r.url.contains(KEY) && !r.body.toString().contains(KEY) && r.body.toString().contains("next"),"secret isolation");
            switch(p) {
                case RESPONSES:
                    check(r.url.endsWith("/v1/responses") && !r.body.getBoolean("store") && r.body.getJSONArray("input").length()==3
                            && r.body.getString("instructions").equals("rule") && r.body.getJSONObject("reasoning").getString("effort").equals("medium"),"responses");
                    break;
                case GEMINI:
                    check(r.url.endsWith("/v1beta/models/test:streamGenerateContent?alt=sse") && KEY.equals(r.headers.get("x-goog-api-key"))
                            && !r.headers.containsKey("Authorization") && r.body.getJSONArray("contents").getJSONObject(1).getString("role").equals("model"),"gemini");
                    break;
                case ANTHROPIC:
                    check(r.url.endsWith("/v1/messages") && r.headers.containsKey("anthropic-version") &&
                            KEY.equals(r.headers.get("x-api-key")) && !r.headers.containsKey("Authorization") &&
                            r.body.getInt("max_tokens")==640 && r.body.getJSONArray("messages").length()==3,"claude");
                    break;
                default: check(r.url.equals(URL) && r.headers.get("Authorization").equals("Bearer "+KEY),"compatible");
            }
        }
        denied(()->profile(GEMINI).prepare(URL,KEY,payload("../private")));
        denied(()->new ModelProfile(ANTHROPIC,2048,0,""));
        denied(()->new ModelProfile(CHAT,2048,900,"high"));
        denied(()->profile(RESPONSES).prepare(URL,KEY,Relay.payload("a",new JSONArray(),"test",true,"photo")));
        String delta="{\"type\":\"response.output_text.delta\",\"delta\":\"visible\"}";
        String done="{\"type\":\"response.completed\",\"response\":{\"status\":\"completed\",\"usage\":{\"input_tokens\":10,\"output_tokens\":6,\"total_tokens\":16}}}";
        JSONObject result=stream(RESPONSES,delta,done);
        check(Relay.answer(result).equals("visible") && result.getJSONObject("usage").getLong("total_tokens")==16,"Responses SSE");
        denied(()->stream(RESPONSES,delta,"[DONE]"));
        denied(()->stream(RESPONSES,delta,done,delta));
        denied(()->stream(RESPONSES,delta,"{\"type\":\"response.failed\"}"));
        check(one(RESPONSES,"{\"status\":\"completed\",\"output\":[{\"type\":\"message\",\"content\":[{\"type\":\"output_text\",\"text\":\"hi\"}]}]}").equals("hi"),"output text");
        String start="{\"type\":\"message_start\",\"message\":{\"usage\":{\"input_tokens\":10,\"cache_creation_input_tokens\":3,\"cache_read_input_tokens\":7}}}";
        String text="{\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"hello\"}}";
        String end="{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"end_turn\"},\"usage\":{\"output_tokens\":9}}";
        String stop="{\"type\":\"message_stop\"}";
        JSONObject reply=stream(ANTHROPIC,start,text,end,stop);
        check(Relay.answer(reply).equals("hello") && reply.getJSONObject("usage").getLong("completion_tokens")==9,"messages SSE");
        denied(()->stream(ANTHROPIC,start,text,end));
        denied(()->stream(ANTHROPIC,start,text,end.replace("end_turn","max_tokens"),stop));
        denied(()->stream(ANTHROPIC,start,text,stop));
        check(one(ANTHROPIC,"{\"content\":[{\"type\":\"thinking\",\"thinking\":\"omit\"},{\"type\":\"text\",\"text\":\"ok\"}],\"stop_reason\":\"end_turn\"}").equals("ok"),"visible only");
        String gem="{\"candidates\":[{\"index\":1},{\"index\":0,\"content\":{\"parts\":[{\"thought\":true,\"text\":\"omit\"},{\"text\":\"answer\"}]},\"finishReason\":\"STOP\"}]}";
        check(one(GEMINI,gem).equals("answer") && Relay.answer(stream(GEMINI,gem)).equals("answer"),"primary response");
        denied(()->stream(GEMINI,gem.replace("STOP","SAFETY")));
        denied(()->one(GEMINI,gem.replace("STOP","MAX_TOKENS")));
        accounting(reply.getJSONObject("usage"));
    }
    private static void accounting(JSONObject usage) throws Exception {
        LocalDate now=Spaces.today();
        JSONObject state=new JSONObject().put("key",KEY).put("model","demo");
        Spaces spaces=new Spaces(state);
        ChatBook b=new ChatBook(state);
        MobileLibrary lib=new MobileLibrary(b,0,(book,n)->true,()->{},i->{},spaces);
        lib.profile("demo",profile(ANTHROPIC));
        check(lib.profile("demo").protocol==ANTHROPIC,"read profile");
        denied(()->lib.preview(new String(new char[2300]).replace('\0','x')));
        lib.price("demo",1,2);
        lib.budgets(0.000038,0);
        ActivityStats.guard(state,"demo",false);
        denied(()->ActivityStats.guard(state,"demo",true));
        denied(()->ActivityStats.guard(state,"other",false));
        RequestLog log=new RequestLog(spaces,()->{});
        log.model("demo"); log.sending(); log.text();
        log.observe(usage); log.observe(usage);
        log.finish(RequestLog.Outcome.COMPLETED); log.finish(RequestLog.Outcome.CANCELLED);
        JSONObject report=lib.activity(365),all=report.getJSONObject("total");
        check(all.getLong("input")==10 && all.getLong("output")==9 && all.getLong("estimatedNanoUSD")==38000 &&
                all.getDouble("cacheRatio")==0.35 && all.getInt("firstCount")==1,"cumulative and separate cache");
        check(!report.toString().contains(KEY) && report.getJSONArray("days").length()==365,"safe export");
        lib.price("demo",100,200);
        check(lib.activity(1).getJSONObject("total").getLong("estimatedNanoUSD")==38000,"prices frozen");
        denied(()->ActivityStats.guard(state,"demo",false));
        lib.budgets(0,1);
        ActivityStats.guard(state,"demo",false);
        ActivityStats.Observation obs=new ActivityStats.Observation();
        obs.read(new JSONObject().put("prompt_tokens",50).put("prompt_cache_hit_tokens",24).put("completion_tokens",2.3));
        ActivityStats.record(state,now,"partial",RequestLog.Outcome.INTERRUPTED,obs,100,0,300);
        denied(()->ActivityStats.guard(state,"demo",false));
        JSONObject partial=lib.activity(7).getJSONObject("models").getJSONObject("partial");
        check(!partial.has("estimatedUSD") && !partial.has("output") && partial.getDouble("cacheRatio")==0.48,"unknown price and output");
        obs=new ActivityStats.Observation();
        obs.read(new JSONObject().put("prompt_tokens",3).put("cache_read",3).put("separate_cache",true));
        ActivityStats.record(state,now,"missing",RequestLog.Outcome.FAILED,obs,100,0,200);
        check(!lib.activity(1).getJSONObject("models").getJSONObject("missing").has("cacheRatio"),"missing cache creation");
        ActivityStats.record(state,now.plusDays(365),"test",RequestLog.Outcome.FAILED,obs,0,0,0);
        check(state.getJSONObject("activityYear").length()==1,"retention");
        b.clearHistory(true);
        check(!state.has("prices") && !state.has("profiles") && !state.has("limits") && !state.has("activityYear"),"account reset");
    }
}
