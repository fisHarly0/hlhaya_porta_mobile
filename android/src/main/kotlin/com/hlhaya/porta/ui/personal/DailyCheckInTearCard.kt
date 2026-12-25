package com.hlhaya.porta.ui.personal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.launch

enum class CheckInFilmCell { PAST, TODAY, DONE, FUTURE }

fun resolveCheckInModalCards(items: List<CardPeriodItem>): List<CardPeriodItem> {
    val activeCheckIns = items.filter { it.plan.kind == "checkin" && it.status == "active" }
    return if (activeCheckIns.any { it.canCheckIn }) activeCheckIns else emptyList()
}

fun isCheckInCardClaimed(card: CardPeriodItem, claimedIds: Set<Long>): Boolean =
    card.contractId in claimedIds || card.todayClaim != null || !card.canCheckIn

fun nextUnclaimedCheckInIndex(cards: List<CardPeriodItem>, claimedIds: Set<Long>): Int =
    cards.indexOfFirst { !isCheckInCardClaimed(it, claimedIds) }

private fun parseCheckInDay(raw: String): LocalDate? =
    raw.trim().take(10).takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

fun buildCheckInFilmCells(
    startsAt: String,
    expiresAt: String,
    todayStr: String,
    claimedToday: Boolean,
): List<CheckInFilmCell> {
    val today = parseCheckInDay(todayStr) ?: LocalDate.now(ZoneOffset.ofHours(8))
    val start = parseCheckInDay(startsAt) ?: today
    val end = parseCheckInDay(expiresAt) ?: start
    val span = (end.toEpochDay() - start.toEpochDay() + 1L).coerceIn(1L, 62L).toInt()
    return List(span) { idx ->
        val day = start.plusDays(idx.toLong())
        when {
            day.isBefore(today) -> CheckInFilmCell.PAST
            day.isEqual(today) -> if (claimedToday) CheckInFilmCell.DONE else CheckInFilmCell.TODAY
            else -> CheckInFilmCell.FUTURE
        }
    }
}

fun formatCheckInReceipt(card: CardPeriodItem, claim: CardClaimItem?): Pair<String, String> {
    val amount = claim?.amountMinor ?: card.plan.dailyCreditMinor
    val target = claim?.payoutTarget?.takeIf { it.isNotBlank() } ?: card.plan.payoutTarget
    val main = if (target == "wallet") {
        "已到账 ${formatFen(amount)} 至永久充值余额"
    } else {
        "已到账 ${formatFen(amount)} 至通用限时额度"
    }
    val bonusParts = buildList {
        if ((claim?.walletBonusMinor ?: 0L) > 0L) add("+${formatFen(claim!!.walletBonusMinor)}")
        if ((claim?.drawTicketCount ?: 0) > 0) add("${claim!!.drawTicketCount} 张抽奖免费券")
        if ((claim?.windowResetCount ?: 0) > 0) add("${claim!!.windowResetCount} 张重置权益")
        if (claim?.hasEligibilityBonus == true) add("隐藏商品购买资格券")
    }
    val sub = if (bonusParts.isNotEmpty()) "全勤奖励已发放：${bonusParts.joinToString(" · ")}" else ""
    return main to sub
}

@Composable
internal fun checkInInkColor(): Color {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    return when {
        colors.isTerminal -> Color(0xFF4FD8FF)
        spec.id == "custom" -> colors.primary
        colors.isDark -> Color(0xFF7CC6E4)
        else -> Color(0xFF1F6E8C)
    }
}

/**
 * Tear-off calendar check-in card face mirroring desktop `CheckinTearFace.vue`:
 * - 6 binding holes across today's calendar sheet resting over tomorrow's sheet
 * - Tear-away trajectory + diagonal scan sheen + rising `+¥X.XX` delta on check-in
 * - Full-period day-cell film strip (`past` hatched, `today` outlined, `done` filled)
 */
