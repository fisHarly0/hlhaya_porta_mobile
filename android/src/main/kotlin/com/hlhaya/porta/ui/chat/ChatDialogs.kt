package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.HexMark
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.ChatMsg
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText

@Composable
fun ChatToolsDialog(
    canAttachPhoto: Boolean,
    isPlaza: Boolean,
    isTemporary: Boolean,
    hasMessages: Boolean,
    onCapturePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onImportDoc: () -> Unit,
    onDictate: () -> Unit,
    onOpenContext: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenBranches: () -> Unit,
    onToggleTemporary: () -> Unit,
    onExportMarkdown: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Text("输入与对话工具", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGridCard(Icons.Rounded.PhotoCamera, "拍照识图", canAttachPhoto, Modifier.weight(1f)) { onDismiss(); onCapturePhoto() }
                ToolGridCard(Icons.Rounded.Image, "相册选图", canAttachPhoto, Modifier.weight(1f)) { onDismiss(); onPickPhoto() }
            }
            if (isPlaza) {
                Text(
                    "当前广场直连会话暂仅支持文字；如需识图，请在「账号与通道」切换到通道密钥。",
                    color = colors.subText,
                    style = PortaType.caption,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGridCard(Icons.Rounded.Description, "导入文档", true, Modifier.weight(1f)) { onDismiss(); onImportDoc() }
                ToolGridCard(Icons.Rounded.Mic, "语音听写", true, Modifier.weight(1f)) { onDismiss(); onDictate() }
                ToolGridCard(Icons.Rounded.Tune, "上下文范围", true, Modifier.weight(1f)) { onDismiss(); onOpenContext() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGridCard(Icons.Rounded.AutoStories, "显式记忆", !isTemporary, Modifier.weight(1f)) { onDismiss(); onOpenMemories() }
                ToolGridCard(
                    Icons.Rounded.VisibilityOff,
                    if (isTemporary) "退出临时" else "临时对话",
                    true,
                    Modifier.weight(1f),
                ) {
                    onDismiss()
                    onToggleTemporary()
                }
            }
            if (hasMessages) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isTemporary) {
                        StudioPillButton("分支图谱", primary = false, modifier = Modifier.weight(1f)) {
                            onDismiss()
                            onOpenBranches()
                        }
                    }
                    StudioPillButton("复制 Markdown", primary = false, modifier = Modifier.weight(1f)) {
                        onDismiss()
                        onExportMarkdown()
                    }
                }
            }
        }
    }
}

