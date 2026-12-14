package com.hlhaya.porta;

import android.text.*;
import android.text.style.ForegroundColorSpan;
import java.util.*;

/** 只为已声明的语言着色。偏移量始终对应原字符，不执行或改写片段。 */
final class CodeColor {
    private static final int KEY=0,STRING=1,COMMENT=2,NUMBER=3,CALL=4;
    private static final int[] LIGHT={0xff893e87,0xff11664b,0xff616c69,0xff9a4b12,0xff245d9a};
    private static final int[] DARK={0xffedaaec,0xff97dec1,0xffa5b3ac,0xffffbb89,0xff9ecaff};
    private static Set<String> words(String list) {
        return new HashSet<>(Arrays.asList(list.split(" ")));
    }
    private static final Set<String> C=words("js javascript jsx ts typescript tsx java kotlin kt swift rust rs go c h cpp c++ csharp cs c# dart json jsonc");
    private static final Set<String> HASH=words("python py python3 bash sh zsh shell ruby rb yaml yml");
    private static final Set<String> SQL=words("sql mysql sqlite postgresql");
    private static final Set<String> KEYS=words("as assert async await break case catch class const continue def default defer delete do elif else enum except export extends false final finally for from func fun function guard if implements import in interface is lambda let match module mut new nil not null of package pass private protected public raise ref return self static struct super switch this throw throws true try type typeof using val var void while with yield and or none fn pub use impl elif bool int string double float char long override open where echo fi then done");
    private static final Set<String> QUERY=words("select from where group by having order limit offset left outer inner right join on as and or not null insert into update set delete drop values distinct count sum avg create table asc desc between like case when then end true false");
    private static boolean ident(char c) { return c=='_' || Character.isLetterOrDigit(c); }
    private static int next(String s,int start,String marker) {
        int end=s.indexOf(marker,start);
        return end<0?s.length():end+marker.length();
    }
    private static int quote(String s,int start,char q) {
        int i=start+1;
        while(i<s.length()) {
            char c=s.charAt(i++);
            if(c==q || (c=='\n' && q!='`')) break;
            if(c=='\\' && i<s.length()) i++;
        }
        return i;
    }
    static CharSequence style(String lang,String src,boolean dark) {
        if(src.isEmpty() || src.length()>32000 || lang.length()>100) return src;
        String name=lang.toLowerCase(Locale.ROOT).trim().split("\\s+",2)[0];
        boolean hash=HASH.contains(name), cStyle=C.contains(name), sql=SQL.contains(name);
        if(!hash && !cStyle && !sql) return src;
        int[] colors=dark?DARK:LIGHT;
        SpannableStringBuilder result=new SpannableStringBuilder(src);
        int total=0;
        for(int i=0;i<src.length();) {
            int a=i, kind=-1;
            char ch=src.charAt(i++);
            if((hash && ch=='#') || (cStyle && src.startsWith("//",a)) || (sql && src.startsWith("--",a))) {
                i=next(src,i,"\n"); kind=COMMENT;
            } else if((cStyle || sql) && src.startsWith("/*",a)) {
                i=next(src,i+1,"*/"); kind=COMMENT;
            } else if(ch=='\'' || ch=='"' || ch=='`') {
                if(hash && i+1<src.length() && src.charAt(i)==ch && src.charAt(i+1)==ch)
                    i=next(src,i+2,src.substring(a,i+2));
                else i=quote(src,a,ch);
                int k=i;
                while(k<src.length() && Character.isWhitespace(src.charAt(k))) k++;
                kind=k<src.length() && src.charAt(k)==':'?CALL:STRING;
            } else if(Character.isDigit(ch)) {
                while(i<src.length() && (ident(src.charAt(i)) || src.charAt(i)=='.')) i++;
                kind=NUMBER;
            } else if(ident(ch)) {
                while(i<src.length() && ident(src.charAt(i))) i++;
                String word=src.substring(a,i);
                if(sql?QUERY.contains(word.toLowerCase(Locale.ROOT)):KEYS.contains(word) ||
                        word.equals("True") || word.equals("False") || word.equals("None")) kind=KEY;
                else if(i<src.length() && src.charAt(i)=='(') kind=CALL;
            }
            if(kind>=0) {
                if(++total>1200) return src;
                result.setSpan(new ForegroundColorSpan(colors[kind]),a,i,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return result;
    }
}
