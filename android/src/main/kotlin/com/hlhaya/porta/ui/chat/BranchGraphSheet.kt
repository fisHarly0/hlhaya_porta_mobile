package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.BranchNode
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot

/**
 * Interactive conversation branch visualization (Metro DAG with cubic Bezier fork rails,
 * 1-tap branch switching, per-turn fork creation, and inline reply version switching).
 */
@Composable
fun BranchGraphSheet(
    snapshot: PortaSnapshot,
    onOpenBranch: (Int) -> Unit,
    onForkTurn: (Int) -> Unit,
    onSelectVersion: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val lanePalette = remember(colors.isDark, colors.accent, colors.copper) {
        if (colors.isDark) {
            listOf(colors.accent, colors.copper, Color(0xFF7FA6D6), Color(0xFFD18BA0))
        } else {
            listOf(colors.accent, colors.copper, Color(0xFF496B91), Color(0xFF9C596B))
        }
    }

    val family = remember(snapshot.branches, snapshot.index, snapshot.messages.size) {
        if (snapshot.branches.isNotEmpty()) {
            snapshot.branches
        } else {
            listOf(
                BranchNode(
                    index = snapshot.index,
                    id = "chat-${snapshot.index}",
                    parentId = "",
                    forkTurn = -1,
                    title = snapshot.messages.firstOrNull()?.content?.replace('\n', ' ')?.take(28)?.ifBlank { "当前对话" } ?: "当前对话",
                    turns = snapshot.messages.size / 2,
                    draft = snapshot.draft.take(64),
                    updated = 0L,
                    isCurrent = true,
                    turnPreviews = snapshot.messages.filterIndexed { i, _ -> i % 2 == 0 }.map { it.content.replace('\n', ' ').take(64) },
                )
            )
        }
    }

    val currentBranch = family.firstOrNull { it.isCurrent } ?: family.first()
    val parentBranch = remember(family, currentBranch) {
        currentBranch.parentId.takeIf { it.isNotEmpty() }?.let { pid -> family.firstOrNull { it.id == pid } }
    }
    val laneOf = remember(family) {
        buildMap { family.forEachIndexed { idx, node -> put(node.id, idx) } }
    }
    fun colorFor(branchId: String): Color = lanePalette[(laneOf[branchId] ?: 0) % lanePalette.size]
    val activeColor = colorFor(currentBranch.id)

    val turnCount = snapshot.messages.size / 2
    val directChildrenByTurn = remember(family, currentBranch) {
        family.filter { it.id != currentBranch.id && it.parentId == currentBranch.id }
            .groupBy { it.forkTurn.coerceAtLeast(0) }
    }
    val siblingOrOther = remember(family, currentBranch, parentBranch, directChildrenByTurn) {
        val shown = mutableSetOf(currentBranch.id)
        parentBranch?.let { shown.add(it.id) }
        directChildrenByTurn.values.flatten().forEach { shown.add(it.id) }
        family.filter { it.id !in shown }
    }
    val versionBranchCount = remember(snapshot.versions) {
        snapshot.versions.values.count { it.count > 1 }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioIconButton(Icons.Rounded.Close, "关闭分支图谱", onDismiss, containerColor = colors.panel, size = 36.dp)
                    Column {
                        Text("分支图谱", color = colors.text, fontSize = 18.5.sp, fontWeight = FontWeight.Bold)
                        val stats = buildString {
                            append("共 ${family.size} 条分支 · $turnCount 轮")
                            if (versionBranchCount > 0) append(" · $versionBranchCount 处多版本")
                        }
                        Text(
                            text = stats,
                            color = colors.subText,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                if (turnCount > 0 && !snapshot.busy) {
                    val src = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .portaPressScale(src, 0.96f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accentSoft)
                            .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                                PortaHaptics.tick(view)
                                onForkTurn((turnCount - 1) * 2)
                                onDismiss()
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CallSplit, null, tint = colors.accent, modifier = Modifier.size(15.dp))
                        Text("新建分支", color = colors.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (family.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    family.forEachIndexed { idx, branch ->
                        val c = lanePalette[idx % lanePalette.size]
                        val src = remember { MutableInteractionSource() }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier
                                .portaPressScale(src, 0.97f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (branch.isCurrent) c.copy(alpha = if (colors.isDark) 0.22f else 0.14f) else colors.panel)
                                .then(if (branch.isCurrent) Modifier.border(1.dp, c.copy(alpha = 0.55f), RoundedCornerShape(14.dp)) else Modifier)
                                .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                                    if (!branch.isCurrent) {
                                        PortaHaptics.tick(view)
                                        onOpenBranch(branch.index)
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                            Text(
                                text = if (idx == 0 && branch.parentId.isEmpty()) "主线" else branch.title.removePrefix("分支 · ").take(14),
                                color = if (branch.isCurrent) c else colors.text,
                                fontSize = 12.5.sp,
                                fontWeight = if (branch.isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (branch.turns > 0) "${branch.turns}轮" else "草稿",
                                color = colors.subText,
                                fontSize = 11.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
            ) {
                if (parentBranch != null) {
                    AncestorBranchRow(
                        parent = parentBranch,
                        forkTurn = currentBranch.forkTurn,
                        parentColor = colorFor(parentBranch.id),
                        childColor = activeColor,
                        onOpen = {
                            onOpenBranch(parentBranch.index)
                            onDismiss()
                        },
                    )
                }

                for (t in 0 until turnCount) {
                    val userMsg = snapshot.messages.getOrNull(t * 2)
                    val assistantMsg = snapshot.messages.getOrNull(t * 2 + 1)
                    val version = snapshot.versions[t * 2 + 1]
                    val mark = snapshot.pins[t] ?: "NORMAL"
                    val childrenAtTurn = directChildrenByTurn[t].orEmpty()
                    val hasNext = t < turnCount - 1 || snapshot.draft.isNotBlank() || childrenAtTurn.isNotEmpty()
                    val isFirst = t == 0 && parentBranch == null

                    TurnMetroRow(
                        turnIndex = t,
                        prompt = userMsg?.content.orEmpty(),
                        reply = assistantMsg?.content.orEmpty(),
                        mark = mark,
                        versionCount = version?.count ?: 1,
                        selectedVersion = version?.selected ?: 0,
                        laneColor = activeColor,
                        connectTop = !isFirst,
                        connectBottom = hasNext,
                        isLatest = t == turnCount - 1 && snapshot.draft.isBlank(),
                        canFork = !snapshot.busy,
                        onFork = {
                            onForkTurn(t * 2)
                            onDismiss()
                        },
                        onSelectVersion = { ver -> onSelectVersion(t * 2 + 1, ver) },
                    )

                    childrenAtTurn.forEachIndexed { cIdx, child ->
                        val hasMore = t < turnCount - 1 || snapshot.draft.isNotBlank() || cIdx < childrenAtTurn.lastIndex
                        ForkChildBranchRow(
                            child = child,
                            parentColor = activeColor,
                            childColor = colorFor(child.id),
                            continueParentRail = hasMore,
                            onOpen = {
                                onOpenBranch(child.index)
                                onDismiss()
                            },
                        )
                    }
                }

                if (snapshot.draft.isNotBlank()) {
                    DraftMetroRow(
                        draft = snapshot.draft,
                        laneColor = activeColor,
                        connectTop = turnCount > 0 || parentBranch != null,
                    )
                }

                if (siblingOrOther.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "同谱系其他分支",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        siblingOrOther.forEach { other ->
                            val oColor = colorFor(other.id)
                            val src = remember { MutableInteractionSource() }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .portaPressScale(src, 0.985f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.panel)
                                    .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                                        PortaHaptics.tick(view)
                                        onOpenBranch(other.index)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(oColor))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(other.title, color = colors.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val meta = buildString {
                                        if (other.forkTurn >= 0) append("第 ${other.forkTurn + 1} 轮分叉 · ")
                                        append(if (other.turns > 0) "${other.turns} 轮对话" else "草稿待发")
                                    }
                                    Text(meta, color = colors.subText, fontSize = 11.5.sp)
                                }
                                Icon(Icons.Rounded.ChevronRight, null, tint = colors.subText.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