@Composable
fun QuickModelDialog(
    snapshot: PortaSnapshot,
    onSelectModel: (String) -> Unit,
    onOpenPlaza: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val allModels = remember(snapshot.models, snapshot.profiles, snapshot.model) {
        buildList {
            if (snapshot.model.isNotBlank()) add(snapshot.model)
            snapshot.models.forEach { if (it !in this) add(it) }
            snapshot.profiles.keys.forEach { if (it !in this) add(it) }
        }
    }
    var search by remember { mutableStateOf("") }
    val filtered = remember(allModels, search) {
        val q = search.trim()
        if (q.isEmpty()) allModels else allModels.filter { it.contains(q, ignoreCase = true) }
    }

    StudioDialog(onDismiss = onDismiss) {
        Text("当前对话模型", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            if (snapshot.model.isBlank()) "尚未配置可用模型，请前往设置页完成模型连接。" else "当前使用：${snapshot.model}",
            color = colors.subText,
            style = PortaType.caption,
        )
        if (allModels.size > 5) {
            Spacer(Modifier.height(10.dp))
            StudioTextField(value = search, onValueChange = { search = it }, placeholder = "搜索模型名称")
        }
        if (filtered.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                filtered.forEach { m ->
                    val active = m == snapshot.model
                    val proto = snapshot.profiles[m]?.protocol
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) colors.accentSoft else colors.panelHi)
                            .clickable(enabled = !active) {
                                PortaHaptics.tick(view)
                                onSelectModel(m)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(m, color = if (active) colors.accent else colors.text, style = PortaType.label, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (proto != null) StudioBadge(proto, colors.subText, colors.panel)
                            if (active) StudioBadge("使用中", colors.accent, colors.panel)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("官方广场", primary = false, modifier = Modifier.weight(1f)) { onDismiss(); onOpenPlaza() }
            StudioPillButton("前往设置", modifier = Modifier.weight(1f)) { onDismiss(); onOpenSettings() }
        }
    }
}

@Composable
fun TempExitConfirmDialog(
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Text("退出临时对话？", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text("临时对话中的消息和草稿不会写入本机历史，退出后将直接丢弃。", color = colors.subText, style = PortaType.caption)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("继续临时聊", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton("丢弃并退出", danger = true, modifier = Modifier.weight(1f)) { onDismiss(); onConfirmExit() }
        }
    }
}

@Composable
fun UserTurnActionsDialog(
    target: ChatMsg,
    currentMark: String,
    isTemporary: Boolean,
    onEditAndBranch: () -> Unit,
    onMarkTurn: (String) -> Unit,
    onSaveMemory: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val turn = target.line / 2
    StudioDialog(onDismiss = onDismiss) {
        Text("提问操作 · 第 ${turn + 1} 轮", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        SheetMenuRow(Icons.Rounded.ContentCopy, "复制提问") {
            copyPlainText(context, target.content)
            onCopyFeedback("已复制提问")
            onDismiss()
        }
        SheetMenuRow(Icons.AutoMirrored.Rounded.CallSplit, "编辑提问并新开分支") {
            onDismiss()
            onEditAndBranch()
        }
        if (!isTemporary) {
            SheetMenuRow(
                Icons.Rounded.PushPin,
                if (currentMark == "PIN") "取消固定上下文" else "固定此轮到上下文",
            ) {
                onMarkTurn(if (currentMark == "PIN") "NORMAL" else "PIN")
                onDismiss()
            }
            SheetMenuRow(
                Icons.Rounded.VisibilityOff,
                if (currentMark == "EXCLUDE") "恢复发送此轮" else "排除此轮 · 不发送",
            ) {
                onMarkTurn(if (currentMark == "EXCLUDE") "NORMAL" else "EXCLUDE")
                onDismiss()
            }
            SheetMenuRow(Icons.Rounded.BookmarkAdd, "存为记忆") {
                onSaveMemory()
                onDismiss()
            }
        }
    }
}

@Composable
fun EditBranchDialog(
    target: ChatMsg,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var text by remember(target) { mutableStateOf(target.content) }
    StudioDialog(onDismiss = onDismiss) {
        Text("编辑提问并新开分支", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text("将从此处分叉出新对话并保留草稿，原对话不会被覆盖。", color = colors.subText, style = PortaType.caption)
        Spacer(Modifier.height(12.dp))
        StudioTextField(value = text, onValueChange = { text = it }, placeholder = "修改提问内容", singleLine = false, minLines = 3, maxLines = 7)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton("创建分支", enabled = text.isNotBlank(), modifier = Modifier.weight(1f)) {
                onConfirm(text.trim())
                onDismiss()
            }
        }
    }
}

@Composable
private fun ToolGridCard(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .portaPressScale(src, 0.965f)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.panelHi.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(enabled = enabled, interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = if (enabled) colors.accent else colors.subText, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, color = if (enabled) colors.text else colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SheetMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { PortaHaptics.tick(view); onClick() }
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Icon(icon, null, tint = colors.icon, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = colors.text, style = PortaType.label)
    }
}

private data class ThinkingOption(val value: String, val title: String, val desc: String, val badge: String = "")

private val THINKING_OPTIONS = listOf(
    ThinkingOption("", "自动（模型默认）", "遵循模型或站点默认思考策略，不额外覆写"),
    ThinkingOption("none", "关闭思考", "优先直接作答，响应更快、消耗更低"),
    ThinkingOption("low", "低强度", "轻度快速推理，适合日常问答与简单代码", "LOW"),
    ThinkingOption("medium", "中强度", "平衡思考深度与速度，适合多数分析写作", "MED"),
    ThinkingOption("high", "高强度", "深度多步推演，适合复杂架构与排错", "HIGH"),
    ThinkingOption("xhigh", "极高强度", "最大推理预算，适合难题攻坚（消耗更高）", "MAX"),
)

@Composable
fun ThinkingEffortDialog(
    current: String,
    isPlazaMode: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    StudioDialog(onDismiss = onDismiss) {
        Text("思考强度", color = colors.text, style = PortaType.title)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "通过标准 reasoning_effort 参数调节支持推理模型的思考深度。",
            color = colors.subText,
            style = PortaType.caption,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            THINKING_OPTIONS.forEach { opt ->
                val selected = current == opt.value
                val isMax = opt.value == "xhigh"
                val accentColor = if (isMax) colors.copper else colors.accent
                val textAccent = if (isMax) colors.copperText else colors.accent
                val softColor = if (isMax) colors.copperSoft else colors.accentSoft
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) softColor else colors.panelHi)
                        .border(1.dp, if (selected) accentColor.copy(alpha = 0.55f) else colors.border, RoundedCornerShape(14.dp))
                        .clickable {
                            PortaHaptics.tick(view)
                            onSelect(opt.value)
                            onDismiss()
                        }
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = opt.title,
                                color = if (selected) textAccent else colors.text,
                                style = PortaType.label,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (opt.badge.isNotEmpty()) {
                                StudioBadge(opt.badge, fg = textAccent, bg = if (selected) colors.panel else softColor)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(opt.desc, color = colors.subText, style = PortaType.caption)
                    }
                    if (selected) {
                        HexMark(size = 19.dp, color = accentColor, checked = true)
                    }
                }
            }
        }
        if (isPlazaMode) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "提示：当前处于免密钥模型广场模式，需服务端放行 reasoning_effort 字段后生效；通道密钥模式下立即生效。",
                color = colors.subText,
                style = PortaType.caption,
            )
        }
    }
}

@Composable
internal fun ReplyMoreActionsDialog(
    onQuote: () -> Unit,
    onSelectText: () -> Unit,
    onShare: () -> Unit,
    onSaveMemory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Text("更多回复操作", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        SheetMenuRow(Icons.Rounded.FormatQuote, "引用回复") { onDismiss(); onQuote() }
        SheetMenuRow(Icons.Rounded.SelectAll, "自由选择文字") { onDismiss(); onSelectText() }
        SheetMenuRow(Icons.Rounded.Share, "分享回复") { onDismiss(); onShare() }
        SheetMenuRow(Icons.Rounded.BookmarkAdd, "存为记忆") { onDismiss(); onSaveMemory() }
    }
}
