package com.hlhaya.porta;

import android.graphics.*;
import android.text.Layout;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.*;

/** 完成的段落直接留在原处。流式更新只替换尚未结束的区块，围栏内的空行不分段。 */
final class ReplyBody extends LinearLayout {
    private final Ui u;
    private final Consumer<String> copy;
    private int fixed, frozen, cursor, lineStart, tableCells;
    private String fence;
    private String previous="";
    private int openAt=-1, pendingMath=-1;
    private TextView streamingCode, tail;
    private boolean plain;
    private String codeLanguage="";
    private static final int MAX_BLOCKS=112;
    private static final Pattern OPEN=Pattern.compile("^ {0,3}(`{3,}|~{3,})([^`]*)$");
    private static final Pattern RULE=Pattern.compile("^ {0,3}(?:-{3,}|\\*{3,}|_{3,}) *$");
    private static final Pattern TITLE=Pattern.compile("^ {0,3}#{1,6}[ \\t]+.*");
    private static final Pattern DIVIDER=Pattern.compile(":?-{3,}:?");

    ReplyBody(Ui ui,Consumer<String> copy) {
        super(ui);
        u=ui; this.copy=copy;
        setOrientation(VERTICAL);
    }

    int stableLength() { return frozen; }

    void display(String raw,boolean done) {
        // Relay 只追加文字。历史重载或服务端修订已有内容时重建这一条。
        if(!previous.isEmpty() && !raw.startsWith(previous)) {
            fixed=frozen=cursor=lineStart=tableCells=0;
            fence=null; openAt=-1; streamingCode=tail=null; pendingMath=-1;
        }
        // 公式逐段到达时保持同一块留白。换行、可能的闭合符和停止都要重新判定。
        if(pendingMath>=0 && !done && raw.length()-pendingMath<=404) {
            String delta=raw.substring(previous.length());
            if(delta.indexOf('\n')<0 && delta.indexOf('$')<0 && delta.indexOf(']')<0) {
                previous=raw;
                return;
            }
        }
        pendingMath=-1;
        // 保持未闭合代码面板的横向阅读位置。收口后继续使用同一个面板。
        if(streamingCode!=null && openAt==frozen && fence!=null && getChildCount()==fixed+1) {
            int first=raw.indexOf('\n',frozen)+1;
            int scan=lineStart;
            while(scan<raw.length()) {
                int e=raw.indexOf('\n',scan);
                if(e<0) break;
                String line=raw.substring(scan,e);
                scan=e+1;
                if(closes(line,fence)) {
                    updateCode(raw.substring(first,scan-line.length()-1),true);
                    streamingCode=null; openAt=-1; fence=null;
                    fixed=getChildCount(); frozen=cursor=lineStart=scan;
                    break;
                }
            }
            if(fence!=null) {
                lineStart=scan; cursor=raw.length();
                String tail=raw.substring(scan);
                int end=closes(tail,fence)?scan:raw.length();
                updateCode(raw.substring(first,end),done);
                if(done) { frozen=cursor; fixed=getChildCount(); streamingCode=null; }
                previous=done?"":raw;
                return;
            }
        }
        // 只追加普通段落时复用原来的文字布局。跨行或变成围栏、公式等结构时交回块解析。
        if(tail!=null && getChildCount()==fixed+1 && raw.indexOf('\n',cursor)<0) {
            String line=raw.substring(frozen);
            if(isProse(line)) {
                boolean same=raw.length()==previous.length();
                if(!same) {
                    boolean append=plain && simple(raw,previous.length());
                    if(append) tail.append(raw,previous.length(),raw.length());
                    else tail.setText(ReplyText.format(u,line));
                    plain=append;
                }
                cursor=raw.length();
                if(done) { fixed=getChildCount(); frozen=cursor; tail=null; }
                previous=done?"":raw;
                return;
            }
        }
        tail=null;
        if(getChildCount()>fixed) removeViews(fixed,getChildCount()-fixed);
        int stableCells=tableCells;
        while(cursor<raw.length() && fixed<MAX_BLOCKS) {
            int e=raw.indexOf('\n',cursor);
            if(e<0) { cursor=raw.length(); break; }
            String line=raw.substring(lineStart,e);
            cursor=e+1;
            if(line.endsWith("\r")) line=line.substring(0,line.length()-1);
            if(fence!=null) {
                if(closes(line,fence)) { fence=null; commit(raw,cursor); }
            } else {
                Matcher open=OPEN.matcher(line);
                if(open.matches()) {
                    commit(raw,lineStart);
                    fence=open.group(1);
                } else if(line.trim().isEmpty() || (cursor-frozen>=2400 && !line.contains("|"))) {
                    commit(raw,cursor);
                }
            }
            lineStart=cursor;
            stableCells=tableCells;
        }
        // 未写完的代码或表格仍保持相同版式。最后一帧只需收尾。
        if(frozen<raw.length()) section(raw.substring(frozen),!done);
        if(done) { fixed=getChildCount(); frozen=raw.length(); }
        else tableCells=stableCells;
        previous=done?"":raw;
    }
    private void commit(String raw,int end) {
        if(end<=frozen) return;
        section(raw.substring(frozen,end),false);
        fixed=getChildCount();
        frozen=end;
    }
    private static boolean closes(String line,String fence) {
        int i=0;
        while(i<line.length() && line.charAt(i)==' ') i++;
        if(i>3 || !line.startsWith(fence,i)) return false;
        i+=fence.length();
        while(i<line.length() && line.charAt(i)==fence.charAt(0)) i++;
        return line.substring(i).trim().isEmpty();
    }
    private void addBlock(View view,int space) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        if(getChildCount()>0) lp.topMargin=u.dp(space);
        addView(view,lp);
    }

    private TextView prose(String raw) {
        TextView t=u.label("",15.5f,u.INK_BODY,false);
        t.setText(ReplyText.format(u,raw));
        t.setTextIsSelectable(true);
        t.setLineSpacing(u.dp(6.5f),1);
        t.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        return t;
    }

    private boolean isProse(String line) {
        if(line.isEmpty() || line.startsWith(">") || mathStart(line)) return false;
        return !OPEN.matcher(line).matches() && !RULE.matcher(line).matches() && !TITLE.matcher(line).matches();
    }
    private boolean simple(String s,int start) {
        // 首批里先排除列表、命令和所有可在后续匹配闭合符的标记。
        if(start==0 && (s.isEmpty() || !Character.isLetter(s.charAt(0)))) return false;
        for(int i=start;i<s.length();i++)
            if("`*_~[$\\\r\n".indexOf(s.charAt(i))>=0) return false;
        return true;
    }

    private void section(String raw,boolean streaming) {
        String block=raw.replace("\r\n","\n");
        int end=block.length();
        while(end>0 && block.charAt(end-1)=='\n') end--;
        if(end==0) return;
        block=block.substring(0,end);
        int first=block.indexOf('\n');
        Matcher open=OPEN.matcher(first<0?block:block.substring(0,first));
        if(open.matches() && getChildCount()<MAX_BLOCKS) {
            String source=first<0?"":block.substring(first+1);
            int last=source.lastIndexOf('\n')+1;
            if(closes(source.substring(last),open.group(1))) source=source.substring(0,last);
            code(open.group(2).trim(),source);
            return;
        }
        if(block.trim().isEmpty()) return;
        if(streaming && block.length()==raw.length() && first<0 && isProse(block)) {
            tail=prose(block);
            plain=simple(block,0);
            addBlock(tail,11);
            return;
        }
        String[] lines=block.split("\n",-1);
        for(int i=0;i<lines.length;) {
            String line=lines[i];
            if(getChildCount()>=MAX_BLOCKS) {
                TextView rest=u.label(join(lines,i,lines.length),15.5f,u.INK_BODY,false);
                rest.setTextIsSelectable(true); rest.setLineSpacing(u.dp(6.5f),1);
                addBlock(rest,12);
                return;
            }
            if(line.trim().isEmpty()){ i++; continue; }
            if(TITLE.matcher(line).matches()) {
                int space=line.trim().startsWith("###") ? 16 : 20;
                addBlock(prose(line),space); i++; continue;
            }
            if(RULE.matcher(line).matches()) {
                View rule=new View(u); rule.setBackgroundColor(u.LINE); rule.setMinimumHeight(u.dp(1));
                addBlock(rule,18); i++; continue;
            }
            if(line.startsWith(">")) {
                StringBuilder quote=new StringBuilder();
                while(i<lines.length && lines[i].startsWith(">")) {
                    if(quote.length()>0) quote.append('\n');
                    quote.append(lines[i++].substring(1).trim());
                }
                LinearLayout card=u.stack(true);
                card.setGravity(Gravity.FILL_VERTICAL);
                card.setBackground(u.card(u.COPPER_SOFT,14,u.dark ? 0xff453216 : 0xffe2d0b4));
                card.setPadding(u.dp(13),u.dp(11),u.dp(14),u.dp(11));
                View stripe=new View(u); stripe.setBackground(u.card(u.COPPER,2,0));
                LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(u.dp(2),-1);
                slp.topMargin=u.dp(2); slp.bottomMargin=u.dp(2);
                card.addView(stripe,slp);
                TextView words=prose(quote.toString());
                words.setTextSize(15);
                words.setTextColor(u.MUTE); words.setPadding(u.dp(12),0,0,0);
                u.place(card,words,0,-2,1);
                addBlock(card,14); continue;
            }
            if(mathStart(line)) {
                int next=equation(lines,i);
                if(next>i) { i=next; continue; }
                if(streaming && lines.length-i<=13) {
                    int length=join(lines,i,lines.length).length();
                    if(length<=404) {
                        pendingMath=frozen+block.length()-length;
                        TextView dots=u.centered("· · ·",20,u.COPPER,false);
                        dots.setContentDescription("正在排版公式");
                        dots.setBackground(u.card(u.dark?u.PAPER_ALT:u.SURFACE,16,u.LINE));
                        dots.setMinimumHeight(u.dp(74));
                        addBlock(dots,14);
                        return;
                    }
                }
            }
            if(hasTable(lines,i)) {
                int next=table(lines,i);
                if(next>i) { i=next; continue; }
            }
            int start=i++;
            while(i<lines.length && !lines[i].startsWith(">") && !TITLE.matcher(lines[i]).matches()
                    && !RULE.matcher(lines[i]).matches() && !mathStart(lines[i]) && !hasTable(lines,i)) i++;
            addBlock(prose(join(lines,start,i)),11);
        }
    }

    private static boolean mathStart(String line) {
        String s=line.trim();
        return s.startsWith("$$") || s.startsWith("\\[");
    }
    private int equation(String[] lines,int start) {
        String t=lines[start].trim();
        String closer=t.startsWith("$$")?"$$":"\\]";
        int end=start;
        while((end==start && t.length()<4) || !lines[end].trim().endsWith(closer)) {
            if(++end>=lines.length || end-start>12) return start;
        }
        String raw=join(lines,start,end+1).trim();
        String source=raw.substring(2,raw.length()-2).trim();
        Formula math=Formula.parse(source,true);
        if(math==null) {
            TextView fallback=u.label(raw,15,u.INK_BODY,false);
            fallback.setTextIsSelectable(true); addBlock(fallback,11);
            return end+1;
        }
        LinearLayout row=u.stack(true);
        row.setBackground(u.card(u.dark?u.PAPER_ALT:u.SURFACE,16,u.LINE));
        row.setMinimumHeight(u.dp(76)); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(u.dp(6),u.dp(2),u.dp(6),u.dp(2));
        HorizontalScrollView scroll=pan();
        scroll.setFillViewport(true);
        TextView expression=u.label("",19,u.INK,false);
        android.text.SpannableString span=new android.text.SpannableString(" ");
        span.setSpan(math,0,1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        expression.setText(span); expression.setGravity(Gravity.CENTER);
        expression.setContentDescription(source);
        u.pad(expression,12,18);
        scroll.addView(expression);
        u.place(row,scroll,0,-2,1);
        u.place(row,u.action("copy","复制公式",u.MUTE,18,()->copy.accept(source)),44,44,0);
        addBlock(row,14);
        return end+1;
    }

    private static String join(String[] lines,int start,int end) {
        if(end==start+1) return lines[start];
        return String.join("\n",Arrays.copyOfRange(lines,start,end));
    }
    private static String[] cells(String s) {
        String t=s.trim();
        if(t.startsWith("|")) t=t.substring(1);
        if(t.endsWith("|") && !t.endsWith("\\|")) t=t.substring(0,t.length()-1);
        return t.split("(?<!\\\\)\\|",-1);
    }
    private static boolean hasTable(String[] lines,int i) {
        if(i+1>=lines.length || !lines[i].contains("|") || !lines[i+1].contains("|")
                || !lines[i+1].contains("---") || lines[i+1].length()>500) return false;
        String[] align=cells(lines[i+1]);
        if(align.length<2 || align.length>10 || align.length!=cells(lines[i]).length) return false;
        for(String a:align) if(!DIVIDER.matcher(a.trim()).matches()) return false;
        return true;
    }
    private int table(String[] lines,int start) {
        int stop=start+2;
        while(stop<lines.length && lines[stop].contains("|")) stop++;
        String[] align=cells(lines[start+1]);
        int count=(stop-start-1)*align.length;
        if(count+tableCells>144) return start;
        for(int i=start;i<stop;i++) if(cells(lines[i]).length!=align.length) return start;
        tableCells+=count;

        FrameLayout frame=new FrameLayout(u);
        frame.setBackground(u.card(u.SURFACE,14,0));
        frame.setForeground(u.card(Color.TRANSPARENT,14,u.LINE));
        frame.setClipToOutline(true);
        TableLayout grid=new TableLayout(u);
        grid.setStretchAllColumns(true);
        int rowIdx=0;
        for(int i=start;i<stop;i++) {
            if(i==start+1) continue;
            TableRow row=new TableRow(u);
            boolean head=i==start;
            row.setBackgroundColor(head ? u.SURFACE_HEAD : (rowIdx%2==0 ? u.SURFACE : u.PAPER));
            String[] parts=cells(lines[i]);
            for(int col=0;col<align.length;col++) {
                TextView cell=prose(parts[col].trim().replace("\\|","|"));
                cell.setTextSize(13.5f);
                cell.setMaxWidth(u.dp(206)); cell.setMinWidth(u.dp(72));
                cell.setLineSpacing(u.dp(3),1);
                cell.setPadding(u.dp(14),u.dp(11),u.dp(14),u.dp(11));
                if(head) { cell.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); cell.setTextColor(u.ACCENT); }
                String direction=align[col].trim();
                cell.setGravity(!direction.endsWith(":")?Gravity.START:
                        direction.startsWith(":")?Gravity.CENTER_HORIZONTAL:Gravity.END);
                row.addView(cell);
            }
            grid.addView(row,new TableLayout.LayoutParams(-1,-2));
            if(i<stop-1) {
                View sep=new View(u);
                sep.setBackgroundColor(head ? u.LINE : u.LINE_SOFT);
                grid.addView(sep,new TableLayout.LayoutParams(-1,1));
            }
            if(!head) rowIdx++;
        }
        HorizontalScrollView pan=pan();
        pan.setFillViewport(true);
        pan.addView(grid);
        frame.addView(pan,new FrameLayout.LayoutParams(-1,-2));
        addBlock(frame,14);
        return stop;
    }

    private HorizontalScrollView pan() {
        HorizontalScrollView v=new HorizontalScrollView(u);
        v.setHorizontalScrollBarEnabled(false);
        v.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        return v;
    }
    private void updateCode(String source,boolean closing) {
        String normalized=source.replace("\r\n","\n");
        streamingCode.setTag(normalized);
        String shown=normalized.endsWith("\n")?normalized.substring(0,normalized.length()-1):normalized;
        streamingCode.setText(shown.length()<4096 || closing ? CodeColor.style(codeLanguage,shown,u.dark):shown);
    }
    private void code(String lang,String source) {
        LinearLayout panel=u.stack(false);
        panel.setBackground(u.card(u.PAPER_ALT,16,0));
        panel.setForeground(u.card(Color.TRANSPARENT,16,u.LINE));
        panel.setClipToOutline(true);
        LinearLayout head=u.stack(true);
        head.setBackgroundColor(u.SURFACE_HEAD);
        head.setPadding(u.dp(14),0,u.dp(6),0);
        head.setMinimumHeight(u.dp(42));
        View dot=new View(u);
        dot.setBackground(u.card(lang.isEmpty()?u.FAINT:u.COPPER,4,0));
        u.place(head,dot,7,7,0);
        u.place(head,new Space(u),8,1,0);
        TextView langLabel=u.single(lang.isEmpty()?"代码":lang,12.5f,u.MUTE);
        langLabel.setTypeface(Typeface.create(Typeface.MONOSPACE,Typeface.NORMAL));
        u.place(head,langLabel,0,-2,1);

        TextView body=u.label("",13.5f,u.INK,false);
        body.setTag(source);
        HorizontalScrollView pan=pan();
        pan.setHorizontalFadingEdgeEnabled(true);
        pan.setFadingEdgeLength(u.dp(14));

        FrameLayout wrapHit=new Motion.Pressable(u);
        TextView wrap=u.centered("换行",12,u.MUTE,true);
        wrap.setBackground(u.card(Color.TRANSPARENT,11,u.LINE));
        wrap.setPadding(u.dp(10),u.dp(4),u.dp(10),u.dp(4));
        wrapHit.setContentDescription("代码自动换行");
        wrapHit.addView(wrap,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        u.tap(wrapHit,Color.TRANSPARENT,16,()->{
            Motion.tick(wrapHit);
            boolean on=!wrap.isSelected();
            wrap.setSelected(on);
            wrap.setText(on?"横滑":"换行");
            wrapHit.setContentDescription(on?"代码横向滚动":"代码自动换行");
            wrap.setTextColor(on?u.ACCENT:u.MUTE);
            wrap.setBackground(u.card(on?u.SURFACE:Color.TRANSPARENT,11,on?u.BUBBLE_LINE:u.LINE));
            pan.scrollTo(0,0);
            body.setMaxWidth(on && pan.getWidth()>0?pan.getWidth():Integer.MAX_VALUE);
        });
        pan.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(wrap.isSelected() && r>l && body.getMaxWidth()!=r-l) body.setMaxWidth(r-l);
        });
        u.place(head,wrapHit,58,42,0);
        u.place(head,u.action("expand","全屏查看代码",u.MUTE,16,()->ReaderSheet.code(u,lang,(String)body.getTag(),copy)),40,42,0);
        u.place(head,u.action("copy","复制代码",u.MUTE,17,()->copy.accept((String)body.getTag())),42,42,0);
        panel.addView(head);
        View sep=new View(u); sep.setBackgroundColor(u.LINE);
        panel.addView(sep,new LayoutParams(-1,1));
        String text=source.endsWith("\n")?source.substring(0,source.length()-1):source;
        body.setText(CodeColor.style(lang,text,u.dark));
        if(fence!=null) { openAt=frozen; streamingCode=body; codeLanguage=lang; }
        body.setTypeface(Typeface.MONOSPACE); body.setTextIsSelectable(true);
        body.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        body.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        body.setLineSpacing(u.dp(5.5f),1); body.setPadding(u.dp(15),u.dp(14),u.dp(15),u.dp(14));
        pan.addView(body); panel.addView(pan); addBlock(panel,14);
    }
}
