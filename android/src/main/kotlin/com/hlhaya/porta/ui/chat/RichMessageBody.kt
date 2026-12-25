package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.hlhaya.porta.ui.components.portaHorizontalScrollGuard
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.tnum
import kotlinx.coroutines.delay

@Composable
fun RichMessageBody(
    markdown: String,
    streaming: Boolean,
    onOpenCodeViewer: (lang: String, code: String) -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val blocks = remember(markdown, streaming) { parseMarkdownBlocks(markdown, streaming) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MsgBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> PortaType.titleLarge
                        2 -> PortaType.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        else -> PortaType.titleMedium
                    }
                    Text(
                        text = buildInlineStyled(block.text, colors),
                        color = colors.text,
                        style = headingStyle,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                is MsgBlock.Paragraph -> {
                    Text(
                        text = buildInlineStyled(block.text, colors),
                        color = colors.text,
                        style = PortaType.bodyLarge,
                    )
                }
                is MsgBlock.Bullet -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = block.prefix,
                            color = colors.textSecondary,
                            style = PortaType.bodyLarge.tnum(),
                        )
                        Text(
                            text = buildInlineStyled(block.text, colors),
                            color = colors.text,
                            style = PortaType.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MsgBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(colors.outlineStrong),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = buildInlineStyled(block.text, colors),
                            color = colors.textSecondary,
                            style = PortaType.bodyLarge,
                        )
                    }
                }
                is MsgBlock.Code -> CodeFenceCard(
                    lang = block.lang,
                    code = block.code,
                    onExpand = { onOpenCodeViewer(block.lang, block.code) },
                    onCopy = { onCopyFeedback("已复制代码") },
                )
                is MsgBlock.Math -> MathCard(
                    raw = block.raw,
                    pending = block.pending,
                    onCopy = { onCopyFeedback("已复制公式") },
                )
                is MsgBlock.Table -> TableCard(block.headers, block.rows)
                MsgBlock.Rule -> HorizontalDivider(
                    color = colors.outline,
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * Code block (DESIGN.md §7.2):
 * `codeBg` background, `s` (10dp) corners, 36dp top bar (`labelMedium` language + copy), 13sp monospace body.
 */
@Composable
private fun CodeFenceCard(
    lang: String,
    code: String,
    onExpand: () -> Unit,
    onCopy: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    var wrap by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1400)
            copied = false
        }
    }
    val styled = remember(lang, code, colors) { highlightCode(lang, code, colors) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.s)
            .background(colors.codeBg)
            .border(1.dp, colors.outline, shapes.s),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .background(colors.surfaceContainer)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = lang.ifBlank { "代码" }.lowercase(),
                color = colors.textSecondary,
                style = PortaType.labelMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (wrap) "代码横向滚动" else "代码自动换行",
                    color = colors.textSecondary,
                    style = PortaType.labelMedium,
                    modifier = Modifier.clickable { PortaHaptics.tick(view); wrap = !wrap },
                )
                Icon(
                    Icons.Rounded.OpenInFull,
                    contentDescription = "全屏查看代码",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(15.dp).clickable { PortaHaptics.tick(view); onExpand() },
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        copyPlainText(context, code)
                        PortaHaptics.confirm(view)
                        copied = true
                        onCopy()
                    },
                ) {
                    Icon(
                        if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "复制代码",
                        tint = if (copied) colors.primary else colors.textSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (copied) "已复制" else "复制代码",
                        color = if (copied) colors.primary else colors.textSecondary,
                        style = PortaType.labelMedium,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.outline)
        val codeScroll = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (wrap) Modifier else Modifier.portaHorizontalScrollGuard(codeScroll).horizontalScroll(codeScroll))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = styled,
                style = PortaType.code,
                color = colors.codeText,
            )
        }
    }
}

@Composable
private fun MathCard(raw: String, pending: Boolean, onCopy: () -> Unit) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    val pretty = remember(raw) { formatLatexReadable(raw) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.s)
            .background(colors.codeBg)
            .border(1.dp, colors.outline, shapes.s)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (pending) "正在排版公式" else "公式",
                color = colors.textSecondary,
                style = PortaType.labelMedium,
            )
            Text(
                text = "复制公式",
                color = colors.primary,
                style = PortaType.labelMedium,
                modifier = Modifier.clickable {
                    copyPlainText(context, raw)
                    PortaHaptics.confirm(view)
                    onCopy()
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        val mathScroll = rememberScrollState()
        Box(Modifier.fillMaxWidth().portaHorizontalScrollGuard(mathScroll).horizontalScroll(mathScroll)) {
            Text(
                text = pretty.ifBlank { raw },
                color = colors.text,
                style = PortaType.bodyLarge.copy(fontFamily = FontFamily.Serif),
            )
        }
    }
}

@Composable
private fun TableCard(headers: List<String>, rows: List<List<String>>) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val cols = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
    if (cols <= 4) {
        val weights = remember(headers, rows, cols) {
            List(cols) { c ->
                val maxLen = maxOf(
                    headers.getOrNull(c)?.length ?: 0,
                    rows.maxOfOrNull { it.getOrNull(c)?.length ?: 0 } ?: 0,
                )
                when {
                    maxLen >= 9 -> 1.85f
                    maxLen >= 5 -> 1.15f
                    else -> 0.82f
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.s)
                .background(colors.surface)
                .border(1.dp, colors.outline, shapes.s),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (c in 0 until cols) {
                    Text(
                        text = headers.getOrNull(c).orEmpty(),
                        color = colors.text,
                        style = PortaType.labelLarge,
                        modifier = Modifier.weight(weights[c]),
                    )
                }
            }
            rows.forEachIndexed { rIdx, r ->
                HorizontalDivider(thickness = 1.dp, color = colors.outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (rIdx % 2 == 1) colors.surfaceContainer.copy(alpha = 0.45f) else colors.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (c in 0 until cols) {
                        Text(
                            text = buildInlineStyled(r.getOrNull(c).orEmpty(), colors),
                            color = colors.text,
                            style = PortaType.bodyMedium,
                            modifier = Modifier.weight(weights[c]),
                        )
                    }
                }
            }
        }
    } else {
        val tableScroll = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.s)
                .background(colors.surface)
                .border(1.dp, colors.outline, shapes.s)
                .portaHorizontalScrollGuard(tableScroll)
                .horizontalScroll(tableScroll)
                .padding(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    headers.forEach { h ->
                        Text(h, color = colors.text, style = PortaType.labelLarge, modifier = Modifier.widthIn(min = 82.dp, max = 180.dp))
                    }
                }
                HorizontalDivider(color = colors.outline, thickness = 1.dp)
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        r.forEach { cell ->
                            Text(buildInlineStyled(cell, colors), color = colors.text, style = PortaType.bodyMedium, modifier = Modifier.widthIn(min = 82.dp, max = 180.dp))
                        }
                    }
                }
            }
        }
    }
}
