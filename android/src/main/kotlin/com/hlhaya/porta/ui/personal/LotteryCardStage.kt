package com.hlhaya.porta.ui.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.*
import kotlinx.coroutines.delay

@Composable
internal fun tierToneColor(tier: String): Color {
    val colors = LocalPortaColors.current
    return when {
        colors.isTerminal -> when (tier) {
            "inferior" -> Color(0xFF2E7A52)
            "uncommon" -> Color(0xFF00FF9C)
            "rare" -> Color(0xFF4FD8FF)
            "epic" -> Color(0xFFD8B4FE)
            else -> Color(0xFFB9FFD8)
        }
        colors.isDark -> when (tier) {
            "inferior" -> Color(0xFFA1A1AA)
            "uncommon" -> Color(0xFF6EE7B7)
            "rare" -> Color(0xFF93C5FD)
            "epic" -> Color(0xFFD8B4FE)
            else -> Color(0xFFF4F4F5)
        }
        else -> when (tier) {
            "inferior" -> Color(0xFF52525B)
            "uncommon" -> Color(0xFF047857)
            "rare" -> Color(0xFF1D4ED8)
            "epic" -> Color(0xFF7E22CE)
            else -> Color(0xFF27272A)
        }
    }
}

/**
 * Online-API-aligned L1 flip card stage (`card-design.css` L1):
 * - 10-draw renders strictly as 5 cards per row × 2 rows (`chunkLotteryRows(total, 5)`).
 * - 1-draw renders as a single centered 150dp × 200dp card.
 * - Includes stacked-deck header emblem, 45° hatched backs, rare/epic hint breathing, and epic iridescent value.
 */
