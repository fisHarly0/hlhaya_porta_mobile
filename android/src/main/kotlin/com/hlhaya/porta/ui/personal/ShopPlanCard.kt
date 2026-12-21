package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.math.BigInteger

/** Splits integer-fen price into `(yuanPart, decimalPart)` for typographic hero pricing. */
fun splitFenParts(minor: Long): Pair<String, String> {
    val value = BigInteger.valueOf(minor)
    val neg = value.signum() < 0
    val abs = value.abs()
    val hundred = BigInteger.valueOf(100L)
    val yuan = abs.divide(hundred).toString()
    val fen = abs.remainder(hundred).toString().padStart(2, '0')
    return (if (neg) "-$yuan" else yuan) to ".$fen"
}

/** Splits multiline product descriptions into clean checkmark feature bullets. */
fun splitShopDescriptionBullets(description: String): List<String> =
    description
        .split(Regex("\\r?\\n"))
        .map { line ->
            line.trim()
                .replace(Regex("^[-•·*▪]+\\s*"), "")
                .trim()
        }
        .filter { it.isNotEmpty() }

/** Derives a stable category filter key from a shop product. */
fun productCategoryKey(product: ShopProductItem): String =
    product.category.trim().ifBlank { product.kind.trim().ifBlank { "other" } }

/**
 * Builds shop category filter tabs in appearance order.
 * Returns empty list when there is only 0 or 1 distinct category so no redundant filter bar shows.
 */
fun buildShopCategoryTabs(items: List<ShopProductItem>): List<Pair<String, String>> {
    val seen = LinkedHashMap<String, String>()
    items.forEach { item ->
        val key = productCategoryKey(item)
        if (!seen.containsKey(key)) {
            val label = item.category.trim().ifBlank { shopKindLabel(item.kind) }
            seen[key] = label
        }
    }
    if (seen.size <= 1) return emptyList()
    return listOf("ALL" to "全部") + seen.entries.map { it.key to it.value }
}

@Composable
internal fun ShopCategoryFilterRow(
    tabs: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    if (tabs.isEmpty()) return
    if (tabs.size <= 3) {
        PortaSlidingSegment(
            options = tabs,
            selected = selectedKey,
            compact = true,
            onSelect = onSelect,
            modifier = modifier.fillMaxWidth(),
        )
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { (key, label) ->
                val active = key == selectedKey
                val shape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (active) colors.accent else colors.panel)
                        .border(
                            width = PortaSpacing.hairline,
                            color = if (active) colors.accent else colors.hairline,
                            shape = shape,
                        )
                        .clickable(role = Role.Tab) { onSelect(key) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.onAccent else colors.text,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * ChatGPT pricing-plan inspired card layout:
 * title + kind badge -> large tabular hero price -> full-width CTA -> hairline divider -> checkmark bullets -> footer meta.
 */
@Composable
internal fun ShopPlanCard(
    product: ShopProductItem,
    checkoutEnabled: Boolean,
    canBuy: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val highlighted = product.kind in listOf("card", "subscription", "membership") && product.available > 0
    val cardShape = RoundedCornerShape(20.dp)
    val borderColor = if (highlighted) colors.accent.copy(alpha = 0.42f) else colors.hairline
    val (yuanPart, decimalPart) = splitFenParts(product.priceMinor)
    val bullets = splitShopDescriptionBullets(product.description)
    val ctaLabel = when {
        product.available <= 0 -> "已售罄"
        !checkoutEnabled -> "暂未开放下单"
        else -> "立即购买"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.panel)
            .border(if (highlighted) 1.dp else PortaSpacing.hairline, borderColor, cardShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header row: plan title + subtle kind badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = product.title,
                color = colors.text,
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 10.dp),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (highlighted) colors.accentSoft else colors.surfaceSunken)
                    .border(
                        width = PortaSpacing.hairline,
                        color = if (highlighted) colors.accent.copy(alpha = 0.35f) else colors.hairline,
                        shape = RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = shopKindLabel(product.kind),
                    color = if (highlighted) colors.accent else colors.subText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        // Hero price row + stock status
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "¥",
                    color = colors.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.alignByBaseline().padding(end = 2.dp),
                )
                Text(
                    text = yuanPart,
                    color = colors.text,
                    fontSize = 30.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    style = PortaType.display.tnum().copy(fontSize = 30.sp, lineHeight = 32.sp),
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = decimalPart,
                    color = colors.subText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = PortaType.title.tnum().copy(fontSize = 18.sp),
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = " / 份" + if (product.perUserLimit > 0) " · 限 ${product.perUserLimit} 份" else "",
                    color = colors.subText,
                    fontSize = 12.sp,
                    modifier = Modifier.alignByBaseline().padding(start = 6.dp),
                )
            }
            Text(
                text = if (product.available > 0) "剩余库存 ${product.available} 份" else "当前已售罄",
                color = if (product.available > 0) colors.subText else colors.error,
                fontSize = 11.sp,
                style = PortaType.micro.tnum(),
            )
        }

        // Full-width primary CTA right beneath price (ChatGPT pricing hierarchy)
        StudioPillButton(
            text = ctaLabel,
            enabled = canBuy,
            primary = canBuy,
            modifier = Modifier.fillMaxWidth(),
            onClick = onBuy,
        )

        // Hairline divider + checkmark feature bullets
        if (bullets.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(PortaSpacing.hairline).background(colors.hairline))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bullets.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.padding(top = 2.dp).size(15.dp),
                        )
                        Text(
                            text = line,
                            color = colors.text,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Compact footer usage line
        val footer = buildString {
            append(shopKindUsage(product.kind))
            if (product.stockTotal > 0) append(" · 总库存 ").append(product.stockTotal)
        }
        Text(
            text = footer,
            color = colors.subText,
            fontSize = 11.sp,
            style = PortaType.micro.tnum(),
        )
    }
}
