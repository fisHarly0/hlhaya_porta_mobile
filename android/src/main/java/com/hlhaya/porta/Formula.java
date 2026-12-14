package com.hlhaya.porta;

import android.graphics.*;
import android.text.style.ReplacementSpan;
import java.util.*;

/** 使用 100 单位的基线盒子排版，分数和根号可以嵌套。解析失败保留原文。 */
final class Formula extends ReplacementSpan {
    private interface Ink { void at(Canvas c,Paint p,float x,float y); }
    private static final class Box {
        final float w,a,d;
        final Ink draw;
        Box(float w,float a,float d,Ink draw){ this.w=w; this.a=a; this.d=d; this.draw=draw; }
    }
    private static final Map<String,String> symbols=new HashMap<>();
    static {
        String pairs="alphaα betaβ gammaγ deltaδ epsilonε zetaζ etaη thetaθ iotaι kappaκ lambdaλ muμ nuν xiξ piπ rhoρ sigmaσ tauτ phiϕ chiχ psiψ omegaω "
                +"GammaΓ DeltaΔ ThetaΘ LambdaΛ XiΞ PiΠ SigmaΣ PhiΦ PsiΨ OmegaΩ times× cdot⋅ div÷ pm± mp∓ le≤ leq≤ ge≥ geq≥ neq≠ ne≠ approx≈ equiv≡ "
                +"infty∞ sum∑ prod∏ int∫ partial∂ nabla∇ in∈ notin∉ subset⊂ cup∪ cap∩ forall∀ exists∃ to→ rightarrow→ leftarrow← Rightarrow⇒ ldots… cdots⋯";
        for(String token:pairs.split(" ")) symbols.put(token.substring(0,token.length()-1),token.substring(token.length()-1));
        for(String token:"sin cos tan log ln lim min max exp".split(" ")) symbols.put(token,token);
    }
    private static final class Parser {
        final String s;
        final Paint measure=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        int pos,count;
        Parser(String s){ this.s=s; measure.setTypeface(Typeface.SERIF); }
        void check(boolean ok){ if(!ok) throw new IllegalArgumentException(); }
        void spaces(){while(pos<s.length() && Character.isWhitespace(s.charAt(pos))) pos++;}
        Box literal(String text,float em) {
            measure.setTextSize(em);
            return new Box(measure.measureText(text),-measure.ascent(),measure.descent(),(c,p,x,y)->{
                p.setTextSize(em); c.drawText(text,x,y,p);
            });
        }
        Box group(float em,int depth) {
            check(depth<10);
            List<Box> parts=new ArrayList<>();
            float w=0,a=0,d=0;
            spaces();
            while(pos<s.length() && s.charAt(pos)!='}') {
                Box base=atom(em,depth);
                Box sup=null,sub=null;
                spaces();
                while(pos<s.length() && (s.charAt(pos)=='^' || s.charAt(pos)=='_')) {
                    boolean high=s.charAt(pos++)=='^';
                    check(high?sup==null:sub==null);
                    Box script=atom(em*.68f,depth+1);
                    if(high) sup=script; else sub=script;
                    spaces();
                }
                Box b=sup==null && sub==null ? base : scripts(base,sup,sub,em);
                w+=b.w; a=Math.max(a,b.a); d=Math.max(d,b.d); parts.add(b);
            }
            check(!parts.isEmpty());
            return new Box(w,a,d,(c,p,x,y)->{
                for(Box b:parts){b.draw.at(c,p,x,y); x+=b.w;}
            });
        }
        Box atom(float em,int depth) {
            spaces(); check(pos<s.length() && depth<10 && ++count<192 && em>12);
            char ch=s.charAt(pos++);
            if(ch=='{') {
                Box b=group(em,depth+1);
                check(pos<s.length() && s.charAt(pos++)=='}');
                return b;
            }
            if(ch=='\\') {
                int start=pos;
                while(pos<s.length() && Character.isLetter(s.charAt(pos))) pos++;
                if(start==pos) {
                    check(pos<s.length() && ",;:{}| ".indexOf(s.charAt(pos))>=0);
                    char mark=s.charAt(pos++);
                    return literal("{}|".indexOf(mark)>=0?String.valueOf(mark):" ",em);
                }
                String name=s.substring(start,pos);
                if(name.equals("frac") || name.equals("dfrac") || name.equals("tfrac"))
                    return fraction(atom(em*.83f,depth+1),atom(em*.83f,depth+1),em);
                if(name.equals("sqrt")) {
                    spaces(); check(pos<s.length() && s.charAt(pos)!='[');
                    return root(atom(em,depth+1),em);
                }
                if(name.equals("left") || name.equals("right")) return atom(em,depth+1);
                String value=symbols.get(name);
                check(value!=null);
                return literal("±∓×÷⋅≈≥≤≠→".contains(value)?" "+value+" ":value,em);
            }
            check("}^_$%&#".indexOf(ch)<0 && !Character.isSurrogate(ch));
            return literal("=+<>-".indexOf(ch)>=0?" "+(ch=='-'?'−':ch)+" ":String.valueOf(ch),em);
        }
        Box scripts(Box base,Box top,Box low,float em) {
            float up=Math.max(em*.49f,base.a*.62f), down=Math.max(em*.29f,base.d*.93f);
            float width=Math.max(top==null?0:top.w,low==null?0:low.w);
            return new Box(base.w+width+em*.04f,Math.max(base.a,top==null?0:up+top.a),
                    Math.max(base.d,low==null?0:down+low.d),(c,p,x,y)->{
                base.draw.at(c,p,x,y);
                if(top!=null) top.draw.at(c,p,x+base.w,y-up);
                if(low!=null) low.draw.at(c,p,x+base.w,y+down);
            });
        }
        Box fraction(Box a,Box b,float em) {
            float w=Math.max(a.w,b.w)+em*.28f, axis=em*.31f, gap=em*.105f;
            float top=axis+gap+a.d, bottom=b.a+gap-axis;
            return new Box(w,top+a.a,bottom+b.d,(c,p,x,y)->{
                a.draw.at(c,p,x+(w-a.w)/2,y-top);
                b.draw.at(c,p,x+(w-b.w)/2,y+bottom);
                p.setStrokeWidth(em*.046f);
                c.drawLine(x+em*.045f,y-axis,x+w-em*.045f,y-axis,p);
            });
        }
        Box root(Box r,float em) {
            float lead=em*.66f, top=r.a+em*.07f;
            return new Box(r.w+lead+em*.12f,top+em*.08f,r.d,(c,p,x,y)->{
                p.setStrokeWidth(.052f*em);
                float foot=y+r.d*.55f;
                c.drawLine(x,y-.28f*em,x+.16f*em,y-.37f*em,p);
                c.drawLine(x+.16f*em,y-.37f*em,x+.34f*em,foot,p);
                c.drawLine(x+.34f*em,foot,x+.58f*em,y-top,p);
                c.drawLine(x+.58f*em,y-top,x+lead+r.w+.08f*em,y-top,p);
                r.draw.at(c,p,x+lead,y);
            });
        }
    }
    private final Box box;
    private Formula(Box box) { this.box=box; }
    static Formula parse(String raw,boolean display) {
        if(raw.isEmpty() || raw.length()>400) return null;
        try {
            Parser parser=new Parser(raw);
            Box result=parser.group(100,0);
            if(parser.pos!=raw.length() || (!display && result.w>1050)) return null;
            return new Formula(result);
        } catch(IllegalArgumentException invalid) { return null; }
    }
    @Override public int getSize(Paint p,CharSequence text,int start,int end,Paint.FontMetricsInt fm) {
        float scale=p.getTextSize()/100;
        if(fm!=null) {
            p.getFontMetricsInt(fm);
            fm.ascent=Math.min(fm.ascent,-(int)Math.ceil((box.a+5)*scale));
            fm.descent=Math.max(fm.descent,(int)Math.ceil((box.d+5)*scale));
            fm.top=Math.min(fm.top,fm.ascent); fm.bottom=Math.max(fm.bottom,fm.descent);
        }
        return (int)Math.ceil((box.w+10)*scale);
    }
    @Override public void draw(Canvas c,CharSequence text,int start,int end,float x,int top,int y,int bottom,Paint p) {
        float scale=p.getTextSize()/100;
        Paint math=new Paint(p);
        math.setTypeface(Typeface.SERIF); math.setSubpixelText(true); math.setAntiAlias(true);
        c.save(); c.translate(x,y); c.scale(scale,scale);
        box.draw.at(c,math,5,0); c.restore();
    }
}
