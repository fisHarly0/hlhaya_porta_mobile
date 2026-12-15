package com.hlhaya.porta;

import java.nio.charset.StandardCharsets;
import org.json.*;

/** 预览和实际请求共用一个连续窗口。字节预算限制正文，不预测模型分词或图片费用。 */
final class ChatContext {
    static final int NORMAL=10, EXTENDED=64, TEXT_BYTES=98304, OVERHEAD=32;
    final int first, end, bytes;
    final boolean extended;
    ChatContext(int first,int end,int bytes,boolean extended) {
        this.first=first; this.end=end; this.bytes=bytes; this.extended=extended;
    }
    int turns() { return (end-first)/2; }
    int omitted() { return first/2; }

    // 页面重建或改选会话后，旧的开关不能再改写原记录。
    static final class Control {
        private final ChatBook book;
        private final int index;
        private final JSONArray rows;
        private final java.util.function.BooleanSupplier valid;
        private final Runnable save;
        Control(ChatBook book,int index,java.util.function.BooleanSupplier valid,Runnable save) {
            this.book=book; this.index=index; rows=book.messages(index); this.valid=valid; this.save=save;
        }
        private void check() {
            if(!valid.getAsBoolean() || index>=book.size() || book.messages(index)!=rows || book.trash(index))
                throw new IllegalStateException("Stale conversation");
        }
        ChatContext preview(String prompt) {
            check();
            try { return ChatPlan.forChat(book,index,rows.length(),prompt.trim(),book.state.optString("model","")).window; }
            catch(Exception e) { throw new IllegalStateException("Cannot preview conversation",e); }
        }
        void setExtended(boolean enabled) {
            check();
            book.extended(index,enabled);
            save.run();
        }
    }
    static int cost(String text) { return text.getBytes(StandardCharsets.UTF_8).length+OVERHEAD; }
    static String body(JSONObject row,String role) {
        if(row==null || !role.equals(row.opt("role")) || !(row.opt("content") instanceof String)) return null;
        String text=row.optString("content");
        return text.trim().isEmpty()?null:text;
    }
    static ChatContext plan(JSONArray history,int end,String prompt,boolean extended) {
        return plan(history,end,prompt,extended,0,TEXT_BYTES);
    }
    static ChatContext plan(JSONArray history,int end,String prompt,boolean extended,int reserved,int budget) {
        if(end<0 || end>history.length() || end%2!=0) throw new IllegalArgumentException("Unpaired history");
        int used=cost(prompt)+reserved, first=end;
        int limit=extended?EXTENDED:NORMAL;
        while(first>=2 && end-first<2*limit) {
            String q=body(history.optJSONObject(first-2),"user");
            String a=body(history.optJSONObject(first-1),"assistant");
            if(q==null || a==null) break;
            int pair=cost(q)+cost(a);
            if(pair>budget-used) break;
            first-=2;
            used+=pair;
        }
        return new ChatContext(first,end,used,extended);
    }
}
