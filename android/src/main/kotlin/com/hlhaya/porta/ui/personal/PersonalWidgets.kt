package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.ActivityDay
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaColors
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.util.Locale

data class KpiItem(
    val label: String,
    val value: String,
    val sub: String,
)

/**
 * Responsive 3-KPI strip (Visual Spec v1 §6.4):
 * Uses 3 columns normally, and switches to 2+1 on compact widths or fontScale >= 1.2x so values never clip.
 */
@Composable
fun KpiCardGrid(
    items: List<KpiItem>,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stacked = fontScale >= 1.2f || maxWidth < 340.dp
        if (stacked && items.size == 3) {
            Column(verticalArrangement = Arrangement.spacedBy(PortaSpacing.space2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
                ) {
                    KpiCard(items[0].label, items[0].value, items[0].sub, Modifier.weight(1f))
                    KpiCard(items[1].label, items[1].value, items[1].sub, Modifier.weight(1f))
                }
                KpiCard(items[2].label, items[2].value, items[2].sub, Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
            ) {
                items.forEach { item ->
                    KpiCard(item.label, item.value, item.sub, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun KpiCard(label: String, value: String, sub: String, modifier: Modifier) {
    val colors = LocalPortaColors.current
    Column(
        modifier = modifier
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
            .padding(horizontal = PortaSpacing.space3, vertical = PortaSpacing.space3),
    ) {
        Text(
            text = label,
            color = colors.subText,
            style = PortaType.caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(PortaSpacing.space1))
        Text(
            text = value,
            color = colors.text,
            style = PortaType.title.tnum(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = sub,
            color = colors.subText,
            style = PortaType.caption.tnum(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Usage is a numeric/billing signal, so the ramp uses copper (spec 1.1); accent stays for selection only.
private fun heatmapRamp(colors: PortaColors): List<Color> = listOf(
    colors.panelHi,
    colors.copper.copy(alpha = 0.24f),
    colors.copper.copy(alpha = 0.46f),
    colors.copper.copy(alpha = 0.70f),
    colors.copper,
)

private fun heatmapCellColor(colors: PortaColors, attempts: Long, ratio: Float): Color {
    val ramp = heatmapRamp(colors)
    return when {
        attempts <= 0L -> ramp[0]
        ratio < 0.25f -> ramp[1]
        ratio < 0.50f -> ramp[2]
        ratio < 0.78f -> ramp[3]
        else -> ramp[4]
    }
}

@Composable
fun HeatmapStrip(
    days: List<ActivityDay>,
    selectedDate: String?,
    onSelect: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val maxAttempts = remember(days) { days.maxOfOrNull { it.stats.attempts }?.coerceAtLeast(1L) ?: 1L }
    val weeks = remember(days) { days.chunked(7) }
    val scroll = rememberScrollState()
    LaunchedEffect(weeks.size) { scroll.scrollTo(scroll.maxValue) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val gap = 4.dp
            if (days.size <= 7) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEach { day ->
                        val ratio = day.stats.attempts.toFloat() / maxAttempts
                        val cellColor = heatmapCellColor(colors, day.stats.attempts, ratio)
                        val selected = day.date == selectedDate
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cellColor)
                                    .then(if (selected) Modifier.border(1.5.dp, colors.accent, RoundedCornerShape(8.dp)) else Modifier)
                                    .clickable { onSelect(day.date) },
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(day.date.takeLast(2), color = colors.subText, style = PortaType.micro.tnum())
                        }
                    }
                }
            } else {
                val fitSize = if (weeks.size in 1..14) {
                    ((maxWidth - gap * (weeks.size - 1)) / weeks.size).coerceIn(14.dp, 22.dp)
                } else {
                    14.dp
                }
                val needsScroll = weeks.size > 14
                Row(
                    modifier = if (needsScroll) Modifier.fillMaxWidth().horizontalScroll(scroll) else Modifier.fillMaxWidth(),
                    horizontalArrangement = if (needsScroll) Arrangement.spacedBy(gap) else Arrangement.SpaceBetween,
                ) {
                    weeks.forEach { week ->
                        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                            week.forEach { day ->
                                val ratio = day.stats.attempts.toFloat() / maxAttempts
                                val cellColor = heatmapCellColor(colors, day.stats.attempts, ratio)
                                val selected = day.date == selectedDate
                                Box(
                                    modifier = Modifier
                                        .size(fitSize)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(cellColor)
                                        .then(if (selected) Modifier.border(1.5.dp, colors.accent, RoundedCornerShape(4.dp)) else Modifier)
                                        .clickable { onSelect(day.date) },
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("少", color = colors.subText, style = PortaType.micro, fontWeight = FontWeight.Normal)
            Spacer(Modifier.width(5.dp))
            heatmapRamp(colors).forEach { c ->
                Box(Modifier.padding(horizontal = 1.5.dp).size(10.dp).clip(RoundedCornerShape(2.5.dp)).background(c))
            }
            Spacer(Modifier.width(5.dp))
            Text("多", color = colors.subText, style = PortaType.micro, fontWeight = FontWeight.Normal)
        }
    }
}

@Composable
fun BudgetEditorDialog(
    initialDaily: Double,
    initialMonthly: Double,
    onSave: (Double, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var daily by remember { mutableStateOf(if (initialDaily > 0) String.format(Locale.US, "%.2f", initialDaily) else "") }
    var monthly by remember { mutableStateOf(if (initialMonthly > 0) String.format(Locale.US, "%.2f", initialMonthly) else "") }

    StudioDialog(onDismiss = onDismiss) {
        Text("本机美元预算上限", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text("留空或填 0 关闭对应周期。开启后，临时对话或未配置单价的模型会在发送前提示拦截。", color = colors.subText, style = PortaType.caption)
        Spacer(Modifier.height(12.dp))
        StudioTextField(
            value = daily,
            onValueChange = { daily = it },
            placeholder = "每日上限 (USD)，0 = 关闭",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Spacer(Modifier.height(8.dp))
        StudioTextField(
            value = monthly,
            onValueChange = { monthly = it },
            placeholder = "每月上限 (USD)，0 = 关闭",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioPillButton("全部关闭", primary = false, modifier = Modifier.weight(1f)) { onSave(0.0, 0.0) }
            StudioPillButton("保存预算", modifier = Modifier.weight(1f)) {
                onSave((daily.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0), (monthly.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0))
            }
        }
    }
}
