package com.hlhaya.porta.ui.personal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class BagPalette(val bg: Color, val ink: Color, val line: Color)

private fun resolveBagPalette(poolId: String, index: Int, isTerminal: Boolean, terminalPrimary: Color): BagPalette {
    if (isTerminal) return BagPalette(Color.Black, terminalPrimary, terminalPrimary)
    return when {
        poolId == "basic" || (poolId !in setOf("standard", "premium") && index % 3 == 0) ->
            BagPalette(Color(0xFFE7DCC8), Color(0xFF4A3B26), Color(0x594A3B26))
        poolId == "standard" || (poolId != "premium" && index % 3 == 1) ->
            BagPalette(Color(0xFF2F5D50), Color(0xFFEAF3EF), Color(0x59EAF3EF))
        else ->
            BagPalette(Color(0xFF1B1B1D), Color(0xFFE3CF9C), Color(0x66E3CF9C))
    }
}

private fun buildSawtoothBagPath(w: Float, h: Float, tooth: Float, depth: Float): Path = Path().apply {
    moveTo(0f, depth)
    var x = 0f
    while (x < w) {
        lineTo((x + tooth * 0.5f).coerceAtMost(w), 0f)
        lineTo((x + tooth).coerceAtMost(w), depth)
        x += tooth
    }
    lineTo(w, h - depth)
    var rx = w
    while (rx > 0f) {
        lineTo((rx - tooth * 0.5f).coerceAtLeast(0f), h)
        lineTo((rx - tooth).coerceAtLeast(0f), h - depth)
        rx -= tooth
    }
    close()
}

private fun buildSawtoothTopFlapPath(w: Float, flapH: Float, tooth: Float, depth: Float): Path = Path().apply {
    moveTo(0f, depth)
    var x = 0f
    while (x < w) {
        lineTo((x + tooth * 0.5f).coerceAtMost(w), 0f)
        lineTo((x + tooth).coerceAtMost(w), depth)
        x += tooth
    }
    lineTo(w, flapH)
    lineTo(0f, flapH)
    close()
}

