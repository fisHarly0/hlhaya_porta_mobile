package com.hlhaya.porta;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.function.Consumer;

/** 只接收服务专门提供的字符串。首个非空字段决定类型，不能拼接两种版本。 */
final class Thought {
    static final int LIMIT=8192;
    static final String SUMMARY="reasoning_summary", DETAIL="reasoning_content";
    final String field, text;

    private Thought(String field,String text) { this.field=field; this.text=text; }
    String title() { return SUMMARY.equals(field)?"思考摘要":"思考过程"; }
    void save(JSONObject message) throws JSONException { message.put(field,text); }

    static Thought read(JSONObject message) {
        if(message==null || (!message.has(SUMMARY) && !message.has(DETAIL))) return null;
        Buffer buffer=new Buffer();
        buffer.add(message,null);
        return buffer.value();
    }

    static final class Buffer {
        private final StringBuilder text=new StringBuilder();
        private String field;
        private long last;
        private int delivered;
        private boolean clipped;

        private boolean present(JSONObject delta,String key) {
            Object part=delta.opt(key);
            return part instanceof String && !((String)part).trim().isEmpty();
        }

        void add(JSONObject delta,Consumer<Thought> progress) {
            if(clipped) return;
            if(field==null) {
                if(present(delta,SUMMARY)) field=SUMMARY;
                else if(present(delta,DETAIL)) field=DETAIL;
                else return;
            }
            Object raw=delta.opt(field);
            if(!(raw instanceof String) || ((String)raw).isEmpty()) return;
            String piece=(String)raw;
            int take=Math.min(LIMIT-text.length(),piece.length());
            text.append(piece,0,take);
            if(take<piece.length()) {
                clipped=true;
                if(Character.isHighSurrogate(text.charAt(text.length()-1))) text.setLength(text.length()-1);
                text.append("…");
            }
            long now=System.nanoTime();
            if(progress!=null && (last==0 || now-last>=80000000L || clipped)) {
                flush(progress);
                last=now;
            }
        }
        void flush(Consumer<Thought> progress) {
            if(progress!=null && delivered<text.length()) {
                delivered=text.length();
                progress.accept(value());
            }
        }
        Thought value() { return field==null?null:new Thought(field,text.toString()); }
    }
}
