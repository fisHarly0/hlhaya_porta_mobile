package com.hlhaya.porta.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * V8.1 Penrose hexagon mark sharing the exact 256-unit coordinates from artwork/06-p01.svg.
 * Used identically by OpeningOverlay and Home empty-state / top-bar dock for seamless handoff.
 */
object PortaMarkGeometry {
    private const val DEG = (PI / 180.0).toFloat()

    val face0Coords = floatArrayOf(128f,42f, 198f,82f, 174f,96f, 128f,70f, 82f,96f, 82f,150f, 58f,164f, 58f,82f)
    val face1Coords = floatArrayOf(198f,82f, 198f,168f, 128f,208f, 104f,194f, 174f,154f, 174f,96f)
    val face2Coords = floatArrayOf(128f,208f, 58f,168f, 82f,154f, 128f,180f, 152f,166f, 152f,110f, 174f,96f, 174f,154f, 128f,180f)
    val coreCoords = floatArrayOf(128f,105.5f, 147.5f,116.75f, 147.5f,139.25f, 128f,150.5f, 108.5f,139.25f, 108.5f,116.75f)

    val faces: List<Path> = listOf(polygon(face0Coords), polygon(face1Coords), polygon(face2Coords))
    val corePath: Path = polygon(coreCoords)
    val combinedFaces: Path = Path().apply { faces.forEach { addPath(it) } }

    private fun polygon(pts: FloatArray): Path = Path().apply {
        moveTo(pts[0], pts[1])
        var i = 2
        while (i < pts.size) {
            lineTo(pts[i], pts[i + 1])
            i += 2
        }
        close()
    }

    fun unit(t: Float): Float = t.coerceIn(0f, 1f)
    fun ease(t: Float): Float { val p = unit(t); return p * p * (3f - 2f * p) }
    fun mix(a: Float, b: Float, p: Float): Float = a + (b - a) * p

    fun bezier(t: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val p = unit(t)
        if (p <= 0f) return 0f
        if (p >= 1f) return 1f
        val cx = 3f * x1; val bx = 3f * (x2 - x1) - cx; val ax = 1f - cx - bx
        val cy = 3f * y1; val by = 3f * (y2 - y1) - cy; val ay = 1f - cy - by
        var u = p
        repeat(6) {
            val dx = ((ax * u + bx) * u + cx) * u - p
            val d = (3f * ax * u + 2f * bx) * u + cx
            if (abs(dx) < 1e-5f || abs(d) < 1e-6f) return@repeat
            u -= dx / d
        }
        if (u < 0f || u > 1f) {
            var lo = 0f; var hi = 1f; u = p
            repeat(12) {
                val x = ((ax * u + bx) * u + cx) * u
                if (x < p) lo = u else hi = u
                u = 0.5f * (lo + hi)
            }
        }
        return ((ay * u + by) * u + cy) * u
    }

    fun expoOut(t: Float) = bezier(t, 0.16f, 1.00f, 0.30f, 1.00f)
    fun silkSweep(t: Float) = bezier(t, 0.28f, 0.04f, 0.14f, 1.00f)
    fun silkUnfurl(t: Float) = bezier(t, 0.22f, 0.12f, 0.12f, 1.00f)
    fun whipSnapIn(t: Float) = bezier(t, 0.68f, 0.00f, 0.84f, 1.00f)
    fun elasticBloom(t: Float) = bezier(t, 0.16f, 1.18f, 0.30f, 1.00f)
    fun handoffEase(t: Float) = bezier(t, 0.22f, 1.00f, 0.36f, 1.00f)