@Composable
internal fun LotteryL1Stage(
    batch: LotteryBatch?,
    batchKey: String,
    placeholderCount: Int,
    revealed: Set<Int>,
    fast: Boolean,
    displayConfig: LotteryDisplayConfig,
    onReveal: (Int) -> Unit,
    onRevealAll: () -> Unit,
    onGoToSubscriptions: () -> Unit,
    onGoToShop: () -> Unit,
    onGoToWalletSubTab: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val allowMotion = motion.enabled && !displayConfig.reducedMotion
    val total = (batch?.items?.size ?: placeholderCount).coerceAtLeast(1)
    val frameBg = if (colors.isTerminal) Color.Black else colors.bg

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(frameBg)
            .border(1.dp, colors.outline)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("福利卡包", color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (batch != null) "已翻开 ${revealed.size} / ${batch.items.size}" else "等待抽取",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                style = PortaType.bodySmall.tnum(),
            )
        }

        Spacer(Modifier.height(20.dp))

        // L1 table surface + stacked-deck emblem at top center
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(1.dp, colors.outline.copy(alpha = 0.72f))
                    .padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (total <= 1) {
                    LotteryFlipCard(
                        index = 0,
                        item = batch?.items?.getOrNull(0),
                        batchKey = batchKey,
                        revealed = 0 in revealed,
                        compactGrid = false,
                        fast = fast,
                        allowMotion = allowMotion,
                        flipMs = displayConfig.flipMs,
                        modifier = Modifier.width(150.dp).aspectRatio(3f / 4f),
                        onTap = { onReveal(0) },
                    )
                } else {
                    val rows = remember(total) { chunkLotteryRows(total, perRow = 5) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rows.forEach { rowIndices ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowIndices.forEach { idx ->
                                    LotteryFlipCard(
                                        index = idx,
                                        item = batch?.items?.getOrNull(idx),
                                        batchKey = batchKey,
                                        revealed = idx in revealed,
                                        compactGrid = true,
                                        fast = fast,
                                        allowMotion = allowMotion,
                                        flipMs = displayConfig.flipMs,
                                        modifier = Modifier.weight(1f).aspectRatio(3f / 4f),
                                        onTap = { onReveal(idx) },
                                    )
                                }
                                repeat((5 - rowIndices.size).coerceAtLeast(0)) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // 3-layer stacked deck emblem (`.l1-surface::before`)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-14).dp)
                    .width(36.dp)
                    .height(24.dp),
            ) {
                listOf((-4).dp, (-2).dp, 0.dp).forEach { dy ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(y = dy)
                            .background(colors.surface)
                            .border(1.dp, colors.outline),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (batch != null) "点击卡背逐张翻开" else "抽取完成后点击卡背揭晓",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
            )
            StudioTextButton(
                text = "全部翻开",
                enabled = batch != null && revealed.size < batch.items.size,
                onClick = onRevealAll,
            )
        }
    }

    val visibleWins = remember(batch, revealed) {
        batch?.items?.mapIndexedNotNull { idx, item ->
            if (idx in revealed && item.prize.kind != "none") item else null
        }.orEmpty()
    }
    if (visibleWins.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(1.dp, colors.outline)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text("已揭晓奖品", color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            visibleWins.forEachIndexed { winIdx, item ->
                if (winIdx > 0) {
                    HorizontalDivider(thickness = 1.dp, color = colors.outline.copy(alpha = 0.55f))
                }
                val p = item.prize
                val tone = tierToneColor(p.visualTier)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "${p.name} ${formatPrizeValue(p)}",
                            color = if (p.visualTier == "inferior") colors.textSecondary else tone,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = when {
                            p.kind == "call_credit" -> formatPrizeScope(p.scope)
                            p.kind == "draw_ticket" -> formatPrizeTicketScope(p)
                            p.kind == "bundle" -> formatPrizeBundleNote(p)
                            else -> ""
                        }
                        if (sub.isNotBlank()) {
                            Text(sub, color = colors.textSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    when {
                        p.kind == "call_credit" -> StudioTextButton("查看调用额度明细", onClick = onGoToSubscriptions)
                        p.kind == "draw_ticket" -> StudioTextButton("查看免费券", onClick = onGoToWalletSubTab)
                        isEligibilityBundlePrize(p) -> {
                            val pending = isEligibilityPendingPrize(p)
                            StudioTextButton(
                                text = if (pending) "前往卡包激活" else "前往商店选购",
                                onClick = if (pending) onGoToSubscriptions else onGoToShop,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LotteryFlipCard(
    index: Int,
    item: LotteryDrawItem?,
    batchKey: String,
    revealed: Boolean,
    compactGrid: Boolean,
    fast: Boolean,
    allowMotion: Boolean,
    flipMs: Map<String, Int>,
    modifier: Modifier,
    onTap: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val density = LocalDensity.current
    val tier = item?.prize?.visualTier ?: "common"
    val tone = tierToneColor(tier)
    val isHintable = item != null && !revealed && (tier == "rare" || tier == "epic")

    val enter = remember(batchKey, index) { Animatable(if (allowMotion) 0f else 1f) }
    LaunchedEffect(batchKey, index, allowMotion) {
        if (allowMotion) {
            enter.snapTo(0f)
            delay(index * 65L)
            enter.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 340f))
        } else {
            enter.snapTo(1f)
        }
    }

    val durationMs = when {
        !allowMotion -> 0
        fast -> 110
        else -> flipMs[tier] ?: when (tier) {
            "inferior" -> 260
            "common" -> 280
            "uncommon" -> 360
            "rare" -> 480
            "epic" -> 600
            else -> 320
        }
    }
    val rotY by animateFloatAsState(
        targetValue = if (revealed) 180f else 0f,
        animationSpec = tween(durationMs),
        label = "l1_flip_$index",
    )

    val burstAnim = remember(batchKey, index) { Animatable(0f) }
    LaunchedEffect(revealed) {
        if (revealed && allowMotion && (tier == "rare" || tier == "epic")) {
            burstAnim.snapTo(0f)
            delay((durationMs * 0.65f).toLong())
            burstAnim.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
        }
    }

    val hintPulse = if (isHintable && allowMotion) {
        val inf = rememberInfiniteTransition(label = "l1_hint_$index")
        inf.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "l1_hint_a",
        ).value
    } else 0.7f

    val epicShift = if (revealed && tier == "epic" && allowMotion) {
        val inf = rememberInfiniteTransition(label = "l1_epic_$index")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 260f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
            label = "l1_epic_x",
        ).value
    } else 0f

    val dealOffsetPx = with(density) { 48.dp.toPx() }
    val hatchColor = colors.outline.copy(alpha = 0.48f)

    Box(
        modifier = modifier
            .graphicsLayer {
                val p = enter.value
                alpha = p.coerceIn(0f, 1f)
                translationY = -(1f - p) * dealOffsetPx
                rotationZ = -(1f - p) * 10f
                val s = 0.72f + 0.28f * p
                scaleX = s
                scaleY = s
                rotationY = rotY
                cameraDistance = 12f * density.density
            }
            .drawWithContent {
                drawContent()
                val bp = burstAnim.value
                if (bp in 0.01f..0.99f) {
                    val spread = (if (compactGrid) 5.dp else 10.dp).toPx() * bp
                    drawRect(
                        color = tone.copy(alpha = (1f - bp) * 0.85f),
                        topLeft = Offset(-spread, -spread),
                        size = Size(size.width + spread * 2f, size.height + spread * 2f),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }
            .clickable(enabled = item != null && !revealed) {
                if (tier == "rare" || tier == "epic") PortaHaptics.confirm(view) else PortaHaptics.tick(view)
                onTap()
            },
    ) {
        if (rotY <= 90f) {
            // Card back: 45° repeating hatch + rare/epic breathing hint
            val borderColor = if (isHintable) tone.copy(alpha = hintPulse) else colors.outline
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface)
                    .drawBehind {
                        val step = 6.dp.toPx()
                        var d = -size.height
                        while (d < size.width + size.height) {
                            drawLine(hatchColor, Offset(d, 0f), Offset(d + size.height, size.height), strokeWidth = 1f)
                            d += step
                        }
                    }
                    .border(if (isHintable) 1.5.dp else 1.dp, borderColor)
                    .padding(4.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = String.format("%02d", index + 1),
                    color = if (isHintable) tone else colors.textSecondary,
                    fontSize = 10.sp,
                    style = PortaType.monoMicro.tnum(),
                )
                Spacer(Modifier.height(if (compactGrid) 2.dp else 5.dp))
                Text(
                    text = "HLHAYA",
                    color = if (isHintable) tone else colors.textSecondary.copy(alpha = 0.82f),
                    fontSize = if (compactGrid) 7.sp else 10.sp,
                    letterSpacing = if (compactGrid) 1.2.sp else 2.6.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                if (!compactGrid) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = if (item != null) "点击揭晓" else "福利卡包",
                        color = colors.textTertiary,
                        fontSize = 10.sp,
                    )
                }
            }
        } else if (item != null) {
            // Card front: sharp L1 frame + top rarity color bar
            val p = item.prize
            val frontBg = if (colors.isTerminal) Color.Black else colors.bg
            val epicBrush = remember(epicShift) {
                Brush.linearGradient(
                    colors = listOf(Color(0xFF8B5CF6), Color(0xFFF43F5E), Color(0xFFEAB308), Color(0xFF8B5CF6)),
                    start = Offset(epicShift - 140f, 0f),
                    end = Offset(epicShift + 140f, 0f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = 180f
                        alpha = if (tier == "inferior") 0.62f else 1f
                    }
                    .background(frontBg)
                    .then(
                        if (tier == "rare" || tier == "epic") {
                            Modifier.background(Brush.radialGradient(listOf(tone.copy(alpha = 0.18f), Color.Transparent)))
                        } else Modifier
                    )
                    .border(1.dp, tone),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactGrid) 2.dp else 3.dp)
                        .align(Alignment.TopCenter)
                        .background(tone),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (compactGrid) 3.dp else 8.dp, vertical = if (compactGrid) 6.dp else 14.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = lotteryTierName(tier),
                        color = tone,
                        fontSize = if (compactGrid) 8.sp else 10.sp,
                        letterSpacing = if (compactGrid) 1.4.sp else 2.6.sp,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(if (compactGrid) 3.dp else 8.dp))
                    val valSize = if (compactGrid) 12.5.sp else 26.sp
                    val valStyle = if (tier == "epic") {
                        TextStyle(brush = epicBrush, fontSize = valSize, fontWeight = FontWeight.Medium)
                    } else {
                        TextStyle(color = colors.text, fontSize = valSize, fontWeight = FontWeight.Normal)
                    }
                    Text(
                        text = formatPrizeValue(p),
                        style = valStyle.tnum(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(if (compactGrid) 3.dp else 6.dp))
                    Text(
                        text = p.name,
                        color = tone,
                        fontSize = if (compactGrid) 8.5.sp else 13.sp,
                        lineHeight = if (compactGrid) 11.sp else 17.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
