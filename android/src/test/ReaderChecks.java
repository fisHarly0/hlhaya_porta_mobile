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
    static final String QUESTION="怎么用 Python 求一元二次方程的根？";
    static final String ANSWER="### 先看判别式\n对 $ax^2+bx+c=0$，当 $a\\ne 0$ 时，求根公式是\n\n"
            +"$$\nx_{1,2}=\\frac{-b\\pm\\sqrt{b^2-4ac}}{2a}\n$$\n\n"
            +"用 `cmath` 也能处理负判别式。\n\n"
            +"```python\nfrom cmath import sqrt\n\ndef roots(a, b, c):\n    d = sqrt(b*b - 4*a*c)\n    return ((-b+d)/(2*a), (-b-d)/(2*a))\n```\n\n"
            +"例如 `roots(1, -3, 2)` 的两个根是 **2 和 1**。";

    int checkMark(MainActivity app) {
        android.graphics.Bitmap image = android.graphics.Bitmap.createBitmap(256,256,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(image);
        PortaMark mark = new PortaMark(app);
        mark.draw(c,128,128,256,0,0);
        verify(image.getPixel(60,174)!=0 && image.getPixel(128,52)==0 && image.getPixel(128,128)==0);
        image.eraseColor(0);
        mark.draw(c,128,128,256,760,0);
        verify(image.getPixel(48,128)!=0 && image.getPixel(128,128)!=0 && image.getPixel(208,128)!=0);
        image.eraseColor(0);
        mark.draw(c,128,128,256,1780,0);
        int f0 = app.dark ? 0xff3ae8a5 : 0xff0e6b47;
        int f1 = app.dark ? 0xffe0a342 : 0xffc07d2a;
        int f2 = app.dark ? 0xff155842 : 0xff92baa9;
        int dot = app.dark ? 0xfff2c166 : 0xffc07d2a;
        verify(image.getPixel(128,52)==f0);
        verify(image.getPixel(186,130)==f1);
        verify(image.getPixel(116,192)==f2);
        verify(image.getPixel(128,128)==dot);
        verify((image.getPixel(27,128) >>> 24) < 48 && image.getPixel(150,128)!=f0 && image.getPixel(150,128)!=f2);
        image.eraseColor(0);
        mark.draw(c,128,128,256,410,0,true);
        verify(image.getPixel(128,52)==f0 && image.getPixel(186,130)==f1 && image.getPixel(128,128)==dot);
        image.eraseColor(0);
        mark.draw(c,128,128,256,Opening.DURATION,1);
        verify(image.getPixel(27,128)==0 && image.getPixel(128,52)==f0 && image.getPixel(150,128)!=f0 && image.getPixel(150,128)!=f2);
        image.recycle();
        return total;
    }

    private void details(Ui u) {
        verify(Opening.travel(0)==0 && Opening.travel(2710)==1);
        for(int t=2120;t<2680;t+=40) verify(Opening.travel(t+40)>Opening.travel(t));
        verify(Opening.repeatTravel(0)==0 && Opening.repeatTravel(945)==1);
        for(int t=500;t<900;t+=40) verify(Opening.repeatTravel(t+40)>Opening.repeatTravel(t));
        ReplyBody prose=new ReplyBody(u,s->{});
        prose.display("沿着",false);
        View firstLine=prose.getChildAt(0);
        prose.display("沿着河边",false);
        verify(find(prose,"沿着河边")==firstLine);
        prose.display("沿着河边**散步**",true);
        verify(find(prose,"沿着河边散步")==firstLine);
        verify(((Spanned)((TextView)firstLine).getText()).getSpans(0,6,StyleSpan.class).length==1);
        ReplyBody changed=new ReplyBody(u,s->{});
        changed.display("$",false);
        changed.display("$$x^2$$",true);
        verify(find(changed,"复制公式")!=null);
        ReplyBody updated=new ReplyBody(u,s->{});
        updated.display("hello",false);
        updated.display("修正后的文本",true);
        verify(find(updated,"修正后的文本")!=null && find(updated,"hello")==null);
        String snippet="def square(x):\n    return x**2  # 平方\nname = 'a#b'";
        CharSequence code=CodeColor.style("python",snippet,u.dark);
        verify(snippet.contentEquals(code));
        verify(((Spanned)code).getSpans(0,code.length(),ForegroundColorSpan.class).length>=5);
        verify(CodeColor.style("unknown",snippet,false)==snippet);
        String big=new String(new char[33000]).replace('\0','x');
        verify(CodeColor.style("swift",big,true)==big);
        verify(CodeColor.style("json","{\"a\":1}",true) instanceof Spanned);
        verify(CodeColor.style("sql","SELECT * FROM users",false) instanceof Spanned);
        verify(Formula.parse("\\frac{1}{\\sqrt{2}}",true)!=null);
        verify(Formula.parse("\\frac{1}{",true)==null);
        verify(Formula.parse("\\unsupported{a}",true)==null);
        verify(Formula.parse("{{{{{{{{{{{{{1}}}}}}}}}}}}}",false)==null);
        verify(Formula.parse("x_i^2 + \\pi",false)!=null);
        verify(Formula.parse("a^2^3",true)==null);
        Spanned inline=(Spanned)ReplyText.format(u,"$a^2$ 和 \\(b_i\\)，`$code$`，价格 $5 和 $10");
        verify(inline.getSpans(0,inline.length(),Formula.class).length==2);
        String[] copied={""};
        ReplyBody expression=new ReplyBody(u,s->copied[0]=s);
        expression.display(ANSWER,true);
        find(expression,"复制公式").performClick();
        verify(copied[0].equals("x_{1,2}=\\frac{-b\\pm\\sqrt{b^2-4ac}}{2a}"));
        find(expression,"代码自动换行").performClick();
        verify(find(expression,"代码横向滚动")!=null);
        find(expression,"代码横向滚动").performClick();
        verify(find(expression,"代码自动换行")!=null);
        find(expression,"复制代码").performClick();
        verify(copied[0].startsWith("from cmath import sqrt") && copied[0].contains("def roots(a, b, c):"));
        ReplyBody raw=new ReplyBody(u,s->{});
        raw.display("$$\\unknown{b}$$",true);
        verify(find(raw,"$$\\unknown{b}$$")!=null && find(raw,"复制公式")==null);
        ReplyBody partial=new ReplyBody(u,s->{});
        String start="先看分式\n\n$$\n\\frac{";
        partial.display(start,false);
        View waiting=find(partial,"正在排版公式");
        verify(waiting!=null && find(partial,"复制公式")==null);
        partial.display(start+"1}{2",false);
        verify(waiting==find(partial,"正在排版公式"));
        partial.display(start+"1}{2}\n$$",false);
        verify(find(partial,"复制公式")!=null && find(partial,"正在排版公式")==null);
        ReplyBody stopped=new ReplyBody(u,s->{});
        stopped.display("$$\\frac{",false);
        stopped.display("$$\\frac{",true);
        verify(find(stopped,"$$\\frac{")!=null && find(stopped,"正在排版公式")==null);
        verify(SwipeRoot.horizontal(42,10,6) && !SwipeRoot.horizontal(10,42,6));
        verify(!SwipeRoot.commit(.07f,22) && SwipeRoot.commit(.4f,0) && SwipeRoot.commit(.15f,700));
        verify(RefreshHint.choose(60,new float[]{60,90,120})==120);
        verify(RefreshHint.choose(60,new float[]{90})==90);
        verify(RefreshHint.choose(60,new float[]{})==0);
        verify(RefreshHint.choose(120,new float[]{60,90})==0);
        verify(ScrollFollow.step(1,8)==1 && ScrollFollow.step(120,200)==120);
        verify(ScrollFollow.step(120,16)>ScrollFollow.step(120,8));
        int remaining=120-ScrollFollow.step(120,8);
        verify(Math.abs(remaining-ScrollFollow.step(remaining,8)-(120-ScrollFollow.step(120,16)))<=1);
        verify(ReplyFlow.interval(30)<ReplyFlow.interval(20000));
        android.icu.text.BreakIterator it=android.icu.text.BreakIterator.getCharacterInstance();
        String cluster="一起去看看路边的🌏👨‍👩‍👧‍👦和春天的樱花";
        int end=ReplyFlow.next(cluster,1,it);
        verify(end>1 && end<cluster.length() && it.isBoundary(end));
        verify(ReplyFlow.next("甲乙丙丁戊己",1,it)>1 && ReplyFlow.next("甲乙丙丁戊己",1,it)<6);
        String literal="这里是代码 `print('hello')`";
        verify(ReplyFlow.next(literal,1,it)==literal.length());
    }

    static JSONObject sample(int theme) throws Exception {
        JSONObject data=new JSONObject().put("theme",theme>2?theme-2:theme).put("intro",false).put("model","Porta");
        ChatBook book=new ChatBook(data);
        book.complete(0,"在台北，怎么安排一个慢节奏的早晨？",TOUR);
        book.rename(0,"河边的慢早晨");
        book.complete(1,"用 Python 整理一下路线？","### 按时间排序\n让 `sorted` 按每一站的时间排列，原来的顺序也能保留。\n\n"
                +"```python\nstops = ['09:40 码头', '08:30 北门']\n\nfor stop in sorted(stops):\n    print(stop)\n```\n\n**运行结果**\n\n1. 08:30 北门\n2. 09:40 码头");
        for(int i=1;i<=40;i++) book.complete(2,"第 "+i+" 天的记录","### 城市散步 · "+i+"\n\n街角有一家新开的书店。翻到一页旧地图，发现昨天经过的那栋楼曾是一座剧场。\n\n> 明天去看看河对岸。");
        book.rename(2,"四十天的散步日记");
        if(theme>2) {
            book.complete(3,QUESTION,ANSWER,Thought.read(new JSONObject()
                    .put("reasoning_summary",ThoughtChecks.SUMMARY)));
            book.rename(3,"Python 与求根公式");
            data.put("active",3);
        }
        return data;
    }
    int run(Ui u) {
        try {
            details(u);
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
