package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.PortaEmptyState
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PlazaGroup
import com.hlhaya.porta.ui.theme.PlazaModel
import com.hlhaya.porta.ui.theme.PortaSnapshot
import java.util.Locale

@Composable
internal fun PlazaGroupsPickerBody(
    snapshot: PortaSnapshot,
    onPickModel: (PlazaGroup, PlazaModel) -> Unit,
) {
    val colors = LocalPortaColors.current
    var mode by remember { mutableIntStateOf(0) } // 0=按分组浏览, 1=跨组倍率对比
    var pickedGroupId by remember(snapshot.groups, snapshot.groupId) {
        mutableLongStateOf(snapshot.groupId.takeIf { id -> snapshot.groups.any { it.id == id } } ?: snapshot.groups.firstOrNull()?.id ?: 0L)
    }
    var query by remember { mutableStateOf("") }
    val groupChoices = remember(snapshot.groups) {
        snapshot.groups.map { g ->
            val effectiveRate = g.userRateMultiplier ?: g.rateMultiplier
            GroupChoiceItem(
                id = g.id,
                name = g.name,
                platform = "",
                rateText = formatGroupRateShort(g),
                rateSort = effectiveRate,
                family = ApiGroupCatalog.classify(g.name, modelIds = g.models.map { it.name }),
            )
        }
    }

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
            StudioTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索广场模型…",
                leading = { Icon(Icons.Rounded.Search, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp)) },
            )
            Spacer(Modifier.height(10.dp))
        }

        if (mode == 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                ExpandableGroupFamilyPicker(
                    items = groupChoices,
                    selectedGroupId = pickedGroupId,
                    onSelect = { pickedGroupId = it },
                    startCollapsedWhenMultiple = true,
                    collapseAfterSelect = true,
                )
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
            if (activeGroup != null && sections.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PortaEmptyState(icon = Icons.Rounded.SearchOff, title = "当前分组下没有匹配模型")
                }
            } else if (activeGroup != null) {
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
                            if (idx < slice.lastIndex) Spacer(Modifier.height(2.dp))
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
            if (pairs.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PortaEmptyState(icon = Icons.Rounded.SearchOff, title = "没有找到匹配的模型")
                }
            } else {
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
                        if (idx < pairs.lastIndex) Spacer(Modifier.height(2.dp))
                    }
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
