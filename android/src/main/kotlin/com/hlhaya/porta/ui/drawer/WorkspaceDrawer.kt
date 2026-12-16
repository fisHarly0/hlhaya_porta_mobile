package com.hlhaya.porta.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.HistoryHit
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.parseHistoryHits

/**
 * Rounded studio side drawer combining searchable conversation history, archive/trash filters,
 * project workspaces, and fixed bottom entries for Personal Dashboard and Settings.
 */
@Composable
fun WorkspaceDrawer(
    visible: Boolean,
    snapshot: PortaSnapshot,
    controller: PortaController,
    onDismiss: () -> Unit,
    onOpenPlaza: () -> Unit,
    onOpenPersonal: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProject: (String) -> Unit,
    onCreateProject: () -> Unit,
    onImportProject: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current

    var drawerTab by remember(snapshot.space) { mutableIntStateOf(0) } // 0=对话, 1=项目
    var query by remember(snapshot.space) { mutableStateOf("") }
    var filterMode by remember(snapshot.space) { mutableIntStateOf(0) } // 0=活跃, 1=归档, 2=回收站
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

    Box(modifier = Modifier.fillMaxSize()) {
        // Scrim backdrop
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(motion.enterSpring()),
            exit = fadeOut(motion.exitTween()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        // Rounded side sheet with natural swipe-left-to-dismiss gesture
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(motion.enterSpring()) { -it },
            exit = slideOutHorizontally(motion.exitTween()) { -it },
        ) {
            val density = LocalDensity.current
            var dragX by remember(visible) { mutableFloatStateOf(0f) }
            val animatedDragX by animateFloatAsState(dragX, motion.springSnap(), label = "drawer_drag")
            val dismissThresholdPx = with(density) { 72.dp.toPx() }
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 340.dp)
                    .graphicsLayer { translationX = animatedDragX.coerceAtMost(0f) }
                    .pointerInput(visible) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragX < -dismissThresholdPx) onDismiss()
                                dragX = 0f
                            },
                            onDragCancel = { dragX = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dragX = (dragX + dragAmount).coerceIn(-360f, 0f)
                            },
                        )
                    }
                    .testTag(PortaTags.DRAWER)
                    .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                    .background(colors.bg)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
            ) {
                // Brand header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PortaMarkStatic(modifier = Modifier.size(24.dp))
                        Text(
                            text = "PORTA",
                            color = colors.text,
                            style = PortaType.mono,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    StudioIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = if (drawerTab == 0) "新建对话" else "新建项目",
                        containerColor = colors.panel,
                        size = 36.dp,
                        onClick = {
                            if (drawerTab == 0) {
                                controller.newChat()
                                onDismiss()
                            } else {
                                onCreateProject()
                            }
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Sliding segment: All Chats vs Projects
                PortaSlidingSegment(
                    options = listOf(0 to "全部对话", 1 to "项目空间"),
                    selected = drawerTab,
                    compact = true,
                    onSelect = { drawerTab = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))

                if (drawerTab == 0) {
                    StudioTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "搜索对话",
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "常规", 1 to "归档", 2 to "回收站").forEach { (id, lbl) ->
                            val active = filterMode == id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) colors.accentSoft else colors.panel)
                                    .clickable { PortaHaptics.tick(view); filterMode = id }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    lbl,
                                    color = if (active) colors.accent else colors.subText,
                                    style = PortaType.caption,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    if (snapshot.isTemporary) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("临时模式下不展示或写入历史对话", color = colors.subText, style = PortaType.caption)
                        }
                    } else if (hits.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (query.isNotBlank()) "未找到匹配对话" else "暂无记录",
                                color = colors.subText,
                                style = PortaType.caption,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(hits, key = { "${it.index}_${it.line}" }) { hit ->
                                HistoryItemRow(
                                    hit = hit,
                                    selected = filterMode == 0 && hit.index == snapshot.index,
                                    onClick = {
                                        if (filterMode == 2) {
                                            actionHit = hit
                                        } else {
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
                } else {
                    // Projects workspace list
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (snapshot.projects.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(colors.panel)
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, null, tint = colors.copper, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.height(8.dp))
                                    Text("还没有项目空间", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(4.dp))
                                    Text("为不同任务独立设定指令、模型和记忆，并支持 PORTA3 加密快照。", color = colors.subText, style = PortaType.caption)
                                    Spacer(Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StudioPillButton("新建项目", onClick = onCreateProject)
                                        StudioPillButton("导入快照", primary = false, onClick = onImportProject)
                                    }
                                }
                            }
                        } else {
                            items(snapshot.projects, key = { it.id }) { proj ->
                                val active = proj.id == snapshot.projectId
                                val src = remember { MutableInteractionSource() }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .portaPressScale(src, 0.985f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (active) colors.accentSoft else colors.panel)
                                        .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                                            PortaHaptics.tick(view)
                                            onOpenProject(proj.id)
                                        }
                                        .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            null,
                                            tint = if (proj.archived) colors.subText else colors.copper,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(proj.name, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val subtitle = buildString {
                                                append(proj.model.ifBlank { proj.background.ifBlank { "专属项目工作区" } })
                                                if (proj.archived) append(" · 已归档")
                                            }
                                            Text(subtitle, color = colors.subText, style = PortaType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (active) StudioBadge("当前", colors.accent, colors.panel)
                                }
                            }
                            item {
                                Spacer(Modifier.height(4.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StudioPillButton("新建项目", primary = false, modifier = Modifier.weight(1f), onClick = onCreateProject)
                                    StudioPillButton("导入 PORTA3", primary = false, modifier = Modifier.weight(1f), onClick = onImportProject)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                DrawerAccountBar(
                    snapshot = snapshot,
                    onClick = { onDismiss(); onOpenPlaza() },
                )

                Spacer(Modifier.height(8.dp))

                // Fixed bottom dock (Personal & Settings)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DrawerDockButton(
                        icon = Icons.Rounded.Insights,
                        title = "个人中心",
                        subtitle = if (snapshot.isOfficial || snapshot.account.signedIn) "用量与兑换" else "365 天看板",
                        modifier = Modifier.weight(1f),
                        onClick = { onDismiss(); onOpenPersonal() },
                    )
                    DrawerDockButton(
                        icon = Icons.Rounded.Tune,
                        title = "设置",
                        subtitle = if (colors.isDark) "深色 · 关于" else "浅色 · 关于",
                        modifier = Modifier.weight(1f),
                        onClick = { onDismiss(); onOpenSettings() },
                    )
                }
            }
        }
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
            onMoveTo = { pid ->
                controller.openChat(hit.index)
                controller.moveProject(pid)
            },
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryItemRow(
    hit: HistoryHit,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.accentSoft else colors.panel)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Text(
            text = hit.title.ifBlank { "新对话" },
            color = if (selected) colors.accent else colors.text,
            style = PortaType.label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (hit.preview.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = hit.preview,
                color = colors.subText,
                style = PortaType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DrawerDockButton(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .portaPressScale(src, 0.975f)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.panel)
            .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Icon(icon, null, tint = colors.accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Column {
            Text(title, color = colors.text, style = PortaType.caption, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = colors.subText, style = PortaType.micro, fontWeight = FontWeight.Normal, maxLines = 1)
        }
    }
}
