package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.portaSheen
import com.hlhaya.porta.ui.theme.AvailableGroupItem
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LoginAgreementState
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import java.util.Locale

@Composable
internal fun LoginAgreementDialog(
    agreement: LoginAgreementState,
    forLogin: Boolean,
    busy: Boolean,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val scroll = rememberScrollState()
    var hasReadAll by remember(agreement.revision) { mutableStateOf(false) }
    val atBottom by remember { derivedStateOf { !scroll.canScrollForward } }
    LaunchedEffect(atBottom) { if (atBottom) hasReadAll = true }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space6)
                .fillMaxHeight(0.84f)
                .clip(PortaSpacing.shapeL)
                .background(colors.panel)
                .padding(PortaSpacing.space4),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("服务条款与免责声明", color = colors.text, style = PortaType.title)
                if (agreement.updatedAt.isNotBlank()) {
                    StudioBadge(agreement.updatedAt, colors.copperText, colors.copperSoft)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (forLogin) "站点要求每次主动登录前完整阅读并同意当前版本条款。" else "当前站点公示条款全文。",
                color = colors.subText,
                style = PortaType.caption,
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.bg)
                    .verticalScroll(scroll)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                agreement.documents.forEach { doc ->
                    Text(doc.title, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                    doc.content.lines().forEach { rawLine ->
                        val line = rawLine.trim()
                        when {
                            line.isEmpty() -> Spacer(Modifier.height(2.dp))
                            line.startsWith("## ") -> Text(
                                line.removePrefix("## ").trim(),
                                color = colors.text,
                                style = PortaType.label,
                                fontWeight = FontWeight.SemiBold,
                            )
                            else -> Text(
                                text = formatInlineBold(line, colors.text),
                                color = colors.subText,
                                style = PortaType.caption,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (forLogin && !hasReadAll) {
                Text(
                    "请向下滑动阅读完整条款后点击同意",
                    color = colors.copperText,
                    style = PortaType.caption,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton(if (forLogin) "取消" else "关闭", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
                if (forLogin) {
                    StudioPillButton(
                        text = if (busy) "正在提交…" else "同意并登录",
                        enabled = hasReadAll && !busy,
                        modifier = Modifier.weight(1.5f),
                        onClick = onAccept,
                    )
                }
            }
        }
    }
}

private fun formatInlineBold(line: String, strongColor: Color) = buildAnnotatedString {
    var cursor = 0
    while (cursor < line.length) {
        val open = line.indexOf("**", cursor)
        if (open < 0) { append(line.substring(cursor)); break }
        val close = line.indexOf("**", open + 2)
        if (close < 0) { append(line.substring(cursor)); break }
        if (open > cursor) append(line.substring(cursor, open))
        withStyle(SpanStyle(color = strongColor, fontWeight = FontWeight.SemiBold)) {
            append(line.substring(open + 2, close))
        }
        cursor = close + 2
    }
}

@Composable
internal fun CreateChannelKeyDialog(
    groups: List<AvailableGroupItem>,
    busy: Boolean,
    onCreate: (String, Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var newKeyName by remember { mutableStateOf("Porta Mobile") }
    val choices = remember(groups) {
        groups.map { g ->
            GroupChoiceItem(
                id = g.id,
                name = g.name,
                platform = g.platform,
                rateText = String.format(Locale.US, "%.2fx", g.rateMultiplier),
                rateSort = g.rateMultiplier,
                family = ApiGroupCatalog.classify(g.name, g.platform),
            )
        }
    }
    var selectedGroupId by remember(groups) {
        mutableLongStateOf(if (groups.size == 1) groups[0].id else 0L)
    }
    val selectedChoice = remember(choices, selectedGroupId) {
        choices.firstOrNull { it.id == selectedGroupId }
    }

    StudioDialog(onDismiss = onDismiss) {
        Text("新建 Porta 专用通道", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text("将在你的 hlhaya 账号下创建一个绑定该分组的专用 API Key 并立即连接。", color = colors.subText, style = PortaType.caption)
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("绑定分组", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
            Text(
                text = selectedChoice?.let { "已选：${it.name} (${it.rateText})" } ?: "点分类展开选择",
                color = if (selectedChoice != null) colors.accent else colors.subText,
                style = PortaType.micro,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            ExpandableGroupFamilyPicker(
                items = choices,
                selectedGroupId = selectedGroupId,
                onSelect = { selectedGroupId = it },
                startCollapsedWhenMultiple = true,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("通道备注名", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        StudioTextField(value = newKeyName, onValueChange = { newKeyName = it.take(40) }, placeholder = "Porta Mobile")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton(
                text = if (busy) "正在创建…" else "创建并连接",
                enabled = selectedGroupId > 0L && !busy,
                modifier = Modifier.weight(1.3f),
            ) { onCreate(newKeyName.ifBlank { "Porta Mobile" }, selectedGroupId) }
        }
    }
}
