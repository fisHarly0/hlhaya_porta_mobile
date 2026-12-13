package com.hlhaya.porta;

import android.graphics.*;
import android.view.View;

/** 与 artwork/06-p01.svg 共用 256 坐标系。开场和首页终点用同一个绘制器。 */
final class PortaMark {
    private final Path[] faces = {
        polygon(128,42, 198,82, 174,96, 128,70, 82,96, 82,150, 58,164, 58,82),
        polygon(198,82, 198,168, 128,208, 104,194, 174,154, 174,96),
        polygon(128,208, 58,168, 82,154, 128,180, 152,166, 152,110, 174,96, 174,154, 128,180)
    };
    private final Path core = polygon(128,98, 154,113, 154,143, 128,158, 102,143, 102,113);
    private final PathMeasure outline = new PathMeasure(
            polygon(128,42, 202.5f,85, 202.5f,171, 128,214, 53.5f,171, 53.5f,85),true);
    private final Path trail = new Path();
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearGradient tile = new LinearGradient(12,12,244,244,
            0xff181c22,0xff08090c,Shader.TileMode.CLAMP);
    private final int[] silver = {0xfff8fafc,0xff94a3b8,0xff334155};
    private final int[] tint;
    private final int paper;
    private static final int[] DX = {-24,36,-12}, DY = {-32,0,34};

    PortaMark(Ui u) {
        paper = u.PAPER;
        tint = u.dark ? new int[]{0xff8cdbc2,0xff5ca696,0xffd8b788}
                      : new int[]{0xff166b5c,0xff56a18a,0xffc79662};
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
    }

    private static Path polygon(float... a) {
        Path path = new Path();
        path.moveTo(a[0],a[1]);
        for (int i=2; i<a.length; i+=2) path.lineTo(a[i],a[i+1]);
        path.close();
        return path;
    }

    private void paint(int color, float alpha, float stroke) {
        brush.setColor(color);
        brush.setAlpha(Math.round(255*alpha));
        brush.setStyle(stroke == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        brush.setStrokeWidth(stroke);
    }

    static float unit(float t) { return Math.max(0,Math.min(1,t)); }
    static float ease(float t) { float p=unit(t); return p*p*(3-2*p); }
    static float out(float t) { float k = 1-unit(t); return 1-k*k*k; }
    static float mix(float a,float b,float p) { return a+(b-a)*p; }
    private static int blend(int a,int b,float p) {
        return Color.rgb(Math.round(mix(Color.red(a),Color.red(b),p)),
                Math.round(mix(Color.green(a),Color.green(b),p)),
                Math.round(mix(Color.blue(a),Color.blue(b),p)));
    }

    void draw(Canvas c,float cx,float cy,float size,float ms,float dock) {
        c.save();
        c.translate(cx,cy);
        c.scale(size/256f,size/256f);
        c.translate(-128,-128);
        float shell = ease((ms-185)/330)*(1-dock);
        float arc = out(ms/455);
        if (shell > 0) {
            float half = 116*out((ms-120)/440);
            float edge = 128-half;
            float r = mix(half,52,ease((ms-215)/355));
            paint(Color.WHITE,shell,0);
            brush.setShader(tile);
            c.drawRoundRect(edge,edge,256-edge,256-edge,r,r,brush);
            brush.setShader(null);
            paint(0xff64748b,shell,4);
            c.drawRoundRect(edge,edge,256-edge,256-edge,r,r,brush);
            paint(0xff64748b,.28f*shell,1.5f);
            c.drawRoundRect(edge+9,edge+9,247-edge,247-edge,r*.83f,r*.83f,brush);
        }
        if (ms<770) {
            trail.rewind();
            outline.getSegment(0,outline.getLength()*arc,trail,true);
            paint(blend(tint[0],0xffb5e4d3,shell),1-ease((ms-460)/310),3);
            c.save();
            c.scale(.16f+.84f*arc,.16f+.84f*arc,128,128);
            c.rotate(-68*(1-arc),128,128);
            c.drawPath(trail,brush);
            c.restore();
        }
        for (int i=0;i<3;i++) {
            float t = (ms-170-i*86)/440;
            float p = out(t);
            if (t<=0) continue;
            c.save();
            c.translate(DX[i]*(1-p),DY[i]*(1-p));
            c.rotate(-39*(1-p),128,128);
            c.scale(.56f+.44f*p,.56f+.44f*p,128,128);
            float alpha = ease(t*1.65f);
            paint(blend(tint[i],silver[i],shell),alpha,0);
            c.drawPath(faces[i],brush);
            paint(blend(0xff08090c,paper,dock),alpha,2.6f);
            c.drawPath(faces[i],brush);
            c.restore();
        }
        float seal = out((ms-455)/285);
        if (seal>0) {
            c.save();
            c.scale(.3f+.7f*seal,.3f+.7f*seal,128,128);
            c.rotate(30*(1-seal),128,128);
            paint(blend(0xff08090c,paper,dock),seal,0);
            c.drawPath(core,brush);
            paint(blend(0xfff8fafc,tint[0],dock),seal,3.2f);
            c.drawPath(core,brush);
            c.restore();
        }
        paint(blend(tint[0],0xfff1f5f9,shell),1,0);
        c.drawCircle(128,128,8+5*(float)Math.sin(Math.PI*unit(ms/285)),brush);
        c.restore();
    }

    static final class Home extends View {
        private final PortaMark logo;
        Home(Ui u) {
            super(u);
            logo = new PortaMark(u);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c) {
            logo.draw(c,getWidth()*.5f,getHeight()*.5f,getWidth()*1.26f,1000,1);
        }
    }
}