    fun leftChevronPath(moveP: Float, extP: Float): Path {
        val arcOut = sin(PI * moveP).toFloat()
        val ax = mix(44f, 58f, moveP) - 7.5f * arcOut
        val ay = mix(128f, 82f, moveP) - 4.0f * arcOut
        val angTop = mix(-55.305f, -29.7449f, moveP) * DEG
        val angBot = mix(55.305f, 90.0f, moveP) * DEG
        val uTx = cos(angTop); val uTy = sin(angTop)
        val uBx = cos(angBot); val uBy = sin(angBot)
        val nTx = -uTy; val nTy = uTx; val nBx = uBy; val nBy = -uBx
        val th = mix(13.6f, 24.0f, ease(moveP * 0.50f + extP * 0.50f))
        val miter = th / sin((angBot - angTop) * 0.5f)
        val bis = (angTop + angBot) * 0.5f
        val extA = silkUnfurl(extP / 0.64f)
        val extB = silkSweep((extP - 0.24f) / 0.76f)
        val lenTop = mix(55.34f, 80.6226f, extA)
        val lenBot = mix(55.34f, 82.0f, extA)
        val p4x = cos(bis) * miter; val p4y = sin(bis) * miter
        val p0x = uTx * lenTop; val p0y = uTy * lenTop
        val p6x = uBx * lenBot; val p6y = uBy * lenBot
        val p3x = p0x + th * nTx * (1f - extA); val p3y = p0y + mix(th * nTy, 28.0f, extA)
        val p5x = p6x + mix(th * nBx, 24.0f, extA); val p5y = p6y + mix(th * nBy, -14.0f, extA)
        val p1x = p0x + 70.0f * extB; val p1y = p0y + 40.0f * extB
        val p2x = p3x + 46.0f * extB; val p2y = p3y + 26.0f * extB
        return Path().apply {
            moveTo(ax + p0x, ay + p0y); lineTo(ax + p1x, ay + p1y); lineTo(ax + p2x, ay + p2y)
            lineTo(ax + p3x, ay + p3y); lineTo(ax + p4x, ay + p4y); lineTo(ax + p5x, ay + p5y)
            lineTo(ax + p6x, ay + p6y); lineTo(ax, ay); close()
        }
    }

    fun rightChevronPath(moveP: Float, extP: Float): Path {
        val arcOut = sin(PI * moveP).toFloat()
        val ax = mix(212f, 198f, moveP) + 7.5f * arcOut
        val ay = mix(128f, 168f, moveP) + 4.0f * arcOut
        val angUp = mix(235.305f, 270.0f, moveP) * DEG
        val angLow = mix(124.695f, 150.2551f, moveP) * DEG
        val uUx = cos(angUp); val uUy = sin(angUp)
        val uLx = cos(angLow); val uLy = sin(angLow)
        val nUx = uUy; val nUy = -uUx; val nLx = -uLy; val nLy = uLx
        val th = mix(13.6f, 24.0f, ease(moveP * 0.50f + extP * 0.50f))
        val miter = th / sin((angUp - angLow) * 0.5f)
        val bis = (angUp + angLow) * 0.5f
        val extA = silkUnfurl(extP / 0.88f)
        val lenUp = mix(55.34f, 86.0f, extA)
        val lenLow = mix(55.34f, 80.6226f, extA)
        val p4x = cos(bis) * miter; val p4y = sin(bis) * miter
        val p0x = uUx * lenUp; val p0y = uUy * lenUp
        val p2x = uLx * lenLow; val p2y = uLy * lenLow
        val p5x = p0x + mix(th * nUx, -24.0f, extA); val p5y = p0y + mix(th * nUy, 14.0f, extA)
        val p3x = p2x + mix(th * nLx, -24.0f, extA); val p3y = p2y + mix(th * nLy, -14.0f, extA)
        return Path().apply {
            moveTo(ax + p0x, ay + p0y); lineTo(ax, ay); lineTo(ax + p2x, ay + p2y)
            lineTo(ax + p3x, ay + p3y); lineTo(ax + p4x, ay + p4y); lineTo(ax + p5x, ay + p5y); close()
        }
    }

