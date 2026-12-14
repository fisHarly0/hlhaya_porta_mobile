package com.hlhaya.porta;

import android.text.*;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import org.json.*;

final class ReaderChecks {
    private int total;
    private void verify(boolean value) {
        if(!value) throw new AssertionError("reader "+total);
        total++;
    }
    private View find(View root,String id) {
        if(id.equals(root.getContentDescription()) ||
                root instanceof TextView && id.contentEquals(((TextView)root).getText())) return root;
        if(root instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++) {
                View hit=find(group.getChildAt(i),id);
                if(hit!=null) return hit;
            }
        }
        return null;
    }
    private static final String TOUR="## 河边的慢早晨\n\n沿着**淡水河**往北走。全程约 `2.4 km`，不用赶时间。\n\n"
            +"| 时间 | 去哪里 | 停留 |\n|:---|:---|---:|\n| 08:30 | 北门站 | 10 分 |\n| 08:50 | 迪化街 | 40 分 |\n| 09:40 | 大稻埕码头 | 30 分 |\n\n"
            +"> 下雨就留在骑楼下，找一间店喝杯热茶。\n\n"
            +"### 出门前\n- [x] 存好离线地图\n- [ ] 带一把轻便的伞";
    static JSONObject sample(int theme) throws Exception {
        JSONObject data=new JSONObject().put("theme",theme).put("intro",false).put("model","Porta");
        ChatBook book=new ChatBook(data);
        book.complete(0,"在台北，怎么安排一个慢节奏的早晨？",TOUR);
        book.rename(0,"河边的慢早晨");
        book.complete(1,"用 Python 整理一下路线？","### 按时间排序\n让 `sorted` 按每一站的时间排列，原来的顺序也能保留。\n\n"
                +"```python\nstops = ['09:40 码头', '08:30 北门']\n\nfor stop in sorted(stops):\n    print(stop)\n```\n\n**运行结果**\n\n1. 08:30 北门\n2. 09:40 码头");
        for(int i=1;i<=40;i++) book.complete(2,"第 "+i+" 天的记录","### 城市散步 · "+i+"\n\n街角有一家新开的书店。翻到一页旧地图，发现昨天经过的那栋楼曾是一座剧场。\n\n> 明天去看看河对岸。");
        book.rename(2,"四十天的散步日记");
        return data;
    }
    int run(Ui u) {
        try {
            String[] copied={""};
            ReplyBody body=new ReplyBody(u,s->copied[0]=s);
            String lead="## 开始\n\n";
            body.display(lead+"```js\nx\n\n",false);
            View heading=body.getChildAt(0);
            View panel=body.getChildAt(1);
            verify(body.stableLength()==lead.length());
            verify(find(body,"开始")!=null);
            String code=lead+"```js\nx\n\n**y**\n```\n";
            body.display(code+"**结",false);
            verify(body.stableLength()==code.length());
            View frozenCode=body.getChildAt(1);
            verify(find(body,"x\n\n**y**")!=null);
            find(body,"复制代码").performClick();
            verify(copied[0].equals("x\n\n**y**\n"));
            body.display(code+"**结束**",true);
            verify(heading==body.getChildAt(0) && frozenCode==body.getChildAt(1));
            verify(panel==frozenCode);
            ReplyBody chunks=new ReplyBody(u,s->copied[0]=s);
            String crlf="~~~text\r\n你好\r\n";
            chunks.display(crlf,false);
            chunks.display(crlf+"world\r\n~~",false);
            chunks.display(crlf+"world\r\n~~~",true);
            find(chunks,"复制代码").performClick();
            verify(copied[0].equals("你好\nworld\n"));
            verify(find(body,"结束")!=null);
            ReplyBody table=new ReplyBody(u,s->{});
            table.display(TOUR,true);
            verify(find(table,"大稻埕码头")!=null && find(table,"停留")!=null);
            verify(find(table,"下雨就留在骑楼下，找一间店喝杯热茶。")!=null);
            ReplyBody bad=new ReplyBody(u,s->{});
            bad.display("甲 | 乙\n---|---\nA|B|C",true);
            verify(find(bad,"甲 | 乙\n---|---\nA|B|C")!=null);
            verify(ReplyText.format("2 * 3 * 4").toString().equals("2 * 3 * 4"));
            Spanned str=(Spanned)ReplyText.format(u,"**重点**  ~~已完成~~  `**原文**`");
            verify(str.toString().equals("重点  已完成  **原文**"));
            verify(str.getSpans(0,str.length(),StrikethroughSpan.class).length==1);
            verify(ReplyText.format("- [x] 核对\n- [ ] 完成").toString().equals("☑  核对\n☐  完成"));
            verify(ReplyText.format("[文档](https://example.org)").toString().contains("https://example.org"));
            verify(ReplyText.format("<a>原文</a>").toString().equals("<a>原文</a>"));
            ReplyBody longText=new ReplyBody(u,s->{});
            StringBuilder source=new StringBuilder();
            for(int i=0;i<36;i++) {
                source.append("### 标题 ").append(i).append("\n");
                for(int j=0;j<72;j++) source.append("树影和阳光一起移动。");
                source.append("\n\n");
                longText.display(source.toString(),false);
            }
            verify(longText.stableLength()==source.length() && source.length()>24000);
            View first=longText.getChildAt(0);
            longText.display(source+"**收尾**",true);
            verify(first==longText.getChildAt(0) && find(longText,"收尾")!=null);
            Transcript thread=new Transcript(u,new Transcript.Actions(){
                public void edit(int i){}
                public void quote(String s){}
            });
            JSONArray turns=new ChatBook(sample(1)).messages(2);
            thread.build(turns,null,4);
            verify(find(thread,"第 3 天的记录")!=null && find(thread,"第 40 天的记录")==null);
            verify(thread.hasNewer() && find(thread,"查看更早的消息")!=null);
            find(thread,"查看之后的消息").performClick();
            verify(find(thread,"第 11 天的记录")!=null && find(thread,"第 40 天的记录")==null);
            find(thread,"回到最新").performClick();
            verify(find(thread,"第 40 天的记录")!=null && !thread.hasNewer());
            verify(find(thread,"第 32 天的记录")==null);
            find(thread,"查看更早的消息").performClick();
            verify(find(thread,"第 32 天的记录")!=null);
            return total;
        } catch(Exception e) { throw new AssertionError(e); }
    }
}
