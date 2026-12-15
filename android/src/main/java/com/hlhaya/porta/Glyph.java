package com.hlhaya.porta;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** 统一 24dp 光学网格与 1.75dp 基准线宽的编辑感线性图标集。 */
final class Glyph extends View {
    final String name;
    private boolean confirmed;
    private int successColor;
    private final Runnable reset=()->{confirmed=false; invalidate();};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();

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
    Glyph(Context context, String name, int color) {
        super(context);
        this.name = name;
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.75f);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void line(Canvas c, float... v) {
        scratch.rewind();
        scratch.moveTo(v[0],v[1]);
        for(int i=2;i<v.length;i+=2) scratch.lineTo(v[i],v[i+1]);
        c.drawPath(scratch,p);
    }
    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(),getHeight());
        c.translate((getWidth()-s)/2f,(getHeight()-s)/2f);
        c.scale(s/24f,s/24f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.75f);
        if(confirmed) {
            int old=p.getColor();
            p.setColor(successColor);
            p.setStrokeWidth(2.1f);
            line(c,4.5f,12.5f,9.6f,17.6f,19.5f,6.8f);
            p.setColor(old);
            return;
        }
        switch(name) {
            case "menu":
                p.setStrokeWidth(1.9f);
                line(c,3.5f,8.2f,20.5f,8.2f);
                line(c,3.5f,15.8f,14.5f,15.8f);
                break;
            case "new":
                scratch.rewind();
                scratch.moveTo(12,4); scratch.lineTo(6.5f,4);
                scratch.quadTo(4,4,4,6.5f); scratch.lineTo(4,17.5f);
                scratch.quadTo(4,20,6.5f,20); scratch.lineTo(17.5f,20);
                scratch.quadTo(20,20,20,17.5f); scratch.lineTo(20,12);
                c.drawPath(scratch,p);
                line(c,10,14,10.9f,10.7f,18.2f,3.4f,20.6f,5.8f,13.3f,13.1f,10,14);
                break;
            case "add":
                p.setStrokeWidth(1.9f);
                line(c,5.5f,12,18.5f,12);
                line(c,12,5.5f,12,18.5f);
                break;
            case "attach":
                scratch.rewind();
                scratch.moveTo(15.5f,6.8f);
                scratch.lineTo(8.3f,14);
                scratch.cubicTo(6.8f,15.5f,6.8f,17.9f,8.3f,19.4f);
                scratch.cubicTo(9.8f,20.9f,12.2f,20.9f,13.7f,19.4f);
                scratch.lineTo(19.5f,13.6f);
                scratch.cubicTo(21.6f,11.5f,21.6f,8.1f,19.5f,6);
                scratch.cubicTo(17.4f,3.9f,14,3.9f,11.9f,6);
                scratch.lineTo(6,11.9f);
                c.drawPath(scratch,p);
                break;
            case "expand":
                line(c,14.5f,4.5f,19.5f,4.5f,19.5f,9.5f);
                line(c,19.5f,4.5f,13.8f,10.2f);
                line(c,9.5f,19.5f,4.5f,19.5f,4.5f,14.5f);
                line(c,4.5f,19.5f,10.2f,13.8f);
                break;
            case "select":
                line(c,5,6.5f,19,6.5f);
                line(c,5,12,15.5f,12);
                line(c,5,17.5f,11.5f,17.5f);
                line(c,16.5f,14.5f,16.5f,20);
                line(c,14.8f,14.5f,18.2f,14.5f);
                line(c,14.8f,20,18.2f,20);
                break;
            case "user":
                c.drawCircle(12,8.4f,3.6f,p);
                scratch.rewind();
                scratch.moveTo(5.2f,19.5f);
                scratch.cubicTo(5.2f,15.4f,8.2f,14.2f,12,14.2f);
                scratch.cubicTo(15.8f,14.2f,18.8f,15.4f,18.8f,19.5f);
                c.drawPath(scratch,p);
                break;
            case "replay":
                c.drawArc(4.8f,4.8f,19.2f,19.2f,-55,285,false,p);
                line(c,16.8f,4.4f,16.8f,8.8f,12.4f,8.8f);
                break;
            case "send":
                p.setStrokeWidth(2.15f);
                line(c,12,5,12,19);
                line(c,6.5f,10.5f,12,5,17.5f,10.5f);
                break;
            case "stop":
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(6.5f,6.5f,17.5f,17.5f,2.6f,2.6f,p);
                break;
            case "copy":
                c.drawRoundRect(8.5f,8.5f,20,20,2.8f,2.8f,p);
                scratch.rewind();
                scratch.moveTo(5.5f,15.2f);
                scratch.quadTo(4,15.2f,4,13.5f);
                scratch.lineTo(4,6.5f);
                scratch.quadTo(4,4,6.5f,4);
                scratch.lineTo(13.5f,4);
                scratch.quadTo(15.2f,4,15.2f,5.5f);
                c.drawPath(scratch,p);
                break;
            case "back":
                p.setStrokeWidth(1.9f);
                line(c,19.5f,12,4.5f,12);
                line(c,10.8f,5.7f,4.5f,12,10.8f,18.3f);
                break;
            case "cross":
                p.setStrokeWidth(1.9f);
                line(c,6.5f,6.5f,17.5f,17.5f);
                line(c,17.5f,6.5f,6.5f,17.5f);
                break;
            case "down":
                p.setStrokeWidth(2.05f);
                line(c,6.5f,9.5f,12,15,17.5f,9.5f);
                break;
            case "next":
                p.setStrokeWidth(1.95f);
                line(c,9.5f,6.5f,15,12,9.5f,17.5f);
                break;
            case "search":
                c.drawCircle(10.5f,10.5f,6.5f,p);
                line(c,15.3f,15.3f,20,20);
                break;
            case "check":
                p.setStrokeWidth(2.1f);
                line(c,4.8f,12.4f,9.8f,17.4f,19.4f,7.2f);
                break;
            case "alert":
                c.drawCircle(12,12,8.5f,p);
                line(c,12,8,12,12.6f);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12,16.1f,1.1f,p);
                break;
            case "chat":
                scratch.rewind();
                scratch.moveTo(4.5f,19.5f); scratch.lineTo(5.6f,15.8f);
                scratch.cubicTo(2.4f,11.8f,4.2f,4.8f,12,4.8f);
                scratch.cubicTo(19.8f,4.8f,21.5f,14.2f,15.6f,17.8f);
                scratch.cubicTo(13.2f,19.3f,9.9f,19.2f,7.8f,18.4f);
                scratch.close();
                c.drawPath(scratch,p);
                break;
            case "sliders":
                line(c,4,7.5f,7.5f,7.5f); c.drawCircle(10,7.5f,2.5f,p); line(c,12.5f,7.5f,20,7.5f);
                line(c,4,16.5f,11.5f,16.5f); c.drawCircle(14,16.5f,2.5f,p); line(c,16.5f,16.5f,20,16.5f);
                break;
            case "computer":
                c.drawRoundRect(3,4.5f,21,16.5f,2.5f,2.5f,p);
                line(c,12,16.5f,12,20); line(c,8.2f,20,15.8f,20);
                break;
            case "pen":
                line(c,4,20,5.2f,15.4f,15.9f,4.7f,19.3f,8.1f,8.6f,18.8f,4,20);
                line(c,13.8f,6.8f,17.2f,10.2f);
                break;
            case "summary":
                c.drawRoundRect(4.5f,4,19.5f,20,3,3,p);
                line(c,8,9,16,9); line(c,8,12.8f,16,12.8f); line(c,8,16.5f,12.8f,16.5f);
                break;
            case "spark":
                scratch.rewind();
                scratch.moveTo(12,3.5f);
                scratch.quadTo(12.6f,11.4f,20.5f,12);
                scratch.quadTo(12.6f,12.6f,12,20.5f);
                scratch.quadTo(11.4f,12.6f,3.5f,12);
                scratch.quadTo(11.4f,11.4f,12,3.5f);
                scratch.close();
                c.drawPath(scratch,p);
                break;
            case "idea":
                scratch.rewind();
                scratch.moveTo(9.2f,16.8f); scratch.lineTo(9.2f,15.6f);
                scratch.cubicTo(9.2f,14,5.8f,12.7f,5.8f,9.2f);
                scratch.cubicTo(5.8f,5.4f,8.6f,3.2f,12,3.2f);
                scratch.cubicTo(15.4f,3.2f,18.2f,5.4f,18.2f,9.2f);
                scratch.cubicTo(18.2f,12.7f,14.8f,14,14.8f,15.6f);
                scratch.lineTo(14.8f,16.8f); scratch.close();
                c.drawPath(scratch,p);
                line(c,9.8f,20.2f,14.2f,20.2f);
                break;
            case "file":
                line(c,14,3.5f,19.5f,9,19.5f,20.5f,4.5f,20.5f,4.5f,3.5f,14,3.5f,14,9,19.5f,9);
                line(c,8,13,15.5f,13); line(c,8,16.5f,13,16.5f);
                break;
            case "translate":
                line(c,3.5f,6.8f,14.5f,6.8f); line(c,9,4.2f,9,6.8f);
                scratch.rewind();
                scratch.moveTo(12.2f,6.8f); scratch.quadTo(10.4f,12.4f,4.5f,16.2f);
                c.drawPath(scratch,p);
                line(c,6.5f,10.2f,11.2f,14.6f);
                line(c,12.8f,19.8f,16.8f,10.5f,20.8f,19.8f);
                line(c,14.2f,16.8f,19.4f,16.8f);
                break;
            case "share":
                line(c,6.5f,10.5f,4.5f,10.5f,4.5f,19.5f,19.5f,19.5f,19.5f,10.5f,17.5f,10.5f);
                line(c,12,14.5f,12,4.2f);
                line(c,8.2f,8,12,4.2f,15.8f,8);
                break;
            case "branch":
                c.drawCircle(7,6,2.2f,p);
                c.drawCircle(7,18,2.2f,p);
                c.drawCircle(17,8.5f,2.2f,p);
                line(c,7,8.2f,7,15.8f);
                scratch.rewind();
                scratch.moveTo(7,15.5f);
                scratch.cubicTo(7,12,17,13.5f,17,10.7f);
                c.drawPath(scratch,p);
                break;
            case "quote":
                c.drawCircle(7.5f,10,2.7f,p);
                c.drawCircle(16.2f,10,2.7f,p);
                scratch.rewind();
                scratch.moveTo(10.2f,10.5f); scratch.cubicTo(10.2f,15.2f,7.8f,17.4f,5.2f,18.2f);
                scratch.moveTo(18.9f,10.5f); scratch.cubicTo(18.9f,15.2f,16.5f,17.4f,13.9f,18.2f);
                c.drawPath(scratch,p);
                break;
            case "latest":
                p.setStrokeWidth(2.0f);
                line(c,12,5.2f,12,18.5f);
                line(c,6.8f,13.4f,12,18.6f,17.2f,13.4f);
                break;
            case "pin":
                line(c,9.5f,4,19.5f,14,15,14.4f,11.6f,17.8f,6.2f,12.4f,9.6f,9,9.5f,4);
                line(c,8.8f,15.2f,4.5f,19.5f);
                break;
            case "more":
                p.setStyle(Paint.Style.FILL);
                for(int i=6;i<=18;i+=6) c.drawCircle(i,12,1.5f,p);
                break;
            case "bin":
                line(c,4.5f,6.5f,19.5f,6.5f); line(c,9.5f,4,14.5f,4);
                line(c,6.2f,6.5f,7.2f,19.5f,16.8f,19.5f,17.8f,6.5f);
                line(c,10,10.5f,10,16); line(c,14,10.5f,14,16);
                break;
            case "archive":
                c.drawRoundRect(3.5f,4.5f,20.5f,8.5f,1.8f,1.8f,p);
                line(c,5,8.5f,5.6f,19.2f,18.4f,19.2f,19,8.5f);
                line(c,9.5f,13,14.5f,13);
                break;
            case "image":
                c.drawRoundRect(3.5f,4.5f,20.5f,19.5f,3,3,p);
                c.drawCircle(15.6f,8.9f,1.45f,p);
                line(c,4.5f,16.8f,9.4f,11.9f,13.4f,15.9f,16,13.3f,19.5f,16.8f);
                break;
            case "mic":
                c.drawRoundRect(9,3.6f,15,13.4f,3,3,p);
                c.drawArc(6,7.6f,18,17.2f,0,180,false,p);
                line(c,12,17.2f,12,20.6f); line(c,8.6f,20.6f,15.4f,20.6f);
                break;
            case "layers":
                line(c,12,4,20,8.2f,12,12.4f,4,8.2f,12,4);
                line(c,4,12.4f,12,16.6f,20,12.4f);
                line(c,4,16.4f,12,20.6f,20,16.4f);
                break;
            case "shield":
                scratch.rewind();
                scratch.moveTo(12,3.5f);
                scratch.lineTo(19,6.2f);
                scratch.lineTo(19,11.6f);
                scratch.cubicTo(19,16.2f,15.8f,19.2f,12,20.6f);
                scratch.cubicTo(8.2f,19.2f,5,16.2f,5,11.6f);
                scratch.lineTo(5,6.2f);
                scratch.close();
                c.drawPath(scratch,p);
                break;
            case "folder":
                scratch.rewind();
                scratch.moveTo(3.5f,7.2f);
                scratch.quadTo(3.5f,5.2f,5.5f,5.2f);
                scratch.lineTo(9.4f,5.2f);
                scratch.lineTo(11.4f,7.6f);
                scratch.lineTo(18.5f,7.6f);
                scratch.quadTo(20.5f,7.6f,20.5f,9.6f);
                scratch.lineTo(20.5f,17.2f);
                scratch.quadTo(20.5f,19.2f,18.5f,19.2f);
                scratch.lineTo(5.5f,19.2f);
                scratch.quadTo(3.5f,19.2f,3.5f,17.2f);
                scratch.close();
                c.drawPath(scratch,p);
                break;
            case "chart":
                line(c,4,19.5f,20,19.5f);
                line(c,7,19.5f,7,13.5f);
                line(c,12,19.5f,12,7.5f);
                line(c,17,19.5f,17,10.5f);
                break;
            case "ban":
                c.drawCircle(12,12,8.2f,p);
                line(c,6.3f,6.3f,17.7f,17.7f);
                break;
            case "globe":
                c.drawCircle(12,12,8.4f,p);
                c.drawOval(8.4f,3.6f,15.6f,20.4f,p);
                line(c,4,12,20,12);
                break;
        }
    }
}
