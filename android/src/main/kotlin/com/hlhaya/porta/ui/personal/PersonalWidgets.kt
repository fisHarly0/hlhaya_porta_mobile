package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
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
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.ActivityDay
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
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
    val shapes = LocalPortaShapes.current
    Column(
        modifier = modifier
            .clip(shapes.m)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.m) else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            style = PortaType.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            color = if (value.startsWith("¥") || value.startsWith("$") || value.startsWith("<")) colors.money else colors.text,
            style = PortaType.titleLarge.tnum(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = sub,
            color = colors.textSecondary,
            style = PortaType.bodySmall.tnum(),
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
        Text("本机美元预算上限", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text("留空或填 0 关闭对应周期。开启后，临时对话或未配置单价的模型会在发送前提示拦截。", color = colors.textSecondary, style = PortaType.bodyMedium)
        Spacer(Modifier.height(14.dp))
        StudioTextField(
            value = daily,
            onValueChange = { daily = it },
            label = "每日上限（USD）",
            placeholder = "0 表示关闭",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Spacer(Modifier.height(10.dp))
        StudioTextField(
            value = monthly,
            onValueChange = { monthly = it },
            label = "每月上限（USD）",
            placeholder = "0 表示关闭",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioTextButton("关闭预算") { onSave(0.0, 0.0) }
            Spacer(Modifier.width(8.dp))
            PortaButton("保存预算", variant = PortaButtonVariant.PRIMARY, onClick = {
                onSave((daily.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0), (monthly.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0))
            })
        }
    }
}

@Composable
internal fun CardCreditLedgerCard(
    walletBalanceText: String,
    activeState: MyCardsState,
    balanceSummary: BalanceSummaryState?,
    lotsExpanded: Boolean,
    onToggleLots: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .background(colors.surface)
            .then(if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val permWallet = balanceSummary?.permanentBalanceCny?.takeIf { it.isNotBlank() }?.let(::formatLotteryMoney)
            ?: walletBalanceText.removePrefix("钱包余额").trim().ifBlank { "—" }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LedgerStat("永久主钱包", permWallet, Modifier.weight(1f))
            LedgerStat("卡内可用", formatCnyNullable(activeState.availableCreditCny), Modifier.weight(1f))
            LedgerStat("卡内预占", formatCnyNullable(activeState.reservedCreditCny), Modifier.weight(1f))
        }
        if (balanceSummary != null) {
            val lotteryTemp = balanceSummary.generalLotteryTempCny ?: balanceSummary.generalTempCny
            val segs = listOf(
                Triple("永久钱包", parseLotteryDecimal(balanceSummary.permanentBalanceCny).toFloat().coerceAtLeast(0f), colors.primary),
                Triple("限时可抽卡", parseLotteryDecimal(lotteryTemp).toFloat().coerceAtLeast(0f), colors.money),
                Triple("永久通用", parseLotteryDecimal(balanceSummary.generalPermanentCreditCny).toFloat().coerceAtLeast(0f), colors.info),
                Triple("分组专项", parseLotteryDecimal(balanceSummary.scopedCreditsTotalCny).toFloat().coerceAtLeast(0f), colors.textTertiary),
                Triple("卡内可用", parseLotteryDecimal(activeState.availableCreditCny).toFloat().coerceAtLeast(0f), colors.textSecondary.copy(alpha = 0.55f)),
            )
            val totalVal = segs.sumOf { it.second.toDouble() }.toFloat()
            if (totalVal.isFinite() && totalVal > 0f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(if (colors.isTerminal) RoundedCornerShape(0.dp) else RoundedCornerShape(5.dp))
                        .background(colors.surfaceContainer),
                ) {
                    segs.filter { it.second > 0f }.forEach { (_, v, c) ->
                        Box(Modifier.weight((v / totalVal).coerceAtLeast(0.03f)).fillMaxHeight().background(c))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    segs.filter { it.second > 0f }.forEach { (label, _, c) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(if (colors.isTerminal) 0.dp else 2.dp)).background(c))
                            Text(label, color = colors.textSecondary, style = PortaType.micro)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerStat("通用限时（可抽奖）", formatLotteryMoney(lotteryTemp), Modifier.weight(1f))
                LedgerStat("永久通用额度", formatLotteryMoney(balanceSummary.generalPermanentCreditCny ?: "0"), Modifier.weight(1f))
                LedgerStat("分组/模型专项", formatLotteryMoney(balanceSummary.scopedCreditsTotalCny), Modifier.weight(1f))
            }
        }
        Text("签到赠送等通用限时余额支持 API 调用与福利抽奖优先抵扣；永久调用额度与专项卡内额度按各自范围独立结算。", color = colors.textSecondary, style = PortaType.bodySmall)
        if (activeState.creditLots.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onToggleLots() }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("最近 ${activeState.creditLots.size} 批额度明细", color = colors.text, style = PortaType.bodyMedium)
                Icon(if (lotsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
            if (lotsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeState.creditLots.take(20).forEach { lot ->
                        val expText = if (lot.expiresAt.isBlank()) "永久有效" else "至 ${lot.expiresAt.take(10)}"
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("#${lot.id} · ${formatCnyNullable(lot.remainingCny)} / ${formatCnyNullable(lot.originalCny)}", color = colors.text, style = PortaType.bodySmall.tnum())
                            Text("$expText${if (lot.revoked) "（已撤销）" else ""}", color = if (lot.revoked) colors.danger else colors.textSecondary, style = PortaType.bodySmall.tnum())
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AnnouncementCard(ann: AnnouncementItem, onClick: () -> Unit) {
    val colors = LocalPortaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.panel)
            .border(1.dp, if (ann.isUnread) colors.accent.copy(alpha = 0.45f) else colors.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (ann.isUnread) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
                Spacer(Modifier.width(6.dp))
            }
            if (ann.notifyMode == "popup") {
                MessageTagBadge("重要公告", colors.copperText, colors.panelHi)
            } else {
                MessageTagBadge("站点公告", colors.accent, colors.accentSoft)
            }
            Spacer(Modifier.weight(1f))
            if (ann.createdAt.isNotBlank()) {
                Text(formatMessageTime(ann.createdAt), color = colors.subText, style = PortaType.micro.tnum())
            }
        }
        Text(
            ann.title,
            color = colors.text,
            style = PortaType.label,
            fontWeight = if (ann.isUnread) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (ann.content.isNotBlank()) {
            Text(ann.content, color = colors.subText, style = PortaType.caption, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun MessageTagBadge(text: String, tint: Color, bg: Color) {
    StudioBadge(text = text, fg = tint, bg = bg)
}
