package com.hlhaya.porta.ui.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.theme.HistoryHit
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.ProjectItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class HistoryBucket(val label: String, val items: List<HistoryHit>)

internal fun bucketHistoryHits(hits: List<HistoryHit>): List<HistoryBucket> {
    if (hits.isEmpty()) return emptyList()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val pinned = mutableListOf<HistoryHit>()
    val todayList = mutableListOf<HistoryHit>()
    val yesterdayList = mutableListOf<HistoryHit>()
    val weekList = mutableListOf<HistoryHit>()
    val monthList = mutableListOf<HistoryHit>()
    val olderList = mutableListOf<HistoryHit>()

    for (hit in hits) {
        if (hit.pinned) {
            pinned.add(hit)
            continue
        }
        if (hit.updated <= 0L) {
            olderList.add(hit)
            continue
        }
        val date = Instant.ofEpochMilli(hit.updated).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(date, today)
        when {
            days <= 0L -> todayList.add(hit)
            days == 1L -> yesterdayList.add(hit)
            days < 7L -> weekList.add(hit)
            days < 30L -> monthList.add(hit)
            else -> olderList.add(hit)
        }
    }
    return buildList {
        if (pinned.isNotEmpty()) add(HistoryBucket("置顶", pinned))
        if (todayList.isNotEmpty()) add(HistoryBucket("今天", todayList))
        if (yesterdayList.isNotEmpty()) add(HistoryBucket("昨天", yesterdayList))
        if (weekList.isNotEmpty()) add(HistoryBucket("7 天内", weekList))
        if (monthList.isNotEmpty()) add(HistoryBucket("30 天内", monthList))
        if (olderList.isNotEmpty()) add(HistoryBucket("更早", olderList))
    }
}

@Composable
internal fun DrawerProjectRow(
    title: String,
    icon: ImageVector,
    active: Boolean,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(shapes.m)
            .background(if (active) colors.surfaceContainerHigh else Color.Transparent)
            .then(
                if (active && colors.primaryFillBorder != Color.Transparent) {
                    Modifier.border(1.dp, colors.primary, shapes.m)
                } else Modifier
            )
            .clickable {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = when {
                active -> colors.primary
                muted -> colors.textTertiary
                else -> colors.textSecondary
            },
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            color = if (muted) colors.textSecondary else colors.text,
            style = PortaType.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryItemRow(
    hit: HistoryHit,
    selected: Boolean,
    showSnippet: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(shapes.m)
            .background(if (selected) colors.surfaceContainerHigh else Color.Transparent)
            .then(
                if (selected && colors.primaryFillBorder != Color.Transparent) {
                    Modifier.border(1.dp, colors.primary, shapes.m)
                } else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(
            text = hit.title.ifBlank { "新对话" },
            color = if (selected && colors.primaryFillBorder != Color.Transparent) colors.onPrimaryFill else colors.text,
            style = PortaType.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showSnippet && hit.preview.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = hit.preview,
                color = colors.textSecondary,
                style = PortaType.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AllProjectsBottomSheet(
    projects: List<ProjectItem>,
    activeProjectId: String,
    onSelectProject: (String) -> Unit,
    onCreateProject: () -> Unit,
    onImportProject: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "全部项目",
        subtitle = "为不同任务独立设定指令、模型与记忆",
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(projects, key = { it.id }) { proj ->
                val active = proj.id == activeProjectId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(shapes.m)
                        .background(if (active) colors.primaryContainer else colors.surfaceContainer)
                        .clickable {
                            PortaHaptics.tick(view)
                            onSelectProject(proj.id)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (active) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(proj.name, color = colors.text, style = PortaType.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = proj.model.ifBlank { proj.background.ifBlank { "独立项目工作区" } }
                            Text(
                                if (proj.archived) "$sub · 已归档" else sub,
                                color = colors.textSecondary,
                                style = PortaType.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (active) StudioBadge("当前", colors.onPrimaryContainer, colors.surface)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PortaButton(
                text = "新建项目",
                onClick = onCreateProject,
                variant = PortaButtonVariant.PRIMARY,
                modifier = Modifier.weight(1f),
            )
            PortaButton(
                text = "导入快照",
                onClick = onImportProject,
                variant = PortaButtonVariant.OUTLINED,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
