package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun LotteryPrizesSection(pools: List<LotteryPool>) {
    val colors = LocalPortaColors.current
    val withPrizes = pools.filter { it.prizes.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("同池免费、付费和不同 VIP 使用相同概率，十连不额外保底。专属池免费券仅在对应奖池掉落，通用免费券全池通用。", color = colors.subText, style = PortaType.caption)
        if (withPrizes.isEmpty()) {
            Text("暂无可展示的奖品概率。", color = colors.subText, style = PortaType.caption)
        } else {
            withPrizes.forEach { pool ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PortaSpacing.shapeM)
                        .background(colors.panel)
                        .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeM)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(pool.name, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                    pool.prizes.forEach { prize ->
                        val tone = tierToneColor(prize.visualTier)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    com.hlhaya.porta.ui.components.StudioBadge(
                                        text = lotteryTierName(prize.visualTier),
                                        fg = if (prize.visualTier == "inferior") colors.textSecondary else tone,
                                        bg = colors.surfaceContainer,
                                    )
                                    Text(
                                        "${prize.name} ${formatPrizeValue(prize)}",
                                        color = if (prize.visualTier == "inferior") colors.subText else colors.text,
                                        style = PortaType.caption,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                if (prize.kind == "call_credit") {
                                    val sc = formatPrizeScope(prize.scope)
                                    if (sc.isNotBlank()) Text(sc, color = colors.subText, fontSize = 11.sp)
                                } else if (prize.kind == "draw_ticket") {
                                    Text(formatPrizeTicketScope(prize), color = colors.subText, fontSize = 11.sp)
                                } else if (prize.kind == "bundle") {
                                    Text(formatPrizeBundleNote(prize), color = colors.subText, fontSize = 11.sp)
                                }
                            }
                            Text(
                                text = String.format(Locale.US, "%.2f%%", prize.weightBp / 100.0),
                                color = if (prize.visualTier == "inferior") colors.subText else tone,
                                style = PortaType.monoMicro.tnum(),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LotteryWalletSection(
    wallet: LotteryWallet?,
    walletStatus: Int,
    walletError: String,
    broadcastEnabled: Boolean,
    creditOnly: Boolean,
    broadcastConsent: Boolean,
    savingPrefs: Set<String>,
    busy: Boolean,
    onRetryWallet: () -> Unit,
    onTogglePref: (String, Boolean) -> Unit,
    onActivateTicket: (Long) -> Unit,
    onGoToSubscriptions: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var spentExpanded by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000L); nowMs = System.currentTimeMillis() }
    }

    when {
        walletStatus == 0 -> com.hlhaya.porta.ui.components.PortaListSkeleton(rows = 2)
        walletStatus != 200 || wallet == null -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBanner(walletError.ifBlank { "抽卡资产读取失败。" }, isError = true)
                StudioPillButton("重新读取抽卡资产", primary = false, onClick = onRetryWallet)
            }
        }
        else -> {
            val remaining = wallet.tickets.filter { it.remaining > 0 }
            val spent = wallet.tickets.filter { it.remaining == 0 }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Token-to-ticket progress card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PortaSpacing.shapeM)
                        .background(colors.panel)
                        .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeM)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Token 赠券进度", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                    val rule = wallet.tokenRule
                    if (rule != null && rule.enabled && rule.threshold > 0L) {
                        val frac = (wallet.tokenRemainder.toFloat() / rule.threshold.toFloat()).coerceIn(0f, 1f)
                        Text(
                            "每累计 ${String.format(Locale.US, "%,d", rule.threshold)} Token 得 ${rule.ticketsPerStep} 张券 · 当前 ${String.format(Locale.US, "%,d", wallet.tokenRemainder)} Token",
                            color = colors.subText,
                            style = PortaType.caption.tnum(),
                        )
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(colors.surfaceSunken)) {
                            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(colors.accent))
                        }
                    } else {
                        Text("Token 赠券活动尚未开启。", color = colors.subText, style = PortaType.caption)
                    }
                    if (wallet.pendingUsage > 0) {
                        Text("${wallet.pendingUsage} 笔用量正在结算或核对，确认后更新进度。", color = colors.copperText, fontSize = 11.sp)
                    }
                    StudioTextButton("查看调用额度余额与扣用明细", onClick = onGoToSubscriptions)
                }

                // Preferences
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PortaSpacing.shapeM)
                        .background(colors.panel)
                        .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeM)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    PrefCheckRow(
                        label = "调用只使用额度（不足或无法预估结算时拒绝请求）",
                        checked = creditOnly,
                        enabled = "credit_only" !in savingPrefs,
                        onChange = { onTogglePref("credit_only", it) },
                    )
                    if (broadcastEnabled) {
                        PrefCheckRow(
                            label = "同意展示脱敏昵称和真实中奖奖品",
                            checked = broadcastConsent,
                            enabled = "broadcast_consent" !in savingPrefs,
                            onChange = { onTogglePref("broadcast_consent", it) },
                        )
                    }
                }

                // Ticket stubs
                Text("免费券（${remaining.sumOf { it.remaining }} 张可用）", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                if (remaining.isEmpty()) {
                    Text("暂无剩余免费券。", color = colors.subText, style = PortaType.caption)
                } else {
                    remaining.forEach { t ->
                        val isPoolSpecific = t.poolIds.isNotEmpty()
                        val kindText = lotteryTicketKindLabel(t.poolIds)
                        val scopeText = lotteryTicketScopeLabel(t.poolIds)
                        val holes = ticketPunchHoles(t)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.panel)
                                .border(1.dp, if (t.availableAt == null) colors.copper.copy(alpha = 0.55f) else colors.hairline, RoundedCornerShape(4.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    "$kindText · #${t.id}",
                                    color = if (isPoolSpecific) colors.copperText else colors.accent,
                                    style = PortaType.monoMicro,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(scopeText, color = colors.subText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${t.remaining} 张" + (t.original?.let { " / $it" } ?: ""),
                                    color = colors.text,
                                    style = PortaType.body.tnum(),
                                    fontWeight = FontWeight.Bold,
                                )
                                if (holes.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        holes.forEach { left ->
                                            Box(
                                                Modifier
                                                    .size(7.dp)
                                                    .background(if (left) colors.accent else Color.Transparent)
                                                    .border(1.dp, if (left) colors.accent else colors.hairline),
                                            )
                                        }
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (t.availableAt == null) {
                                    StudioPillButton("激活", primary = true, enabled = !busy) { onActivateTicket(t.id) }
                                    Text("待激活", color = colors.copperText, fontSize = 11.sp)
                                } else {
                                    Text(formatTicketTimeLeft(t.expiresAt, nowMs), color = colors.text, style = PortaType.caption.tnum(), fontWeight = FontWeight.Medium)
                                    t.expiresAt?.let { Text("至 ${it.take(10)}", color = colors.subText, fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
                if (spent.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { spentExpanded = !spentExpanded }.padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("已用完（${spent.size} 批）", color = colors.subText, style = PortaType.caption)
                        Icon(if (spentExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = colors.subText, modifier = Modifier.size(18.dp))
                    }
                    if (spentExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            spent.forEach { t ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("#${t.id} · ${lotteryTicketScopeLabel(t.poolIds)}", color = colors.subText, fontSize = 11.sp)
                                    t.original?.let { Text("原有 $it 张", color = colors.subText, fontSize = 11.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PrefCheckRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalPortaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onChange(it) }, enabled = enabled)
        Text(label, color = if (enabled) colors.text else colors.subText, style = PortaType.caption, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun LotteryRecordsSection(
    records: List<LotteryBatch>,
    pools: List<LotteryPool> = emptyList(),
    recordsStatus: Int,
    recordsError: String,
    nextBefore: String,
    loadingMore: Boolean,
    onLoadAll: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onViewBatch: (LotteryBatch) -> Unit,
) {
    val colors = LocalPortaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("记录来自已提交的真实交易，奖池暂停后仍可查询。历史账务永久保留。", color = colors.subText, style = PortaType.caption)
        StudioPillButton("查看全部历史记录", primary = false, enabled = recordsStatus != 0, onClick = onLoadAll)
        when {
            recordsStatus == 0 -> com.hlhaya.porta.ui.components.PortaListSkeleton(rows = 2)
            recordsStatus != 200 -> {
                StatusBanner(recordsError.ifBlank { "抽卡记录读取失败。" }, isError = true)
                StudioPillButton("重新读取抽卡记录", primary = false, onClick = onRetry)
            }
            records.isEmpty() -> Text("暂无抽卡记录。", color = colors.subText, style = PortaType.caption)
            else -> {
                records.forEach { b ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(PortaSpacing.shapeM)
                            .background(colors.panel)
                            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeM)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            val poolTitle = formatLotteryPoolDisplayName(b.poolId, pools)
                            Text("$poolTitle · ${b.count} 抽 · ${formatLotteryMoney(b.feeCny)}", color = colors.text, style = PortaType.caption.tnum(), fontWeight = FontWeight.SemiBold)
                            StudioTextButton("查看卡牌") { onViewBatch(b) }
                        }
                        Text("请求编号 ${b.operationId}", color = colors.subText, style = PortaType.monoMicro, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        b.items.forEach { item ->
                            Text(
                                "${item.prize.name} ${formatPrizeValue(item.prize)}",
                                color = if (item.prize.visualTier == "inferior") colors.subText else tierToneColor(item.prize.visualTier),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
                if (nextBefore.isNotBlank()) {
                    StudioPillButton(if (loadingMore) "加载中…" else "加载更早记录", primary = false, enabled = !loadingMore, onClick = onLoadMore)
                }
            }
        }
    }
}

@Composable
internal fun LotteryBroadcastStrip(items: List<LotteryBroadcastItem>) {
    val colors = LocalPortaColors.current
    if (items.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeM)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeM)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("已同意展示的中奖记录", color = colors.text, style = PortaType.caption, fontWeight = FontWeight.SemiBold)
        items.take(10).forEach { row ->
            Text("${row.nickname} · ${row.prize}", color = colors.subText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
