package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.LinkedCard
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioSectionTitle
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.plaza.VendorMark
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.RedeemRecord
import com.hlhaya.porta.ui.theme.SiteTrendPoint
import com.hlhaya.porta.ui.theme.SiteUsageReport
import com.hlhaya.porta.ui.theme.formatTokensCompact
import java.util.Locale

@Composable
internal fun SiteUsageAnalyticsSection(
    report: SiteUsageReport,
    redeemHistory: List<RedeemRecord>,
    onChangeDays: (Int) -> Unit,
) {
    val colors = LocalPortaColors.current
    var metric by remember { mutableIntStateOf(0) } // 0=费用, 1=Tokens, 2=请求
    var selectedIdx by remember(report.trend) { mutableIntStateOf((report.trend.size - 1).coerceAtLeast(0)) }

    if (!report.loaded) {
        LinkedCard(shape = RoundedCornerShape(20.dp), padding = PaddingValues(18.dp)) {
            Text(
                "正在同步 api.hlhaya.cn 实时用量图表…如长时间未出现，可点击右上角刷新。",
                color = colors.subText,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
        return
    }

    // Editorial KPI row: Today / All-time / Latency & Keys
    StudioSectionTitle("站点实时概览")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KpiCard(
            label = "今日消耗",
            value = formatCny(report.todayActualCost),
            sub = "${report.todayRequests} 次 · ${formatTokensCompact(report.todayTokens)}",
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = "累计消耗",
            value = formatCny(report.totalActualCost),
            sub = "${report.totalRequests} 次请求",
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = "累计用量",
            value = formatTokensCompact(report.totalTokens),
            sub = if (report.averageDurationMs > 0) "均耗时 ${String.format(Locale.US, "%.1fs", report.averageDurationMs / 1000.0)}" else "活跃密钥 ${report.activeApiKeys}",
            modifier = Modifier.weight(1f),
        )
    }

    Spacer(Modifier.height(12.dp))

    // Interactive Trend Chart Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.panel)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("消费与用量趋势", color = colors.text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 30, 90).forEach { d ->
                    val active = report.days == d
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) colors.accentSoft else colors.panelHi)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${d}天",
                            color = if (active) colors.accent else colors.subText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.pointerInput(d) { detectTapGestures { onChangeDays(d) } },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PortaSlidingSegment(
            options = listOf(0 to "实际消耗 (¥)", 1 to "Tokens", 2 to "请求数"),
            selected = metric,
            compact = true,
            onSelect = { metric = it },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))

        if (report.trend.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) {
                Text("近 ${report.days} 天暂无站点调用记录", color = colors.subText, fontSize = 13.sp)
            }
        } else {
            val safeIdx = selectedIdx.coerceIn(0, report.trend.lastIndex)
            val focus = report.trend[safeIdx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = focus.date,
                    color = colors.text,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Text(
                    text = "${formatCny(focus.actualCost)}  ·  ${formatTokensCompact(focus.totalTokens)}  ·  ${focus.requests} 次",
                    color = colors.copper,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }

            Spacer(Modifier.height(12.dp))

            SiteTrendCanvas(
                points = report.trend,
                metric = metric,
                selectedIndex = safeIdx,
                onSelect = { selectedIdx = it },
            )
        }
    }

    // Real Site Model Share Breakdown
    if (report.models.isNotEmpty()) {
        StudioSectionTitle("站点模型消耗分布（近 ${report.days} 天）")
        val sorted = remember(report.models) {
            report.models.sortedByDescending { if (it.actualCost > 0) it.actualCost else it.totalTokens.toDouble() }.take(8)
        }
        val peak = sorted.maxOfOrNull { if (it.actualCost > 0) it.actualCost else it.totalTokens.toDouble() }?.coerceAtLeast(1e-6) ?: 1.0
        LinkedCardGroup {
            sorted.forEachIndexed { idx, row ->
                val meta = remember(row.model) { ModelCatalog.inspect(row.model) }
                val ratio = ((if (row.actualCost > 0) row.actualCost else row.totalTokens.toDouble()) / peak).toFloat().coerceIn(0.05f, 1f)
                LinkedCard(shape = linkedCardShape(idx, sorted.size), padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        VendorMark(vendor = meta.vendor, size = 30.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = meta.displayName.ifBlank { row.model },
                                    color = colors.text,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                Text(
                                    text = "${formatCny(row.actualCost)} · ${formatTokensCompact(row.totalTokens)}",
                                    color = colors.copper,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(colors.panelHi),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(ratio).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(colors.accent),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Recent Redeem History
    if (redeemHistory.isNotEmpty()) {
        StudioSectionTitle("近期兑换记录")
        LinkedCardGroup {
            redeemHistory.take(6).forEachIndexed { idx, item ->
                LinkedCard(shape = linkedCardShape(idx, minOf(redeemHistory.size, 6)), padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.code, color = colors.text, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
                            if (item.usedAt.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(item.usedAt.take(16).replace('T', ' '), color = colors.subText, fontSize = 11.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                            }
                        }
                        StudioBadge(
                            text = when (item.type.lowercase()) {
                                "balance" -> "+${formatCny(item.value)}"
                                "subscription" -> "订阅套餐"
                                "concurrency" -> "并发 +${item.value.toInt()}"
                                else -> "已兑换"
                            },
                            fg = colors.accent,
                            bg = colors.accentSoft,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteTrendCanvas(
    points: List<SiteTrendPoint>,
    metric: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val values = remember(points, metric) {
        points.map { p ->
            when (metric) {
                0 -> p.actualCost
                1 -> p.totalTokens.toDouble()
                else -> p.requests.toDouble()
            }
        }
    }
    val maxVal = remember(values) { (values.maxOrNull() ?: 0.0).coerceAtLeast(1e-6) }
    val lineColor = if (metric == 0) colors.copper else colors.accent
    val gridColor = colors.border

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(points.size) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty() && size.width > 0) {
                            val idx = ((offset.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                            PortaHaptics.tick(view)
                            onSelect(idx)
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val padTop = 10.dp.toPx()
            val padBot = 10.dp.toPx()
            val usableH = (h - padTop - padBot).coerceAtLeast(1f)

            // 3 subtle horizontal guide lines
            for (g in 0..2) {
                val y = padTop + usableH * (g / 2f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }

            val count = values.size
            val slotW = w / count.coerceAtLeast(1)
            val barW = (slotW * 0.56f).coerceIn(4f, 18.dp.toPx())
            val curve = Path()
            val fill = Path()

            values.forEachIndexed { i, v ->
                val ratio = (v / maxVal).toFloat().coerceIn(0f, 1f)
                val cx = slotW * i + slotW / 2f
                val y = padTop + usableH * (1f - ratio)
                val barH = (usableH * ratio).coerceAtLeast(if (v > 0) 3.dp.toPx() else 0f)

                // Soft vertical bar
                if (barH > 0f) {
                    drawRoundRect(
                        color = lineColor.copy(alpha = if (i == selectedIndex) 0.50f else 0.16f),
                        topLeft = Offset(cx - barW / 2f, padTop + usableH - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }

                if (i == 0) {
                    curve.moveTo(cx, y)
                    fill.moveTo(cx, padTop + usableH)
                    fill.lineTo(cx, y)
                } else {
                    val prevCx = slotW * (i - 1) + slotW / 2f
                    val prevY = padTop + usableH * (1f - (values[i - 1] / maxVal).toFloat().coerceIn(0f, 1f))
                    val midX = (prevCx + cx) / 2f
                    curve.cubicTo(midX, prevY, midX, y, cx, y)
                    fill.cubicTo(midX, prevY, midX, y, cx, y)
                }
                if (i == count - 1) {
                    fill.lineTo(cx, padTop + usableH)
                    fill.close()
                }
            }

            if (count > 1) {
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + usableH,
                    ),
                )
                drawPath(
                    path = curve,
                    color = lineColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // Active point halo
            if (selectedIndex in values.indices) {
                val selRatio = (values[selectedIndex] / maxVal).toFloat().coerceIn(0f, 1f)
                val sx = slotW * selectedIndex + slotW / 2f
                val sy = padTop + usableH * (1f - selRatio)
                drawCircle(lineColor.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = Offset(sx, sy))
                drawCircle(lineColor, radius = 4.dp.toPx(), center = Offset(sx, sy))
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().date.takeLast(5), color = colors.subText, fontSize = 10.5.sp, style = TextStyle(fontFeatureSettings = "tnum"))
            Text("点按图表查看单日明细", color = colors.subText.copy(alpha = 0.7f), fontSize = 10.5.sp)
            Text(points.last().date.takeLast(5), color = colors.subText, fontSize = 10.5.sp, style = TextStyle(fontFeatureSettings = "tnum"))
        }
    }
}

private fun formatCny(v: Double): String = when {
    v > 0.0 && v < 0.0001 -> "< ¥0.0001"
    v != 0.0 && kotlin.math.abs(v) < 1.0 -> String.format(Locale.US, "¥%.4f", v)
    else -> String.format(Locale.US, "¥%,.2f", v)
}
