package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.MonoTag
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.TerminalStatusLine
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.plaza.VendorMark
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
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
    val view = LocalView.current
    var metric by remember { mutableIntStateOf(0) } // 0=费用, 1=Tokens, 2=请求
    var selectedIdx by remember(report.trend) { mutableIntStateOf(-1) } // -1 = default clean state

    if (!report.loaded) {
        Spacer(Modifier.height(PortaSpacing.space4))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PortaSpacing.shapeL)
                .background(colors.panel)
                .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
                .padding(PortaSpacing.space4),
        ) {
            TerminalStatusLine(
                label = "loading",
                preview = "同步 api.hlhaya.cn 实时用量",
            )
        }
        return
    }

    // Responsive 3-KPI strip (2+1 at font_scale >= 1.2x or narrow screens)
    GroupSectionHeader("站点实时概览", terminalTag = "USAGE OVERVIEW", topPadding = PortaSpacing.space4)
    KpiCardGrid(
        items = listOf(
            KpiItem(
                label = "今日消耗",
                value = formatCny(report.todayActualCost),
                sub = "${report.todayRequests} 次 · ${formatTokensCompact(report.todayTokens)}",
            ),
            KpiItem(
                label = "累计消耗",
                value = formatCny(report.totalActualCost),
                sub = "${report.totalRequests} 次请求",
            ),
            KpiItem(
                label = "累计用量",
                value = formatTokensCompact(report.totalTokens),
                sub = if (report.averageDurationMs > 0) {
                    "均耗时 ${String.format(Locale.US, "%.1fs", report.averageDurationMs / 1000.0)}"
                } else {
                    "活跃密钥 ${report.activeApiKeys}"
                },
            ),
        ),
    )

    Spacer(Modifier.height(PortaSpacing.space4))

    // Single-encoding interactive line-area trend card (Visual Spec v1 §6.4)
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
            Text("消费与用量趋势", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            // Mono text range tabs (no capsule boxes)
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(7, 30, 90).forEach { d ->
                    val active = report.days == d
                    val src = remember { MutableInteractionSource() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .heightIn(min = PortaSpacing.touchTarget)
                            .selectable(
                                selected = active,
                                interactionSource = src,
                                indication = null,
                                role = Role.Tab,
                            ) {
                                if (!active) {
                                    PortaHaptics.tick(view)
                                    onChangeDays(d)
                                }
                            }
                            .padding(horizontal = PortaSpacing.space2),
                    ) {
                        Text(
                            text = "${d}天",
                            color = if (active) colors.accent else colors.subText,
                            style = PortaType.mono,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(1.5.dp)
                                .background(if (active) colors.accent else Color.Transparent),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(PortaSpacing.space2))

        PortaSlidingSegment(
            options = listOf(0 to "实际消耗 (¥)", 1 to "Tokens", 2 to "请求数"),
            selected = metric,
            compact = true,
            onSelect = { metric = it },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(PortaSpacing.space3))

        if (report.trend.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                Text("近 ${report.days} 天暂无站点调用记录", color = colors.subText, style = PortaType.caption)
            }
        } else {
            val activePoint = if (selectedIdx in report.trend.indices) report.trend[selectedIdx] else null
            if (activePoint != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PortaSpacing.shapeM)
                        .background(colors.surfaceSunken)
                        .clickable { selectedIdx = -1 }
                        .padding(horizontal = PortaSpacing.space3, vertical = PortaSpacing.space2),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activePoint.date,
                        color = colors.textMono,
                        style = PortaType.mono,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${formatCny(activePoint.actualCost)} · ${formatTokensCompact(activePoint.totalTokens)} · ${activePoint.requests} 次",
                        color = if (metric == 0) colors.copperText else colors.accent,
                        style = PortaType.mono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = PortaSpacing.space2),
                    )
                }
                Spacer(Modifier.height(PortaSpacing.space2))
            }

            SiteTrendCanvas(
                points = report.trend,
                metric = metric,
                selectedIndex = selectedIdx,
                onSelect = { selectedIdx = it },
            )
        }
    }

    // Site model share breakdown inside single-container LinkedGroup
    if (report.models.isNotEmpty()) {
        GroupSectionHeader("站点模型消耗分布（近 ${report.days} 天）", terminalTag = "MODEL BREAKDOWN")
        val sorted = remember(report.models) {
            report.models.sortedByDescending { if (it.actualCost > 0) it.actualCost else it.totalTokens.toDouble() }.take(8)
        }
        val peak = sorted.maxOfOrNull { if (it.actualCost > 0) it.actualCost else it.totalTokens.toDouble() }?.coerceAtLeast(1e-6) ?: 1.0
        LinkedGroup {
            sorted.forEachIndexed { idx, row ->
                val meta = remember(row.model) { ModelCatalog.inspect(row.model) }
                val ratio = ((if (row.actualCost > 0) row.actualCost else row.totalTokens.toDouble()) / peak).toFloat().coerceIn(0.05f, 1f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                ) {
                    VendorMark(vendor = meta.vendor, size = 28.dp)
                    Spacer(Modifier.width(PortaSpacing.space3))
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = meta.displayName.ifBlank { row.model },
                                color = colors.text,
                                style = PortaType.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = PortaSpacing.space2),
                            )
                            Text(
                                text = "${formatCny(row.actualCost)} · ${formatTokensCompact(row.totalTokens)}",
                                color = colors.copperText,
                                style = PortaType.mono,
                                maxLines = 1,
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
                                    .fillMaxWidth(ratio)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(colors.accent),
                            )
                        }
                    }
                }
                if (idx < sorted.lastIndex) {
                    GroupDivider(hasIcon = true, insetStart = 56.dp)
                }
            }
        }
    }

    // Recent Redeem History inside single-container LinkedGroup
    if (redeemHistory.isNotEmpty()) {
        GroupSectionHeader("近期兑换记录", terminalTag = "REDEEM HISTORY")
        val shown = redeemHistory.take(6)
        LinkedGroup {
            shown.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = PortaSpacing.space2)) {
                        Text(item.code, color = colors.textMono, style = PortaType.mono, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (item.usedAt.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(item.usedAt.take(16).replace('T', ' '), color = colors.subText, style = PortaType.monoMicro, fontWeight = FontWeight.Normal)
                        }
                    }
                    MonoTag(
                        text = when (item.type.lowercase()) {
                            "balance" -> "+${formatCny(item.value)}"
                            "subscription" -> "SUB"
                            "concurrency" -> "+${item.value.toInt()}"
                            else -> "OK"
                        },
                        fg = colors.accent,
                        bg = colors.accentSoft,
                    )
                }
                if (idx < shown.lastIndex) {
                    GroupDivider(hasIcon = false)
                }
            }
        }
    }
}

