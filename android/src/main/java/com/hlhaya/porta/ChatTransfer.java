package com.hlhaya.porta;

import org.json.*;

final class ChatTransfer {
    static String markdown(String title,JSONArray history) {
        StringBuilder s=new StringBuilder("# ").append(title.replace('\n',' ')).append("\n");
        for(int i=0;i<history.length();i++) {
            JSONObject m=history.optJSONObject(i);
            s.append("\n## ").append("user".equals(m.optString("role"))?"我":"Porta")
                .append("\n\n").append(m.optString("content")).append('\n');
        }
        return s.toString();
    }
    static long interval(int length) {
        return length<4096 ? 32000000L : length<16000 ? 48000000L : 64000000L;
    }
}