    fun face2Path(p: Float): Path {
        if (p >= 0.996f) return faces[2]
        val s1 = silkUnfurl(p / 0.54f)
        val s2 = silkSweep((p - 0.30f) / 0.70f)
        val s2a = expoOut(s2 / 0.46f)
        val s2b = silkSweep((s2 - 0.18f) / 0.82f)
        val obx = mix(58f, 128f, s1); val oby = mix(168f, 208f, s1)
        val ibx = mix(82f, 128f, s1); val iby = mix(154f, 180f, s1)
        val mixX = mix(ibx, 152f, s2a); val mixY = mix(iby, 166f, s2a)
        val moxX = mix(ibx, 174f, s2a); val moxY = mix(iby, 154f, s2a)
        val tixX = mix(mixX, 152f, s2b); val tixY = mix(mixY, 110f, s2b)
        val toxX = mix(moxX, 174f, s2b); val toxY = mix(moxY, 96f, s2b)
        return Path().apply {
            moveTo(obx, oby); lineTo(58f, 168f); lineTo(82f, 154f); lineTo(ibx, iby)
            lineTo(mixX, mixY); lineTo(tixX, tixY); lineTo(toxX, toxY); lineTo(moxX, moxY); lineTo(ibx, iby); close()
        }
    }
}

private data class MarkPalette(
    val dark: Boolean,
    val seam: Color,
    val fg: Color,
    val tints: List<Color>,
    val coreStroke: Color,
    val coreDot: Color,
)

private fun markPalette(colors: PortaColors): MarkPalette = if (colors.isDark) {
    MarkPalette(
        dark = true,
        seam = colors.bg,
        fg = Color(0xFF3AE8A5),
        tints = listOf(Color(0xFF3AE8A5), Color(0xFFE0A342), Color(0xFF155842)),
        coreStroke = Color(0xFF3AE8A5),
        coreDot = Color(0xFFF2C166),
    )
} else {
    MarkPalette(
        dark = false,
        seam = colors.bg,
        fg = Color(0xFF0E6B47),
        tints = listOf(Color(0xFF0E6B47), Color(0xFFC07D2A), Color(0xFF92BAA9)),
        coreStroke = Color(0xFF0E6B47),
        coreDot = Color(0xFFC07D2A),
    )
}

@Composable
fun PortaMarkStatic(
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
) {
    val colors = LocalPortaColors.current
    Canvas(modifier = modifier) {
        drawPortaMark(
            colors = colors,
            cx = size.width * 0.5f,
            cy = size.height * 0.5f,
            markSize = minOf(size.width, size.height) * 1.24f,
            ms = 2750f,
            dock = 1f,
            repeat = false,
            alpha = alpha,
        )
    }
}

fun DrawScope.drawPortaMark(
    colors: PortaColors,
    cx: Float,
    cy: Float,
    markSize: Float,
    ms: Float,
    dock: Float,
    repeat: Boolean,
    alpha: Float = 1f,
) {
    if (alpha <= 0.005f || markSize <= 1f) return
    val p = markPalette(colors)
    if (dock >= 0.999f) {
        withTransform({
            translate(cx, cy)
            scale(markSize / 256f, markSize / 256f, Offset.Zero)
            translate(-128f, -128f)
        }) {
            drawStaticFaces(p, alpha)
        }
        return
    }
    if (repeat) {
        withTransform({
            translate(cx, cy)
            scale(markSize / 256f, markSize / 256f, Offset.Zero)
            translate(-128f, -128f)
        }) {
            drawRepeatFrame(p, ms, alpha)
        }
    } else {
        drawFirstFrame(p, cx, cy, markSize, ms, alpha)
    }
}

