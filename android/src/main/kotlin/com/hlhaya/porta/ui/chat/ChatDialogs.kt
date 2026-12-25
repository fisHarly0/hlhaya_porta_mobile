package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.ChatMsg
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText

/**
 * Tools & attachment bottom sheet opened by the composer `+` button (DESIGN.md §6.5 & §7.3).
 */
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
    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "工具与附件",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolGridCard(Icons.Rounded.PhotoCamera, "拍照识图", canAttachPhoto, Modifier.weight(1f)) { onDismiss(); onCapturePhoto() }
                ToolGridCard(Icons.Rounded.Image, "相册选图", canAttachPhoto, Modifier.weight(1f)) { onDismiss(); onPickPhoto() }
                ToolGridCard(Icons.Rounded.Description, "导入文档", true, Modifier.weight(1f)) { onDismiss(); onImportDoc() }
            }
            if (isPlaza) {
                Text(
                    "当前免密钥广场仅支持文字对话；如需识图，请在「账号与通道」切换至专用通道。",
                    color = colors.textSecondary,
                    style = PortaType.bodySmall,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolGridCard(Icons.Rounded.Mic, "语音听写", true, Modifier.weight(1f)) { onDismiss(); onDictate() }
                ToolGridCard(Icons.Rounded.Tune, "上下文范围", true, Modifier.weight(1f)) { onDismiss(); onOpenContext() }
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolGridCard(Icons.Rounded.AutoStories, "显式记忆", !isTemporary, Modifier.weight(1f)) { onDismiss(); onOpenMemories() }
                if (hasMessages && !isTemporary) {
                    ToolGridCard(Icons.Rounded.AccountTree, "分支图谱", true, Modifier.weight(1f)) { onDismiss(); onOpenBranches() }
                }
                if (hasMessages) {
                    ToolGridCard(Icons.Rounded.ContentCopy, "复制对话", true, Modifier.weight(1f)) { onDismiss(); onExportMarkdown() }
                }
            }
        }
    }
}

/**
 * Model selector bottom sheet opened from the conversation top bar title (DESIGN.md §6.1 & §6.5).
 */
