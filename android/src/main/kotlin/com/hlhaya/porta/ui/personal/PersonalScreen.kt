package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupNavRow
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.plaza.AccountWalletCard
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.plaza.VendorMark
import com.hlhaya.porta.ui.theme.ActivityDay
import com.hlhaya.porta.ui.theme.ActivityTotals
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.formatTokensCompact
import com.hlhaya.porta.ui.theme.formatUsd
import com.hlhaya.porta.ui.theme.tnum

/**
 * 365-day local activity dashboard with honest coverage reporting, 5-level emerald heatmap,
 * model breakdown, daily/monthly USD budget controls, and official hlhaya status card.
 */
@Composable
fun PersonalScreen(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onBack: () -> Unit,
    onOpenPlaza: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val view = LocalView.current

    val accountKey = "${snapshot.account.signedIn}_${snapshot.account.email}_${snapshot.account.username}"
    var centerTab by remember(accountKey) { mutableIntStateOf(if (snapshot.account.signedIn) 0 else 3) } // 0=订阅签到, 1=商店, 2=用量, 3=本机
    var windowDays by remember(snapshot.space) { mutableIntStateOf(90) }
    var selectedDate by remember(snapshot.space) { mutableStateOf<String?>(null) }
    var showBudgetDialog by remember(snapshot.space) { mutableStateOf(false) }
    var showRedeemDialog by remember(accountKey) { mutableStateOf(false) }
    var redeemPrefill by remember(accountKey) { mutableStateOf("") }
    var cardRedeemPrefill by remember(accountKey) { mutableStateOf("") }

    LaunchedEffect(snapshot.account.signedIn) {
        if (snapshot.account.signedIn) {
            if (!snapshot.account.siteUsage.loaded) controller.loadSiteUsage(30)
            controller.syncBalanceOnResume()
        }
    }

    val sliceDays = remember(snapshot.activity.days, windowDays) {
        snapshot.activity.days.takeLast(windowDays)
    }
    val sliceTotal = remember(sliceDays) { aggregateDays(sliceDays) }
    val selectedDay = remember(sliceDays, selectedDate) {
        sliceDays.firstOrNull { it.date == selectedDate } ?: sliceDays.lastOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(PortaTags.PERSONAL)
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回对话", onBack, containerColor = colors.panel, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("个人中心", color = colors.text, style = PortaType.title)
                Text(
                    if (snapshot.account.signedIn) "账号钱包 · 订阅签到 · 商店与兑换" else "台北日历 · ${snapshot.activity.timezone}",
                    color = colors.subText,
                    style = PortaType.caption,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PortaSpacing.space4)
                .padding(bottom = PortaSpacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                // Unified Editorial Account & Wallet Card
                val signed = snapshot.isOfficial || snapshot.account.signedIn || snapshot.groups.isNotEmpty()
                val balLine = ModelCatalog.resolveBalanceHeadline(snapshot)
                AccountWalletCard(
                    snapshot = snapshot,
                    balanceHeadline = balLine,
                    onRefresh = if (signed) ({ controller.refresh() }) else null,
                    onLogout = if (signed) ({ controller.logout() }) else null,
                ) {
                    if (snapshot.account.signedIn) {
                        StudioPillButton(
                            text = "兑换码充值",
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = { redeemPrefill = ""; showRedeemDialog = true },
                        )
                        StudioTextButton(
                            text = if (snapshot.isOfficial) "模型与通道" else "进入广场",
                            onClick = onOpenPlaza,
                        )
                    } else {
                        StudioPillButton(
                            text = when {
                                snapshot.isOfficial -> "选择官方模型"
                                snapshot.groups.isNotEmpty() -> "进入官方广场"
                                else -> "登录 / 注册 hlhaya"
                            },
                            modifier = Modifier.weight(1f),
                            onClick = onOpenPlaza,
                        )
                        if (!signed) {
                            StudioTextButton("自定义服务", onClick = onOpenSettings)
                        }
                    }
                }

                if (snapshot.account.signedIn) {
                    Spacer(Modifier.height(14.dp))
                    PortaSlidingSegment(
                        options = listOf(0 to "订阅签到", 1 to "商店", 2 to "用量", 3 to "本机"),
                        selected = centerTab,
                        compact = true,
                        onSelect = { centerTab = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (snapshot.account.signedIn && centerTab == 0) {
                    SubscriptionsTab(
                        controller = controller,
                        accountKey = accountKey,
                        walletBalanceText = balLine,
                        prefillCardCode = cardRedeemPrefill,
                        onClearPrefillCardCode = { cardRedeemPrefill = "" },
                        onOpenRedeemDialog = { code ->
                            redeemPrefill = code
                            showRedeemDialog = true
                        },
                    )
                } else if (snapshot.account.signedIn && centerTab == 1) {
                    ShopTab(
                        controller = controller,
                        accountKey = accountKey,
                        onRedeemStandardCode = { code ->
                            redeemPrefill = code
                            showRedeemDialog = true
                        },
                        onRedeemCardCode = { code ->
                            cardRedeemPrefill = code
                            centerTab = 0
                        },
                    )
                } else if (snapshot.account.signedIn && centerTab == 2) {
                    SiteUsageAnalyticsSection(
                        report = snapshot.account.siteUsage,
                        redeemHistory = snapshot.account.redeemHistory,
                        onChangeDays = { days -> controller.loadSiteUsage(days) },
                    )
                } else {
                GroupSectionHeader("本机活动统计（真实覆盖 · 缺失不补零）", terminalTag = "LOCAL ACTIVITY")
                PortaSlidingSegment(
                    options = listOf(7 to "7 天", 30 to "30 天", 90 to "90 天", 365 to "365 天"),
                    selected = windowDays,
                    compact = true,
                    onSelect = { windowDays = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(PortaSpacing.space3))

                // Responsive 3-KPI strip
                val totalTok = sliceTotal.input + sliceTotal.output
                val tokCov = maxOf(sliceTotal.withInput, sliceTotal.withOutput)
                KpiCardGrid(
                    items = listOf(
                        KpiItem(
                            label = "总请求",
                            value = "${sliceTotal.attempts}",
                            sub = if (sliceTotal.attempts > 0) "成功 ${sliceTotal.completed}" else "暂无记录",
                        ),
                        KpiItem(
                            label = "已知用量",
                            value = if (tokCov > 0) formatTokensCompact(totalTok) else "未知",
                            sub = if (sliceTotal.sent > 0) "覆盖 $tokCov/${sliceTotal.sent}" else "无补零",
                        ),
                        KpiItem(
                            label = "本机估值",
                            value = sliceTotal.estimatedUsd?.let(::formatUsd) ?: "未知",
                            sub = if (sliceTotal.sent > 0) "计价 ${sliceTotal.priced}/${sliceTotal.sent}" else "未设单价",
                        ),
                    ),
                )

                Spacer(Modifier.height(PortaSpacing.space3))

                // 5-level emerald activity heatmap
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PortaSpacing.shapeL)
                        .background(colors.panel)
                        .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
                        .padding(PortaSpacing.space4),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("活跃热力图（近 $windowDays 天）", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                        Text(
                            selectedDay?.date ?: "",
                            color = colors.accent,
                            style = PortaType.mono,
                        )
                    }
                    Spacer(Modifier.height(PortaSpacing.space3))
                    HeatmapStrip(
                        days = sliceDays,
                        selectedDate = selectedDay?.date,
                        onSelect = { PortaHaptics.tick(view); selectedDate = it },
                    )
                    selectedDay?.let { day ->
                        Spacer(Modifier.height(PortaSpacing.space3))
                        val s = day.stats
                        Text(
                            text = "${day.date} · 请求 ${s.attempts} 次（完成 ${s.completed} / 中断 ${s.interrupted} / 失败 ${s.failed}）" +
                                if (s.withInput + s.withOutput > 0) " · Tokens ${formatTokensCompact(s.input + s.output)}" else "",
                            color = colors.subText,
                            style = PortaType.caption.tnum(),
                        )
                    }
                }

                // Model share breakdown inside single-container LinkedGroup
                if (snapshot.activity.models.isNotEmpty()) {
                    GroupSectionHeader("模型调用分布（365 天汇总）", terminalTag = "MODEL DISTRIBUTION")
                    val sorted = remember(snapshot.activity.models) {
                        snapshot.activity.models.entries.sortedByDescending { it.value.attempts }.take(8)
                    }
                    val peak = sorted.maxOfOrNull { it.value.attempts }?.coerceAtLeast(1L) ?: 1L
                    LinkedGroup {
                        sorted.forEachIndexed { idx, (name, st) ->
                            val meta = remember(name) { ModelCatalog.inspect(name.ifBlank { "other" }) }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space3),
                                ) {
                                    VendorMark(vendor = meta.vendor, size = 24.dp)
                                    Text(
                                        text = if (name.isBlank()) "其他模型" else meta.displayName,
                                        color = colors.text,
                                        style = PortaType.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        "${st.attempts} 次",
                                        color = colors.subText,
                                        style = PortaType.mono,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.surfaceSunken),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((st.attempts.toFloat() / peak).coerceIn(0.06f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(colors.accent),
                                    )
                                }
                            }
                            if (idx < sorted.lastIndex) {
                                GroupDivider(hasIcon = true, insetStart = 52.dp)
                            }
                        }
                    }
                }

                GroupSectionHeader("预算控制与数据摘要", terminalTag = "BUDGET & EXPORT")
                val dailyText = if (snapshot.limits.dailyUsd > 0) formatUsd(snapshot.limits.dailyUsd) else "未开启"
                val monthlyText = if (snapshot.limits.monthlyUsd > 0) formatUsd(snapshot.limits.monthlyUsd) else "未开启"
                LinkedGroup {
                    GroupNavRow(
                        title = "日 / 月美元预算上限",
                        summary = "日上限 $dailyText · 月上限 $monthlyText（仅本机估值，不替代站点账单）",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        onClick = { showBudgetDialog = true },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "复制活动统计摘要",
                        summary = "复制近 $windowDays 天汇总以便核对账单",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val summary = buildString {
                                append("Porta 近 ").append(windowDays).append(" 天本机统计 (").append(snapshot.activity.timezone).append(")\n")
                                append("请求：").append(sliceTotal.attempts).append("（完成 ").append(sliceTotal.completed).append("）\n")
                                append("输入/输出 Tokens：").append(sliceTotal.input).append(" / ").append(sliceTotal.output).append("\n")
                                sliceTotal.estimatedUsd?.let { append("本机估值：").append(formatUsd(it)).append("\n") }
                            }
                            copyPlainText(context, summary)
                            PortaHaptics.confirm(view)
                            controller.toast("已复制统计摘要")
                        },
                    )
                }
                }
            }
        }
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            initialDaily = snapshot.limits.dailyUsd,
            initialMonthly = snapshot.limits.monthlyUsd,
            onSave = { d, m ->
                controller.budgets(d, m)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false },
        )
    }
    if (showRedeemDialog) {
        RedeemCodeDialog(
            busy = snapshot.busy,
            initialCode = redeemPrefill,
            onRedeem = { controller.redeemCode(it) },
            onDismiss = { showRedeemDialog = false; redeemPrefill = "" },
        )
    }
}

private fun aggregateDays(days: List<ActivityDay>): ActivityTotals {
    var attempts = 0L; var completed = 0L; var failed = 0L; var interrupted = 0L; var cancelled = 0L
    var input = 0L; var output = 0L; var withIn = 0L; var withOut = 0L; var sent = 0L; var priced = 0L
    var usdSum = 0.0; var hasUsd = false
    days.forEach { d ->
        val s = d.stats
        attempts += s.attempts; completed += s.completed; failed += s.failed; interrupted += s.interrupted; cancelled += s.cancelled
        input += s.input; output += s.output; withIn += s.withInput; withOut += s.withOutput; sent += s.sent; priced += s.priced
        if (s.estimatedUsd != null) { usdSum += s.estimatedUsd; hasUsd = true }
    }
    return ActivityTotals(
        attempts = attempts, completed = completed, failed = failed, interrupted = interrupted, cancelled = cancelled,
        input = input, output = output, withInput = withIn, withOutput = withOut, sent = sent, priced = priced,
        estimatedUsd = if (hasUsd) usdSum else null,
    )
}