/** 4-segment real-time asset strip (`本池券 | 通用券 | 限时余额 | 钱包`). */
@Composable
internal fun LotteryAssetBar(
    poolId: String,
    wallet: LotteryWallet?,
    walletStatus: Int,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val barShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.m
    val items = if (walletStatus == 200 && wallet != null) {
        listOf(
            "本池券" to "${countAvailableTickets(wallet.tickets, poolId, false, nowMs)} 张",
            "通用券" to "${countAvailableTickets(wallet.tickets, poolId, true, nowMs)} 张",
            "限时余额" to formatLotteryMoney(wallet.tempBalanceCny),
            "钱包" to formatLotteryMoney(wallet.balanceCny),
        )
    } else {
        listOf("本池券" to "—", "通用券" to "—", "限时余额" to "—", "钱包" to "—")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(barShape)
            .background(colors.surface)
            .border(1.dp, colors.outline, barShape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { idx, (label, value) ->
            if (idx > 0) Box(Modifier.width(1.dp).height(26.dp).background(colors.outline))
            var prev by remember(idx) { mutableStateOf(value) }
            var bump by remember(idx) { mutableStateOf(false) }
            LaunchedEffect(value) {
                if (prev != "—" && value != "—" && prev != value) {
                    bump = true; delay(480L); bump = false
                }
                prev = value
            }
            val valColor by animateColorAsState(if (bump) colors.warning else colors.text, tween(220), label = "asset_bump_$idx")
            Column(
                modifier = Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(label, color = colors.textTertiary, fontSize = 10.5.sp, maxLines = 1)
                Spacer(Modifier.height(1.dp))
                Text(value, color = valColor, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, style = PortaType.labelLarge.tnum(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Minimalist flat sawtooth-sealed bag-pack carousel with tear-open animation. */
@Composable
internal fun LotteryBagCarousel(
    pools: List<LotteryPool>,
    selectedPoolId: String,
    enabled: Boolean,
    opening: Boolean,
    peekPlan: LotteryEstimatedPlan?,
    useGeneral: Boolean,
    onSelectPool: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val view = LocalView.current

    val selectedIdx = pools.indexOfFirst { it.id == selectedPoolId }.coerceAtLeast(0)
    val latestPools by rememberUpdatedState(pools)
    val latestOnSelectPool by rememberUpdatedState(onSelectPool)
    var dragDxPx by remember { mutableFloatStateOf(0f) }
    val stepPx = with(density) { 154.dp.toPx() }
    val thresholdPx = with(density) { 46.dp.toPx() }

    val jiggleAnim = remember { Animatable(0f) }
    val flapAnim = remember { Animatable(0f) }
    val dropAnim = remember { Animatable(0f) }

    LaunchedEffect(opening) {
        if (opening && motion.enabled) {
            jiggleAnim.snapTo(0f); flapAnim.snapTo(0f); dropAnim.snapTo(0f)
            jiggleAnim.animateTo(-2.5f, tween(90))
            jiggleAnim.animateTo(2.0f, tween(110))
            jiggleAnim.animateTo(0f, tween(80))
            launch { flapAnim.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
            delay(360L)
            dropAnim.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        } else {
            jiggleAnim.snapTo(0f); flapAnim.snapTo(0f); dropAnim.snapTo(0f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(pools.size, selectedIdx, enabled, opening) {
                if (!enabled || opening || latestPools.size <= 1) return@pointerInput
                try {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragDxPx < -thresholdPx && selectedIdx < latestPools.lastIndex -> {
                                    PortaHaptics.tick(view); latestOnSelectPool(latestPools[selectedIdx + 1].id)
                                }
                                dragDxPx > thresholdPx && selectedIdx > 0 -> {
                                    PortaHaptics.tick(view); latestOnSelectPool(latestPools[selectedIdx - 1].id)
                                }
                            }
                            dragDxPx = 0f
                        },
                        onDragCancel = { dragDxPx = 0f },
                    ) { change, dragAmount ->
                        change.consume()
                        dragDxPx = (dragDxPx + dragAmount * 0.85f).coerceIn(-stepPx * 1.1f, stepPx * 1.1f)
                    }
                } finally {
                    dragDxPx = 0f
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(294.dp), contentAlignment = Alignment.Center) {
            pools.forEachIndexed { idx, pool ->
                val d = idx - selectedIdx
                val isCenter = d == 0
                val animX by animateFloatAsState(
                    targetValue = d * stepPx + dragDxPx,
                    animationSpec = if (dragDxPx != 0f || !motion.enabled) tween(0) else spring(dampingRatio = 0.82f, stiffness = 380f),
                    label = "bag_x_$idx",
                )
                val animScale by animateFloatAsState(
                    targetValue = if (isCenter) 1f else 0.76f,
                    animationSpec = if (motion.enabled) spring(dampingRatio = 0.82f, stiffness = 380f) else tween(0),
                    label = "bag_s_$idx",
                )
                val animAlpha by animateFloatAsState(
                    targetValue = when {
                        kotlin.math.abs(d) > 1 -> 0f
                        isCenter -> 1f
                        else -> 0.45f
                    },
                    animationSpec = tween(if (motion.enabled) 240 else 0),
                    label = "bag_a_$idx",
                )
                if (animAlpha > 0.01f) {
                    val palette = resolveBagPalette(pool.id, idx, colors.isTerminal, colors.primary)
                    val dropP = if (isCenter) dropAnim.value else 0f
                    val flapP = if (isCenter) flapAnim.value else 0f
                    val jigDeg = if (isCenter) jiggleAnim.value else 0f
                    Box(
                        modifier = Modifier
                            .zIndex((10 - kotlin.math.abs(d)).toFloat())
                            .width(188.dp)
                            .height(282.dp)
                            .graphicsLayer {
                                translationX = animX
                                translationY = dropP * 38.dp.toPx()
                                val s = animScale * (1f - 0.1f * dropP)
                                scaleX = s; scaleY = s
                                rotationZ = jigDeg
                                alpha = animAlpha * (1f - dropP)
                            }
                            .then(
                                if (!isCenter && enabled && !opening && kotlin.math.abs(d) == 1) {
                                    Modifier.clickable { PortaHaptics.tick(view); onSelectPool(pool.id) }
                                } else Modifier
                            ),
                    ) {
                        LotteryBagFace(pool, idx, palette, colors.isTerminal, flapP)
                    }
                }
            }
        }

        if (pools.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                pools.forEachIndexed { idx, p ->
                    val on = idx == selectedIdx
                    val w by animateDpAsState(if (on) 18.dp else 5.dp, tween(240), label = "dot_w_$idx")
                    Box(
                        modifier = Modifier
                            .width(w)
                            .height(5.dp)
                            .clip(if (colors.isTerminal) RoundedCornerShape(0.dp) else CircleShape)
                            .background(if (on) colors.text else colors.outline)
                            .clickable(enabled = enabled && !opening) { onSelectPool(p.id) },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        val activePool = pools.getOrNull(selectedIdx)
        Box(modifier = Modifier.heightIn(min = 20.dp), contentAlignment = Alignment.Center) {
            when {
                activePool != null && !activePool.ready -> {
                    val reason = when (activePool.state) {
                        "locked" -> "尚未满足该奖池解锁条件"
                        "unpublished" -> "该奖池尚未发布"
                        else -> activePool.pauseReasons.joinToString("；") { lotteryReasonText(it) }.ifBlank { "该奖池暂未开放" }
                    }
                    Text(reason, color = colors.warning, fontSize = 12.sp)
                }
                useGeneral && (peekPlan?.general ?: 0) > 0 -> Text(
                    text = buildAnnotatedString {
                        append("十连会用到 ")
                        withStyle(SpanStyle(color = colors.warning, fontWeight = FontWeight.SemiBold)) { append("${peekPlan!!.general} 张通用券") }
                    },
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
                !useGeneral -> Text("通用券已保留", color = colors.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LotteryBagFace(
    pool: LotteryPool,
    index: Int,
    palette: BagPalette,
    isTerminal: Boolean,
    flapProgress: Float,
) {
    val density = LocalDensity.current
    val odds = remember(pool.prizes) { summarizePoolTopOdds(pool) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isTerminal) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.68f)
                    .height(12.dp)
                    .background(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent)), CircleShape),
            )
        }

        Box(modifier = Modifier.fillMaxWidth().height(268.dp).align(Alignment.TopCenter)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tooth = 9.dp.toPx()
                val depth = 5.dp.toPx()
                val tearY = 30.dp.toPx()
                val bagPath = buildSawtoothBagPath(size.width, size.height, tooth, depth)
                drawPath(bagPath, color = palette.bg, style = Fill)
                drawPath(bagPath, color = palette.line, style = Stroke(width = 1.dp.toPx()))
                drawLine(
                    color = palette.line,
                    start = Offset(12.dp.toPx(), tearY),
                    end = Offset(size.width - 12.dp.toPx(), tearY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
                )
                val cr = if (isTerminal) 0f else 4.dp.toPx()
                drawRoundRect(
                    color = palette.line,
                    topLeft = Offset(14.dp.toPx(), 44.dp.toPx()),
                    size = Size(size.width - 28.dp.toPx(), size.height - 68.dp.toPx()),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            Column(
                modifier = Modifier.fillMaxSize().padding(start = 26.dp, end = 26.dp, top = 56.dp, bottom = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(String.format("NO.%02d", index + 1), color = palette.ink.copy(alpha = 0.62f), fontSize = 10.sp, letterSpacing = 1.2.sp, style = PortaType.monoMicro.tnum())
                    Text("PORTA", color = palette.ink.copy(alpha = 0.62f), fontSize = 10.sp, letterSpacing = 1.2.sp, style = PortaType.monoMicro)
                }
                Spacer(Modifier.height(18.dp))
                Canvas(modifier = Modifier.size(42.dp)) {
                    val s = size.minDimension / 48f
                    val outer = Path().apply {
                        moveTo(24f * s, 3f * s); lineTo(42f * s, 13.5f * s); lineTo(42f * s, 34.5f * s)
                        lineTo(24f * s, 45f * s); lineTo(6f * s, 34.5f * s); lineTo(6f * s, 13.5f * s); close()
                    }
                    val inner = Path().apply {
                        moveTo(24f * s, 15f * s); lineTo(32.5f * s, 20f * s); lineTo(32.5f * s, 28f * s)
                        lineTo(24f * s, 33f * s); lineTo(15.5f * s, 28f * s); lineTo(15.5f * s, 20f * s); close()
                    }
                    val stroke = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
                    drawPath(outer, color = palette.ink.copy(alpha = 0.85f), style = stroke)
                    drawPath(inner, color = palette.ink.copy(alpha = 0.85f), style = stroke)
                }
                Spacer(Modifier.height(14.dp))
                Text(pool.name, color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(if (pool.priceMinor > 0L) "每抽 ${formatFen(pool.priceMinor)}" else "免费抽取", color = palette.ink.copy(alpha = 0.68f), fontSize = 12.sp, style = PortaType.bodySmall.tnum())
                Spacer(Modifier.weight(1f))
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    odds.forEach { (tierLabel, pctText) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tierLabel, color = palette.ink.copy(alpha = 0.76f), fontSize = 10.5.sp)
                            Text(pctText, color = palette.ink.copy(alpha = 0.76f), fontSize = 10.5.sp, style = PortaType.bodySmall.tnum())
                        }
                    }
                }
            }

            if (flapProgress > 0.005f) {
                val tx = with(density) { 60.dp.toPx() } * flapProgress
                val ty = with(density) { (-70).dp.toPx() } * flapProgress
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0.12f, 1f)
                            translationX = tx; translationY = ty
                            rotationZ = 30f * flapProgress
                            alpha = (1f - flapProgress).coerceIn(0f, 1f)
                        },
                ) {
                    val flap = buildSawtoothTopFlapPath(size.width, size.height, 9.dp.toPx(), 5.dp.toPx())
                    drawPath(flap, color = palette.bg, style = Fill)
                    drawPath(flap, color = palette.line, style = Stroke(width = 1.dp.toPx()))
                }
            }
        }
    }
}
