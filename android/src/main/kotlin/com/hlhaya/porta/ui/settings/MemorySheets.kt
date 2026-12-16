package com.hlhaya.porta.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.LinkedCard
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioSwitch
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.MemoryItem
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType

private val MEMORY_CATEGORIES = listOf(
    "PREFERENCE" to "偏好",
    "PERSONAL" to "个人",
    "BACKGROUND" to "背景",
    "CONSTRAINT" to "约束",
    "DECISION" to "决策",
)

/**
 * Three-scope explicit memory manager (global / project / session).
 * Strictly user-confirmed writes only; never extracts memories silently.
 */
@Composable
fun MemoryManagerDialog(
    snapshot: PortaSnapshot,
    controller: PortaController,
    prefillText: String? = null,
    initialScope: String = "global",
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val hasProject = snapshot.projectId.isNotEmpty()
    val hasSession = snapshot.messages.isNotEmpty()
    var scope by remember(initialScope, hasProject, hasSession) {
        mutableStateOf(
            when {
                initialScope == "project" && hasProject -> "project"
                initialScope == "session" && hasSession -> "session"
                else -> "global"
            }
        )
    }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryItem?>(null) }
    var creatingPrefill by remember(prefillText) { mutableStateOf(prefillText) }

    val list = when (scope) {
        "project" -> snapshot.projectMemory
        "session" -> snapshot.sessionMemory
        else -> snapshot.globalMemory
    }.filter {
        search.isBlank() || it.label.contains(search, ignoreCase = true) || it.text.contains(search, ignoreCase = true)
    }

    val canAddHere = when (scope) {
        "project" -> hasProject
        "session" -> hasSession
        else -> true
    }

    StudioDialog(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("显式记忆", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
                Text("仅采用你明确保存的资料（上限 8 KiB）", color = colors.subText, style = PortaType.caption)
            }
            StudioIconButton(Icons.Rounded.Close, "关闭", onDismiss, size = 34.dp)
        }
        Spacer(Modifier.height(12.dp))
        PortaSlidingSegment(
            options = listOf("global" to "全局", "project" to "当前项目", "session" to "当前对话"),
            selected = scope,
            compact = true,
            onSelect = { scope = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        StudioTextField(value = search, onValueChange = { search = it }, placeholder = "搜索标签或正文")
        Spacer(Modifier.height(10.dp))

        if (!canAddHere) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.panelHi)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (scope == "project") "当前对话未归属项目，进入项目后再添加项目记忆。" else "请先发送至少一轮对话后再添加会话级记忆。",
                    color = colors.subText,
                    style = PortaType.caption,
                )
            }
        } else if (list.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.panelHi)
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("当前作用域还没有记忆条目", color = colors.subText, style = PortaType.caption)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
            ) {
                LinkedCardGroup {
                    list.forEachIndexed { idx, item ->
                        LinkedCard(
                            shape = linkedCardShape(idx, list.size, outer = 16.dp),
                            onClick = { editing = item },
                            padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StudioBadge(
                                            MEMORY_CATEGORIES.firstOrNull { it.first == item.category }?.second ?: item.category,
                                            colors.accent,
                                            colors.accentSoft,
                                        )
                                        Text(
                                            item.label.ifBlank { "未命名" },
                                            color = colors.text,
                                            style = PortaType.label,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        item.text,
                                        color = colors.subText,
                                        style = PortaType.caption,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                StudioSwitch(
                                    checked = item.enabled,
                                    onCheckedChange = { enabled ->
                                        controller.reviseMemory(scope, item.id, item.revision, item.category, item.label, item.text, enabled)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        StudioPillButton(
            text = "新增记忆条目",
            enabled = canAddHere,
            modifier = Modifier.fillMaxWidth(),
            onClick = { creatingPrefill = "" },
        )
    }

    creatingPrefill?.let { initial ->
        MemoryEditorDialog(
            title = "新增显式记忆",
            initialCategory = "PREFERENCE",
            initialLabel = "",
            initialText = initial.take(1024),
            onSave = { cat, label, text ->
                controller.addMemory(scope, cat, label, text)
                creatingPrefill = null
            },
            onDelete = null,
            onDismiss = { creatingPrefill = null },
        )
    }

    editing?.let { item ->
        MemoryEditorDialog(
            title = "编辑记忆 · 修订 #${item.revision}",
            initialCategory = item.category,
            initialLabel = item.label,
            initialText = item.text,
            onSave = { cat, label, text ->
                controller.reviseMemory(scope, item.id, item.revision, cat, label, text, item.enabled)
                editing = null
            },
            onDelete = {
                controller.deleteMemory(scope, item.id, item.revision)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    title: String,
    initialCategory: String,
    initialLabel: String,
    initialText: String,
    onSave: (category: String, label: String, text: String) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var label by remember(initialLabel) { mutableStateOf(initialLabel) }
    var text by remember(initialText) { mutableStateOf(initialText) }

    StudioDialog(onDismiss = onDismiss) {
        Text(title, color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MEMORY_CATEGORIES.forEach { (key, name) ->
                    val active = category == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) colors.accent else colors.panelHi)
                            .clickable { PortaHaptics.tick(view); category = key }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            name,
                            color = if (active) colors.onAccent else colors.subText,
                            style = PortaType.caption,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            StudioTextField(value = label, onValueChange = { label = it }, placeholder = "短标签（例如：代码风格）")
            StudioTextField(
                value = text,
                onValueChange = { if (it.length <= 1024) text = it },
                placeholder = "具体记忆正文（最多 1024 字）",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onDelete != null) {
                StudioPillButton("删除", danger = true, onClick = onDelete)
            } else {
                StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            }
            StudioPillButton(
                "确认保存",
                enabled = label.isNotBlank() && text.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                onSave(category, label.trim(), text.trim())
            }
        }
    }
}