private fun DrawScope.drawStaticFaces(p: MarkPalette, alpha: Float) {
    val seamStroke = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    PortaMarkGeometry.faces.forEachIndexed { idx, path ->
        drawPath(path, color = p.tints[idx].copy(alpha = alpha))
        drawPath(path, color = p.seam.copy(alpha = alpha), style = seamStroke)
    }
    drawPath(PortaMarkGeometry.corePath, color = p.seam.copy(alpha = alpha))
    drawPath(
        PortaMarkGeometry.corePath,
        color = p.coreStroke.copy(alpha = alpha),
        style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    if (p.dark && alpha > 0.5f) {
        drawCircle(p.coreDot.copy(alpha = 0.16f * alpha), radius = 13.5f, center = Offset(128f, 128f))
    }
    drawCircle(p.coreDot.copy(alpha = alpha), radius = 7.2f, center = Offset(128f, 128f))
}

private fun DrawScope.drawHexRipple(p: MarkPalette, ms: Float, tStart: Float, tEnd: Float, maxScale: Float, alphaMul: Float) {
    if (ms < tStart || ms > tEnd) return
    val k = PortaMarkGeometry.expoOut((ms - tStart) / (tEnd - tStart))
    val a = (1f - k).pow(1.5f) * (if (p.dark) 0.62f else 0.46f) * alphaMul
    if (a <= 0.01f) return
    val sc = PortaMarkGeometry.mix(0.28f, maxScale, k)
    val rot = PortaMarkGeometry.mix(-24f, 6f, k)
    withTransform({
        rotate(rot, Offset(128f, 128f))
        scale(sc, sc, Offset(128f, 128f))
    }) {
        drawPath(
            PortaMarkGeometry.corePath,
            color = p.coreDot.copy(alpha = a),
            style = Stroke(width = PortaMarkGeometry.mix(2.6f, 0.7f, k) / sc, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun DrawScope.drawSheenSweep(p: MarkPalette, ms: Float, startMs: Float, durMs: Float, alphaMul: Float) {
    val k = (ms - startMs) / durMs
    if (k <= 0f || k >= 1f) return
    val sweep = PortaMarkGeometry.mix(-50f, 310f, PortaMarkGeometry.ease(k))
    val peak = (if (p.dark) 0.34f else 0.42f) * sin(PI * k).toFloat() * alphaMul
    clipPath(PortaMarkGeometry.combinedFaces) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = peak), Color.Transparent),
                start = Offset(sweep - 44f, sweep - 44f),
                end = Offset(sweep + 44f, sweep + 44f),
            ),
            topLeft = Offset.Zero,
            size = Size(256f, 256f),
        )
    }
}

