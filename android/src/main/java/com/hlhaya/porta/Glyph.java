package com.hlhaya.porta;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** 共用 24dp 坐标，避免不同手机上的表情字体改变按钮的形状与基线。 */
final class Glyph extends View {
    final String name;
    private boolean confirmed;
    private int successColor;
    private final Runnable reset=()->{confirmed=false; invalidate();};
    void confirmCopy(int color) {
        if(!name.equals("copy")) return;
        removeCallbacks(reset);
        successColor=color; confirmed=true; invalidate();
        if(isAttachedToWindow()) postDelayed(reset,1250);
        else confirmed=false;
    }
    @Override protected void onDetachedFromWindow() {
        removeCallbacks(reset); confirmed=false;
        super.onDetachedFromWindow();
    }
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Glyph(Context context, String name, int color) {
        super(context);
        this.name = name;
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void path(Canvas c, float... v) {
        Path path = new Path();
        path.moveTo(v[0],v[1]);
        for(int i=2;i<v.length;i+=2) path.lineTo(v[i],v[i+1]);
        c.drawPath(path,p);
    }
    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(),getHeight());
        c.translate((getWidth()-s)/2,(getHeight()-s)/2);
        c.scale(s/24f,s/24f);
        if(confirmed) {
            int old=p.getColor();
            p.setColor(successColor);
            path(c,4,12,10,18,20,6);
            p.setColor(old);
            return;
        }
        switch(name) {
            case "menu":
                p.setStrokeWidth(2); path(c,3,8,21,8); path(c,3,16,15,16); break;
            case "new":
                Path square = new Path();
                square.moveTo(12,4); square.lineTo(6,4); square.quadTo(3,4,3,7);
                square.lineTo(3,18); square.quadTo(3,21,6,21); square.lineTo(17,21);
                square.quadTo(20,21,20,18); square.lineTo(20,12); c.drawPath(square,p);
                path(c,9,15,10,11,18.5f,2.5f,21.5f,5.5f,13,14,9,15); break;
            case "add":
                path(c,5,12,19,12); path(c,12,5,12,19); break;
            case "send":
                p.setStrokeWidth(2.35f); path(c,12,4,12,20); path(c,5,11,12,4,19,11); break;
            case "stop":
                p.setStyle(Paint.Style.FILL); c.drawRoundRect(5,5,19,19,2,2,p); break;
            case "mic":
                c.drawRoundRect(9,2,15,15,3,3,p); c.drawArc(5,5,19,19,0,180,false,p);
                path(c,12,19,12,22); break;
            case "copy":
                c.drawRoundRect(8,8,21,21,3,3,p);
                Path copy = new Path(); copy.moveTo(4,15); copy.quadTo(2.5f,14,2.5f,12);
                copy.lineTo(2.5f,5.5f); copy.quadTo(2.5f,2.5f,5.5f,2.5f);
                copy.lineTo(12,2.5f); copy.quadTo(14,2.5f,15,4); c.drawPath(copy,p); break;
            case "back":
                path(c,20,12,4,12); path(c,11,5,4,12,11,19); break;
            case "cross":
                path(c,6,6,18,18); path(c,18,6,6,18); break;
            case "down":
                p.setStrokeWidth(2.35f); path(c,5,9,12,16,19,9); break;
            case "next":
                path(c,9,5,16,12,9,19); break;
            case "search":
                c.drawCircle(10,10,7,p); path(c,15,15,21,21); break;
            case "check":
                path(c,4,12,10,18,20,6); break;
            case "chat":
                Path bubble = new Path();
                bubble.moveTo(3,21); bubble.lineTo(4,16);
                bubble.cubicTo(-1,7,6,3,12,3); bubble.cubicTo(24,3,24,20,12,20);
                bubble.lineTo(9,19); bubble.close(); c.drawPath(bubble,p); break;
            case "sliders":
                path(c,3,7,6,7); c.drawCircle(9,7,3,p); path(c,12,7,21,7);
                path(c,3,17,12,17); c.drawCircle(15,17,3,p); path(c,18,17,21,17); break;
            case "computer":
                c.drawRoundRect(2,4,22,17,2,2,p); path(c,12,17,12,21); path(c,8,21,16,21); break;
            case "pen":
                path(c,3,21,4,16,17,3,21,7,8,20,3,21); path(c,14,6,18,10); break;
            case "idea":
                Path bulb = new Path(); bulb.moveTo(9,17); bulb.lineTo(9,16);
                bulb.cubicTo(9,14,5,13,5,9); bulb.cubicTo(5,0,19,0,19,9);
                bulb.cubicTo(19,13,15,14,15,16); bulb.lineTo(15,17); bulb.close();
                c.drawPath(bulb,p); path(c,10,21,14,21); break;
            case "file":
                path(c,14,3,20,9,20,21,4,21,4,3,14,3,14,9,20,9);
                path(c,8,12,15,12); path(c,8,16,13,16); break;
            case "translate":
                path(c,2,6,15,6); path(c,8,3,8,6); path(c,12,6,10,11,7,14,3,17);
                path(c,5,9,7,12,10,15); path(c,12,21,17,10,22,21); path(c,14,17,20,17); break;
            case "share":
                path(c,5,10,3,10,3,21,21,21,21,10,19,10); path(c,12,15,12,2);
                path(c,7,7,12,2,17,7); break;
            case "branch":
                path(c,6,3,6,16); c.drawCircle(6,19,2.6f,p);
                path(c,6,13,11,13,17,7); c.drawCircle(18,5,2.6f,p); break;
            case "quote":
                c.drawRoundRect(3,4,10,12,2,2,p); c.drawRoundRect(14,4,21,12,2,2,p);
                c.drawArc(0,7,10,19,0,85,false,p); c.drawArc(11,7,21,19,0,85,false,p); break;
            case "latest":
                path(c,12,3,12,20); path(c,5,13,12,20,19,13); break;
            case "pin":
                path(c,9,3,20,14,15,14,11,18,5,12,9,8,9,3); path(c,8,15,3,20); break;
            case "more":
                p.setStyle(Paint.Style.FILL); for(int i=5;i<=19;i+=7) c.drawCircle(i,12,1.65f,p);
                break;
            case "bin":
                path(c,3,6,21,6); path(c,9,3,15,3); path(c,5,6,6,21,18,21,19,6);
                path(c,10,10,10,17); path(c,14,10,14,17); break;
        }
    }
}
