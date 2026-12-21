package com.hlhaya.porta.ui.personal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum

/**
 * Pure selection rule for the stacked wallet deck:
 * keep the user's explicit selection if still present; otherwise prioritize a card ready for check-in.
 */
fun selectDeckFrontPeriodId(items: List<CardPeriodItem>, selectedPeriodId: Long?): Long? {
    if (items.isEmpty()) return null
    if (selectedPeriodId != null && items.any { it.periodId == selectedPeriodId }) return selectedPeriodId
    return items.firstOrNull { it.canCheckIn }?.periodId ?: items.first().periodId
}

/**
 * Apple Wallet-style stacked deck for active subscription / check-in / credit-pack cards.
 * Single card renders directly without deck chrome; 2+ cards overlap with clickable peek headers.
 */
@Composable
internal fun SubscriptionCardDeck(
    items: List<CardPeriodItem>,
    accountKey: String,
    checkingInId: Long?,
    redeemBusy: Boolean,
    justClaimedMap: Map<Long, Long>,
    celebrationSeq: Int,
    onCheckIn: (CardPeriodItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    if (items.size == 1) {
        val single = items.first()
        SubscriptionCardWithActions(
            period = single,
            checkingInId = checkingInId,
            redeemBusy = redeemBusy,
            justClaimedMap = justClaimedMap,
            celebrationSeq = celebrationSeq,
            onCheckIn = onCheckIn,
            modifier = modifier,
        )
        return
    }

    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val density = LocalDensity.current

    var selectedPeriodId by remember(accountKey) { mutableStateOf<Long?>(null) }
    var expandedAll by remember(accountKey) { mutableStateOf(false) }

    val checkInReadyCount = remember(items) { items.count { it.canCheckIn } }
    val sizeAnimModifier = if (motion.enabled) {
        Modifier.animateContentSize(spring(stiffness = 460f, dampingRatio = 0.85f))
    } else {
        Modifier
    }

    Column(
        modifier = modifier.fillMaxWidth().then(sizeAnimModifier),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "共 ${items.size} 张有效卡",
                    color = colors.subText,
                    style = PortaType.caption.tnum(),
                )
                if (checkInReadyCount > 0) {
                    Text(
                        text = " · $checkInReadyCount 张可签到",
                        color = colors.accent,
                        style = PortaType.caption.tnum(),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            StudioTextButton(if (expandedAll) "叠放收起" else "展开全部") {
                PortaHaptics.tick(view)
                expandedAll = !expandedAll
            }
        }

        if (expandedAll) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEach { period ->
                    SubscriptionCardWithActions(
                        period = period,
                        checkingInId = checkingInId,
                        redeemBusy = redeemBusy,
                        justClaimedMap = justClaimedMap,
                        celebrationSeq = celebrationSeq,
                        onCheckIn = onCheckIn,
                    )
                }
            }
        } else {
            val frontId = selectDeckFrontPeriodId(items, selectedPeriodId) ?: items.first().periodId
            val frontIndex = items.indexOfFirst { it.periodId == frontId }.coerceAtLeast(0)
            val frontCard = items[frontIndex]
            val backgroundCards = remember(items, frontId) { items.filter { it.periodId != frontId } }
            val fontScaleBump = if (density.fontScale >= 1.2f) 8.dp else 0.dp
            val peekStep = (if (backgroundCards.size <= 4) 48.dp else 44.dp) + fontScaleBump
            val cardShape = RoundedCornerShape(2.dp)

            Box(modifier = Modifier.fillMaxWidth()) {
                backgroundCards.forEachIndexed { idx, bgCard ->
                    val depthFromFront = backgroundCards.size - idx
                    val sideInset = (depthFromFront.coerceAtMost(4) * 4).dp
                    val elevation = (2 + idx).coerceAtMost(6).dp
                    SubscriptionCardPeekHeader(
                        period = bgCard,
                        onClick = {
                            PortaHaptics.tick(view)
                            selectedPeriodId = bgCard.periodId
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = peekStep * idx, start = sideInset, end = sideInset)
                            .height(peekStep + 22.dp)
                            .zIndex(idx.toFloat())
                            .shadow(elevation = elevation, shape = cardShape, clip = false),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = peekStep * backgroundCards.size)
                        .zIndex(backgroundCards.size.toFloat())
                        .shadow(elevation = 8.dp, shape = cardShape, clip = false),
                ) {
                    AnimatedContent(
                        targetState = frontCard.periodId,
                        transitionSpec = {
                            if (motion.enabled) {
                                (fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 8 }) togetherWith
                                    fadeOut(tween(130))
                            } else {
                                EnterTransition.None togetherWith ExitTransition.None
                            }
                        },
                        label = "deck_front_card",
                    ) { pid ->
                        val card = if (pid == frontCard.periodId) frontCard else items.firstOrNull { it.periodId == pid } ?: frontCard
                        val amountJust = justClaimedMap[card.periodId] ?: card.todayClaim?.amountMinor
                        SubscriptionCardFace(
                            period = card,
                            justCheckedInAmountMinor = if (card.plan.kind == "checkin" && (justClaimedMap.containsKey(card.periodId) || card.todayClaim != null)) amountJust else null,
                            celebrationSeq = if (justClaimedMap.containsKey(card.periodId)) celebrationSeq else 0,
                        )
                    }
                }
            }

            if (frontCard.plan.kind == "checkin") {
                CheckInActionRow(
                    period = frontCard,
                    checkingInId = checkingInId,
                    redeemBusy = redeemBusy,
                    onCheckIn = { target ->
                        // Pin the card in front so the 650ms sweep plays through reloadAll().
                        selectedPeriodId = target.periodId
                        onCheckIn(target)
                    },
                )
            }

            Text(
                text = "当前第 ${frontIndex + 1} / ${items.size} 张 · 点击上方卡头切换",
                color = colors.subText,
                fontSize = 11.sp,
                style = PortaType.micro.tnum(),
            )
        }
    }
}

