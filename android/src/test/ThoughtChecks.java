package com.hlhaya.porta;

import java.io.*;
import java.util.ArrayList;
import org.json.*;

final class ThoughtChecks {
    static final String SUMMARY="先用判别式区分实根和复根，再给出求根公式和一段可运行的 Python 示例。最后代入一组系数，检查两个根。";
    private int total;
    private void verify(boolean ok) {
        if(!ok) throw new AssertionError("thought "+total);
        total++;
    }
    private static String event(String json) {
        return "data: {\"choices\":[{\"delta\":"+json+"}]}\n\n";
    }
    private JSONObject stream(String events,java.util.function.Consumer<Thought> listener) throws Exception {
        InputStream input=new ByteArrayInputStream((events+"data: [DONE]\n\n").getBytes("UTF-8"));
        return new Relay().events(input,null,listener);
    }
    int run() throws Exception {
        ArrayList<Thought> seen=new ArrayList<>();
        String proof=event("{\"reasoning_content\":\"第一部分\",\"content\":null}");
        JSONObject data=stream(proof+event("{\"reasoning_content\":\"，第二部分\",\"content\":\"答\"}")+
                event("{\"reasoning_summary\":\"不能混合\",\"content\":\"案\"}"),seen::add);
        verify(seen.size()>0 && "第一部分".equals(seen.get(0).text));
        Thought note=Thought.read(Relay.responseMessage(data));
        verify(note.text.equals("第一部分，第二部分") && note.title().equals("思考过程"));
        verify(Relay.answer(data).equals("答案"));
        JSONObject state=new JSONObject();
        new ChatBook(state).complete(0,"问题",Relay.answer(data),note);
        JSONArray lines=new ChatBook(new JSONObject(state.toString())).messages(0);
        verify(Thought.read(lines.getJSONObject(1)).text.equals(note.text));
        String wire=Relay.payload("model",lines,"下一个",true).toString();
        verify(!wire.contains("reasoning_") && !wire.contains("部分") && wire.contains("答案"));
        verify(!ChatFiles.markdown("Title",lines).contains("部分"));
        verify(seen.get(seen.size()-1).text.equals(note.text));
        JSONObject plain=stream(event("{\"reasoning_content\":[],\"reasoning_summary\":null,\"content\":\"正文\"}"),null);
        verify(Thought.read(Relay.responseMessage(plain))==null && Relay.answer(plain).equals("正文"));
        verify(Thought.read(new JSONObject().put("reasoning_summary","  \n"))==null);
        JSONObject both=new JSONObject().put("reasoning_content","原文").put("reasoning_summary","摘要");
        verify(Thought.read(both).text.equals("摘要"));
        try { Relay.answer(stream(proof,null)); verify(false); }
        catch(Relay.Problem expected) { total++; }
        StringBuilder longText=new StringBuilder();
        while(longText.length()<Thought.LIMIT-1) longText.append('字');
        longText.append("🌱越界");
        Thought longNote=Thought.read(new JSONObject().put("reasoning_summary",longText.toString()));
        verify(longNote.text.length()==Thought.LIMIT && longNote.text.endsWith("字…"));
        return total;
    }

    static InputStream replayStream() {
        return new InputStream() {
            int cursor, note;
            byte[] frame;
            int offset;
            @Override public int read() throws IOException {
                byte[] buf=new byte[1];
                return read(buf,0,1)<0?-1:buf[0]&255;
            }
            @Override public int read(byte[] b,int off,int len) throws IOException {
                boolean preview=note<SUMMARY.length();
                String text=preview?SUMMARY:ReaderChecks.ANSWER;
                if(frame==null || offset==frame.length) {
                    if(cursor>text.length()) return -1;
                    try { Thread.sleep(preview?135:84); } catch(InterruptedException ignored){return -1;}
                    if(preview) {
                        int end=Math.min(note+3,text.length());
                        frame=delta(text.substring(note,end)).replace("\"content\"","\"reasoning_summary\"").getBytes("UTF-8");
                        note=end;
                    } else {
                        int end=Math.min(cursor+5,text.length());
                        boolean finished=cursor==text.length();
                        frame=(finished?"data: [DONE]\n\n":delta(text.substring(cursor,end))).getBytes("UTF-8");
                        cursor=finished?end+1:end;
                    }
                    offset=0;
                }
                int amount=Math.min(len,frame.length-offset);
                System.arraycopy(frame,offset,b,off,amount);
                offset+=amount;
                return amount;
            }
        };
    }

    private static String delta(String piece) {
        return "data: {\"choices\":[{\"delta\":{\"content\":"+JSONObject.quote(piece)+"}}]}\r\n\r\n";
    }
}
