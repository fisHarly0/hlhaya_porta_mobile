package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.AvailableGroupItem
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.LoginAgreementState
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
    val shapes = LocalPortaShapes.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var hasReadAll by remember(agreement.revision) { mutableStateOf(false) }
    val atBottom by remember {
        derivedStateOf {
            scroll.maxValue == 0 || (scroll.maxValue < Int.MAX_VALUE && scroll.value >= scroll.maxValue - 64)
        }
    }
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
                .clip(shapes.xl)
                .background(colors.surface)
                .border(1.dp, colors.outline, shapes.xl)
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("服务条款与免责声明", color = colors.text, style = PortaType.titleLarge)
                if (agreement.updatedAt.isNotBlank()) {
                    StudioBadge(agreement.updatedAt, colors.textSecondary, colors.surfaceContainer)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (forLogin) "站点要求每次主动登录前完整阅读并同意当前版本条款。" else "当前站点公示条款全文。",
                color = colors.textSecondary,
                style = PortaType.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(shapes.m)
                    .background(colors.surfaceContainer)
                    .verticalScroll(scroll)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                agreement.documents.forEach { doc ->
                    Text(doc.title, color = colors.text, style = PortaType.titleMedium)
                    doc.content.lines().forEach { rawLine ->
                        val line = rawLine.trim()
                        when {
                            line.isEmpty() -> Spacer(Modifier.height(2.dp))
                            line.startsWith("## ") -> Text(
                                line.removePrefix("## ").trim(),
                                color = colors.text,
                                style = PortaType.labelLarge,
                            )
                            else -> Text(
                                text = formatInlineBold(line, colors.text),
                                color = colors.textSecondary,
                                style = PortaType.bodySmall,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (forLogin && !hasReadAll) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "请滑动阅读完整条款后点击同意",
                        color = colors.warning,
                        style = PortaType.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "滑到底部 ↓",
                        color = colors.primary,
                        style = PortaType.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(shapes.button)
                            .clickable {
                                scope.launch {
                                    if (scroll.maxValue < Int.MAX_VALUE) scroll.animateScrollTo(scroll.maxValue)
                                    hasReadAll = true
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PortaButton(
                    text = if (forLogin) "取消" else "关闭",
                    variant = PortaButtonVariant.OUTLINED,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss,
                )
                if (forLogin) {
                    PortaButton(
                        text = "同意并登录",
                        loading = busy,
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

    PortaBottomSheet(onDismiss = onDismiss, title = "新建专用通道") {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(
                "在你的 hlhaya 账号下创建一个绑定该分组的专用 API Key 并立即连接。",
                color = colors.textSecondary,
                style = PortaType.bodySmall,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("绑定分组", color = colors.textSecondary, style = PortaType.labelMedium)
                Text(
                    text = selectedChoice?.let { "已选：${it.name} (${it.rateText})" } ?: "未选择",
                    color = if (selectedChoice != null) colors.primary else colors.textTertiary,
                    style = PortaType.bodySmall,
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
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                ExpandableGroupFamilyPicker(
                    items = choices,
                    selectedGroupId = selectedGroupId,
                    onSelect = { selectedGroupId = it },
                    startCollapsedWhenMultiple = true,
                )
            }
            Spacer(Modifier.height(14.dp))
            StudioTextField(
                value = newKeyName,
                onValueChange = { newKeyName = it.take(40) },
                label = "通道备注名",
                placeholder = "Porta Mobile",
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PortaButton(
                    text = "取消",
                    variant = PortaButtonVariant.OUTLINED,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss,
                )
                PortaButton(
                    text = "创建并连接",
                    loading = busy,
                    enabled = selectedGroupId > 0L && !busy,
                    modifier = Modifier.weight(1.3f),
                    onClick = { onCreate(newKeyName.ifBlank { "Porta Mobile" }, selectedGroupId) },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
