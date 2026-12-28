package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum

/**
 * QQ-style full-screen long-form writing studio with live tabular metrics and IME-docked action bar.
 */
@Composable
fun FullScreenComposerSheet(
    draft: String,
    onDraftChange: (String) -> Unit,
    hasPhoto: Boolean = false,
    photoCount: Int = if (hasPhoto) 1 else 0,
    onImportDocument: () -> Unit,
    onDictate: () -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val focusRequester = remember { FocusRequester() }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.panel)
                        .clickable { PortaHaptics.tick(view); onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.CloseFullscreen, "收起全屏输入", tint = colors.icon, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("收起", color = colors.text, style = PortaType.label)
                }

                val lines = (draft.count { it == '\n' } + 1).coerceAtLeast(1)
                val photoNote = if (hasPhoto && photoCount > 0) "已附 $photoCount 图 · " else ""
                Text(
                    text = "${photoNote}$lines 行 · ${draft.length} 字",
                    color = colors.subText,
                    style = PortaType.caption.tnum(),
                    fontWeight = FontWeight.Medium,
                )

                StudioIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "清空草稿",
                    tint = if (draft.isNotEmpty()) colors.error else colors.subText.copy(alpha = 0.4f),
                    containerColor = colors.panel,
                    size = 36.dp,
                    onClick = { if (draft.isNotEmpty()) confirmClear = true },
                )
            }

            // Spacious writing canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space2)
                    .clip(PortaSpacing.shapeL)
                    .background(colors.panel)
                    .verticalScroll(rememberScrollState())
                    .padding(PortaSpacing.space4),
            ) {
                if (draft.isEmpty()) {
                    Text(
                        "在这里沉浸编辑长文、提示词或代码片段…",
                        color = colors.subText,
                        style = PortaType.body,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    cursorBrush = SolidColor(colors.accent),
                    textStyle = PortaType.body.copy(color = colors.text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 260.dp)
                        .focusRequester(focusRequester),
                )
            }

            // IME-docked footer bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMiniToolPill(Icons.Rounded.Description, "文档") {
                        onDismiss()
                        onImportDocument()
                    }
                    StudioMiniToolPill(Icons.Rounded.Mic, "听写") {
                        onDismiss()
                        onDictate()
                    }
                }
                StudioPillButton(
                    text = "发送",
                    enabled = draft.isNotBlank() || hasPhoto,
                    onClick = {
                        onDismiss()
                        onSend()
                    },
                )
            }
        }
    }

    if (confirmClear) {
        StudioDialog(onDismiss = { confirmClear = false }) {
            Text("清空当前草稿？", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("清空后将无法恢复当前未发送的文本内容。", color = colors.subText, style = PortaType.caption)
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = { confirmClear = false })
                StudioPillButton(
                    "确认清空",
                    danger = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDraftChange("")
                        confirmClear = false
                    },
                )
            }
        }
    }
}

@Composable
private fun StudioMiniToolPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .portaPressScale(src, 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.panel)
            .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(icon, label, tint = colors.icon, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = colors.text, style = PortaType.label)
    }
}
