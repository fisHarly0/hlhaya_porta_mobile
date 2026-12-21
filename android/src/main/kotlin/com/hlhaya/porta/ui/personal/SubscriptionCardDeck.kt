package com.hlhaya.porta.ui.personal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.input.pointer.pointerInput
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

/** Keep explicit selection if still present; otherwise prioritize a card ready for check-in. */
fun selectDeckFrontPeriodId(items: List<CardPeriodItem>, selectedPeriodId: Long?): Long? {
    if (items.isEmpty()) return null
    if (selectedPeriodId != null && items.any { it.periodId == selectedPeriodId }) return selectedPeriodId
    return items.firstOrNull { it.canCheckIn }?.periodId ?: items.first().periodId
}

/** O(1) physical thickness slice cap behind the single clickable peek card. */
fun deckThicknessSliceCount(totalCount: Int): Int =
    if (totalCount <= 2) 0 else (totalCount - 2).coerceAtMost(3)

/** Circularly advances/rewinds the active card in the deck by [delta] steps. */
fun cycleDeckPeriodId(items: List<CardPeriodItem>, currentPeriodId: Long, delta: Int): Long? {
    if (items.isEmpty()) return null
    val idx = items.indexOfFirst { it.periodId == currentPeriodId }.takeIf { it >= 0 } ?: 0
    return items[(idx + delta).mod(items.size)].periodId
}

/** Finds the next card (cyclically after [excludePeriodId]) that is currently ready for check-in. */
fun nextCheckInPeriodId(items: List<CardPeriodItem>, excludePeriodId: Long): Long? {
    if (items.size <= 1) return null
    val startIdx = items.indexOfFirst { it.periodId == excludePeriodId }.takeIf { it >= 0 } ?: 0
    for (offset in 1 until items.size) {
        val candidate = items[(startIdx + offset) % items.size]
        if (candidate.canCheckIn) return candidate.periodId
    }
    return null
}

