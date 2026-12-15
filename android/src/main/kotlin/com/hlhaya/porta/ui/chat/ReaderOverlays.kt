package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.components.LinkedCard
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.LinkedSwitchRow
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.copyPlainText

/** Full-screen immersive code viewer with line numbers, font size controls, and wrap toggle. */
@Composable
fun CodeViewerOverlay(
    lang: String,
    code: String,
    onDismiss: () -> Unit,
    onCopied: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val view = LocalView.current
    var fontSize by remember { mutableIntStateOf(13) }
    var showLines by remember { mutableStateOf(true) }
    var wrap by remember { mutableStateOf(false) }
    val styledLines = remember(lang, code, colors.isDark) {
        val full = highlightCode(lang, code, colors)
        val out = mutableListOf<AnnotatedString>()
        var start = 0
        for (i in code.indices) {
            if (code[i] == '\n') {
                out.add(full.subSequence(start, i))
                start = i + 1
            }
        }
        out.add(full.subSequence(start, code.length))
        out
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioIconButton(Icons.Rounded.Close, "关闭代码阅读器", onDismiss, containerColor = colors.panel, size = 36.dp)
                    Text(
                        text = lang.ifBlank { "code" }.uppercase(),
                        color = colors.text,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallViewerPill("A-") { fontSize = (fontSize - 1).coerceAtLeast(10) }
                    SmallViewerPill("A+") { fontSize = (fontSize + 1).coerceAtMost(20) }
                    SmallViewerPill(if (showLines) "隐行号" else "行号") { showLines = !showLines }
                    SmallViewerPill(if (wrap) "横滑" else "折行") { wrap = !wrap }
                    SmallViewerPill("复制", accent = true) {
                        copyPlainText(context, code)
                        PortaHaptics.confirm(view)
                        onCopied()
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.panelHi)
                    .verticalScroll(rememberScrollState())
                    .then(if (wrap) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                    .padding(14.dp),
            ) {
                SelectionContainer {
                    val gutterDigits = styledLines.size.toString().length.coerceAtLeast(2)
                    val gutterWidth = (gutterDigits * 9 + 10).dp
                    Column {
                        styledLines.forEachIndexed { idx, lineText ->
                            Row(verticalAlignment = Alignment.Top) {
                                if (showLines) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = colors.subText.copy(alpha = 0.55f),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = fontSize.sp,
                                        lineHeight = (fontSize + 7).sp,
                                        textAlign = TextAlign.End,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.width(gutterWidth).padding(end = 12.dp),
                                    )
                                }
                                Text(
                                    text = if (lineText.isEmpty()) AnnotatedString(" ") else lineText,
                                    color = colors.text,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = fontSize.sp,
                                    lineHeight = (fontSize + 7).sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Free text selection overlay with direct one-tap Save as Memory action. */
@Composable
fun FreeSelectOverlay(
    text: String,
    canSaveMemory: Boolean,
    onSaveMemory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val view = LocalView.current
    StudioDialog(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("自由选择文字", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            StudioIconButton(Icons.Rounded.Close, "关闭", onDismiss, size = 34.dp)
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.panelHi)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
        ) {
            SelectionContainer {
                Text(text, color = colors.textBody, fontSize = 15.sp, lineHeight = 23.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("复制全文", primary = false, modifier = Modifier.weight(1f)) {
                copyPlainText(context, text)
                PortaHaptics.confirm(view)
                onDismiss()
            }
            if (canSaveMemory) {
                StudioPillButton("存为记忆", modifier = Modifier.weight(1f)) {
                    onDismiss()
                    onSaveMemory(text)
                }
            }
        }
    }
}

/** Context window, excerpts toggle, and per-turn PIN/EXCLUDE control dialog. */
@Composable
fun ContextControlDialog(
    snapshot: PortaSnapshot,
    onSetExtended: (Boolean) -> Unit,
    onSetExtracts: (Boolean) -> Unit,
    onMarkTurn: (Int, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val turns = remember(snapshot.messages) { snapshot.messages.chunked(2) }
    StudioDialog(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("上下文发送范围", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            StudioIconButton(Icons.Rounded.Close, "关闭", onDismiss, size = 34.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "默认携带最近 10 轮（预算 96 KiB）。扩展后最多携带 64 轮，可能增加模型用量。",
            color = colors.subText,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(12.dp))
        LinkedCardGroup {
            LinkedSwitchRow(
                title = "扩展至 64 轮上下文",
                summary = "仅对当前对话生效，切模型保留",
                checked = snapshot.extended,
                shape = linkedCardShape(0, 2),
                onCheckedChange = onSetExtended,
            )
            LinkedSwitchRow(
                title = "附带被舍弃轮次短摘",
                summary = "最多保留 8 轮简短原文摘要（上限 4 KiB）",
                checked = snapshot.extract,
                enabled = !snapshot.isTemporary,
                shape = linkedCardShape(1, 2),
                onCheckedChange = onSetExtracts,
            )
        }
        if (turns.isNotEmpty() && !snapshot.isTemporary) {
            Spacer(Modifier.height(14.dp))
            Text("逐轮上下文标记", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                turns.forEachIndexed { turnIdx, pair ->
                    val q = pair.firstOrNull()?.content.orEmpty().replace('\n', ' ').take(28)
                    val mode = snapshot.pins[turnIdx] ?: "NORMAL"
                    LinkedCard(shape = RoundedCornerShape(12.dp), padding = PaddingValues(10.dp)) {
                        Column {
                            Text("第 ${turnIdx + 1} 轮 · $q", color = colors.text, fontSize = 12.5.sp, maxLines = 1)
                            Spacer(Modifier.height(6.dp))
                            PortaSlidingSegment(
                                options = listOf("NORMAL" to "默认", "PIN" to "固定", "EXCLUDE" to "排除"),
                                selected = mode,
                                compact = true,
                                onSelect = { onMarkTurn(turnIdx, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Document excerpt selector for DraftInputs preview pages. */
@Composable
fun DocumentPreviewDialog(
    pages: List<String>,
    onInsert: (page: Int, start: Int, end: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var pageIdx by remember(pages) { mutableIntStateOf(0) }
    val safeIdx = pageIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentText = pages.getOrElse(safeIdx) { "" }

    StudioDialog(onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("插入文档摘录", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            StudioBadge("第 ${safeIdx + 1}/${pages.size} 页", colors.accent, colors.accentSoft)
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.panelHi)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(currentText, color = colors.textBody, fontSize = 13.5.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (pages.size > 1) {
                StudioPillButton("上一页", primary = false, enabled = safeIdx > 0) { pageIdx = (safeIdx - 1).coerceAtLeast(0) }
                StudioPillButton("下一页", primary = false, enabled = safeIdx < pages.lastIndex) { pageIdx = (safeIdx + 1).coerceAtMost(pages.lastIndex) }
            }
            StudioPillButton("插入本页到草稿", enabled = currentText.isNotEmpty(), modifier = Modifier.weight(1f)) {
                onInsert(safeIdx, 0, currentText.length)
                onDismiss()
            }
        }
    }
}

@Composable
private fun SmallViewerPill(label: String, accent: Boolean = false, onClick: () -> Unit) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (accent) colors.accent else colors.panel)
            .clickable { PortaHaptics.tick(view); onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            color = if (accent) colors.onAccent else colors.text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
