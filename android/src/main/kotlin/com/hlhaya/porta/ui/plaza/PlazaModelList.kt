package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.LinkedCard
import com.hlhaya.porta.ui.components.PortaEmptyState
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.util.Locale

private enum class VendorFilter { ALL, FAVORITES, VENDOR }

@Composable
internal fun OfficialModelPickerBody(
    snapshot: PortaSnapshot,
    onSelectModel: (String) -> Unit,
    onSwitchChannel: (() -> Unit)?,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    var query by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(FavoriteModelsStore.load(context)) }
    var filterMode by remember { mutableStateOf(VendorFilter.ALL) }
    var pickedVendor by remember { mutableStateOf<ModelVendor?>(null) }

    val catalog = remember(snapshot.models) { snapshot.models.map(ModelCatalog::inspect) }
    val availableVendors = remember(catalog) {
        ModelVendor.entries.filter { v -> catalog.any { it.vendor == v } }
    }
    val filtered = remember(catalog, query, filterMode, pickedVendor, favorites) {
        val q = query.trim()
        catalog.filter { m ->
            val matchQuery = q.isEmpty() ||
                m.rawId.contains(q, ignoreCase = true) ||
                m.displayName.contains(q, ignoreCase = true) ||
                m.vendor.label.contains(q, ignoreCase = true)
            val matchFilter = when (filterMode) {
                VendorFilter.ALL -> true
                VendorFilter.FAVORITES -> m.rawId in favorites
                VendorFilter.VENDOR -> m.vendor == pickedVendor
            }
            matchQuery && matchFilter
        }
    }
    val grouped = remember(filtered, favorites, filterMode) {
        val favItems = if (filterMode == VendorFilter.ALL && query.isBlank()) {
            filtered.filter { it.rawId in favorites }
        } else emptyList()
        val byVendor = availableVendors.mapNotNull { v ->
            val rows = filtered.filter { it.vendor == v }
            if (rows.isEmpty()) null else (v to rows)
        }
        favItems to byVendor
    }

    Column(modifier = Modifier.fillMaxSize()) {
        snapshot.account.activeKey?.let { key ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
                    .clip(shapes.m)
                    .background(colors.surface)
                    .border(1.dp, colors.outline, shapes.m)
                    .then(if (onSwitchChannel != null) Modifier.clickable { PortaHaptics.tick(view); onSwitchChannel() } else Modifier)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(colors.primary))
                    Text(
                        text = "${key.groupName} · ${key.name}",
                        color = colors.text,
                        style = PortaType.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioBadge(
                        text = String.format(Locale.US, "%.2fx", key.rateMultiplier),
                        fg = colors.money,
                        bg = colors.moneyContainer,
                    )
                    if (onSwitchChannel != null) {
                        Icon(Icons.Rounded.SwapHoriz, "切换通道", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            StudioTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索 ${snapshot.models.size} 个官方模型…",
                leading = { Icon(Icons.Rounded.Search, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp)) },
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChipPill(
                label = "全部",
                count = catalog.size,
                selected = filterMode == VendorFilter.ALL,
                onClick = { filterMode = VendorFilter.ALL; pickedVendor = null },
            )
            if (favorites.any { f -> catalog.any { it.rawId == f } }) {
                FilterChipPill(
                    label = "常用",
                    count = catalog.count { it.rawId in favorites },
                    selected = filterMode == VendorFilter.FAVORITES,
                    onClick = { filterMode = VendorFilter.FAVORITES; pickedVendor = null },
                )
            }
            availableVendors.forEach { v ->
                FilterChipPill(
                    label = v.label,
                    count = catalog.count { it.vendor == v },
                    vendor = v,
                    selected = filterMode == VendorFilter.VENDOR && pickedVendor == v,
                    onClick = { filterMode = VendorFilter.VENDOR; pickedVendor = v },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                PortaEmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "没有找到匹配的模型",
                    subtitle = "尝试缩短关键词或切换厂商筛选",
                )
            }
        } else {
            val (favRows, vendorSections) = grouped
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            ) {
                if (favRows.isNotEmpty()) {
                    item(key = "hdr_fav") {
                        VendorGroupHeader(title = "常用模型", count = favRows.size, vendor = null)
                    }
                    itemsIndexed(favRows, key = { _, m -> "fav_${m.rawId}" }) { idx, meta ->
                        ModelCatalogRow(
                            meta = meta,
                            active = meta.rawId == snapshot.model,
                            starred = true,
                            shape = linkedCardShape(idx, favRows.size),
                            onClick = { onSelectModel(meta.rawId) },
                            onToggleStar = { favorites = FavoriteModelsStore.toggle(context, meta.rawId) },
                        )
                        if (idx < favRows.lastIndex) Spacer(Modifier.height(2.dp))
                    }
                }
                vendorSections.forEach { (vendor, rows) ->
                    item(key = "hdr_${vendor.name}") {
                        VendorGroupHeader(title = vendor.label, count = rows.size, vendor = vendor)
                    }
                    itemsIndexed(rows, key = { _, m -> "${vendor.name}_${m.rawId}" }) { idx, meta ->
                        ModelCatalogRow(
                            meta = meta,
                            active = meta.rawId == snapshot.model,
                            starred = meta.rawId in favorites,
                            shape = linkedCardShape(idx, rows.size),
                            onClick = { onSelectModel(meta.rawId) },
                            onToggleStar = { favorites = FavoriteModelsStore.toggle(context, meta.rawId) },
                        )
                        if (idx < rows.lastIndex) Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    count: Int,
    selected: Boolean,
    vendor: ModelVendor? = null,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val borderColor = if (selected) {
        if (colors.primaryFillBorder != Color.Transparent) colors.primaryFillBorder else colors.primaryFill
    } else colors.outline
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(shapes.button)
            .background(if (selected) colors.primaryFill else colors.surface)
            .border(1.dp, borderColor, shapes.button)
            .clickable { PortaHaptics.tick(view); onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        if (vendor != null && !selected) {
            VendorMark(vendor = vendor, size = 14.dp, badgeStyle = false)
        }
        Text(
            text = label,
            color = if (selected) colors.onPrimaryFill else colors.text,
            style = PortaType.labelMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "$count",
            color = if (selected) colors.onPrimaryFill.copy(alpha = 0.8f) else colors.textSecondary,
            style = PortaType.labelSmall.tnum(),
        )
    }
}

@Composable
internal fun VendorGroupHeader(title: String, count: Int, vendor: ModelVendor?) {
    val colors = LocalPortaColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (vendor != null) {
                VendorMark(vendor = vendor, size = 16.dp, badgeStyle = false)
            } else {
                Icon(Icons.Rounded.Star, null, tint = colors.money, modifier = Modifier.size(15.dp))
            }
            Text(title, color = colors.textSecondary, style = PortaType.labelMedium, fontWeight = FontWeight.Medium)
        }
        Text("$count", color = colors.textTertiary, style = PortaType.labelSmall.tnum())
    }
}

@Composable
private fun ModelCatalogRow(
    meta: ModelMeta,
    active: Boolean,
    starred: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    LinkedCard(shape = shape, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            VendorMark(vendor = meta.vendor, size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = meta.displayName,
                        color = if (active) colors.primary else colors.text,
                        style = PortaType.titleMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    meta.tags.forEach { tag ->
                        StudioBadge(tag, colors.textSecondary, colors.surfaceContainer)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta.rawId,
                    color = colors.textSecondary,
                    style = PortaType.code,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (starred) "取消常用" else "加入常用",
                tint = if (starred) colors.money else colors.textTertiary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { PortaHaptics.tick(view); onToggleStar() }
                    .padding(8.dp)
                    .size(18.dp),
            )
            if (active) {
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.Check, contentDescription = "当前模型", tint = colors.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun PlazaRateModelRow(
    meta: ModelMeta,
    subtitle: String,
    rateBadge: String?,
    active: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    LinkedCard(shape = shape, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            VendorMark(vendor = meta.vendor, size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = meta.displayName,
                    color = if (active) colors.primary else colors.text,
                    style = PortaType.titleMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    style = PortaType.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (active) {
                Icon(Icons.Rounded.Check, contentDescription = "当前模型", tint = colors.primary, modifier = Modifier.size(20.dp))
            } else if (rateBadge != null) {
                StudioBadge(rateBadge, colors.money, colors.moneyContainer)
            }
        }
    }
}