@Composable
internal fun DailyCheckInTearCard(
    card: CardPeriodItem,
    todayStr: String,
    claimed: Boolean,
    claiming: Boolean,
    remainingClaims: Int,
    claimAnimToken: Int,
    claimedAmountMinor: Long,
    onClaim: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val ink = checkInInkColor()
    val inkLine = ink.copy(alpha = 0.36f)
    val cardBg = if (colors.isTerminal) Color.Black else colors.bg.copy(alpha = 0.96f)

    val todayDate = remember(todayStr) { parseCheckInDay(todayStr) ?: LocalDate.now(ZoneOffset.ofHours(8)) }
    val todayDom = todayDate.dayOfMonth.toString()
    val tomorrowDom = todayDate.plusDays(1).dayOfMonth.toString()
    val (yuanWhole, yuanFrac) = remember(card.plan.dailyCreditMinor) { splitFenParts(card.plan.dailyCreditMinor) }
    val cells = remember(card.startsAt, card.expiresAt, todayStr, claimed) {
        buildCheckInFilmCells(card.startsAt, card.expiresAt, todayStr, claimed)
    }

    val tearProgress = remember(card.contractId) { Animatable(if (claimed) 1f else 0f) }
    val deltaProgress = remember(card.contractId) { Animatable(0f) }
    val scanProgress = remember(card.contractId) { Animatable(0f) }
    var showDelta by remember(card.contractId) { mutableStateOf(false) }

    LaunchedEffect(card.contractId, claimed, claimAnimToken) {
        if (claimAnimToken > 0 && claimed) {
            if (motion.enabled) {
                showDelta = true
                tearProgress.snapTo(0f)
                deltaProgress.snapTo(0f)
                scanProgress.snapTo(0f)
                launch { tearProgress.animateTo(1f, tween(760, easing = FastOutSlowInEasing)) }
                launch { scanProgress.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
                launch {
                    deltaProgress.animateTo(1f, tween(1080, easing = FastOutSlowInEasing))
                    showDelta = false
                }
            } else {
                tearProgress.snapTo(1f)
                showDelta = false
            }
        } else {
            tearProgress.snapTo(if (claimed) 1f else 0f)
            showDelta = false
        }
    }

    val flutterDeg = if (!claimed && motion.enabled && tearProgress.value == 0f) {
        val inf = rememberInfiniteTransition(label = "checkin_flutter")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = -6.5f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "flutter_rx",
        ).value
    } else 0f

    val canTap = !claimed && !claiming
    val expiresShort = card.expiresAt.take(10).let { if (it.length >= 10) it.substring(5, 10) else "—" }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg)
            .then(
                if (!colors.isTerminal) Modifier.background(ink.copy(alpha = 0.04f)) else Modifier
            )
            .border(1.dp, if (canTap) inkLine else colors.outline, androidx.compose.ui.graphics.RectangleShape)
            .clickable(enabled = canTap, onClick = onClaim)
            .drawWithContent {
                drawContent()
                val sp = scanProgress.value
                if (sp in 0.01f..0.99f) {
                    val x = size.width * (1.35f - 1.7f * sp)
                    val bandW = size.width * 0.36f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, ink.copy(alpha = 0.22f), Color.Transparent),
                            start = Offset(x - bandW, 0f),
                            end = Offset(x + bandW, size.height * 0.35f),
                        ),
                    )
                }
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = cardKindLabel(card.plan.kind),
                        color = ink,
                        fontSize = 10.5.sp,
                        letterSpacing = 2.8.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = card.plan.name,
                        color = colors.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    val stateTint = if (claimed) colors.textSecondary else ink
                    Box(Modifier.size(6.dp).background(stateTint, CircleShape))
                    Text(
                        text = if (claimed) "今日已签" else "今日可签",
                        color = stateTint,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text("¥", color = colors.textSecondary, fontSize = 15.sp, style = PortaType.bodyMedium.tnum())
                Spacer(Modifier.width(2.dp))
                Text(
                    text = yuanWhole,
                    color = colors.text,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Light,
                    lineHeight = 34.sp,
                    style = PortaType.titleLarge.tnum(),
                )
                Text(
                    text = yuanFrac,
                    color = colors.textSecondary,
                    fontSize = 17.sp,
                    style = PortaType.titleMedium.tnum(),
                )
                Spacer(Modifier.width(6.dp))
                Text("每天", color = colors.textSecondary, fontSize = 12.sp)
            }

            // Tear-off calendar pad
            Box(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                val sheetBg = if (colors.isTerminal) Color.Black else colors.bg
                // Tomorrow under-sheet
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = 4.dp, y = 4.dp)
                        .graphicsLayer { alpha = 0.72f }
                        .background(sheetBg)
                        .border(1.dp, inkLine),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(tomorrowDom, color = ink, fontSize = 42.sp, fontWeight = FontWeight.Light, style = PortaType.titleLarge.tnum())
                    Text("明天", color = colors.textSecondary, fontSize = 11.5.sp)
                }

                // Today top-sheet
                val tp = tearProgress.value
                if (tp < 0.995f) {
                    val txPx = with(density) { 40.dp.toPx() } * tp
                    val tyPx = with(density) { 120.dp.toPx() } * tp
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                cameraDistance = 12f * density.density
                                alpha = (1f - tp).coerceIn(0f, 1f)
                                translationX = txPx
                                translationY = tyPx
                                rotationZ = 24f * tp
                                rotationX = if (tp == 0f) flutterDeg else 0f
                            }
                            .background(sheetBg)
                            .border(1.dp, if (!claimed) ink else inkLine),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, start = 28.dp, end = 28.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            repeat(6) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(sheetBg)
                                        .border(1.dp, inkLine),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(todayDom, color = ink, fontSize = 42.sp, fontWeight = FontWeight.Light, style = PortaType.titleLarge.tnum())
                            Text(
                                text = if (claimed) "今日已签" else "今日可领 ${formatFen(card.plan.dailyCreditMinor)}",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                style = PortaType.bodySmall.tnum(),
                            )
                        }
                    }
                }

                // Rising +¥X.XX delta
                if (showDelta) {
                    val dp = deltaProgress.value
                    val risePx = with(density) { (-46).dp.toPx() } * dp
                    val dAlpha = when {
                        dp < 0.16f -> dp / 0.16f
                        else -> (1f - (dp - 0.16f) / 0.84f).coerceIn(0f, 1f)
                    }
                    Text(
                        text = "+${formatFen(claimedAmountMinor)}",
                        color = colors.success,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = PortaType.titleLarge.tnum(),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer {
                                alpha = dAlpha
                                translationY = risePx
                            },
                    )
                }
            }

            // Full-period day-cell film strip
            val faintHatch = colors.textTertiary.copy(alpha = 0.45f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                cells.forEach { state ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .then(
                                when (state) {
                                    CheckInFilmCell.DONE -> Modifier.background(ink)
                                    CheckInFilmCell.TODAY -> Modifier.border(1.dp, ink)
                                    CheckInFilmCell.PAST -> Modifier
                                        .drawBehind {
                                            val step = 3.dp.toPx()
                                            var x = -size.height
                                            while (x < size.width + size.height) {
                                                drawLine(faintHatch, Offset(x + size.height, 0f), Offset(x, size.height), strokeWidth = 1f)
                                                x += step
                                            }
                                        }
                                        .border(1.dp, colors.outline.copy(alpha = 0.5f))
                                    CheckInFilmCell.FUTURE -> Modifier.border(1.dp, colors.outline)
                                }
                            ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("本周期剩 $remainingClaims 次", color = colors.textSecondary, fontSize = 11.sp, style = PortaType.bodySmall.tnum())
                Text("至 $expiresShort", color = colors.textSecondary, fontSize = 11.sp, style = PortaType.bodySmall.tnum())
            }
        }
    }
}
