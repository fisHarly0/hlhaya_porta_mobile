package com.hlhaya.porta;

import android.graphics.*;
import android.view.View;

/** 与 artwork/06-p01.svg 共用 256 坐标系。开场与首页终点共用同一绘制器，避免交接跳变。 */
final class PortaMark {
    private static final float DEG = (float)(Math.PI / 180.0);
    private final Path[] faces = {
        polygon(128,42, 198,82, 174,96, 128,70, 82,96, 82,150, 58,164, 58,82),
        polygon(198,82, 198,168, 128,208, 104,194, 174,154, 174,96),
        polygon(128,208, 58,168, 82,154, 128,180, 152,166, 152,110, 174,96, 174,154, 128,180)
    };
    // 0.75x 净空内六角（外缘 x=149.0 与 Face 2 笔直内缘 x=153.3 之间留出 4.3px 完整净空）。
    private final Path core = polygon(128,105.5f, 147.5f,116.75f, 147.5f,139.25f,
            128,150.5f, 108.5f,139.25f, 108.5f,116.75f);
    private final Path clipFaces = new Path();
    private final Path work = new Path();
    private final RectF box = new RectF();
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint auraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix sheenMatrix = new Matrix();
    private final LinearGradient sheenGrad;
    private final RadialGradient auraGrad, igniteGrad;
    private final int[] tint;
    private final int paper, fg, coreStroke, coreDot;
    private final boolean dark;

