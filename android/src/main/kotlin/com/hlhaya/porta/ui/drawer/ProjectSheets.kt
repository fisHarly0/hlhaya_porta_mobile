package com.hlhaya.porta.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.LinkedSwitchRow
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.ProjectItem
import com.hlhaya.porta.ui.theme.copyPlainText

@Composable
fun CreateProjectDialog(
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var name by remember { mutableStateOf("") }
    StudioDialog(onDismiss = onDismiss) {
        Text("新建项目空间", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("项目可独立设定专属模型、系统指令和背景资料，与普通对话隔离管理。", color = colors.subText, fontSize = 12.5.sp)
        Spacer(Modifier.height(14.dp))
        StudioTextField(value = name, onValueChange = { name = it }, placeholder = "例如：Porta 移动端设计")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton("创建", enabled = name.isNotBlank(), modifier = Modifier.weight(1f)) {
                onCreate(name.trim())
                onDismiss()
            }
        }
    }
}

@Composable
fun ProjectDetailDialog(
    project: ProjectItem,
    controller: PortaController,
    onOpenMemories: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var name by remember(project) { mutableStateOf(project.name) }
    var prompt by remember(project) { mutableStateOf(project.prompt) }
    var background by remember(project) { mutableStateOf(project.background) }
    var model by remember(project) { mutableStateOf(project.model) }
    var showExport by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    StudioDialog(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("项目设置", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (project.archived) StudioBadge("已归档", colors.subText, colors.panelHi)
            }
            StudioIconButton(Icons.Rounded.Close, "关闭", onDismiss, size = 34.dp)
        }
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("名称", color = colors.subText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            StudioTextField(value = name, onValueChange = { name = it }, placeholder = "项目名称")
            Text("项目专属模型（留空跟随全局）", color = colors.subText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            StudioTextField(value = model, onValueChange = { model = it }, placeholder = "可选模型 ID")
            Text("项目指令（System Prompt）", color = colors.subText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            StudioTextField(value = prompt, onValueChange = { prompt = it }, placeholder = "仅在本项目生效的固定要求", singleLine = false, minLines = 2, maxLines = 4)
            Text("背景资料", color = colors.subText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            StudioTextField(value = background, onValueChange = { background = it }, placeholder = "项目上下文背景", singleLine = false, minLines = 2, maxLines = 4)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!project.archived) {
                StudioPillButton("在此开新聊", modifier = Modifier.weight(1f)) {
                    controller.startProjectChat(project.id)
                    onDismiss()
                }
            }
            StudioPillButton("保存设定", primary = project.archived, modifier = Modifier.weight(1f)) {
                controller.configureProject(project.id, name.trim(), prompt.trim(), background.trim(), model.trim())
                onDismiss()
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioPillButton("项目记忆", primary = false, modifier = Modifier.weight(1f)) {
                onDismiss()
                onOpenMemories()
            }
            StudioPillButton("导出 PORTA3", primary = false, modifier = Modifier.weight(1f)) {
                showExport = true
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioPillButton(
                if (project.archived) "取消归档" else "归档项目",
                primary = false,
                modifier = Modifier.weight(1f),
            ) {
                controller.archiveProject(project.id, !project.archived)
                onDismiss()
            }
            StudioPillButton("删除项目", danger = true, modifier = Modifier.weight(1f)) {
                confirmDelete = true
            }
        }
    }

    if (showExport) {
        ProjectExportDialog(
            project = project,
            recoveryCode = remember { controller.recoveryCode() },
            onExport = { includeMemory, code ->
                controller.exportProject(project.id, includeMemory, code)
                showExport = false
                onDismiss()
            },
            onDismiss = { showExport = false },
        )
    }

    if (confirmDelete) {
        StudioDialog(onDismiss = { confirmDelete = false }) {
            Text("删除项目「${project.name}」？", color = colors.text, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("删除项目后原有对话将保留并移回普通对话区。", color = colors.subText, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f)) { confirmDelete = false }
                StudioPillButton("确认删除", danger = true, modifier = Modifier.weight(1f)) {
                    controller.deleteProject(project.id)
                    confirmDelete = false
                    onDismiss()
                }
            }
        }
    }
}

/** Secure FLAG_SECURE PORTA3 export dialog with explicit memory opt-in and one-time recovery code. */
@Composable
fun ProjectExportDialog(
    project: ProjectItem,
    recoveryCode: String,
    onExport: (includeMemory: Boolean, code: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val view = LocalView.current
    var includeMemory by remember { mutableStateOf(false) }

    StudioDialog(onDismiss = onDismiss, secure = true) {
        Text("导出加密快照（PORTA3）", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "仅包含非回收站对话、回答版本、项目设定与排除标记，不含草稿、凭据或思考原文。请将下方恢复码与文件分开保存：",
            color = colors.subText,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.panelHi)
                .padding(14.dp),
        ) {
            Text(
                text = recoveryCode,
                color = colors.accent,
                fontFamily = FontFamily.Monospace,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))
        LinkedCardGroup {
            LinkedSwitchRow(
                title = "显式包含当前项目记忆",
                summary = "默认关闭；勾选后才会写入当前生效的项目记忆条目",
                checked = includeMemory,
                shape = linkedCardShape(0, 1),
                onCheckedChange = { includeMemory = it },
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("复制恢复码", primary = false, modifier = Modifier.weight(1f)) {
                copyPlainText(context, recoveryCode)
                PortaHaptics.confirm(view)
            }
            StudioPillButton("选择保存位置", modifier = Modifier.weight(1f)) {
                onExport(includeMemory, recoveryCode)
            }
        }
    }
}

@Composable
fun ImportProjectDialog(
    onImport: (code: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var code by remember { mutableStateOf("") }
    StudioDialog(onDismiss = onDismiss, secure = true) {
        Text("导入项目快照（PORTA3）", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("输入导出时生成的恢复码后选择 .porta 快照文件，将在当前空间作为归档新项目安全导入。", color = colors.subText, fontSize = 12.5.sp)
        Spacer(Modifier.height(12.dp))
        StudioTextField(value = code, onValueChange = { code = it }, placeholder = "粘贴恢复码")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton("选择文件并导入", enabled = code.isNotBlank(), modifier = Modifier.weight(1f)) {
                onImport(code.trim())
                onDismiss()
            }
        }
    }
}
