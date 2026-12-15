package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.copyPlainText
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MsgBlock.Heading -> {
                    val sz = when (block.level) {
                        1 -> 19.sp
                        2 -> 17.sp
                        else -> 15.5.sp
                    }
                    Text(
                        text = buildInlineStyled(block.text, colors),
                        color = colors.text,
                        fontSize = sz,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (sz.value + 7).sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                is MsgBlock.Paragraph -> {
                    Text(
                        text = buildInlineStyled(block.text, colors),
                        color = colors.textBody,
                        fontSize = 15.5.sp,
                        lineHeight = 24.5.sp,
                    )
                }
                is MsgBlock.Bullet -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = block.prefix,
                            color = colors.accent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 24.sp,
                        )
                        Text(
                            text = buildInlineStyled(block.text, colors),
                            color = colors.textBody,
                            fontSize = 15.5.sp,
                            lineHeight = 24.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MsgBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.panel)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .heightIn(min = 20.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent.copy(alpha = 0.7f)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = buildInlineStyled(block.text, colors),
                            color = colors.subText,
                            fontSize = 14.5.sp,
                            lineHeight = 22.sp,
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
                    color = colors.subText.copy(alpha = 0.16f),
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CodeFenceCard(
    lang: String,
    code: String,
    onExpand: () -> Unit,
    onCopy: () -> Unit,
) {
    val colors = LocalPortaColors.current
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
    val styled = remember(lang, code, colors.isDark) { highlightCode(lang, code, colors) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.panelHi),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panel.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = lang.ifBlank { "code" }.lowercase(),
                color = colors.subText,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (wrap) "代码横向滚动" else "代码自动换行",
                    color = colors.subText,
                    fontSize = 11.5.sp,
                    modifier = Modifier.clickable { PortaHaptics.tick(view); wrap = !wrap },
                )
                Icon(
                    Icons.Rounded.OpenInFull,
                    contentDescription = "全屏查看代码",
                    tint = colors.subText,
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
                        tint = if (copied) colors.accent else colors.subText,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        if (copied) "已复制" else "复制代码",
                        color = if (copied) colors.accent else colors.subText,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (wrap) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = styled,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 19.5.sp,
                color = colors.text,
            )
        }
    }
}

@Composable
private fun MathCard(raw: String, pending: Boolean, onCopy: () -> Unit) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val pretty = remember(raw) { formatLatexReadable(raw) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.panel)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (pending) "正在排版公式" else "公式",
                color = colors.subText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "复制公式",
                color = colors.accent,
                fontSize = 11.5.sp,
                modifier = Modifier.clickable {
                    copyPlainText(context, raw)
                    PortaHaptics.confirm(view)
                    onCopy()
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Text(
                text = pretty.ifBlank { raw },
                color = colors.text,
                fontFamily = FontFamily.Serif,
                fontSize = 16.sp,
                lineHeight = 24.sp,
            )
        }
    }
}

@Composable
private fun TableCard(headers: List<String>, rows: List<List<String>>) {
    val colors = LocalPortaColors.current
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
                .clip(RoundedCornerShape(16.dp))
                .background(colors.panel),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.panelHi.copy(alpha = 0.7f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (c in 0 until cols) {
                    Text(
                        text = headers.getOrNull(c).orEmpty(),
                        color = colors.text,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(weights[c]),
                    )
                }
            }
            rows.forEachIndexed { rIdx, r ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (rIdx % 2 == 1) colors.panelHi.copy(alpha = 0.28f) else colors.panel)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (c in 0 until cols) {
                        Text(
                            text = buildInlineStyled(r.getOrNull(c).orEmpty(), colors),
                            color = colors.textBody,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(weights[c]),
                        )
                    }
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.panel)
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    headers.forEach { h ->
                        Text(h, color = colors.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.widthIn(min = 82.dp, max = 180.dp))
                    }
                }
                HorizontalDivider(color = colors.subText.copy(alpha = 0.16f), thickness = 1.dp)
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        r.forEach { cell ->
                            Text(buildInlineStyled(cell, colors), color = colors.textBody, fontSize = 12.5.sp, modifier = Modifier.widthIn(min = 82.dp, max = 180.dp))
                        }
                    }
                }
            }
        }
    }
}
