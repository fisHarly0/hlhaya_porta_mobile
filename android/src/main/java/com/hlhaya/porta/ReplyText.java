package com.hlhaya.porta;

import android.graphics.*;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.*;
import java.util.regex.*;

/** 样式只加在显示副本上。链接保留目的地址，不请求图片、网页或执行 HTML。 */
final class ReplyText {
    private static final Pattern INLINE = Pattern.compile(
            "`([^`\\n]+)`|\\*\\*([^*\\n]+)\\*\\*|__([^_\\n]+)__|~~([^~\\n]+)~~"
            + "|(?<!\\*)\\*(?!\\s|\\*)([^*\\n]+?)(?<!\\s)\\*(?!\\*)"
            + "|(?<!!)\\[([^\\]\\n]{1,180})\\]\\((https?://[^\\s()]{1,1200})\\)"
            + "|(?<![\\\\$])\\$(?![\\s$])([^$\\n]{1,150}?)(?<!\\s)\\$(?![$0-9])|\\\\\\(([^\\n]{1,150}?)\\\\\\)");
    private static final Pattern TITLE=Pattern.compile("^ {0,3}(#{1,6})[ \\t]+(.+)$");
    private static final Pattern LIST=Pattern.compile("^( {0,8})([-+*]|[0-9]{1,8}[.)])[ \\t]+(?:\\[([ xX])\\][ \\t]+)?(.+)$");

    // 短代码用字体自身的高度绘底，避免把整行行距涂满。长代码交给系统换行。
    private static final class Chip extends ReplacementSpan {
        final int background,accent;
        Chip(int fg,int bg){ accent=fg; background=bg; }
        private Paint font(Paint src) {
            Paint p=new Paint(src);
            p.setTypeface(Typeface.MONOSPACE);
            p.setTextSize(src.getTextSize()*.92f);
            return p;
        }
        @Override public int getSize(Paint paint,CharSequence s,int a,int b,Paint.FontMetricsInt metrics) {
            if(metrics!=null) paint.getFontMetricsInt(metrics);
            return (int)Math.ceil(font(paint).measureText(s,a,b)+paint.getTextSize()*.5f);
        }
        @Override public void draw(Canvas c,CharSequence s,int a,int b,float x,int top,int y,int bottom,Paint paint) {
            Paint p=font(paint);
            float pad=paint.getTextSize()*.25f;
            float width=p.measureText(s,a,b)+2*pad;
            p.setColor(background);
            c.drawRoundRect(x,y+p.ascent()-pad*.35f,x+width,y+p.descent()+pad*.35f,pad*.85f,pad*.85f,p);
            p.setColor(accent);
            c.drawText(s,a,b,x+pad,y,p);
        }
    }
    private static void style(SpannableStringBuilder text,Object span,int from) {
        if(text.length()>from) text.setSpan(span,from,text.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    private static void inline(SpannableStringBuilder out,String line,int accent,int background) {
        Matcher m=INLINE.matcher(line);
        int cursor=0;
        while(m.find()) {
            out.append(line,cursor,m.start());
            int at=out.length();
            if(m.group(1)!=null) {
                out.append(m.group(1));
                if(m.group(1).length()<=12) style(out,new Chip(accent,background),at);
                else {
                    style(out,new TypefaceSpan("monospace"),at);
                    style(out,new RelativeSizeSpan(.94f),at);
                    style(out,new ForegroundColorSpan(accent),at);
                }
            } else if(m.group(2)!=null || m.group(3)!=null) {
                out.append(m.group(2)!=null ? m.group(2) : m.group(3));
                style(out,new StyleSpan(Typeface.BOLD),at);
            } else if(m.group(4)!=null) {
                out.append(m.group(4));
                style(out,new StrikethroughSpan(),at);
            } else if(m.group(5)!=null) {
                out.append(m.group(5));
                style(out,new StyleSpan(Typeface.ITALIC),at);
            } else if(m.group(8)!=null || m.group(9)!=null) {
                String raw=m.group(8)!=null?m.group(8):m.group(9);
                Formula math=Formula.parse(raw,false);
                out.append(m.group());
                if(math!=null) style(out,math,at);
            } else {
                out.append(m.group(6));
                style(out,new ForegroundColorSpan(accent),at);
                int url=out.length();
                out.append(" (").append(m.group(7)).append(')');
                style(out,new RelativeSizeSpan(.87f),url);
            }
            cursor=m.end();
        }
        out.append(line,cursor,line.length());
    }
    static CharSequence format(String value) { return format(null,value); }

    static CharSequence format(Ui u,String value) {
        int accent=u==null?0xff146859:u.ACCENT, background=u==null?0x20808880:u.BUBBLE;
        SpannableStringBuilder out=new SpannableStringBuilder();
        boolean code=false,first=true;
        for(String line:value.split("\n",-1)) {
            if(line.startsWith("```")) { code=!code; continue; }
            if(!first) out.append('\n');
            first=false;
            int at=out.length();
            if(code) {
                out.append(line);
                style(out,new TypefaceSpan("monospace"),at);
                continue;
            }
            Matcher title=TITLE.matcher(line), list=LIST.matcher(line);
            if(title.matches()) {
                inline(out,title.group(2),accent,background);
                style(out,new StyleSpan(Typeface.BOLD),at);
                int level=title.group(1).length();
                style(out,new RelativeSizeSpan(level==1?1.34f:level==2?1.21f:1.09f),at);
            } else if(list.matches()) {
                String marker=list.group(2);
                if(list.group(3)!=null) marker=list.group(3).equals(" ")?"☐":"☑";
                else if(marker.length()==1) marker="•";
                out.append(marker).append("  ");
                style(out,new ForegroundColorSpan(accent),at);
                inline(out,list.group(4),accent,background);
                if(u!=null) {
                    int indent=u.dp(6*list.group(1).length());
                    style(out,new LeadingMarginSpan.Standard(indent,indent+u.dp(13+marker.length()*6)),at);
                }
            } else inline(out,line,accent,background);
        }
        return code || out.length()==0 ? value : out;
    }
}