@Composable
private fun SubscriptionCardPeekHeader(
    period: CardPeriodItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val isDark = colors.isDark
    val plan = period.plan
    val isUnlimited = plan.kind == "unlimited"
    val accent = cardAccentColor(plan.kind, isDark)
    val borderBrush = cardBorderBrush(plan.kind, isDark, accent)
    val surfaceBrush = cardSurfaceBrush(plan.kind, isDark, colors.panel, colors.bg)
    val cardAlpha = if (period.status in listOf("scheduled", "expired", "revoked")) 0.64f else 1f
    val shape = RoundedCornerShape(2.dp)

    val pillText = when {
        period.canCheckIn -> "可签到"
        period.todayClaim != null -> "今日已签"
        else -> cardStatusLabel(period.status)
    }
    val pillStrong = period.canCheckIn

    Box(
        modifier = modifier
            .alpha(cardAlpha)
            .clip(shape)
            .background(surfaceBrush)
            .border(width = if (isUnlimited) 1.2.dp else 1.dp, brush = borderBrush, shape = shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val gridStep = 24.dp.toPx()
            val gridColor = if (isDark) Color.White.copy(alpha = 0.032f) else Color.Black.copy(alpha = 0.035f)
            var x = gridStep
            while (x < w) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                x += gridStep
            }

            val inset = 6.dp.toPx()
            val arm = 14.dp.toPx()
            val stroke = 1.2.dp.toPx()
            val retColor = accent.copy(alpha = if (isUnlimited) 1f else 0.8f)
            drawLine(retColor, Offset(inset, inset), Offset(inset + arm, inset), stroke)
            drawLine(retColor, Offset(inset, inset), Offset(inset, inset + arm), stroke)
            drawLine(retColor, Offset(w - inset - arm, inset), Offset(w - inset, inset), stroke)
            drawLine(retColor, Offset(w - inset, inset), Offset(w - inset, inset + arm), stroke)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = cardKindLabel(plan.kind),
                    color = accent,
                    fontSize = 10.sp,
                    letterSpacing = if (isUnlimited) 2.2.sp else 1.4.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
                Text(
                    text = plan.name,
                    color = colors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .border(1.dp, accent.copy(alpha = if (pillStrong) 0.72f else 0.42f), RoundedCornerShape(2.dp))
                    .background(accent.copy(alpha = if (pillStrong) 0.20f else 0.10f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = pillText,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(18.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = if (isDark) 0.22f else 0.08f)),
                    ),
                ),
        )
    }
}

@Composable
private fun SubscriptionCardWithActions(
    period: CardPeriodItem,
    checkingInId: Long?,
    redeemBusy: Boolean,
    justClaimedMap: Map<Long, Long>,
    celebrationSeq: Int,
    onCheckIn: (CardPeriodItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val amountJust = justClaimedMap[period.periodId] ?: period.todayClaim?.amountMinor
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SubscriptionCardFace(
            period = period,
            justCheckedInAmountMinor = if (period.plan.kind == "checkin" && (justClaimedMap.containsKey(period.periodId) || period.todayClaim != null)) amountJust else null,
            celebrationSeq = if (justClaimedMap.containsKey(period.periodId)) celebrationSeq else 0,
        )
        if (period.plan.kind == "checkin") {
            CheckInActionRow(
                period = period,
                checkingInId = checkingInId,
                redeemBusy = redeemBusy,
                onCheckIn = onCheckIn,
            )
        }
    }
}

@Composable
private fun CheckInActionRow(
    period: CardPeriodItem,
    checkingInId: Long?,
    redeemBusy: Boolean,
    onCheckIn: (CardPeriodItem) -> Unit,
) {
    val colors = LocalPortaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (period.canCheckIn) {
                StudioPillButton(
                    text = if (checkingInId == period.contractId) "签到中…" else "今日签到",
                    enabled = checkingInId == null && !redeemBusy,
                    primary = true,
                    onClick = { onCheckIn(period) },
                )
            } else {
                Text(checkInReasonLabel(period.checkInReason), color = colors.subText, style = PortaType.caption)
            }
            Text("本周期剩 ${period.remainingClaims} 次", color = colors.subText, style = PortaType.caption.tnum())
        }
        if (!period.plan.stackable) {
            Text("此卡不与其他签到卡同日叠加。", color = colors.subText, fontSize = 11.sp)
        }
    }
}