/**
 * Bounded O(1)-height Wallet card deck:
 * 1 card renders directly; 2+ collapsed cards show at most 3 thin thickness slices + 1 peek header + 1 front card.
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
        SubscriptionCardWithActions(items.first(), checkingInId, redeemBusy, justClaimedMap, celebrationSeq, onCheckIn, modifier)
        return
    }

    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val density = LocalDensity.current
    var selectedPeriodId by remember(accountKey) { mutableStateOf<Long?>(null) }
    var slideDir by remember(accountKey) { mutableIntStateOf(1) }
    var expandedAll by remember(accountKey) { mutableStateOf(false) }
    var hasToggledExpand by remember(accountKey) { mutableStateOf(false) }

    AnimatedContent(
        targetState = expandedAll,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            if (!motion.enabled) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (targetState) {
                (fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(tween(280, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(140, easing = FastOutSlowInEasing)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top)) using
                    SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.86f, stiffness = 360f) }
            } else {
                (fadeIn(tween(220, easing = FastOutSlowInEasing)) + scaleIn(tween(250, easing = FastOutSlowInEasing), initialScale = 0.97f)) togetherWith
                    (fadeOut(tween(150, easing = FastOutSlowInEasing)) + shrinkVertically(tween(240, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top)) using
                    SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.88f, stiffness = 380f) }
            }
        },
        label = "deck_expand_collapse",
    ) { isExpanded ->
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isExpanded) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("共 ${items.size} 张有效卡", color = colors.subText, style = PortaType.caption.tnum())
                    StudioTextButton("叠放收起") {
                        PortaHaptics.tick(view)
                        hasToggledExpand = true
                        expandedAll = false
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEachIndexed { index, period ->
                        StaggeredExpandedCard(index = index, enabled = motion.enabled) {
                            SubscriptionCardWithActions(period, checkingInId, redeemBusy, justClaimedMap, celebrationSeq, onCheckIn)
                        }
                    }
                }
            } else {
                val gatherAnim = remember(accountKey) { Animatable(if (motion.enabled && hasToggledExpand) 0f else 1f) }
                LaunchedEffect(hasToggledExpand, motion.enabled) {
                    if (motion.enabled && hasToggledExpand) {
                        gatherAnim.snapTo(0f)
                        gatherAnim.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 400f))
                    } else {
                        gatherAnim.snapTo(1f)
                    }
                }
                val gatherProgress = gatherAnim.value
                val frontId = selectDeckFrontPeriodId(items, selectedPeriodId) ?: items.first().periodId
                val frontIndex = items.indexOfFirst { it.periodId == frontId }.coerceAtLeast(0)
                val frontCard = items[frontIndex]
                val nextCard = items[(frontIndex + 1) % items.size]
                val hiddenCards = remember(items, frontIndex) {
                    if (items.size <= 2) emptyList()
                    else List(items.size - 2) { offset -> items[(frontIndex + 2 + offset) % items.size] }
                }
                val sliceCount = deckThicknessSliceCount(items.size)
                val sliceStep = 5.dp * (1f + 1.3f * (1f - gatherProgress))
                val peekStep = (if (density.fontScale >= 1.2f) 42.dp else 36.dp) + 14.dp * (1f - gatherProgress)
                val cardShape = RoundedCornerShape(2.dp)
                val swipeThresholdPx = with(density) { 44.dp.toPx() }
                val otherCheckInId = nextCheckInPeriodId(items, frontCard.periodId)
                val otherCheckInCount = remember(items, frontCard.periodId) {
                    items.count { it.periodId != frontCard.periodId && it.canCheckIn }
                }

                fun stepDeck(delta: Int) {
                    val target = cycleDeckPeriodId(items, frontCard.periodId, delta) ?: return
                    if (target != frontCard.periodId) {
                        slideDir = if (delta >= 0) 1 else -1
                        PortaHaptics.tick(view)
                        selectedPeriodId = target
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    for (s in 0 until sliceCount) {
                        val sampleCard = hiddenCards.getOrNull(sliceCount - 1 - s) ?: hiddenCards.last()
                        val sideInset = ((sliceCount + 1 - s) * 6).dp
                        DeckThicknessSlice(
                            period = sampleCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = sliceStep * s, start = sideInset, end = sideInset)
                                .height(22.dp)
                                .zIndex(s.toFloat())
                                .shadow((1 + s).dp, cardShape, clip = false),
                        )
                    }

                    SubscriptionCardPeekHeader(
                        period = nextCard,
                        extraHiddenCount = hiddenCards.size,
                        onClick = { stepDeck(+1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = sliceStep * sliceCount, start = 6.dp, end = 6.dp)
                            .height(peekStep + 20.dp)
                            .zIndex(sliceCount.toFloat())
                            .shadow(4.dp, cardShape, clip = false),
                    )

                    val latestFrontId by rememberUpdatedState(frontCard.periodId)
                    val latestItems by rememberUpdatedState(items)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = sliceStep * sliceCount + peekStep)
                            .zIndex((sliceCount + 1).toFloat())
                            .shadow(8.dp, cardShape, clip = false)
                            .pointerInput(latestItems.size, swipeThresholdPx) {
                                var dragTotal = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { dragTotal = 0f },
                                    onDragCancel = { dragTotal = 0f },
                                    onDragEnd = {
                                        val delta = when {
                                            dragTotal <= -swipeThresholdPx -> +1
                                            dragTotal >= swipeThresholdPx -> -1
                                            else -> 0
                                        }
                                        if (delta != 0) {
                                            val target = cycleDeckPeriodId(latestItems, latestFrontId, delta)
                                            if (target != null && target != latestFrontId) {
                                                slideDir = if (delta > 0) 1 else -1
                                                PortaHaptics.tick(view)
                                                selectedPeriodId = target
                                            }
                                        }
                                        dragTotal = 0f
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        dragTotal += dragAmount
                                        if (kotlin.math.abs(dragTotal) > 12f) change.consume()
                                    },
                                )
                            },
                    ) {
                        AnimatedContent(
                            targetState = frontCard.periodId,
                            transitionSpec = {
                                if (motion.enabled) {
                                    val enter = fadeIn(tween(180)) + slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) {
                                        if (slideDir >= 0) it / 7 else -it / 7
                                    }
                                    enter togetherWith fadeOut(tween(120))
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
                    CheckInActionRow(frontCard, checkingInId, redeemBusy) { target ->
                        // Pin card in front so the 650ms sweep completes across reloadAll().
                        selectedPeriodId = target.periodId
                        onCheckIn(target)
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button) { stepDeck(-1) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ChevronLeft, "上一张", tint = colors.subText, modifier = Modifier.size(18.dp))
                        }
                        Text("${frontIndex + 1} / ${items.size}", color = colors.subText, fontSize = 12.sp, style = PortaType.monoMicro.tnum(), modifier = Modifier.padding(horizontal = 4.dp))
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button) { stepDeck(+1) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ChevronRight, "下一张", tint = colors.subText, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (otherCheckInId != null) {
                            Text(
                                text = "去签到 ($otherCheckInCount)",
                                color = colors.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(role = Role.Button) {
                                        slideDir = 1
                                        PortaHaptics.tick(view)
                                        selectedPeriodId = otherCheckInId
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                        StudioTextButton("展开全部") {
                            PortaHaptics.tick(view)
                            hasToggledExpand = true
                            expandedAll = true
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaggeredExpandedCard(index: Int, enabled: Boolean, content: @Composable () -> Unit) {
    val progress = remember(index) { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(enabled) {
        if (enabled) {
            progress.snapTo(0f)
            delay(index.coerceAtMost(5) * 30L)
            progress.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 420f))
        } else {
            progress.snapTo(1f)
        }
    }
    val p = progress.value
    Box(
        Modifier.graphicsLayer {
            alpha = p; translationY = -14.dp.toPx() * (1f - p); val s = 0.97f + 0.03f * p; scaleX = s; scaleY = s
        },
    ) { content() }
}

@Composable
private fun DeckThicknessSlice(period: CardPeriodItem, modifier: Modifier = Modifier) {
    val colors = LocalPortaColors.current
    val isDark = colors.isDark
    val plan = period.plan
    val accent = cardAccentColor(plan.kind, isDark)
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .alpha(if (period.status in listOf("scheduled", "expired", "revoked")) 0.56f else 0.92f)
            .clip(shape)
            .background(cardSurfaceBrush(plan.kind, isDark, colors.panel, colors.bg))
            .border(if (plan.kind == "unlimited") 1.dp else 0.8.dp, cardBorderBrush(plan.kind, isDark, accent), shape),
    )
}

@Composable
private fun SubscriptionCardPeekHeader(
    period: CardPeriodItem,
    extraHiddenCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val isDark = colors.isDark
    val plan = period.plan
    val isUnlimited = plan.kind == "unlimited"
    val accent = cardAccentColor(plan.kind, isDark)
    val shape = RoundedCornerShape(2.dp)
    val pillText = when {
        period.canCheckIn -> "可签到"
        period.todayClaim != null -> "今日已签"
        else -> cardStatusLabel(period.status)
    }

    Box(
        modifier = modifier
            .alpha(if (period.status in listOf("scheduled", "expired", "revoked")) 0.64f else 1f)
            .clip(shape)
            .background(cardSurfaceBrush(plan.kind, isDark, colors.panel, colors.bg))
            .border(if (isUnlimited) 1.2.dp else 1.dp, cardBorderBrush(plan.kind, isDark, accent), shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val gridStep = 24.dp.toPx()
            val gridColor = if (isDark) Color.White.copy(alpha = 0.032f) else Color.Black.copy(alpha = 0.035f)
            var x = gridStep
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += gridStep
            }
            val inset = 5.dp.toPx(); val arm = 12.dp.toPx(); val stroke = 1.1.dp.toPx()
            val ret = accent.copy(alpha = if (isUnlimited) 1f else 0.78f)
            drawLine(ret, Offset(inset, inset), Offset(inset + arm, inset), stroke)
            drawLine(ret, Offset(inset, inset), Offset(inset, inset + arm), stroke)
            drawLine(ret, Offset(size.width - inset - arm, inset), Offset(size.width - inset, inset), stroke)
            drawLine(ret, Offset(size.width - inset, inset), Offset(size.width - inset, inset + arm), stroke)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = cardKindLabel(plan.kind),
                    color = accent,
                    fontSize = 10.sp,
                    letterSpacing = if (isUnlimited) 1.8.sp else 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
                Text(plan.name, color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (extraHiddenCount > 0) {
                    Text("+$extraHiddenCount", color = colors.subText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, style = PortaType.monoMicro.tnum())
                }
                Box(
                    modifier = Modifier
                        .border(1.dp, accent.copy(alpha = if (period.canCheckIn) 0.72f else 0.42f), shape)
                        .background(accent.copy(alpha = if (period.canCheckIn) 0.20f else 0.10f), shape)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(pillText, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(16.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (isDark) 0.24f else 0.09f)))),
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
        if (period.plan.kind == "checkin") CheckInActionRow(period, checkingInId, redeemBusy, onCheckIn)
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
        if (!period.plan.stackable) Text("此卡不与其他签到卡同日叠加。", color = colors.subText, fontSize = 11.sp)
    }
}