private fun DrawScope.drawRepeatFrame(p: MarkPalette, ms: Float, alphaMul: Float) {
    drawHexRipple(p, ms, 25f, 360f, 2.15f, alphaMul)
    val lin = PortaMarkGeometry.unit((ms - 40f) / 370f)
    val pop = PortaMarkGeometry.elasticBloom(lin)
    val outerScale = PortaMarkGeometry.mix(0.58f, 1.0f, pop)
    val outerRot = PortaMarkGeometry.mix(-20f, 0f, PortaMarkGeometry.expoOut(lin))
    val outerAlpha = PortaMarkGeometry.ease(lin / 0.25f) * alphaMul
    if (outerAlpha > 0.01f) {
        withTransform({
            rotate(outerRot, Offset(128f, 128f))
            scale(outerScale, outerScale, Offset(128f, 128f))
        }) {
            val seam = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            PortaMarkGeometry.faces.forEachIndexed { idx, path ->
                drawPath(path, p.tints[idx].copy(alpha = outerAlpha))
                drawPath(path, p.seam.copy(alpha = outerAlpha), style = seam)
            }
            drawPath(PortaMarkGeometry.corePath, p.seam.copy(alpha = outerAlpha))
            drawPath(PortaMarkGeometry.corePath, p.coreStroke.copy(alpha = outerAlpha), style = Stroke(3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    val sparkP = PortaMarkGeometry.elasticBloom(PortaMarkGeometry.unit(ms / 240f))
    val r = (PortaMarkGeometry.mix(0.5f, 7.2f, sparkP) + sin(PI * PortaMarkGeometry.unit(ms / 120f)).toFloat() * 2.5f).coerceAtLeast(0.5f)
    if (p.dark) drawCircle(p.coreDot.copy(alpha = 0.20f * alphaMul), radius = r * 1.9f, center = Offset(128f, 128f))
    drawCircle(p.coreDot.copy(alpha = alphaMul), radius = r, center = Offset(128f, 128f))
    drawSheenSweep(p, ms, 240f, 170f, alphaMul)
}

private fun DrawScope.drawFirstFrame(p: MarkPalette, cx: Float, cy: Float, markSize: Float, ms: Float, alphaMul: Float) {
    var breathScale = 1.0f
    var globalTwist = 0.0f
    if (ms >= 970f && ms < 1940f) {
        val inhaleIn = PortaMarkGeometry.ease((ms - 970f) / 80f)
        val inhaleOut = PortaMarkGeometry.silkSweep((ms - 1050f) / 730f)
        val settleWave = sin(PI * PortaMarkGeometry.unit((ms - 1600f) / 320f)).toFloat() * 0.016f
        breathScale = 1.0f - 0.04f * inhaleIn * (1f - inhaleOut) + settleWave
        val twistEnv = sin(PI * PortaMarkGeometry.ease((ms - 1020f) / 760f)).toFloat()
        globalTwist = -4.0f * twistEnv * (1f - PortaMarkGeometry.ease((ms - 1560f) / 220f))
    }

    withTransform({
        translate(cx, cy)
        scale((markSize / 256f) * breathScale, (markSize / 256f) * breathScale, Offset.Zero)
        if (abs(globalTwist) > 0.01f) rotate(globalTwist, Offset.Zero)
        translate(-128f, -128f)
    }) {
        val moveP = PortaMarkGeometry.expoOut((ms - 1020f) / 400f)
        val extP = PortaMarkGeometry.silkUnfurl((ms - 1120f) / 660f)
        val face2P = PortaMarkGeometry.silkSweep((ms - 1335f) / 445f)
        val tenseP = sin(PI * PortaMarkGeometry.unit((ms - 1065f) / 60f)).toFloat()
        val implodeP = PortaMarkGeometry.whipSnapIn((ms - 1095f) / 145f)
        val bloomP = PortaMarkGeometry.elasticBloom((ms - 1245f) / 520f)
        val bloomLin = PortaMarkGeometry.unit((ms - 1245f) / 520f)
        val toneP = PortaMarkGeometry.ease((ms - 1065f) / 665f)
        val seamA = PortaMarkGeometry.ease((extP - 0.12f) / 0.58f)
        val seamStroke = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        if (p.dark && ms >= 500f) {
            val auraA = PortaMarkGeometry.ease((ms - 500f) / 240f) * alphaMul
            drawCircle(
                brush = Brush.radialGradient(listOf(p.fg.copy(alpha = 0.14f * auraA), Color.Transparent), Offset(128f, 128f), 128f),
                radius = 128f,
                center = Offset(128f, 128f),
            )
            val ignite = exp(-((ms - 1240.0) / 75.0).pow(2)).toFloat()
            if (ignite > 0.04f) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(p.coreDot.copy(alpha = 0.22f * ignite * alphaMul), Color.Transparent), Offset(128f, 128f), 128f),
                    radius = 128f,
                    center = Offset(128f, 128f),
                )
            }
        }

        if (ms < 990f) {
            var curX = 60f; var vis = true
            when {
                ms < 500f -> { curX = 60f; if (ms >= 185f && ms < 335f) vis = false }
                ms < 625f -> curX = 128f
                ms < 735f -> curX = 196f
                else -> { curX = 232f; if (ms > 970f) vis = false }
            }
            if (vis) drawRect(p.fg.copy(alpha = alphaMul), topLeft = Offset(curX - 14f, 171f), size = Size(28f, 7.5f))
        }

        if (ms >= 500f) {
            val stA = PortaMarkGeometry.unit((ms - 500f) / 22f) * alphaMul
            val p0 = if (moveP >= 0.998f && extP >= 0.998f) PortaMarkGeometry.faces[0] else PortaMarkGeometry.leftChevronPath(moveP, extP)
            drawPath(p0, lerp(p.fg, p.tints[0], toneP).copy(alpha = stA))
            if (seamA > 0.01f) drawPath(p0, p.seam.copy(alpha = seamA * stA), style = seamStroke)
        }

        if (ms >= 735f) {
            val stA = PortaMarkGeometry.unit((ms - 735f) / 22f) * alphaMul
            val p1 = if (moveP >= 0.998f && extP >= 0.998f) PortaMarkGeometry.faces[1] else PortaMarkGeometry.rightChevronPath(moveP, extP)
            drawPath(p1, lerp(p.fg, p.tints[1], toneP).copy(alpha = stA))
            if (seamA > 0.01f) drawPath(p1, p.seam.copy(alpha = seamA * stA), style = seamStroke)
        }

        if (face2P > 0.004f) {
            val a2 = PortaMarkGeometry.ease(face2P * 3.2f) * alphaMul
            val p2 = PortaMarkGeometry.face2Path(face2P)
            drawPath(p2, lerp(p.fg, p.tints[2], (toneP * 1.15f).coerceAtMost(1f)).copy(alpha = a2))
            if (seamA > 0.01f) drawPath(p2, p.seam.copy(alpha = seamA * a2), style = seamStroke)
        }

        if (ms >= 625f) {
            val stA = PortaMarkGeometry.unit((ms - 625f) / 22f) * alphaMul
            drawHexRipple(p, ms, 1240f, 1620f, 2.05f, alphaMul)
            if (bloomLin > 0.002f) {
                val hexScale = PortaMarkGeometry.mix(0.06f, 1.0f, bloomP).coerceAtLeast(0.05f)
                val hexRot = PortaMarkGeometry.mix(-36f, 0f, PortaMarkGeometry.expoOut(bloomLin))
                val hexAlpha = PortaMarkGeometry.ease(bloomLin / 0.16f) * alphaMul
                withTransform({
                    rotate(hexRot, Offset(128f, 128f))
                    scale(hexScale, hexScale, Offset(128f, 128f))
                }) {
                    drawPath(PortaMarkGeometry.corePath, p.seam.copy(alpha = hexAlpha))
                    drawPath(
                        PortaMarkGeometry.corePath,
                        p.coreStroke.copy(alpha = hexAlpha),
                        style = Stroke(PortaMarkGeometry.mix(5.0f, 3.0f, PortaMarkGeometry.expoOut(bloomLin)), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            if (ms < 1240f) {
                val preFlare = if (ms < 1095f) tenseP * 2.8f else 0f
                val dx = PortaMarkGeometry.mix(21.0f + preFlare, 0f, implodeP)
                val halfH = PortaMarkGeometry.mix(49.0f + preFlare * 1.4f, 0f, PortaMarkGeometry.ease(implodeP / 0.90f))
                val sw = PortaMarkGeometry.mix(13.6f, 8.2f, implodeP)
                val hCol = lerp(p.fg, p.coreDot, PortaMarkGeometry.ease(implodeP)).copy(alpha = stA)
                withTransform({ rotate(implodeP * 16.0f, Offset(128f, 128f)) }) {
                    if (halfH > 0.8f) {
                        drawLine(hCol, Offset(128f - dx, 128f - halfH), Offset(128f - dx, 128f + halfH), strokeWidth = sw, cap = StrokeCap.Butt)
                        drawLine(hCol, Offset(128f + dx, 128f - halfH), Offset(128f + dx, 128f + halfH), strokeWidth = sw, cap = StrokeCap.Butt)
                    }
                    val bw = PortaMarkGeometry.mix(42.0f + preFlare * 2f, 11.0f, implodeP)
                    val bh = PortaMarkGeometry.mix(13.2f, 11.0f, PortaMarkGeometry.ease(implodeP))
                    val br = PortaMarkGeometry.mix(0f, 5.5f, implodeP.pow(0.6f))
                    drawRoundRect(hCol, Offset(128f - bw * 0.5f, 128f - bh * 0.5f), Size(bw, bh), CornerRadius(br, br))
                }
            } else {
                val sparkT = PortaMarkGeometry.unit((ms - 1240f) / 260f)
                val flashKick = sin(PI * PortaMarkGeometry.unit((ms - 1240f) / 115f)).toFloat() * 3.4f
                val r = (PortaMarkGeometry.mix(5.2f, 7.2f, PortaMarkGeometry.elasticBloom(sparkT)) + flashKick).coerceAtLeast(1f)
                if (p.dark) drawCircle(p.coreDot.copy(alpha = (0.18f + 0.16f * (flashKick / 3.4f)) * alphaMul), radius = r * 1.95f, center = Offset(128f, 128f))
                drawCircle(p.coreDot.copy(alpha = stA), radius = r, center = Offset(128f, 128f))
            }
        }
        drawSheenSweep(p, ms, 1520f, 260f, alphaMul)
    }
}
