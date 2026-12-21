package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.util.UUID
import org.json.JSONObject

private data class PendingCardOp(
    val operationId: String,
    val action: String, // "check-in" | "redeem"
    val contractId: Long = 0L,
)

/**
 * Subscriptions & Check-in Cards tab inside PersonalScreen:
 * - Active credential cards with server-governed check-in button & celebration sweep
 * - Separate card credit ledger & expandable credit lots (never merged with cash balance)
 * - CARD- subscription card redeem box with idempotent operation_id recovery
 * - Traditional group subscriptions (/api/v1/subscriptions) with usage meters & renew via redeem code
 * - History periods & on-demand card-funded usage log
 */
@Composable
fun SubscriptionsTab(
    controller: PortaController,
    accountKey: String,
    walletBalanceText: String,
    prefillCardCode: String,
    onClearPrefillCardCode: () -> Unit,
    onOpenRedeemDialog: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current

    var loading by remember(accountKey) { mutableStateOf(true) }
    var bundle by remember(accountKey) { mutableStateOf(SubscriptionsBundle()) }
    var historyItems by remember(accountKey) { mutableStateOf<List<CardPeriodItem>>(emptyList()) }
    var historyHasMore by remember(accountKey) { mutableStateOf(false) }
    var loadingMoreHistory by remember(accountKey) { mutableStateOf(false) }
    var usageItems by remember(accountKey) { mutableStateOf<List<CardUsageItem>>(emptyList()) }
    var usageLoaded by remember(accountKey) { mutableStateOf(false) }
    var usageHasMore by remember(accountKey) { mutableStateOf(false) }
    var usageLoading by remember(accountKey) { mutableStateOf(false) }
    var usageError by remember(accountKey) { mutableStateOf("") }
    var lotsExpanded by remember(accountKey) { mutableStateOf(false) }

    var checkingInId by remember(accountKey) { mutableStateOf<Long?>(null) }
    var cardCode by remember(accountKey) { mutableStateOf("") }
    var redeemBusy by remember(accountKey) { mutableStateOf(false) }
    var pendingOp by remember(accountKey) { mutableStateOf<PendingCardOp?>(null) }
    var noticeText by remember(accountKey) { mutableStateOf("") }
    var errorText by remember(accountKey) { mutableStateOf("") }
    var justClaimedMap by remember(accountKey) { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    var celebrationSeq by remember(accountKey) { mutableIntStateOf(0) }

    LaunchedEffect(prefillCardCode) {
        if (prefillCardCode.isNotBlank()) {
            cardCode = prefillCardCode
            onClearPrefillCardCode()
        }
    }

    fun reloadAll() {
        loading = true
        controller.commerce().loadSubscriptionsAndCards { res ->
            loading = false
            if (res.ok) {
                val parsed = parseSubscriptionsBundle(res.json)
                bundle = parsed
                historyItems = parsed.historyCards
                historyHasMore = parsed.historyHasMore
            } else if (res.error.isNotBlank()) {
                errorText = res.error
            }
        }
    }

    LaunchedEffect(accountKey) { reloadAll() }

    fun performCheckIn(period: CardPeriodItem, existingOpId: String? = null) {
        if (checkingInId != null || (!period.canCheckIn && existingOpId == null)) return
        val opId = existingOpId ?: UUID.randomUUID().toString()
        val op = PendingCardOp(opId, "check-in", period.contractId)
        errorText = ""
        noticeText = ""
        checkingInId = period.contractId
        controller.commerce().checkInCard(opId, period.contractId) { res ->
            checkingInId = null
            if (res.ok) {
                pendingOp = null
                val claim = runCatching { parseCardClaim(JSONObject(res.json)) }.getOrNull()
                val amount = claim?.amountMinor ?: period.plan.dailyCreditMinor
                justClaimedMap = justClaimedMap + (period.periodId to amount)
                celebrationSeq++
                PortaHaptics.confirm(view)
                noticeText = "已签到，领取 ${formatFen(amount)}" + (claim?.day?.takeIf { it.isNotBlank() }?.let { "（$it）" } ?: "")
                reloadAll()
            } else if (res.unknown) {
                pendingOp = op
                errorText = "签到结果未知，已保留操作编号，请先查询原操作。"
            } else {
                pendingOp = null
                errorText = if (res.status == 403) "今天不能签到（已领、超出次数或不可叠加），以服务端为准。" else res.error.ifBlank { "签到失败，请稍后重试。" }
                reloadAll()
            }
        }
    }

    fun performRedeemCard(raw: String, existingOpId: String? = null) {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || redeemBusy) return
        val opId = existingOpId ?: UUID.randomUUID().toString()
        val op = PendingCardOp(opId, "redeem")
        errorText = ""
        noticeText = ""
        redeemBusy = true
        controller.commerce().redeemCard(opId, cleaned) { res ->
            redeemBusy = false
            if (res.ok) {
                pendingOp = null
                cardCode = ""
                val planName = runCatching { JSONObject(res.json).optJSONObject("plan")?.optString("name", "").orEmpty() }.getOrDefault("")
                PortaHaptics.confirm(view)
                noticeText = if (planName.isNotBlank()) "已兑换订阅卡：$planName" else "这张订阅卡码已兑换过，已显示原周期。"
                reloadAll()
            } else if (res.unknown) {
                pendingOp = op
                errorText = "兑换结果未知，已保留操作编号，请先查询原操作。"
            } else {
                pendingOp = null
                errorText = when (res.status) {
                    400 -> "订阅卡码格式不正确。"
                    404 -> "未找到该订阅卡码，或已过期、停用。"
                    409 -> "该订阅卡码状态已变化（可能已被领取或冻结）。"
                    else -> res.error.ifBlank { "兑换失败，请稍后重试。" }
                }
            }
        }
    }

    fun resolvePending(op: PendingCardOp) {
        if (redeemBusy || checkingInId != null) return
        errorText = ""
        controller.commerce().queryCardOperation(op.operationId) { res ->
            if (res.ok) {
                pendingOp = null
                noticeText = "原操作已确认完成，已刷新最新状态。"
                reloadAll()
            } else if (res.status == 404) {
                if (op.action == "check-in" && op.contractId > 0L) {
                    val target = bundle.activeCards?.items?.firstOrNull { it.contractId == op.contractId }
                    if (target != null) performCheckIn(target, op.operationId)
                    else { pendingOp = null; errorText = "未查到回执，请刷新后核对签到状态。" }
                } else {
                    errorText = "未查到回执；如确认要继续兑换，请保持输入框为原卡码并点击兑换。"
                }
            } else {
                errorText = "结果仍未知，请稍后再试。"
            }
        }
    }

    fun loadUsage(reset: Boolean) {
        if (usageLoading) return
        usageLoading = true
        usageError = ""
        val before = if (reset) "" else usageItems.lastOrNull()?.id.orEmpty()
        controller.commerce().loadCardUsage(before) { res ->
            usageLoading = false
            if (res.ok) {
                val page = parseCardUsagePage(res.json)
                usageItems = if (reset) page.items else usageItems + page.items.filter { n -> usageItems.none { it.id == n.id } }
                usageHasMore = page.hasMore
                usageLoaded = true
            } else {
                usageError = "读取失败，不代表没有卡内扣款。"
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Pending unknown-result recovery banner
    pendingOp?.let { op ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PortaSpacing.shapeM)
                .background(colors.panelHi)
                .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f), PortaSpacing.shapeM)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("有未确认结果的${if (op.action == "check-in") "签到" else "兑换"}操作", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            Text("操作编号：${op.operationId}", color = colors.subText, style = PortaType.monoMicro)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPillButton("查询原操作", primary = true, onClick = { resolvePending(op) })
                if (op.action == "redeem" && cardCode.trim().isNotEmpty()) {
                    StudioPillButton("原编号重试", primary = false, onClick = { performRedeemCard(cardCode, op.operationId) })
                }
                StudioTextButton("忽略") { pendingOp = null }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (errorText.isNotBlank()) {
        StatusBanner(text = errorText, isError = true)
        Spacer(Modifier.height(8.dp))
    }
    if (noticeText.isNotBlank()) {
        StatusBanner(text = noticeText, isError = false)
        Spacer(Modifier.height(8.dp))
    }

    // Active Subscription & Check-in Cards
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        GroupSectionHeader("当前有效权益", terminalTag = "CARDS & CHECK-IN")
        StudioTextButton(if (loading) "刷新中…" else "刷新") { reloadAll() }
    }

    val activeState = bundle.activeCards
    if (loading && activeState == null && bundle.activeCardsStatus == 0) {
        Text("正在读取订阅卡与签到状态…", color = colors.subText, style = PortaType.caption, modifier = Modifier.padding(vertical = 8.dp))
    } else if (bundle.activeCardsStatus != 200) {
        val msg = if (bundle.activeCardsStatus == 404 || bundle.activeCardsStatus == 503) {
            "订阅卡暂不可用（服务尚未开通或维护中），不代表没有订阅卡。"
        } else {
            bundle.activeCardsError.ifBlank { "读取失败，不代表没有订阅卡。" }
        }
        StatusBanner(text = msg, isError = true)
    } else if (activeState != null) {
        if (activeState.unlimited) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFF59E0B).copy(alpha = 0.10f))
                    .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                    .padding(12.dp),
            ) {
                Text("畅用中：当前已开放授权模型由畅用卡覆盖；模型单价不变，并发与站点开关照常生效。", color = colors.text, style = PortaType.caption)
            }
            Spacer(Modifier.height(10.dp))
        }
        val sorted = remember(activeState.items) { sortActiveCards(activeState.items) }
        if (sorted.isEmpty()) {
            Text("当前没有生效中的订阅卡。", color = colors.subText, style = PortaType.caption, modifier = Modifier.padding(vertical = 6.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                sorted.forEach { period ->
                    val amountJust = justClaimedMap[period.periodId] ?: period.todayClaim?.amountMinor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubscriptionCardFace(
                            period = period,
                            justCheckedInAmountMinor = if (period.plan.kind == "checkin" && (justClaimedMap.containsKey(period.periodId) || period.todayClaim != null)) amountJust else null,
                            celebrationSeq = if (justClaimedMap.containsKey(period.periodId)) celebrationSeq else 0,
                        )
                        if (period.plan.kind == "checkin") {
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
                                        onClick = { performCheckIn(period) },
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
                }
            }
        }
        if (activeState.serverTime.isNotBlank() || activeState.today.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "以服务端时间为准：今日 ${activeState.today.ifBlank { activeState.serverTime.take(10) }}（UTC+8）",
                color = colors.subText,
                fontSize = 11.sp,
            )
        }

        // Card Credit Ledger (strictly separate from cash wallet balance)
        Spacer(Modifier.height(14.dp))
        GroupSectionHeader("卡内额度（与充值余额分账）", terminalTag = "CARD CREDIT")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PortaSpacing.shapeL)
                .background(colors.panel)
                .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerStat("充值余额", walletBalanceText.removePrefix("钱包余额").trim().ifBlank { "—" }, Modifier.weight(1f))
                LedgerStat("卡内可用", formatCnyNullable(activeState.availableCreditCny), Modifier.weight(1f))
                LedgerStat("卡内预占", formatCnyNullable(activeState.reservedCreditCny), Modifier.weight(1f))
            }
            Text("卡内额度不可提现，多袋按各自分组与模型范围使用，不等于任意模型通用余额。", color = colors.subText, fontSize = 11.sp)
            if (activeState.creditLots.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { lotsExpanded = !lotsExpanded }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("最近 ${activeState.creditLots.size} 批额度明细", color = colors.text, style = PortaType.caption, fontWeight = FontWeight.Medium)
                    Icon(if (lotsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = colors.subText, modifier = Modifier.size(18.dp))
                }
                if (lotsExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeState.creditLots.take(20).forEach { lot ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("#${lot.id} · ${formatCnyNullable(lot.remainingCny)} / ${formatCnyNullable(lot.originalCny)}", color = colors.text, fontSize = 11.sp, style = PortaType.monoMicro.tnum())
                                Text("至 ${lot.expiresAt.take(10)}${if (lot.revoked) " (已撤销)" else ""}", color = if (lot.revoked) colors.error else colors.subText, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    // Redeem CARD- subscription card code
    Spacer(Modifier.height(14.dp))
    GroupSectionHeader("兑换订阅卡码（CARD-）", terminalTag = "REDEEM CARD")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            StudioTextField(
                value = cardCode,
                onValueChange = { cardCode = it.take(96) },
                placeholder = "CARD-…",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
        }
        StudioPillButton(
            text = if (redeemBusy) "兑换中" else "兑换",
            enabled = cardCode.trim().isNotEmpty() && !redeemBusy && checkingInId == null,
            primary = true,
            onClick = { performRedeemCard(cardCode) },
        )
    }

    // Traditional Group Subscriptions (/api/v1/subscriptions)
    Spacer(Modifier.height(14.dp))
    GroupSectionHeader("分组订阅", terminalTag = "SUBSCRIPTIONS")
    if (bundle.subscriptionsStatus != 200) {
        Text(bundle.subscriptionsError.ifBlank { "分组订阅暂不可用。" }, color = colors.subText, style = PortaType.caption)
    } else if (bundle.subscriptions.isEmpty()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("当前没有分组订阅。", color = colors.subText, style = PortaType.caption)
            StudioTextButton("兑换码开通") { onOpenRedeemDialog("") }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            bundle.subscriptions.forEach { sub ->
                GroupSubscriptionCard(sub = sub, onRenewByCode = { onOpenRedeemDialog("") })
            }
        }
    }

    // Scheduled & History Card Periods
    Spacer(Modifier.height(14.dp))
    GroupSectionHeader("待开始与历史周期", terminalTag = "HISTORY")
    if (historyItems.isEmpty()) {
        Text(if (bundle.historyCardsStatus == 200) "还没有订阅卡记录。" else "历史读取失败。", color = colors.subText, style = PortaType.caption)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            historyItems.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(PortaSpacing.shapeM).background(colors.panel).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${p.plan.name} · ${cardKindLabel(p.plan.kind)}", color = colors.text, style = PortaType.caption, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${p.startsAt.take(10)} → ${p.expiresAt.take(10)}", color = colors.subText, style = PortaType.monoMicro.tnum())
                    }
                    Text(cardStatusLabel(p.status), color = if (p.status == "active") colors.accent else colors.subText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (historyHasMore) {
                StudioTextButton(if (loadingMoreHistory) "加载中…" else "加载更多历史") {
                    val before = historyItems.lastOrNull()?.periodId ?: 0L
                    if (!loadingMoreHistory && before > 0L) {
                        loadingMoreHistory = true
                        controller.commerce().loadMoreCardHistory(before) { res ->
                            loadingMoreHistory = false
                            if (res.ok) {
                                val next = parseMyCardsState(runCatching { JSONObject(res.json) }.getOrNull())
                                if (next != null) {
                                    historyItems = historyItems + next.items.filter { n -> historyItems.none { it.periodId == n.periodId } }
                                    historyHasMore = next.hasMore
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // On-demand card-funded usage log
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        GroupSectionHeader("卡内支付记录", terminalTag = "CARD USAGE")
        StudioTextButton(if (usageLoading) "读取中…" else if (usageLoaded) "刷新记录" else "查看记录") { loadUsage(true) }
    }
    if (usageError.isNotBlank()) Text(usageError, color = colors.error, style = PortaType.caption)
    if (usageLoaded && usageItems.isEmpty() && usageError.isEmpty()) {
        Text("暂无卡内支付记录（仅列发生过卡内预占的请求）。", color = colors.subText, style = PortaType.caption)
    } else if (usageItems.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            usageItems.forEach { u ->
                Column(
                    modifier = Modifier.fillMaxWidth().clip(PortaSpacing.shapeM).background(colors.panel).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(u.model.ifBlank { u.referenceId }, color = colors.text, style = PortaType.caption, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("覆盖 ${formatCnyNullable(u.cardCoveredCny)} · 余额实扣 ${formatCnyNullable(u.balanceChargedCny)} · 状态 ${u.state}", color = colors.subText, fontSize = 11.sp, style = PortaType.micro.tnum())
                }
            }
            if (usageHasMore) StudioTextButton("加载更多记录") { loadUsage(false) }
        }
    }
}