@Composable
fun QuickModelDialog(
    snapshot: PortaSnapshot,
    onSelectModel: (String) -> Unit,
    onOpenPlaza: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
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

    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "选择对话模型",
        subtitle = if (snapshot.model.isBlank()) "尚未连接模型，请登录官方账号或在设置中配置" else "当前使用：${snapshot.model}",
    ) {
        if (allModels.size > 5) {
            StudioTextField(value = search, onValueChange = { search = it }, placeholder = "搜索模型名称")
            Spacer(Modifier.height(10.dp))
        }
        if (filtered.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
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
                            .heightIn(min = 52.dp)
                            .clip(shapes.m)
                            .background(if (active) colors.primaryContainer else colors.surfaceContainer)
                            .then(
                                if (active && colors.primaryFillBorder != Color.Transparent) {
                                    Modifier.border(1.dp, colors.primary, shapes.m)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(enabled = !active) {
                                PortaHaptics.tick(view)
                                onSelectModel(m)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = m,
                            color = if (active) colors.onPrimaryContainer else colors.text,
                            style = PortaType.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (proto != null) StudioBadge(proto, colors.textSecondary, colors.surface)
                            if (active) Icon(Icons.Rounded.Check, contentDescription = "当前选中", tint = colors.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PortaButton(
                text = "账号与通道",
                onClick = { onDismiss(); onOpenPlaza() },
                variant = PortaButtonVariant.TONAL,
                modifier = Modifier.weight(1f),
            )
            PortaButton(
                text = "模型设置",
                onClick = { onDismiss(); onOpenSettings() },
                variant = PortaButtonVariant.OUTLINED,
                modifier = Modifier.weight(1f),
            )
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
        Text("退出临时对话？", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("临时对话中的消息和草稿不会写入本机历史，退出后将直接清除。", color = colors.textSecondary, style = PortaType.bodyMedium)
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioTextButton("继续对话", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            PortaButton(
                text = "清除并退出",
                onClick = { onDismiss(); onConfirmExit() },
                variant = PortaButtonVariant.DANGER,
            )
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
    val context = LocalContext.current
    val turn = target.line / 2
    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "提问操作 · 第 ${turn + 1} 轮",
    ) {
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
                if (currentMark == "EXCLUDE") "恢复携带此轮" else "排除此轮上下文",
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
        Text("编辑提问并新开分支", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text("将从此处分叉出新对话并保留草稿，原对话不会被覆盖。", color = colors.textSecondary, style = PortaType.bodyMedium)
        Spacer(Modifier.height(14.dp))
        StudioTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = "修改提问内容",
            singleLine = false,
            minLines = 3,
            maxLines = 7,
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioTextButton("取消", onClick = onDismiss)
            Spacer(Modifier.width(8.dp))
            PortaButton(
                text = "新建分支",
                enabled = text.isNotBlank(),
                onClick = {
                    onConfirm(text.trim())
                    onDismiss()
                },
            )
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
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .heightIn(min = 72.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .portaPressScale(src, 0.97f)
            .clip(shapes.m)
            .background(colors.surfaceContainer)
            .then(
                if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, colors.outline, shapes.m) else Modifier
            )
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = PortaLiquidIndication(colors.isDark, colors.pressOverlay),
            ) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, label, tint = colors.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = colors.text, style = PortaType.labelMedium, maxLines = 1)
    }
}

@Composable
private fun SheetMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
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
        Icon(icon, null, tint = colors.textSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = colors.text, style = PortaType.bodyLarge)
    }
}

private data class ThinkingOption(val value: String, val title: String, val desc: String)

private val THINKING_OPTIONS = listOf(
    ThinkingOption("", "自动", "遵循模型默认推理策略"),
    ThinkingOption("none", "关闭思考", "直接作答，响应更快"),
    ThinkingOption("low", "低强度", "轻量快速推理，适合日常问答"),
    ThinkingOption("medium", "中强度", "平衡思考深度与响应速度"),
    ThinkingOption("high", "高强度", "多步深度推演，适合复杂分析"),
    ThinkingOption("xhigh", "极高强度", "最大推理预算，适合难题攻坚"),
)

@Composable
fun ThinkingEffortDialog(
    current: String,
    isPlazaMode: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "思考强度",
        subtitle = "调节支持推理模型的思考深度",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            THINKING_OPTIONS.forEach { opt ->
                val selected = current == opt.value
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(shapes.m)
                        .background(if (selected) colors.primaryContainer else colors.surfaceContainer)
                        .then(
                            if (selected) Modifier.border(1.dp, colors.primary, shapes.m)
                            else if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, colors.outline, shapes.m)
                            else Modifier
                        )
                        .clickable {
                            PortaHaptics.tick(view)
                            onSelect(opt.value)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = opt.title,
                            color = if (selected) colors.onPrimaryContainer else colors.text,
                            style = PortaType.titleMedium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(opt.desc, color = colors.textSecondary, style = PortaType.bodyMedium)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = "已选中", tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        if (isPlazaMode) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "当前为免密钥模型广场连接，切换到专用通道密钥后可确保思考参数完整透传。",
                color = colors.textSecondary,
                style = PortaType.bodySmall,
            )
        }
    }
}

@Composable
internal fun ReplyMoreActionsDialog(
    onQuote: () -> Unit,
    onSelectText: () -> Unit,
    onBranch: () -> Unit = {},
    onShare: () -> Unit,
    onSaveMemory: () -> Unit,
    onDismiss: () -> Unit,
) {
    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "更多操作",
    ) {
        SheetMenuRow(Icons.Rounded.FormatQuote, "引用回复") { onDismiss(); onQuote() }
        SheetMenuRow(Icons.Rounded.SelectAll, "自由选择文字") { onDismiss(); onSelectText() }
        SheetMenuRow(Icons.AutoMirrored.Rounded.CallSplit, "从此处分叉对话") { onDismiss(); onBranch() }
        SheetMenuRow(Icons.Rounded.Share, "分享回复") { onDismiss(); onShare() }
        SheetMenuRow(Icons.Rounded.BookmarkAdd, "存为记忆") { onDismiss(); onSaveMemory() }
    }
}