    PortaMark(Ui u) {
        dark = u.dark;
        paper = u.PAPER;
        if (dark) {
            fg = 0xff3ae8a5;
            tint = new int[]{0xff3ae8a5, 0xffe0a342, 0xff155842};
            coreStroke = 0xff3ae8a5;
            coreDot = 0xfff2c166;
        } else {
            fg = 0xff0e6b47;
            tint = new int[]{0xff0e6b47, 0xffc07d2a, 0xff92baa9};
            coreStroke = 0xff0e6b47;
            coreDot = 0xffc07d2a;
        }
        for (Path f : faces) clipFaces.addPath(f);
        sheenGrad = new LinearGradient(-44, -44, 44, 44,
                new int[]{0x00ffffff, 0x48ffffff, 0x00ffffff},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        sheenPaint.setShader(sheenGrad);
        auraGrad = new RadialGradient(128, 128, 128,
                new int[]{(fg & 0x00ffffff) | 0x26000000, 0x00000000},
                new float[]{0.08f, 1f}, Shader.TileMode.CLAMP);
        igniteGrad = new RadialGradient(128, 128, 128,
                new int[]{(coreDot & 0x00ffffff) | 0x38000000, 0x00000000},
                new float[]{0.06f, 1f}, Shader.TileMode.CLAMP);
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
    }

    private static Path polygon(float... a) {
        Path path = new Path();
        path.moveTo(a[0], a[1]);
        for (int i = 2; i < a.length; i += 2) path.lineTo(a[i], a[i + 1]);
        path.close();
        return path;
    }

    private void paint(int color, float alpha, float stroke) {
        brush.setColor(color);
        brush.setAlpha(Math.round(255 * unit(alpha)));
        brush.setStyle(stroke == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        brush.setStrokeWidth(stroke);
    }

    static float unit(float t) { return Math.max(0f, Math.min(1f, t)); }
    static float ease(float t) { float p = unit(t); return p * p * (3f - 2f * p); }
    static float out(float t) { float k = 1f - unit(t); return 1f - k * k * k; }
    static float mix(float a, float b, float p) { return a + (b - a) * p; }

    /** Newton-Raphson cubic-bezier 求解，零对象分配。 */
    static float bezier(float t, float x1, float y1, float x2, float y2) {
        float p = unit(t);
        if (p <= 0f) return 0f;
        if (p >= 1f) return 1f;
        float cx = 3f * x1, bx = 3f * (x2 - x1) - cx, ax = 1f - cx - bx;
        float cy = 3f * y1, by = 3f * (y2 - y1) - cy, ay = 1f - cy - by;
        float u = p;
        for (int i = 0; i < 6; i++) {
            float dx = ((ax * u + bx) * u + cx) * u - p;
            float d = (3f * ax * u + 2f * bx) * u + cx;
            if (Math.abs(dx) < 1e-5f || Math.abs(d) < 1e-6f) break;
            u -= dx / d;
        }
        if (u < 0f || u > 1f) {
            float lo = 0f, hi = 1f;
            u = p;
            for (int i = 0; i < 12; i++) {
                float x = ((ax * u + bx) * u + cx) * u;
                if (x < p) lo = u; else hi = u;
                u = 0.5f * (lo + hi);
            }
        }
        return ((ay * u + by) * u + cy) * u;
    }

    static float expoOut(float t) { return bezier(t, 0.16f, 1.00f, 0.30f, 1.00f); }
    static float silkSweep(float t) { return bezier(t, 0.28f, 0.04f, 0.14f, 1.00f); }
    static float silkUnfurl(float t) { return bezier(t, 0.22f, 0.12f, 0.12f, 1.00f); }
    static float whipSnapIn(float t) { return bezier(t, 0.68f, 0.00f, 0.84f, 1.00f); }
    static float elasticBloom(float t) { return bezier(t, 0.16f, 1.18f, 0.30f, 1.00f); }
    static float handoffEase(float t) { return bezier(t, 0.22f, 1.00f, 0.36f, 1.00f); }

    private static int blend(int a, int b, float p) {
        float k = unit(p);
        return Color.rgb(Math.round(mix(Color.red(a), Color.red(b), k)),
                Math.round(mix(Color.green(a), Color.green(b), k)),
                Math.round(mix(Color.blue(a), Color.blue(b), k)));
    }

    private void buildLeftChevron(float moveP, float extP) {
        float arcOut = (float)Math.sin(Math.PI * moveP);
        float ax = mix(44f, 58f, moveP) - 7.5f * arcOut;
        float ay = mix(128f, 82f, moveP) - 4.0f * arcOut;
        float angTop = mix(-55.305f, -29.7449f, moveP) * DEG;
        float angBot = mix(55.305f, 90.0f, moveP) * DEG;
        float uTx = (float)Math.cos(angTop), uTy = (float)Math.sin(angTop);
        float uBx = (float)Math.cos(angBot), uBy = (float)Math.sin(angBot);
        float nTx = -uTy, nTy = uTx, nBx = uBy, nBy = -uBx;
        float th = mix(13.6f, 24.0f, ease(moveP * 0.50f + extP * 0.50f));
        float half = (angBot - angTop) * 0.5f;
        float bis = (angTop + angBot) * 0.5f;
        float miter = th / (float)Math.sin(half);
        float extA = silkUnfurl(extP / 0.64f);
        float extB = silkSweep((extP - 0.24f) / 0.76f);
        float lenTop = mix(55.34f, 80.6226f, extA);
        float lenBot = mix(55.34f, 82.0f, extA);

        float p4x = (float)Math.cos(bis) * miter, p4y = (float)Math.sin(bis) * miter;
        float p0x = uTx * lenTop, p0y = uTy * lenTop;
        float p6x = uBx * lenBot, p6y = uBy * lenBot;
        float p3x = p0x + th * nTx * (1f - extA);
        float p3y = p0y + mix(th * nTy, 28.0f, extA);
        float p5x = p6x + mix(th * nBx, 24.0f, extA);
        float p5y = p6y + mix(th * nBy, -14.0f, extA);
        float p1x = p0x + 70.0f * extB, p1y = p0y + 40.0f * extB;
        float p2x = p3x + 46.0f * extB, p2y = p3y + 26.0f * extB;

        work.rewind();
        work.moveTo(ax + p0x, ay + p0y);
        work.lineTo(ax + p1x, ay + p1y);
        work.lineTo(ax + p2x, ay + p2y);
        work.lineTo(ax + p3x, ay + p3y);
        work.lineTo(ax + p4x, ay + p4y);
        work.lineTo(ax + p5x, ay + p5y);
        work.lineTo(ax + p6x, ay + p6y);
        work.lineTo(ax, ay);
        work.close();
    }

    private void buildRightChevron(float moveP, float extP) {
        float arcOut = (float)Math.sin(Math.PI * moveP);
        float ax = mix(212f, 198f, moveP) + 7.5f * arcOut;
        float ay = mix(128f, 168f, moveP) + 4.0f * arcOut;
        float angUp = mix(235.305f, 270.0f, moveP) * DEG;
        float angLow = mix(124.695f, 150.2551f, moveP) * DEG;
        float uUx = (float)Math.cos(angUp), uUy = (float)Math.sin(angUp);
        float uLx = (float)Math.cos(angLow), uLy = (float)Math.sin(angLow);
        float nUx = uUy, nUy = -uUx, nLx = -uLy, nLy = uLx;
        float th = mix(13.6f, 24.0f, ease(moveP * 0.50f + extP * 0.50f));
        float half = (angUp - angLow) * 0.5f;
        float bis = (angUp + angLow) * 0.5f;
        float miter = th / (float)Math.sin(half);
        float extA = silkUnfurl(extP / 0.88f);
        float lenUp = mix(55.34f, 86.0f, extA);
        float lenLow = mix(55.34f, 80.6226f, extA);

        float p4x = (float)Math.cos(bis) * miter, p4y = (float)Math.sin(bis) * miter;
        float p0x = uUx * lenUp, p0y = uUy * lenUp;
        float p2x = uLx * lenLow, p2y = uLy * lenLow;
        float p5x = p0x + mix(th * nUx, -24.0f, extA);
        float p5y = p0y + mix(th * nUy, 14.0f, extA);
        float p3x = p2x + mix(th * nLx, -24.0f, extA);
        float p3y = p2y + mix(th * nLy, -14.0f, extA);

        work.rewind();
        work.moveTo(ax + p0x, ay + p0y);
        work.lineTo(ax, ay);
        work.lineTo(ax + p2x, ay + p2y);
        work.lineTo(ax + p3x, ay + p3y);
        work.lineTo(ax + p4x, ay + p4y);
        work.lineTo(ax + p5x, ay + p5y);
        work.close();
    }

    private void drawFace2Growth(Canvas c, float p, int col, float alpha, float seamA) {
        if (p <= 0.004f) return;
        Path path;
        if (p >= 0.996f) {
            path = faces[2];
        } else {
            float s1 = silkUnfurl(p / 0.54f);
            float s2 = silkSweep((p - 0.30f) / 0.70f);
            float s2a = expoOut(s2 / 0.46f);
            float s2b = silkSweep((s2 - 0.18f) / 0.82f);
            float obx = mix(58f, 128f, s1), oby = mix(168f, 208f, s1);
            float ibx = mix(82f, 128f, s1), iby = mix(154f, 180f, s1);
            float mixX = mix(ibx, 152f, s2a), mixY = mix(iby, 166f, s2a);
            float moxX = mix(ibx, 174f, s2a), moxY = mix(iby, 154f, s2a);
            float tixX = mix(mixX, 152f, s2b), tixY = mix(mixY, 110f, s2b);
            float toxX = mix(moxX, 174f, s2b), toxY = mix(moxY, 96f, s2b);
            work.rewind();
            work.moveTo(obx, oby);
            work.lineTo(58f, 168f); work.lineTo(82f, 154f); work.lineTo(ibx, iby);
            work.lineTo(mixX, mixY); work.lineTo(tixX, tixY); work.lineTo(toxX, toxY);
            work.lineTo(moxX, moxY); work.lineTo(ibx, iby);
            work.close();
            path = work;
        }
        paint(col, alpha, 0);
        c.drawPath(path, brush);
        if (seamA > 0.01f) {
            paint(paper, seamA * alpha, 2.6f);
            c.drawPath(path, brush);
        }
    }

    private void drawHexRipple(Canvas c, float ms, float tStart, float tEnd, float maxScale) {
        if (ms < tStart || ms > tEnd) return;
        float p = expoOut((ms - tStart) / (tEnd - tStart));
        float alpha = (float)Math.pow(1f - p, 1.5) * (dark ? 0.62f : 0.46f);
        if (alpha <= 0.01f) return;
        float sc = mix(0.28f, maxScale, p);
        float rot = mix(-24f, 6f, p);
        c.save();
        c.rotate(rot, 128f, 128f);
        c.scale(sc, sc, 128f, 128f);
        paint(coreDot, alpha, mix(2.6f, 0.7f, p) / sc);
        c.drawPath(core, brush);
        c.restore();
    }

    private void drawSheen(Canvas c, float ms, float startMs, float durMs) {
        float p = (ms - startMs) / durMs;
        if (p <= 0f || p >= 1f) return;
        c.save();
        c.clipPath(clipFaces);
        float sweep = mix(-50f, 310f, ease(p));
        sheenMatrix.setTranslate(sweep, sweep);
        sheenGrad.setLocalMatrix(sheenMatrix);
        sheenPaint.setAlpha(Math.round(255 * (dark ? 0.75f : 0.90f) * (float)Math.sin(Math.PI * p)));
        c.drawRect(0, 0, 256, 256, sheenPaint);
        c.restore();
    }

    private void drawStatic(Canvas c, float alpha) {
        for (int idx = 0; idx < 3; idx++) {
            paint(tint[idx], alpha, 0);
            c.drawPath(faces[idx], brush);
            paint(paper, alpha, 2.6f);
            c.drawPath(faces[idx], brush);
        }
        paint(paper, alpha, 0);
        c.drawPath(core, brush);
        paint(coreStroke, alpha, 3.0f);
        c.drawPath(core, brush);
        if (dark && alpha > 0.5f) {
            paint(coreDot, 0.16f * alpha, 0);
            c.drawCircle(128f, 128f, 13.5f, brush);
        }
        paint(coreDot, alpha, 0);
        c.drawCircle(128f, 128f, 7.2f, brush);
    }

    void draw(Canvas c, float cx, float cy, float size, float ms, float dock) {
        draw(c, cx, cy, size, ms, dock, false);
    }

    void draw(Canvas c, float cx, float cy, float size, float ms, float dock, boolean repeat) {
        c.save();
        c.translate(cx, cy);
        if (dock >= 0.999f) {
            c.scale(size / 256f, size / 256f);
            c.translate(-128f, -128f);
            drawStatic(c, 1f);
            c.restore();
            return;
        }
        if (repeat) {
            drawRepeat(c, size, ms);
            c.restore();
            return;
        }
        drawFirst(c, size, ms);
        c.restore();
    }

    private void drawRepeat(Canvas c, float size, float ms) {
        c.scale(size / 256f, size / 256f);
        c.translate(-128f, -128f);
        drawHexRipple(c, ms, 25f, 360f, 2.15f);
        float unfoldLin = unit((ms - 40f) / 370f);
        float unfoldPop = elasticBloom(unfoldLin);
        float outerScale = mix(0.58f, 1.0f, unfoldPop);
        float outerRot = mix(-20f, 0f, expoOut(unfoldLin));
        float outerAlpha = ease(unfoldLin / 0.25f);
        if (outerAlpha > 0.01f) {
            c.save();
            c.rotate(outerRot, 128f, 128f);
            c.scale(outerScale, outerScale, 128f, 128f);
            for (int idx = 0; idx < 3; idx++) {
                paint(tint[idx], outerAlpha, 0);
                c.drawPath(faces[idx], brush);
                paint(paper, outerAlpha, 2.6f);
                c.drawPath(faces[idx], brush);
            }
            paint(paper, outerAlpha, 0);
            c.drawPath(core, brush);
            paint(coreStroke, outerAlpha, 3.0f);
            c.drawPath(core, brush);
            c.restore();
        }
        float sparkP = elasticBloom(unit(ms / 240f));
        float r = Math.max(0.5f, mix(0.5f, 7.2f, sparkP) + (float)Math.sin(Math.PI * unit(ms / 120f)) * 2.5f);
        if (dark) {
            paint(coreDot, 0.20f, 0);
            c.drawCircle(128f, 128f, r * 1.9f, brush);
        }
        paint(coreDot, 1f, 0);
        c.drawCircle(128f, 128f, r, brush);
        drawSheen(c, ms, 240f, 170f);
    }

    private void drawFirst(Canvas c, float size, float ms) {
        float breathScale = 1.0f, globalTwist = 0.0f;
        if (ms >= 970f && ms < 1940f) {
            float inhaleIn = ease((ms - 970f) / 80f);
            float inhaleOut = silkSweep((ms - 1050f) / 730f);
            float inhaleDip = -0.04f * inhaleIn * (1f - inhaleOut);
            float settleWave = (float)Math.sin(Math.PI * unit((ms - 1600f) / 320f)) * 0.016f;
            breathScale = 1.0f + inhaleDip + settleWave;
            float twistEnv = (float)Math.sin(Math.PI * ease((ms - 1020f) / 760f));
            globalTwist = -4.0f * twistEnv * (1f - ease((ms - 1560f) / 220f));
        }
        c.scale((size / 256f) * breathScale, (size / 256f) * breathScale);
        if (Math.abs(globalTwist) > 0.01f) c.rotate(globalTwist);
        c.translate(-128f, -128f);

        float moveP = expoOut((ms - 1020f) / 400f);
        float extP = silkUnfurl((ms - 1120f) / 660f);
        float face2P = silkSweep((ms - 1335f) / 445f);
        float tenseP = (float)Math.sin(Math.PI * unit((ms - 1065f) / 60f));
        float implodeP = whipSnapIn((ms - 1095f) / 145f);
        float bloomP = elasticBloom((ms - 1245f) / 520f);
        float bloomLin = unit((ms - 1245f) / 520f);
        float toneP = ease((ms - 1065f) / 665f);
        float seamA = ease((extP - 0.12f) / 0.58f);

        // 终端夜间柔和磷光光晕（白天严守零外发光规范）
        if (dark && ms >= 500f) {
            float auraA = ease((ms - 500f) / 240f);
            auraPaint.setShader(auraGrad);
            auraPaint.setAlpha(Math.round(255 * auraA));
            c.drawRect(0, 0, 256, 256, auraPaint);
            float ignite = (float)Math.exp(-Math.pow((ms - 1240f) / 75.0, 2));
            if (ignite > 0.04f) {
                auraPaint.setShader(igniteGrad);
                auraPaint.setAlpha(Math.round(255 * ignite));
                c.drawRect(0, 0, 256, 256, auraPaint);
            }
        }

        // 1. 真实终端等宽步进光标 '_'（0px 直角块）
        if (ms < 990f) {
            float cx = 60f;
            boolean vis = true;
            if (ms < 500f) { cx = 60f; if (ms >= 185f && ms < 335f) vis = false; }
            else if (ms < 625f) cx = 128f;
            else if (ms < 735f) cx = 196f;
            else { cx = 232f; if (ms > 970f) vis = false; }
            if (vis) {
                paint(fg, 1f, 0);
                c.drawRect(cx - 14f, 171f, cx + 14f, 178.5f, brush);
            }
        }

        // 2. 左 '<' -> Face 0（柔光翡翠）
        if (ms >= 500f) {
            float stA = unit((ms - 500f) / 22f);
            Path p0;
            if (moveP >= 0.998f && extP >= 0.998f) p0 = faces[0];
            else { buildLeftChevron(moveP, extP); p0 = work; }
            paint(blend(fg, tint[0], toneP), stA, 0);
            c.drawPath(p0, brush);
            if (seamA > 0.01f) { paint(paper, seamA * stA, 2.6f); c.drawPath(p0, brush); }
        }

        // 3. 右 '>' -> Face 1（温润铜珀，180° 对角对称平衡）
        if (ms >= 735f) {
            float stA = unit((ms - 735f) / 22f);
            Path p1;
            if (moveP >= 0.998f && extP >= 0.998f) p1 = faces[1];
            else { buildRightChevron(moveP, extP); p1 = work; }
            paint(blend(fg, tint[1], toneP), stA, 0);
            c.drawPath(p1, brush);
            if (seamA > 0.01f) { paint(paper, seamA * stA, 2.6f); c.drawPath(p1, brush); }
        }

        // 4. 底侧影带 Face 2（最后绘于 Face 1 之上，形成原版 06-p01.svg 彭罗斯循环咬合）
        if (face2P > 0.004f) {
            int col2 = blend(fg, tint[2], Math.min(1f, toneP * 1.15f));
            drawFace2Growth(c, face2P, col2, ease(face2P * 3.2f), seamA);
        }

        // 5. 中间 'H' -> 145ms 闪电旋收成原点 -> 激波细环 + 弹性旋绽内六角
        if (ms >= 625f) {
            float stA = unit((ms - 625f) / 22f);
            drawHexRipple(c, ms, 1240f, 1620f, 2.05f);
            if (bloomLin > 0.002f) {
                float hexScale = Math.max(0.05f, mix(0.06f, 1.0f, bloomP));
                float hexRot = mix(-36f, 0f, expoOut(bloomLin));
                float hexAlpha = ease(bloomLin / 0.16f);
                c.save();
                c.rotate(hexRot, 128f, 128f);
                c.scale(hexScale, hexScale, 128f, 128f);
                paint(paper, hexAlpha, 0);
                c.drawPath(core, brush);
                paint(coreStroke, hexAlpha, mix(5.0f, 3.0f, expoOut(bloomLin)));
                c.drawPath(core, brush);
                c.restore();
            }
            if (ms < 1240f) {
                float preFlare = ms < 1095f ? tenseP * 2.8f : 0f;
                float spin = implodeP * 16.0f;
                float dx = mix(21.0f + preFlare, 0f, implodeP);
                float halfH = mix(49.0f + preFlare * 1.4f, 0f, ease(implodeP / 0.90f));
                float sw = mix(13.6f, 8.2f, implodeP);
                int hCol = blend(fg, coreDot, ease(implodeP));
                c.save();
                c.rotate(spin, 128f, 128f);
                if (halfH > 0.8f) {
                    brush.setStrokeCap(Paint.Cap.BUTT);
                    paint(hCol, stA, sw);
                    c.drawLine(128f - dx, 128f - halfH, 128f - dx, 128f + halfH, brush);
                    c.drawLine(128f + dx, 128f - halfH, 128f + dx, 128f + halfH, brush);
                    brush.setStrokeCap(Paint.Cap.ROUND);
                }
                float bw = mix(42.0f + preFlare * 2f, 11.0f, implodeP);
                float bh = mix(13.2f, 11.0f, ease(implodeP));
                float br = mix(0f, 5.5f, (float)Math.pow(implodeP, 0.6));
                box.set(128f - bw * 0.5f, 128f - bh * 0.5f, 128f + bw * 0.5f, 128f + bh * 0.5f);
                paint(hCol, stA, 0);
                c.drawRoundRect(box, br, br, brush);
                c.restore();
            } else {
                float sparkT = unit((ms - 1240f) / 260f);
                float flashKick = (float)Math.sin(Math.PI * unit((ms - 1240f) / 115f)) * 3.4f;
                float r = Math.max(1f, mix(5.2f, 7.2f, elasticBloom(sparkT)) + flashKick);
                if (dark) {
                    paint(coreDot, 0.18f + 0.16f * (flashKick / 3.4f), 0);
                    c.drawCircle(128f, 128f, r * 1.95f, brush);
                }
                paint(coreDot, stA, 0);
                c.drawCircle(128f, 128f, r, brush);
            }
        }

        // 6. 锁合瞬间的斜向微光扫过三折面（1780ms 落锁瞬间收束，便于视图封印零重绘飞行）
        drawSheen(c, ms, 1520f, 260f);
    }

    static final class Home extends View {
        private final PortaMark logo;
        Home(Ui u) {
            super(u);
            logo = new PortaMark(u);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c) {
            logo.draw(c, getWidth() * 0.5f, getHeight() * 0.5f, getWidth() * 1.26f, Opening.DURATION, 1f);
        }
    }
}
