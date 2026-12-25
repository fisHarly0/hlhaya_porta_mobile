package com.hlhaya.porta.ui.drawer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.HistoryHit
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.ProjectItem

@Composable
fun HistoryActionDialog(
    hit: HistoryHit,
    filterMode: Int,
    hasProjects: Boolean,
    controller: PortaController,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onEraseConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PortaBottomSheet(
        onDismiss = onDismiss,
        title = hit.title.ifBlank { "对话操作" },
    ) {
        if (filterMode == 2) {
            HistoryMenuRow(Icons.Rounded.RestoreFromTrash, "恢复对话") {
                controller.history(hit.index, "restore", "")
                onDismiss()
            }
            HistoryMenuRow(Icons.Rounded.DeleteForever, "彻底删除", danger = true) {
                onDismiss()
                onEraseConfirm()
            }
        } else {
            HistoryMenuRow(Icons.Rounded.PushPin, if (hit.pinned) "取消置顶" else "置顶") {
                controller.history(hit.index, "pin", "")
                onDismiss()
            }
            HistoryMenuRow(Icons.Rounded.Edit, "重命名") {
                onDismiss()
                onRename()
            }
            if (hasProjects && filterMode == 0) {
                HistoryMenuRow(Icons.AutoMirrored.Rounded.DriveFileMove, "移入项目") {
                    onDismiss()
                    onMove()
                }
            }
            HistoryMenuRow(Icons.Rounded.Inventory2, if (filterMode == 1) "取消归档" else "归档对话") {
                controller.history(hit.index, "archive", "")
                onDismiss()
            }
            HistoryMenuRow(Icons.Rounded.DeleteOutline, "移入回收站", danger = true) {
                controller.history(hit.index, "trash", "")
                onDismiss()
            }
        }
    }
}

@Composable
fun RenameChatDialog(
    hit: HistoryHit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var text by remember(hit) { mutableStateOf(hit.title) }
    StudioDialog(onDismiss = onDismiss) {
        Text("重命名对话", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(14.dp))
        StudioTextField(value = text, onValueChange = { text = it }, placeholder = "输入新标题")
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioTextButton("取消", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            PortaButton("保存", enabled = text.isNotBlank(), onClick = {
                onSave(text.trim())
                onDismiss()
            })
        }
    }
}

@Composable
fun MoveChatDialog(
    projects: List<ProjectItem>,
    onMoveTo: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "移入项目",
    ) {
        HistoryMenuRow(Icons.Rounded.ChatBubbleOutline, "移回常规对话") {
            onMoveTo("")
            onDismiss()
        }
        projects.filter { !it.archived }.forEach { proj ->
            HistoryMenuRow(Icons.Rounded.FolderOpen, proj.name) {
                onMoveTo(proj.id)
                onDismiss()
            }
        }
    }
}

@Composable
fun EraseChatDialog(
    hit: HistoryHit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Text("彻底删除此对话？", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("将从本机加密记录中永久移除「${hit.title}」，删除后无法恢复。", color = colors.textSecondary, style = PortaType.bodyMedium)
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioTextButton("取消", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            PortaButton(
                text = "彻底删除",
                variant = PortaButtonVariant.DANGER,
                onClick = {
                    onConfirm()
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun HistoryMenuRow(
    icon: ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shapes.m)
            .clickable { PortaHaptics.tick(view); onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Icon(icon, null, tint = if (danger) colors.danger else colors.textSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = if (danger) colors.danger else colors.text, style = PortaType.bodyLarge)
    }
}
