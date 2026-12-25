package com.hlhaya.porta.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.HexAvatar
import com.hlhaya.porta.ui.components.PortaEmptyState
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.portaDrawerCloseGesture
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.theme.HistoryHit
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.parseHistoryHits
import com.hlhaya.porta.ui.theme.tnum

@Composable
fun WorkspaceDrawer(
    progress: Float,
    drawerWidth: Dp,
    snapshot: PortaSnapshot,
    controller: PortaController,
    onDragProgress: (Float) -> Unit,
    onDragEnd: (keepOpen: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onOpenPlaza: () -> Unit,
    onOpenPersonal: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProject: (String) -> Unit,
    onCreateProject: () -> Unit,
    onImportProject: () -> Unit,
    dragging: Boolean = false,
    docked: Boolean = false,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val shapes = spec.shapes
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val density = LocalDensity.current
    val visible = progress > 0.002f || dragging
    val clampedProgress = progress.coerceIn(0f, 1f)
    val drawerWidthPx = with(density) { drawerWidth.toPx() }.coerceAtLeast(1f)
    val latestProgress by rememberUpdatedState(clampedProgress)

    var query by remember(snapshot.space) { mutableStateOf("") }
    var filterMode by remember(snapshot.space) { mutableIntStateOf(0) } // 0=常规, 1=归档, 2=回收站
    var showFilterStrip by remember(snapshot.space) { mutableStateOf(false) }
    var projectsExpanded by remember(snapshot.space) { mutableStateOf(true) }
    var showAllProjects by remember(snapshot.space) { mutableStateOf(false) }
    var actionHit by remember(snapshot.space) { mutableStateOf<HistoryHit?>(null) }
    var renameHit by remember(snapshot.space) { mutableStateOf<HistoryHit?>(null) }
    var moveHit by remember(snapshot.space) { mutableStateOf<HistoryHit?>(null) }
    var eraseConfirmHit by remember(snapshot.space) { mutableStateOf<HistoryHit?>(null) }

    val hits = remember(visible, query, filterMode, snapshot.index, snapshot.messages.size, snapshot.space, snapshot.busy) {
        if (!visible || snapshot.isTemporary) emptyList()
        else runCatching {
            parseHistoryHits(controller.search(query.trim(), filterMode == 2, filterMode == 1))
        }.getOrDefault(emptyList())
    }
    val buckets = remember(hits, filterMode, query) {
        if (filterMode != 0 || query.isNotBlank()) {
            val title = when {
                query.isNotBlank() -> "搜索结果"
                filterMode == 1 -> "已归档"
                else -> "回收站"
            }
            if (hits.isEmpty()) emptyList() else listOf(HistoryBucket(title, hits))
        } else {
            bucketHistoryHits(hits)
        }
    }

    if (visible) {
        val sheetContent: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(drawerWidth)
                    .then(
                        if (docked) Modifier
                        else Modifier.graphicsLayer { translationX = -(1f - clampedProgress) * drawerWidthPx }
                    )
                    .testTag(PortaTags.DRAWER)
                    .background(colors.bg),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(shapes.m)
                                .background(colors.surfaceContainer)
                                .then(
                                    if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, colors.outline, shapes.m)
                                    else Modifier
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (query.isEmpty()) {
                                    Text("搜索对话", color = colors.textTertiary, style = PortaType.bodyMedium, maxLines = 1)
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(colors.primary),
                                    textStyle = PortaType.bodyMedium.copy(color = colors.text, fontFamily = spec.typeFamily),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (query.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "清除搜索",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp).clickable { query = "" },
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Inventory2,
                                    contentDescription = "归档与回收站筛选",
                                    tint = if (filterMode != 0 || showFilterStrip) colors.primary else colors.textTertiary,
                                    modifier = Modifier.size(17.dp).clickable {
                                        PortaHaptics.tick(view)
                                        showFilterStrip = !showFilterStrip
                                        if (!showFilterStrip && filterMode != 0) filterMode = 0
                                    },
                                )
                            }
                        }

                        StudioIconButton(
                            icon = Icons.Rounded.AddComment,
                            contentDescription = "新建对话",
                            tint = colors.text,
                            onClick = {
                                controller.newChat()
                                onDismiss()
                            },
                        )
                    }

                    AnimatedVisibility(visible = showFilterStrip || filterMode != 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(0 to "全部", 1 to "归档", 2 to "回收站").forEach { (id, lbl) ->
                                val active = filterMode == id
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.xs)
                                        .background(if (active) colors.primaryContainer else colors.surfaceContainer)
                                        .clickable { PortaHaptics.tick(view); filterMode = id }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = lbl,
                                        color = if (active) colors.onPrimaryContainer else colors.textSecondary,
                                        style = PortaType.labelMedium,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!snapshot.isTemporary && query.isBlank() && filterMode == 0) {
                            item(key = "projects_header") {
                                val chevronRot by animateFloatAsState(
                                    targetValue = if (projectsExpanded) 90f else 0f,
                                    animationSpec = motion.springSnap(),
                                    label = "projChevron",
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 4.dp, start = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(shapes.xs)
                                            .clickable {
                                                PortaHaptics.tick(view)
                                                projectsExpanded = !projectsExpanded
                                            }
                                            .padding(vertical = 4.dp, horizontal = 4.dp),
                                    ) {
                                        Text("项目", color = colors.textSecondary, style = PortaType.labelMedium)
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = chevronRot },
                                        )
                                    }
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = "新建项目",
                                        tint = colors.textSecondary,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(shapes.xs)
                                            .clickable { PortaHaptics.tick(view); onCreateProject() }
                                            .padding(5.dp),
                                    )
                                }
                            }

                            if (projectsExpanded) {
                                val visibleProjects = snapshot.projects.filter { !it.archived }.take(3)
                                if (visibleProjects.isEmpty() && snapshot.projects.isEmpty()) {
                                    item(key = "project_new_row") {
                                        DrawerProjectRow(
                                            title = "新建项目",
                                            icon = Icons.Rounded.CreateNewFolder,
                                            active = false,
                                            muted = true,
                                            onClick = onCreateProject,
                                        )
                                    }
                                } else {
                                    items(visibleProjects, key = { "proj_${it.id}" }) { proj ->
                                        DrawerProjectRow(
                                            title = proj.name,
                                            icon = Icons.Rounded.FolderOpen,
                                            active = proj.id == snapshot.projectId,
                                            onClick = { onOpenProject(proj.id) },
                                        )
                                    }
                                    if (snapshot.projects.size > 3 || snapshot.projects.any { it.archived }) {
                                        item(key = "projects_all") {
                                            DrawerProjectRow(
                                                title = "全部项目（${snapshot.projects.size}）",
                                                icon = Icons.Rounded.MoreHoriz,
                                                active = false,
                                                muted = true,
                                                onClick = { showAllProjects = true },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (snapshot.isTemporary) {
                            item(key = "temp_empty") {
                                PortaEmptyState(title = "临时对话进行中", description = "临时对话不会写入本机历史记录")
                            }
                        } else if (buckets.isEmpty()) {
                            item(key = "history_empty") {
                                PortaEmptyState(
                                    title = if (query.isNotBlank()) "未找到匹配对话" else "暂无历史对话",
                                    description = if (query.isNotBlank()) "尝试更换关键词搜索" else "发送第一条消息即可自动保存对话",
                                )
                            }
                        } else {
                            buckets.forEach { bucket ->
                                item(key = "bucket_${bucket.label}") {
                                    Text(
                                        text = bucket.label,
                                        color = colors.textSecondary,
                                        style = PortaType.labelMedium,
                                        modifier = Modifier.padding(start = 12.dp, top = 14.dp, bottom = 4.dp),
                                    )
                                }
                                items(bucket.items, key = { "${bucket.label}_${it.index}_${it.line}" }) { hit ->
                                    HistoryItemRow(
                                        hit = hit,
                                        selected = filterMode == 0 && hit.index == snapshot.index,
                                        showSnippet = query.isNotBlank(),
                                        onClick = {
                                            if (filterMode == 2) actionHit = hit
                                            else {
                                                controller.openChat(hit.index)
                                                onDismiss()
                                            }
                                        },
                                        onLongClick = {
                                            PortaHaptics.hold(view)
                                            actionHit = hit
                                        },
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = colors.outline, modifier = Modifier.padding(vertical = 8.dp))

                    val signed = snapshot.isOfficial || snapshot.account.signedIn || snapshot.groups.isNotEmpty()
                    val displayName = snapshot.account.displayName.ifBlank {
                        if (signed) "hlhaya 账号" else "未登录账号"
                    }
                    val balRaw = ModelCatalog.resolveBalanceHeadline(snapshot)
                    val parsed = remember(balRaw) { ModelCatalog.parseBalance(balRaw) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(shapes.m)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = PortaLiquidIndication(colors.isDark, colors.pressOverlay),
                                    role = Role.Button,
                                ) {
                                    PortaHaptics.tick(view)
                                    onDismiss()
                                    if (signed) onOpenPersonal() else onOpenPlaza()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            HexAvatar(name = if (signed) displayName else "H", size = 32.dp, official = signed)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(displayName, color = colors.text, style = PortaType.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (signed && parsed.available) {
                                    Text(
                                        text = "${parsed.amount} ${parsed.unit}".trim(),
                                        color = colors.money,
                                        style = PortaType.bodySmall.tnum(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                } else {
                                    Text(
                                        text = if (signed) "个人中心与卡包" else "点击登录 hlhaya",
                                        color = colors.textSecondary,
                                        style = PortaType.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        StudioIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "设置",
                            tint = colors.textSecondary,
                            onClick = {
                                onDismiss()
                                onOpenSettings()
                            },
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(colors.outline))
            }
        }

        if (docked) {
            sheetContent()
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .portaDrawerCloseGesture(
                        enabled = true,
                        drawerWidthPx = drawerWidthPx,
                        currentProgress = { latestProgress },
                        onDragProgress = onDragProgress,
                        onDragEnd = onDragEnd,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = clampedProgress }
                        .background(colors.scrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        ),
                )
                sheetContent()
            }
        }
    }

    if (showAllProjects) {
        AllProjectsBottomSheet(
            projects = snapshot.projects,
            activeProjectId = snapshot.projectId,
            onSelectProject = { pid -> showAllProjects = false; onOpenProject(pid) },
            onCreateProject = { showAllProjects = false; onCreateProject() },
            onImportProject = { showAllProjects = false; onImportProject() },
            onDismiss = { showAllProjects = false },
        )
    }
    actionHit?.let { hit ->
        HistoryActionDialog(
            hit = hit,
            filterMode = filterMode,
            hasProjects = snapshot.projects.isNotEmpty(),
            controller = controller,
            onRename = { renameHit = hit },
            onMove = { moveHit = hit },
            onEraseConfirm = { eraseConfirmHit = hit },
            onDismiss = { actionHit = null },
        )
    }
    renameHit?.let { hit ->
        RenameChatDialog(
            hit = hit,
            onSave = { title -> controller.history(hit.index, "rename", title) },
            onDismiss = { renameHit = null },
        )
    }
    moveHit?.let { hit ->
        MoveChatDialog(
            projects = snapshot.projects,
            onMoveTo = { pid -> controller.openChat(hit.index); controller.moveProject(pid) },
            onDismiss = { moveHit = null },
        )
    }
    eraseConfirmHit?.let { hit ->
        EraseChatDialog(
            hit = hit,
            onConfirm = { controller.history(hit.index, "erase", "") },
            onDismiss = { eraseConfirmHit = null },
        )
    }
}
