package com.hlhaya.porta;

import org.json.*;

/** One decoder per HTTP exchange. Normalizes only user-visible text and reported counters. */
final class ProviderDecoder {
    private final ModelProfile.Protocol protocol;
    private final JSONObject totals=new JSONObject();
    private boolean terminal;
    private String stop;
    ProviderDecoder(ModelProfile.Protocol protocol) { this.protocol=protocol; }
    private static Relay.Incomplete invalid() { return new Relay.Incomplete(Relay.End.INVALID); }
    private static Relay.Incomplete tool() { return new Relay.Incomplete(Relay.End.TOOL); }
    private static Relay.Incomplete filtered() { return new Relay.Incomplete(Relay.End.FILTERED); }
    private static String text(JSONObject data,String field) throws Exception {
        if(!(data.opt(field) instanceof String)) throw invalid();
        return data.getString(field);
    }
    private void count(JSONObject data,String key,String dest) throws JSONException {
        if(data==null || !(data.opt(key) instanceof Number)) return;
        double value=((Number)data.opt(key)).doubleValue();
        if(value>=0 && value<=Integer.MAX_VALUE && value==Math.rint(value)) totals.put(dest,(long)value);
    }
    private void usage(JSONObject raw) throws JSONException {
        if(raw==null) return;
        if(protocol==ModelProfile.Protocol.GEMINI) {
            count(raw,"promptTokenCount","prompt_tokens");
            count(raw,"candidatesTokenCount","completion_tokens");
            count(raw,"cachedContentTokenCount","cache_read");
            count(raw,"totalTokenCount","total_tokens");
            count(raw,"thoughtsTokenCount","reasoning_tokens");
        } else {
            count(raw,"input_tokens","prompt_tokens");
            count(raw,"output_tokens","completion_tokens");
            count(raw,"total_tokens","total_tokens");
            count(raw.optJSONObject("input_tokens_details"),"cached_tokens","cache_read");
            count(raw,"cache_read_input_tokens","cache_read");
            count(raw,"cache_creation_input_tokens","cache_write");
            if(protocol==ModelProfile.Protocol.ANTHROPIC) totals.put("separate_cache",true);
        }
    }
    private JSONObject result(boolean stream,String content,String reason) throws Exception {
        if(!stream && reason==null) throw invalid();
        if(reason!=null) terminal=true;
        JSONObject choice=new JSONObject().put(stream?"delta":"message",Relay.message("assistant",content)).put("finish_reason",reason);
        return new JSONObject().put("choices",new JSONArray().put(choice)).put("usage",totals.length()==0?null:totals);
    }
    JSONObject parse(JSONObject data,boolean stream) throws Exception {
        if(!data.isNull("error") || terminal) throw invalid();
        switch(protocol) {
            case RESPONSES: return responses(data,stream);
            case ANTHROPIC: return anthropic(data,stream);
            case GEMINI: return gemini(data,stream);
            default: return data;
        }
    }
    private JSONObject responses(JSONObject part,boolean stream) throws Exception {
        JSONObject reply=part;
        if(stream) {
            String type=text(part,"type");
            switch(type) {
                case "response.output_text.delta": return result(true,text(part,"delta"),null);
                case "response.refusal.delta": case "response.refusal.done": throw filtered();
                case "response.output_item.added": case "response.output_item.done":
                    String item=part.getJSONObject("item").optString("type");
                    if(!"message".equals(item) && !"reasoning".equals(item)) throw tool();
                    return null;
                case "response.failed": case "error": throw invalid();
                case "response.incomplete": case "response.completed":
                    reply=part.getJSONObject("response"); break;
                default: return null;
            }
        }
        usage(reply.optJSONObject("usage"));
        String status=text(reply,"status");
        if("incomplete".equals(status)) {
            JSONObject details=reply.optJSONObject("incomplete_details");
            return result(stream,"",details==null?"invalid":details.optString("reason","invalid"));
        }
        if(!"completed".equals(status)) throw invalid();
        JSONArray items=reply.optJSONArray("output");
        if(items==null && !stream) throw invalid();
        StringBuilder body=new StringBuilder();
        for(int i=0;items!=null && i<items.length();i++) {
            JSONObject item=items.getJSONObject(i);
            if("reasoning".equals(item.opt("type"))) continue;
            if(!"message".equals(item.opt("type"))) throw tool();
            JSONArray content=item.getJSONArray("content");
            for(int j=0;j<content.length();j++) {
                JSONObject block=content.getJSONObject(j);
                if(!"output_text".equals(block.opt("type"))) throw filtered();
                body.append(text(block,"text"));
            }
        }
        return result(stream,stream?"":body.toString(),"stop");
    }
    private JSONObject anthropic(JSONObject part,boolean stream) throws Exception {
        usage(part.optJSONObject("usage"));
        if(!stream) {
            StringBuilder body=new StringBuilder();
            JSONArray content=part.getJSONArray("content");
            for(int i=0;i<content.length();i++) {
                JSONObject block=content.getJSONObject(i);
                String type=text(block,"type");
                if("text".equals(type)) body.append(text(block,"text"));
                else if(!"thinking".equals(type) && !"redacted_thinking".equals(type)) throw tool();
            }
            return result(false,body.toString(),text(part,"stop_reason"));
        }
        switch(text(part,"type")) {
            case "message_start":
                usage(part.getJSONObject("message").optJSONObject("usage"));
                return result(true,"",null);
            case "content_block_start":
                JSONObject block=part.getJSONObject("content_block");
                String type=text(block,"type");
                if("text".equals(type)) return result(true,text(block,"text"),null);
                if(!"thinking".equals(type) && !"redacted_thinking".equals(type)) throw tool();
                return null;
            case "content_block_delta":
                if(stop!=null) throw invalid();
                JSONObject delta=part.getJSONObject("delta");
                if("text_delta".equals(delta.opt("type"))) return result(true,text(delta,"text"),null);
                if("input_json_delta".equals(delta.opt("type"))) throw tool();
                return null;
            case "message_delta":
                stop=text(part.getJSONObject("delta"),"stop_reason");
                return result(true,"",null);
            case "message_stop":
                if(stop==null) throw invalid();
                return result(true,"",stop);
            case "error": throw invalid();
            default: return null;
        }
    }
    private JSONObject gemini(JSONObject part,boolean stream) throws Exception {
        usage(part.optJSONObject("usageMetadata"));
        JSONObject feedback=part.optJSONObject("promptFeedback");
        if(feedback!=null && !feedback.isNull("blockReason")) throw filtered();
        JSONArray candidates=part.optJSONArray("candidates");
        for(int i=0;candidates!=null && i<candidates.length();i++) {
            JSONObject candidate=candidates.getJSONObject(i);
            if(candidate.has("index") ? !(candidate.opt("index") instanceof Number) ||
                    candidate.getDouble("index")!=0 : i!=0) continue;
            JSONObject content=candidate.optJSONObject("content");
            JSONArray parts=content==null?null:content.optJSONArray("parts");
            StringBuilder body=new StringBuilder();
            for(int j=0;parts!=null && j<parts.length();j++) {
                JSONObject block=parts.getJSONObject(j);
                if(block.has("functionCall")) throw tool();
                if(block.optBoolean("thought")) continue;
                body.append(text(block,"text"));
            }
            String reason=candidate.isNull("finishReason")?null:text(candidate,"finishReason");
            return result(stream,body.toString(),reason);
        }
        return result(stream,"",null);
    }
}
