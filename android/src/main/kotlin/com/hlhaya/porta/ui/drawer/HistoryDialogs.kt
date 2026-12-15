package com.hlhaya.porta.ui.drawer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.HistoryHit
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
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
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Text(hit.title.ifBlank { "对话操作" }, color = colors.text, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        Spacer(Modifier.height(12.dp))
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
            HistoryMenuRow(Icons.Rounded.PushPin, "置顶 / 取消置顶") {
                controller.history(hit.index, "pin", "")
                onDismiss()
            }
            HistoryMenuRow(Icons.Rounded.Edit, "重命名") {
                onDismiss()
                onRename()
            }
            if (hasProjects && filterMode == 0) {
                HistoryMenuRow(Icons.AutoMirrored.Rounded.DriveFileMove, "移入项目空间") {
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
        Text("重命名对话", color = colors.text, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        StudioTextField(value = text, onValueChange = { text = it }, placeholder = "输入新标题")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton("保存", enabled = text.isNotBlank(), modifier = Modifier.weight(1f)) {
                onSave(text.trim())
                onDismiss()
            }
        }
    }
}

@Composable
fun MoveChatDialog(
    projects: List<ProjectItem>,
    onMoveTo: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Text("选择目标项目", color = colors.text, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        HistoryMenuRow(Icons.Rounded.ChatBubbleOutline, "移回普通对话区") {
            onMoveTo("")
            onDismiss()
        }
        projects.filter { !it.archived }.forEach { proj ->
            HistoryMenuRow(Icons.Rounded.Folder, proj.name) {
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
        Text("彻底删除此对话？", color = colors.text, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("将从本机加密记录中永久移除「${hit.title}」，无法恢复。", color = colors.subText, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton("彻底删除", danger = true, modifier = Modifier.weight(1f)) {
                onConfirm()
                onDismiss()
            }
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
    val view = LocalView.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { PortaHaptics.tick(view); onClick() }
            .padding(horizontal = 10.dp, vertical = 11.dp),
    ) {
        Icon(icon, null, tint = if (danger) colors.error else colors.icon, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = if (danger) colors.error else colors.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
    }
}
