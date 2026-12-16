package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.components.portaSheen
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PlazaGroup
import com.hlhaya.porta.ui.theme.PlazaModel
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import java.util.Locale

@Composable
internal fun PlazaGroupsPickerBody(
    snapshot: PortaSnapshot,
    onPickModel: (PlazaGroup, PlazaModel) -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    var mode by remember { mutableIntStateOf(0) } // 0=按分组浏览, 1=跨组倍率对比
    var pickedGroupId by remember(snapshot.groups, snapshot.groupId) {
        mutableLongStateOf(snapshot.groupId.takeIf { id -> snapshot.groups.any { it.id == id } } ?: snapshot.groups.firstOrNull()?.id ?: 0L)
    }
    var query by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            PortaSlidingSegment(
                options = listOf(0 to "按分组浏览", 1 to "跨组倍率对比"),
                selected = mode,
                compact = true,
                onSelect = { mode = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            StudioTextField(value = query, onValueChange = { query = it }, placeholder = "搜索广场模型…")
            Spacer(Modifier.height(10.dp))
        }

        if (mode == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                snapshot.groups.forEach { g ->
                    val active = g.id == pickedGroupId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .portaSheen(active)
                            .background(if (active) colors.accent else colors.panel)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(14.dp))
                            .clickable { PortaHaptics.tick(view); pickedGroupId = g.id }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                    ) {
                        Text(g.name, color = if (active) colors.onAccent else colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            formatGroupRateShort(g),
                            color = if (active) colors.onAccent.copy(alpha = 0.88f) else colors.copperText,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val activeGroup = snapshot.groups.firstOrNull { it.id == pickedGroupId }
            val rows = remember(activeGroup, query) {
                val q = query.trim()
                activeGroup?.models.orEmpty()
                    .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.provider.contains(q, ignoreCase = true) }
                    .map { it to ModelCatalog.inspect(it.name, it.provider, it.contextWindow) }
            }
            val sections = remember(rows) {
                ModelVendor.entries.mapNotNull { v ->
                    val slice = rows.filter { it.second.vendor == v }
                    if (slice.isEmpty()) null else v to slice
                }
            }
            if (activeGroup != null) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                ) {
                    sections.forEach { (vendor, slice) ->
                        item(key = "pg_hdr_${vendor.name}") {
                            VendorGroupHeader(title = vendor.label, count = slice.size, vendor = vendor)
                        }
                        itemsIndexed(slice, key = { _, pair -> "${activeGroup.id}_${pair.first.name}" }) { idx, (model, meta) ->
                            val isCurrent = snapshot.groupId == activeGroup.id && snapshot.model == model.name
                            PlazaRateModelRow(
                                meta = meta,
                                subtitle = formatModelRateNote(activeGroup, model),
                                rateBadge = model.fixedSaleRate?.let { String.format(Locale.US, "固定 %.2fx", it) },
                                active = isCurrent,
                                shape = linkedCardShape(idx, slice.size),
                                onClick = { onPickModel(activeGroup, model) },
                            )
                            if (idx < slice.lastIndex) Spacer(Modifier.height(3.dp))
                        }
                    }
                }
            }
        } else {
            val pairs = remember(snapshot.groups, query) {
                val q = query.trim()
                snapshot.groups.flatMap { g -> g.models.map { Triple(g, it, ModelCatalog.inspect(it.name, it.provider, it.contextWindow)) } }
                    .filter { q.isEmpty() || it.second.name.contains(q, ignoreCase = true) || it.third.displayName.contains(q, ignoreCase = true) }
                    .sortedBy { it.second.name }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            ) {
                itemsIndexed(pairs, key = { _, t -> "cmp_${t.first.id}_${t.second.name}" }) { idx, (g, m, meta) ->
                    PlazaRateModelRow(
                        meta = meta,
                        subtitle = "${g.name} · ${formatModelRateNote(g, m)}",
                        rateBadge = formatGroupRateShort(g),
                        active = snapshot.groupId == g.id && snapshot.model == m.name,
                        shape = linkedCardShape(idx, pairs.size),
                        onClick = { onPickModel(g, m) },
                    )
                    if (idx < pairs.lastIndex) Spacer(Modifier.height(3.dp))
                }
            }
        }
    }
}

internal fun formatGroupRate(g: PlazaGroup): String =
    g.userRateMultiplier?.let { String.format(Locale.US, "你的倍率 %.2fx", it) }
        ?: String.format(Locale.US, "组倍率 %.2fx", g.rateMultiplier)

private fun formatGroupRateShort(g: PlazaGroup): String =
    String.format(Locale.US, "%.2fx", g.userRateMultiplier ?: g.rateMultiplier)

internal fun formatModelRateNote(g: PlazaGroup, m: PlazaModel): String {
    val base = when {
        m.fixedSaleRate != null -> String.format(Locale.US, "固定售价 %.2fx（不乘组倍率）", m.fixedSaleRate)
        m.rateMultiplier != null -> String.format(Locale.US, "模型 %.2fx · %s", m.rateMultiplier, formatGroupRate(g))
        else -> "按站点实际定价（${formatGroupRate(g)}）"
    }
    val inP = m.inputPrice
    val outP = m.outputPrice
    if (inP != null && outP != null && (inP > 0.0 || outP > 0.0)) {
        return String.format(Locale.US, "%s · 参考 %.2f/%.2f /M", base, inP * 1_000_000.0, outP * 1_000_000.0)
    }
    return base
}
