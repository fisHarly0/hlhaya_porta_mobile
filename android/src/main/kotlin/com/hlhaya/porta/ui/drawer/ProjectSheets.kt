package com.hlhaya.porta.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.LinkedSwitchRow
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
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
        Text("新建项目", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text("项目可独立设定专属模型、系统指令和背景资料，与常规对话隔离管理。", color = colors.textSecondary, style = PortaType.bodyMedium)
        Spacer(Modifier.height(14.dp))
        StudioTextField(
            value = name,
            onValueChange = { name = it },
            label = "项目名称",
            placeholder = "例如：Porta 移动端设计",
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioTextButton("取消", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            PortaButton("新建项目", enabled = name.isNotBlank(), onClick = {
                onCreate(name.trim())
                onDismiss()
            })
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

    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "项目设置",
        trailingHeader = if (project.archived) {
            { StudioBadge("已归档", colors.textSecondary, colors.surfaceContainer) }
        } else null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StudioTextField(value = name, onValueChange = { name = it }, label = "项目名称", placeholder = "输入项目名称")
            StudioTextField(value = model, onValueChange = { model = it }, label = "专属模型（留空跟随全局）", placeholder = "可选模型名称")
            StudioTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = "项目指令",
                placeholder = "仅在本项目生效的固定要求",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
            )
            StudioTextField(
                value = background,
                onValueChange = { background = it },
                label = "背景资料",
                placeholder = "项目上下文资料",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!project.archived) {
                PortaButton(
                    text = "在此新建对话",
                    onClick = {
                        controller.startProjectChat(project.id)
                        onDismiss()
                    },
                    variant = PortaButtonVariant.PRIMARY,
                    modifier = Modifier.weight(1f),
                )
            }
            PortaButton(
                text = "保存设定",
                onClick = {
                    controller.configureProject(project.id, name.trim(), prompt.trim(), background.trim(), model.trim())
                    onDismiss()
                },
                variant = if (project.archived) PortaButtonVariant.PRIMARY else PortaButtonVariant.TONAL,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PortaButton(
                text = "项目记忆",
                onClick = { onDismiss(); onOpenMemories() },
                variant = PortaButtonVariant.OUTLINED,
                modifier = Modifier.weight(1f),
            )
            PortaButton(
                text = "导出加密快照",
                onClick = { showExport = true },
                variant = PortaButtonVariant.OUTLINED,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PortaButton(
                text = if (project.archived) "取消归档" else "归档项目",
                onClick = {
                    controller.archiveProject(project.id, !project.archived)
                    onDismiss()
                },
                variant = PortaButtonVariant.OUTLINED,
                modifier = Modifier.weight(1f),
            )
            PortaButton(
                text = "删除项目",
                onClick = { confirmDelete = true },
                variant = PortaButtonVariant.DANGER,
                modifier = Modifier.weight(1f),
            )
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
            Text("删除项目「${project.name}」？", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("删除项目后，该项目下的原有对话将保留并移回常规对话列表。", color = colors.textSecondary, style = PortaType.bodyMedium)
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioTextButton("取消", onClick = { confirmDelete = false })
                Spacer(Modifier.width(8.dp))
                PortaButton(
                    text = "删除项目",
                    variant = PortaButtonVariant.DANGER,
                    onClick = {
                        controller.deleteProject(project.id)
                        confirmDelete = false
                        onDismiss()
                    },
                )
            }
        }
    }
}

/** Secure FLAG_SECURE PORTA3 export dialog with explicit memory opt-in and one-time recovery code. */
@Composable
fun ProjectExportDialog(
    @Suppress("UNUSED_PARAMETER") project: ProjectItem,
    recoveryCode: String,
    onExport: (includeMemory: Boolean, code: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    var includeMemory by remember { mutableStateOf(false) }

    StudioDialog(onDismiss = onDismiss, secure = true) {
        Text("导出加密快照", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "快照包含非回收站对话、回答版本与项目设定，不含草稿、凭据或思考原文。请将下方恢复码与快照文件分开保管：",
            color = colors.textSecondary,
            style = PortaType.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.s)
                .background(colors.codeBg)
                .border(1.dp, colors.outline, shapes.s)
                .padding(14.dp),
        ) {
            Text(
                text = recoveryCode,
                color = colors.primary,
                style = PortaType.code,
            )
        }
        Spacer(Modifier.height(10.dp))
        LinkedCardGroup {
            LinkedSwitchRow(
                title = "包含当前项目记忆",
                summary = "默认关闭；开启后将一并写入当前生效的项目记忆",
                checked = includeMemory,
                shape = linkedCardShape(0, 1),
                onCheckedChange = { includeMemory = it },
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PortaButton(
                text = "复制恢复码",
                variant = PortaButtonVariant.OUTLINED,
                modifier = Modifier.weight(1f),
                onClick = {
                    copyPlainText(context, recoveryCode)
                    PortaHaptics.confirm(view)
                },
            )
            PortaButton(
                text = "保存快照文件",
                variant = PortaButtonVariant.PRIMARY,
                modifier = Modifier.weight(1f),
                onClick = { onExport(includeMemory, recoveryCode) },
            )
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
        Text("导入加密快照", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text("输入导出时生成的恢复码后选择 .porta 快照文件，将以归档新项目形式安全导入。", color = colors.textSecondary, style = PortaType.bodyMedium)
        Spacer(Modifier.height(12.dp))
        StudioTextField(value = code, onValueChange = { code = it }, label = "恢复码", placeholder = "粘贴恢复码")
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioTextButton("取消", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            PortaButton("选择快照文件", enabled = code.isNotBlank(), onClick = {
                onImport(code.trim())
                onDismiss()
            })
        }
    }
}
