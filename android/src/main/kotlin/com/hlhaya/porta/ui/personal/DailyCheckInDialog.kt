package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import kotlinx.coroutines.delay

@Composable
internal fun DailyCheckInDialog(
    cards: List<CardPeriodItem>,
    todayStr: String,
    checkingInId: Long?,
    claimedClaims: Map<Long, CardClaimItem>,
    errorMessage: String,
    onClearError: () -> Unit,
    onCheckIn: (CardPeriodItem, (CardClaimItem) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onOpenSubscriptions: () -> Unit,
) {
    val spec = LocalPortaThemeSpec.current
    if (cards.isEmpty()) return
    val colors = spec.colors
    val shapes = LocalPortaShapes.current
    val ink = checkInInkColor()
    val claimedIds = claimedClaims.keys

    val latestCards by rememberUpdatedState(cards)
    val latestClaimedClaims by rememberUpdatedState(claimedClaims)
    val latestCheckingInId by rememberUpdatedState(checkingInId)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnClearError by rememberUpdatedState(onClearError)

    var selectedIdx by remember(cards) {
        mutableIntStateOf(nextUnclaimedCheckInIndex(cards, claimedIds).coerceAtLeast(0))
    }
    val safeIdx = selectedIdx.coerceIn(0, (cards.size - 1).coerceAtLeast(0))
    val current = cards[safeIdx]
    val currentClaimed = isCheckInCardClaimed(current, claimedIds)
    val allClaimed = cards.all { isCheckInCardClaimed(it, claimedIds) }
    val nextOpenIdx = nextUnclaimedCheckInIndex(cards, claimedIds)

    var receipt by remember { mutableStateOf<Pair<String, String>?>(null) }
    var animTokens by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var autoStepSeq by remember { mutableIntStateOf(0) }

    LaunchedEffect(autoStepSeq) {
        if (autoStepSeq <= 0) return@LaunchedEffect
        val initiallyAllDone = latestCards.all { isCheckInCardClaimed(it, latestClaimedClaims.keys) }
        delay(if (initiallyAllDone) 1100L else 1000L)
        if (latestCheckingInId != null) return@LaunchedEffect
        val nowIds = latestClaimedClaims.keys
        if (latestCards.all { isCheckInCardClaimed(it, nowIds) }) {
            latestOnDismiss()
        } else {
            val next = nextUnclaimedCheckInIndex(latestCards, nowIds)
            if (next != -1) {
                selectedIdx = next
                receipt = null
                latestOnClearError()
            }
        }
    }

    fun triggerClaim() {
        if (currentClaimed || checkingInId != null) return
        autoStepSeq = 0
        receipt = null
        onCheckIn(current) { claim ->
            receipt = formatCheckInReceipt(current, claim)
            animTokens = animTokens + (current.contractId to ((animTokens[current.contractId] ?: 0) + 1))
            autoStepSeq++
        }
    }

    Dialog(
        onDismissRequest = { if (checkingInId == null) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val dlgShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.xl
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .widthIn(max = 420.dp)
                .then(
                    if (spec.allowShadow) Modifier.shadow(18.dp, dlgShape, spotColor = Color.Black.copy(alpha = 0.22f)) else Modifier
                )
                .clip(dlgShape)
                .background(colors.surface)
                .border(1.dp, colors.outline, dlgShape),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 15.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (allClaimed) "今日签到已完成" else "今日签到额度待领取",
                    color = colors.text,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier.size(32.dp).clip(shapes.full).clickable(enabled = checkingInId == null, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭签到弹窗", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(thickness = 1.dp, color = colors.outline.copy(alpha = 0.65f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("每日签到 · $todayStr", color = colors.textSecondary, fontSize = 11.5.sp, style = PortaType.bodySmall.tnum())
                    if (!allClaimed) {
                        Text("点击卡片或按钮即可撕下今日日历", color = colors.textSecondary, fontSize = 11.5.sp)
                    }
                }

                if (cards.size > 1) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            cards.forEachIndexed { idx, c ->
                                val active = idx == safeIdx
                                val done = isCheckInCardClaimed(c, claimedIds)
                                val pillShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.full
                                Column(
                                    modifier = Modifier.clickable(enabled = checkingInId == null, role = Role.Tab) {
                                        autoStepSeq = 0; selectedIdx = idx; receipt = null; onClearError()
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = c.plan.name,
                                            color = if (active) colors.text else colors.textSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                        Text(
                                            text = if (done) "已签" else "待签",
                                            color = if (done) colors.textSecondary else ink,
                                            fontSize = 10.5.sp,
                                            modifier = Modifier
                                                .border(1.dp, if (done) colors.outline else ink.copy(alpha = 0.38f), pillShape)
                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                    Box(Modifier.height(2.dp).fillMaxWidth().background(if (active) colors.text else Color.Transparent))
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.outline.copy(alpha = 0.65f))
                    }
                }

                val claimForCurrent = claimedClaims[current.contractId] ?: current.todayClaim
                val shownRemaining = if (claimedClaims.containsKey(current.contractId)) {
                    (current.remainingClaims - 1).coerceAtLeast(0)
                } else current.remainingClaims

                DailyCheckInTearCard(
                    card = current,
                    todayStr = todayStr,
                    claimed = currentClaimed,
                    claiming = checkingInId == current.contractId,
                    remainingClaims = shownRemaining,
                    claimAnimToken = animTokens[current.contractId] ?: 0,
                    claimedAmountMinor = claimForCurrent?.amountMinor ?: current.plan.dailyCreditMinor,
                    onClaim = ::triggerClaim,
                )

                val rec = receipt
                if (rec != null) {
                    val boxShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.m
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(boxShape)
                            .background(if (colors.isTerminal) Color.Black else colors.successContainer)
                            .border(1.dp, colors.success.copy(alpha = 0.45f), boxShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(rec.first, color = colors.success, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = PortaType.bodyMedium.tnum())
                        if (rec.second.isNotBlank()) {
                            Text(rec.second, color = colors.success, fontSize = 11.5.sp, style = PortaType.bodySmall.tnum())
                        }
                    }
                } else if (errorMessage.isNotBlank()) {
                    val boxShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.m
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(boxShape)
                            .background(if (colors.isTerminal) Color.Black else colors.dangerContainer)
                            .border(1.dp, colors.danger.copy(alpha = 0.45f), boxShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(errorMessage, color = colors.danger, fontSize = 12.5.sp)
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = colors.outline.copy(alpha = 0.65f))

            val btnShape = shapes.button
            val busy = checkingInId != null
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!currentClaimed) {
                        Box(
                            modifier = Modifier.weight(1f).height(44.dp).clip(btnShape).clickable(enabled = !busy, role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("今日不再弹出", color = colors.textSecondary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.6f)
                                .height(44.dp)
                                .clip(btnShape)
                                .background(colors.primaryFill)
                                .then(if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, colors.primaryFillBorder, btnShape) else Modifier)
                                .clickable(enabled = !busy, role = Role.Button, onClick = ::triggerClaim),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checkingInId == current.contractId) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(color = colors.onPrimaryFill, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                    Text("签到领取中…", color = colors.onPrimaryFill, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Text(
                                    text = "今日签到 · 领 ${formatFen(current.plan.dailyCreditMinor)}",
                                    color = colors.onPrimaryFill,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = PortaType.labelLarge.tnum(),
                                )
                            }
                        }
                    } else if (nextOpenIdx != -1) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(btnShape)
                                .background(colors.primaryFill)
                                .then(if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, colors.primaryFillBorder, btnShape) else Modifier)
                                .clickable(role = Role.Button) { autoStepSeq = 0; selectedIdx = nextOpenIdx; receipt = null; onClearError() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("继续签下一张", color = colors.onPrimaryFill, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(btnShape)
                                .background(if (colors.isTerminal) Color.Transparent else colors.text.copy(alpha = 0.07f))
                                .then(if (colors.isTerminal) Modifier.border(1.dp, colors.outline, btnShape) else Modifier)
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("完成并关闭", color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Text(
                    text = "前往卡包",
                    color = colors.primary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(shapes.xs).clickable(enabled = !busy, role = Role.Button, onClick = onOpenSubscriptions).padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
        }
    }
}
