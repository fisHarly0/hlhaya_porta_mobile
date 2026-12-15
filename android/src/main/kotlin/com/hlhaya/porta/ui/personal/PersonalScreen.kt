package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.LinkedCard
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.LinkedNavRow
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioSectionTitle
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.ActivityDay
import com.hlhaya.porta.ui.theme.ActivityTotals
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.formatTokensCompact
import com.hlhaya.porta.ui.theme.formatUsd
import java.util.Locale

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

    var windowDays by remember(snapshot.space) { mutableIntStateOf(90) }
    var selectedDate by remember(snapshot.space) { mutableStateOf<String?>(null) }
    var showBudgetDialog by remember(snapshot.space) { mutableStateOf(false) }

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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回对话", onBack, containerColor = colors.panel, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("个人记录", color = colors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("台北日历 · ${snapshot.activity.timezone}", color = colors.subText, fontSize = 12.sp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                // Official hlhaya hero card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.panel,
                                    if (snapshot.isOfficial) colors.copperSoft else colors.accentSoft,
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Public, null, tint = colors.copper, modifier = Modifier.size(20.dp))
                                Text("hlhaya 官方服务", color = colors.text, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                            }
                            StudioBadge(
                                text = if (snapshot.isOfficial) "官方空间" else "本机空间",
                                fg = if (snapshot.isOfficial) colors.copper else colors.accent,
                                bg = colors.panel,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (snapshot.isOfficial) snapshot.balance else "未接入官方分组 · 个人密钥与自定义服务可直接使用",
                            color = if (snapshot.isOfficial) colors.copper else colors.subText,
                            fontSize = if (snapshot.isOfficial) 20.sp else 13.sp,
                            fontWeight = if (snapshot.isOfficial) FontWeight.Bold else FontWeight.Normal,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioPillButton(
                                text = if (snapshot.isOfficial) "打开模型广场" else "登录 / 查看广场",
                                modifier = Modifier.weight(1f),
                                onClick = onOpenPlaza,
                            )
                            if (snapshot.isOfficial) {
                                StudioPillButton("退出授权", primary = false, onClick = { controller.logout() })
                            } else {
                                StudioPillButton("个人密钥", primary = false, onClick = onOpenSettings)
                            }
                        }
                    }
                }

                StudioSectionTitle("本机活动统计（真实覆盖 · 缺失不补零）")
                PortaSlidingSegment(
                    options = listOf(7 to "7 天", 30 to "30 天", 90 to "90 天", 365 to "365 天"),
                    selected = windowDays,
                    compact = true,
                    onSelect = { windowDays = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))

                // 3-column tabular KPI strip
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard(
                        label = "总请求",
                        value = "${sliceTotal.attempts}",
                        sub = if (sliceTotal.attempts > 0) "成功 ${sliceTotal.completed}" else "暂无记录",
                        modifier = Modifier.weight(1f),
                    )
                    val totalTok = sliceTotal.input + sliceTotal.output
                    val tokCov = maxOf(sliceTotal.withInput, sliceTotal.withOutput)
                    KpiCard(
                        label = "已知用量",
                        value = if (tokCov > 0) formatTokensCompact(totalTok) else "未知",
                        sub = if (sliceTotal.sent > 0) "覆盖 $tokCov/${sliceTotal.sent}" else "无补零",
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        label = "本机估值",
                        value = sliceTotal.estimatedUsd?.let(::formatUsd) ?: "未知",
                        sub = if (sliceTotal.sent > 0) "计价 ${sliceTotal.priced}/${sliceTotal.sent}" else "未设单价",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(10.dp))

                // 5-level emerald activity heatmap
                LinkedCard(shape = RoundedCornerShape(20.dp), padding = PaddingValues(16.dp)) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("活跃热力图（近 $windowDays 天）", color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                selectedDay?.date ?: "",
                                color = colors.accent,
                                fontSize = 12.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        HeatmapStrip(
                            days = sliceDays,
                            selectedDate = selectedDay?.date,
                            onSelect = { PortaHaptics.tick(view); selectedDate = it },
                        )
                        selectedDay?.let { day ->
                            Spacer(Modifier.height(10.dp))
                            val s = day.stats
                            Text(
                                text = "${day.date} · 请求 ${s.attempts} 次（完成 ${s.completed} / 中断 ${s.interrupted} / 失败 ${s.failed}）" +
                                    if (s.withInput + s.withOutput > 0) " · Tokens ${formatTokensCompact(s.input + s.output)}" else "",
                                color = colors.subText,
                                fontSize = 12.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }

                // Model share breakdown
                if (snapshot.activity.models.isNotEmpty()) {
                    StudioSectionTitle("模型调用分布（365 天汇总）")
                    val sorted = remember(snapshot.activity.models) {
                        snapshot.activity.models.entries.sortedByDescending { it.value.attempts }.take(8)
                    }
                    val peak = sorted.maxOfOrNull { it.value.attempts }?.coerceAtLeast(1L) ?: 1L
                    LinkedCardGroup {
                        sorted.forEachIndexed { idx, (name, st) ->
                            LinkedCard(shape = linkedCardShape(idx, sorted.size), padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                                Column {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            name.ifBlank { "其他模型" },
                                            color = colors.text,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            "${st.attempts} 次",
                                            color = colors.subText,
                                            fontSize = 12.sp,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(colors.panelHi),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((st.attempts.toFloat() / peak).coerceIn(0.06f, 1f))
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(colors.accent),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                StudioSectionTitle("预算控制与数据摘要")
                val dailyText = if (snapshot.limits.dailyUsd > 0) formatUsd(snapshot.limits.dailyUsd) else "未开启"
                val monthlyText = if (snapshot.limits.monthlyUsd > 0) formatUsd(snapshot.limits.monthlyUsd) else "未开启"
                LinkedCardGroup {
                    LinkedNavRow(
                        title = "日 / 月美元预算上限",
                        summary = "日上限 $dailyText · 月上限 $monthlyText（仅本机估值，不替代站点账单）",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        shape = linkedCardShape(0, 2),
                        onClick = { showBudgetDialog = true },
                    )
                    LinkedNavRow(
                        title = "复制活动统计摘要",
                        summary = "复制近 $windowDays 天汇总以便核对账单",
                        icon = Icons.Rounded.ContentCopy,
                        shape = linkedCardShape(1, 2),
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
