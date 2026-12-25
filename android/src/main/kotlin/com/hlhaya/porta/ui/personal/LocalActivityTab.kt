package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupNavRow
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.portaGroupRow
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.plaza.VendorMark
import com.hlhaya.porta.ui.theme.ActivityDay
import com.hlhaya.porta.ui.theme.ActivityTotals
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.formatTokensCompact
import com.hlhaya.porta.ui.theme.formatUsd
import com.hlhaya.porta.ui.theme.tnum

@Composable
internal fun LocalActivitySection(
    snapshot: PortaSnapshot,
    windowDays: Int,
    selectedDate: String?,
    onSelectWindowDays: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onOpenBudget: () -> Unit,
    onToast: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    val sliceDays = remember(snapshot.activity.days, windowDays) {
        snapshot.activity.days.takeLast(windowDays)
    }
    val sliceTotal = remember(sliceDays) { aggregateDays(sliceDays) }
    val selectedDay = remember(sliceDays, selectedDate) {
        sliceDays.firstOrNull { it.date == selectedDate } ?: sliceDays.lastOrNull()
    }

    GroupSectionHeader("本机活动统计（真实覆盖 · 缺失不补零）", topPadding = 16.dp)
    PortaSlidingSegment(
        options = listOf(7 to "7 天", 30 to "30 天", 90 to "90 天", 365 to "365 天"),
        selected = windowDays,
        compact = true,
        onSelect = onSelectWindowDays,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(12.dp))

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

    Spacer(Modifier.height(12.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier
            )
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("活跃热力图（近 $windowDays 天）", color = colors.text, style = PortaType.titleMedium)
            Text(
                selectedDay?.date ?: "",
                color = colors.primary,
                style = PortaType.labelMedium.tnum(),
            )
        }
        Spacer(Modifier.height(12.dp))
        HeatmapStrip(
            days = sliceDays,
            selectedDate = selectedDay?.date,
            onSelect = { PortaHaptics.tick(view); onSelectDate(it) },
        )
        selectedDay?.let { day ->
            Spacer(Modifier.height(10.dp))
            val s = day.stats
            Text(
                text = "${day.date} · 请求 ${s.attempts} 次（完成 ${s.completed} / 中断 ${s.interrupted} / 失败 ${s.failed}）" +
                    if (s.withInput + s.withOutput > 0) " · ${formatTokensCompact(s.input + s.output)} Tokens" else "",
                color = colors.textSecondary,
                style = PortaType.bodySmall.tnum(),
            )
        }
    }

    if (snapshot.activity.models.isNotEmpty()) {
        GroupSectionHeader("模型调用分布（365 天汇总）")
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
                        .portaGroupRow()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        VendorMark(vendor = meta.vendor, size = 24.dp)
                        Text(
                            text = if (name.isBlank()) "其他模型" else meta.displayName,
                            color = colors.text,
                            style = PortaType.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${st.attempts} 次",
                            color = colors.textSecondary,
                            style = PortaType.labelMedium.tnum(),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(shapes.full)
                            .background(colors.surfaceContainer),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((st.attempts.toFloat() / peak).coerceIn(0.06f, 1f))
                                .fillMaxHeight()
                                .clip(shapes.full)
                                .background(colors.primary),
                        )
                    }
                }
                if (idx < sorted.lastIndex) {
                    GroupDivider(hasIcon = true, insetStart = 52.dp)
                }
            }
        }
    }

    GroupSectionHeader("预算与导出")
    val dailyText = if (snapshot.limits.dailyUsd > 0) formatUsd(snapshot.limits.dailyUsd) else "未开启"
    val monthlyText = if (snapshot.limits.monthlyUsd > 0) formatUsd(snapshot.limits.monthlyUsd) else "未开启"
    LinkedGroup {
        GroupNavRow(
            title = "日 / 月美元预算上限",
            summary = "日上限 $dailyText · 月上限 $monthlyText（本机估值提醒）",
            icon = Icons.Rounded.AccountBalanceWallet,
            onClick = onOpenBudget,
        )
        GroupDivider()
        GroupNavRow(
            title = "复制活动统计摘要",
            summary = "复制近 $windowDays 天本机用量汇总",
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
                onToast("已复制统计摘要")
            },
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
