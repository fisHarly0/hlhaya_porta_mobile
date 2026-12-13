package com.hlhaya.porta;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 仅排版常见文本。保留消息原文用于复制和继续聊天，不解析 HTML 或加载远程内容。 */
final class ReplyText {
    private static final Pattern INLINE = Pattern.compile("\\*\\*([^*\\n]+)\\*\\*|`([^`\\n]+)`");
    private static final Pattern HEADING = Pattern.compile("^(#{1,3})\\s+(.+)$");

    private static void style(SpannableStringBuilder text, Object span, int from) {
        if (text.length() > from) text.setSpan(span,from,text.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    static CharSequence format(String value) {
        if (value.length() > 16000) return value;
        SpannableStringBuilder text = new SpannableStringBuilder();
        String[] lines = value.split("\n",-1);
        boolean code = false;
        boolean first = true;
        for (String line : lines) {
            if (line.startsWith("```")) { code = !code; continue; }
            if (!first) text.append('\n');
            first = false;
            int start = text.length();
            if (code) {
                text.append(line);
                style(text,new TypefaceSpan("monospace"),start);
                style(text,new BackgroundColorSpan(0x34808880),start);
                continue;
            }
            Matcher heading = HEADING.matcher(line);
            boolean title = heading.matches();
            if (title) line = heading.group(2);
            else if (line.startsWith("- ") || line.startsWith("* ")) line = "•  "+line.substring(2);
            Matcher tokens = INLINE.matcher(line);
            int offset = 0;
            while(tokens.find()) {
                text.append(line,offset,tokens.start());
                int at = text.length();
                if (tokens.group(1)!=null) {
                    text.append(tokens.group(1));
                    style(text,new StyleSpan(Typeface.BOLD),at);
                } else {
                    text.append(tokens.group(2));
                    style(text,new TypefaceSpan("monospace"),at);
                    style(text,new BackgroundColorSpan(0x34808880),at);
                }
                offset = tokens.end();
            }
            text.append(line,offset,line.length());
            if (title) {
                style(text,new StyleSpan(Typeface.BOLD),start);
                style(text,new RelativeSizeSpan(1.12f),start);
            }
        }
        return code || text.length()==0 ? value : text;
    }
}