/**
 * Clean single-encoding line + subtle area gradient chart (Visual Spec v1 §6.4):
 * - 1.5dp smooth spline, area gradient <= 12% alpha to transparent
 * - 3 hairline horizontal grid lines with 3 quiet mono Y-axis ticks
 * - Default highlights final point only; tap or horizontal drag scrubs with vertical hairline + tooltip
 */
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
    val gridColor = colors.hairline
    val axisColor = colors.subText.copy(alpha = 0.72f)
    val latestSelect by rememberUpdatedState(onSelect)
    val latestSelectedIdx by rememberUpdatedState(selectedIndex)

    fun formatAxis(v: Double): String = when (metric) {
        0 -> if (maxVal >= 1.0) String.format(Locale.US, "¥%.1f", v) else String.format(Locale.US, "¥%.2f", v)
        1 -> formatTokensCompact(v.toLong())
        else -> "${v.toInt()}"
    }

    Column {
        Box(modifier = Modifier.fillMaxWidth().height(152.dp)) {
            // 3 quiet mono Y-axis labels aligned to top / middle / bottom grid lines
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatAxis(maxVal), color = axisColor, style = PortaType.monoMicro, fontWeight = FontWeight.Normal)
                Text(formatAxis(maxVal * 0.5), color = axisColor, style = PortaType.monoMicro, fontWeight = FontWeight.Normal)
                Text(formatAxis(0.0), color = axisColor, style = PortaType.monoMicro, fontWeight = FontWeight.Normal)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 46.dp)
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val idx = ((offset.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                                PortaHaptics.tick(view)
                                latestSelect(if (idx == latestSelectedIdx) -1 else idx)
                            }
                        }
                    }
                    .pointerInput(points.size) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (points.isNotEmpty() && size.width > 0) {
                                val idx = ((change.position.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                                if (idx != latestSelectedIdx) {
                                    PortaHaptics.tick(view)
                                    latestSelect(idx)
                                }
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val padTop = 10.dp.toPx()
                val padBot = 10.dp.toPx()
                val usableH = (h - padTop - padBot).coerceAtLeast(1f)
                val hairlinePx = PortaSpacing.hairline.toPx().coerceAtLeast(1f)

                // 3 horizontal hairline guides
                for (g in 0..2) {
                    val y = padTop + usableH * (g / 2f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = hairlinePx)
                }

                val count = values.size
                val stepX = if (count > 1) w / (count - 1).toFloat() else 0f
                val curve = Path()
                val fill = Path()

                values.forEachIndexed { i, v ->
                    val ratio = (v / maxVal).toFloat().coerceIn(0f, 1f)
                    val cx = if (count > 1) stepX * i else w / 2f
                    val y = padTop + usableH * (1f - ratio)
                    if (i == 0) {
                        curve.moveTo(cx, y)
                        fill.moveTo(cx, padTop + usableH)
                        fill.lineTo(cx, y)
                    } else {
                        val prevCx = stepX * (i - 1)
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
                            listOf(lineColor.copy(alpha = 0.12f), Color.Transparent),
                            startY = padTop,
                            endY = padTop + usableH,
                        ),
                    )
                    drawPath(
                        path = curve,
                        color = lineColor,
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                // Highlight either scrubbed point (+ vertical hairline) or latest point by default
                val focusIdx = if (selectedIndex in values.indices) selectedIndex else values.lastIndex
                if (focusIdx in values.indices) {
                    val fRatio = (values[focusIdx] / maxVal).toFloat().coerceIn(0f, 1f)
                    val fx = if (count > 1) stepX * focusIdx else w / 2f
                    val fy = padTop + usableH * (1f - fRatio)
                    if (selectedIndex in values.indices) {
                        drawLine(
                            color = lineColor.copy(alpha = 0.35f),
                            start = Offset(fx, padTop),
                            end = Offset(fx, padTop + usableH),
                            strokeWidth = hairlinePx,
                        )
                    }
                    drawCircle(lineColor.copy(alpha = 0.18f), radius = 7.dp.toPx(), center = Offset(fx, fy))
                    drawCircle(lineColor, radius = 3.5.dp.toPx(), center = Offset(fx, fy))
                }
            }
        }

        Spacer(Modifier.height(PortaSpacing.space2))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 46.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(points.first().date.takeLast(5), color = axisColor, style = PortaType.monoMicro, fontWeight = FontWeight.Normal)
            Text(points.last().date.takeLast(5), color = axisColor, style = PortaType.monoMicro, fontWeight = FontWeight.Normal)
        }
    }
}

private fun formatCny(v: Double): String = when {
    v > 0.0 && v < 0.0001 -> "< ¥0.0001"
    v != 0.0 && kotlin.math.abs(v) < 1.0 -> String.format(Locale.US, "¥%.4f", v)
    else -> String.format(Locale.US, "¥%,.2f", v)
}
