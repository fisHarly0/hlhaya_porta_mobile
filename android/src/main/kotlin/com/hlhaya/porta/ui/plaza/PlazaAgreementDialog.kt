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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                .padding(horizontal = 18.dp, vertical = 28.dp)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.panel)
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("服务条款与免责声明", color = colors.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (agreement.updatedAt.isNotBlank()) {
                    StudioBadge(agreement.updatedAt, colors.copperText, colors.copperSoft)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (forLogin) "站点要求每次主动登录前完整阅读并同意当前版本条款。" else "当前站点公示条款全文。",
                color = colors.subText,
                fontSize = 12.sp,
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
                    Text(doc.title, color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    doc.content.lines().forEach { rawLine ->
                        val line = rawLine.trim()
                        when {
                            line.isEmpty() -> Spacer(Modifier.height(2.dp))
                            line.startsWith("## ") -> Text(
                                line.removePrefix("## ").trim(),
                                color = colors.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            else -> Text(
                                text = formatInlineBold(line, colors.text),
                                color = colors.subText,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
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
                    fontSize = 12.sp,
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
    val view = LocalView.current
    var newKeyName by remember { mutableStateOf("Porta Mobile") }
    var selectedGroupId by remember(groups) { mutableLongStateOf(groups.firstOrNull()?.id ?: 0L) }

    StudioDialog(onDismiss = onDismiss) {
        Text("新建 Porta 专用通道", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("将在你的 hlhaya 账号下创建一个绑定该分组的专用 API Key 并立即连接。", color = colors.subText, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(14.dp))
        Text("绑定分组", color = colors.subText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { g ->
                val picked = g.id == selectedGroupId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .portaSheen(picked)
                        .background(if (picked) colors.accent else colors.panelHi)
                        .clickable { PortaHaptics.tick(view); selectedGroupId = g.id }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(g.name, color = if (picked) colors.onAccent else colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        String.format(Locale.US, "%.2fx", g.rateMultiplier),
                        color = if (picked) colors.onAccent.copy(alpha = 0.86f) else colors.copperText,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("通道备注名", color = colors.subText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
