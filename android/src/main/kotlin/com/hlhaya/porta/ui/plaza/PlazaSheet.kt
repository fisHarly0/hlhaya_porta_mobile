package com.hlhaya.porta.ui.plaza

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.*
import com.hlhaya.porta.ui.personal.RedeemCodeDialog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PlazaGroup
import com.hlhaya.porta.ui.theme.PlazaModel
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum

@Composable
fun PlazaSheet(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val account = snapshot.account
    val hasSession = snapshot.isOfficial || account.signedIn || snapshot.groups.isNotEmpty()
    val balanceHeadline = ModelCatalog.resolveBalanceHeadline(snapshot)
    val parsedBalance = remember(balanceHeadline) { ModelCatalog.parseBalance(balanceHeadline) }

    var connectedTab by remember(snapshot.isOfficial, account.signedIn, snapshot.groups.isNotEmpty()) { mutableIntStateOf(0) }
    var lastActiveKeyId by remember { mutableLongStateOf(account.activeKeyId) }
    LaunchedEffect(account.activeKeyId, snapshot.isOfficial) {
        if (snapshot.isOfficial && account.activeKeyId != 0L && account.activeKeyId != lastActiveKeyId) {
            connectedTab = 0
        }
        lastActiveKeyId = account.activeKeyId
    }
    var pendingPick by remember { mutableStateOf<Pair<PlazaGroup, PlazaModel>?>(null) }
    var showRedeemDialog by remember { mutableStateOf(false) }
    val showingAccountCard = account.signedIn && (connectedTab == 1 || (!snapshot.isOfficial && snapshot.groups.isEmpty()))

    LaunchedEffect(hasSession) {
        if (!hasSession && !account.agreement.loaded) {
            controller.loadLoginAgreement()
        } else if (account.signedIn) {
            controller.syncBalanceOnResume()
        }
    }

    val headerTitle = when {
        !hasSession -> "账号与连接"
        snapshot.groups.isNotEmpty() -> if (connectedTab == 1) "账号与余额" else "官方模型广场"
        snapshot.isOfficial -> if (connectedTab == 1) "账号与通道" else "选择模型"
        else -> "账号与通道"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(PortaTags.PLAZA)
                .background(colors.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            PortaSubPageTopBar(
                title = headerTitle,
                onBack = onDismiss,
                backIcon = Icons.Rounded.Close,
                backDescription = "关闭",
                largeTitle = false,
                trailing = {
                    if (hasSession) {
                        if (parsedBalance.available && connectedTab == 0 && (snapshot.isOfficial || snapshot.groups.isNotEmpty())) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(shapes.button)
                                    .background(colors.surface)
                                    .border(1.dp, colors.outline, shapes.button)
                                    .clickable(enabled = account.signedIn || snapshot.groups.isNotEmpty()) {
                                        PortaHaptics.tick(view)
                                        connectedTab = 1
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = parsedBalance.amount,
                                    color = colors.money,
                                    style = PortaType.labelLarge.tnum(),
                                )
                                if (parsedBalance.unit.isNotBlank()) {
                                    Text(parsedBalance.unit, color = colors.textSecondary, style = PortaType.labelSmall)
                                }
                            }
                        }
                        if (!showingAccountCard) {
                            StudioIconButton(Icons.Rounded.Refresh, "刷新目录与余额", { controller.refresh() }, size = 40.dp)
                        }
                        if (!account.signedIn) {
                            StudioIconButton(Icons.AutoMirrored.Rounded.Logout, "退出官方账号", { controller.logout() }, tint = colors.danger, size = 40.dp)
                        }
                    }
                },
            )

            AnimatedVisibility(visible = snapshot.event.isNotBlank()) {
                val isErr = snapshot.event.contains("失败") || snapshot.event.contains("不正确") ||
                    snapshot.event.contains("无法") || snapshot.event.contains("失效") ||
                    snapshot.event.contains("过期") || snapshot.event.contains("限制") ||
                    snapshot.event.contains("未完成") ||
                    snapshot.event.contains("频繁") || snapshot.event.contains("有效") ||
                    snapshot.event.contains("超时") || snapshot.event.contains("中断") ||
                    snapshot.event.contains("异常") || snapshot.event.contains("未通过") ||
                    snapshot.event.contains("不存在")
                PortaInlineNotice(
                    message = snapshot.event,
                    tone = if (isErr) PortaNoticeTone.DANGER else PortaNoticeTone.INFO,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    actionLabel = "关闭",
                    onAction = { controller.clearEvent() },
                )
            }

            if (snapshot.isOfficial && snapshot.draft.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(shapes.m)
                        .background(colors.primaryContainer)
                        .border(1.dp, colors.primary.copy(alpha = 0.35f), shapes.m)
                        .clickable { PortaHaptics.tap(view); onDismiss() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "已保留你登录前的提问 · 点此返回发送",
                        color = colors.onPrimaryContainer,
                        style = PortaType.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text("→", color = colors.onPrimaryContainer, style = PortaType.labelLarge)
                }
            }

            if (account.signedIn && (snapshot.isOfficial || snapshot.groups.isNotEmpty())) {
                PortaSlidingSegment(
                    options = listOf(
                        0 to if (snapshot.groups.isNotEmpty()) "模型广场" else "官方模型 (${snapshot.models.size})",
                        1 to if (snapshot.groups.isNotEmpty()) "账号与余额" else "账号与通道",
                    ),
                    selected = connectedTab,
                    compact = true,
                    onSelect = { connectedTab = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space2),
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    snapshot.groups.isNotEmpty() -> {
                        if (connectedTab == 1 && account.signedIn) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                AccountWalletCard(
                                    snapshot = snapshot,
                                    balanceHeadline = balanceHeadline,
                                    onRefresh = { controller.refresh() },
                                    onLogout = { controller.logout() },
                                    footerActions = {
                                        PortaButton("兑换码充值", modifier = Modifier.weight(1f)) {
                                            showRedeemDialog = true
                                        }
                                        PortaButton("模型广场", variant = PortaButtonVariant.OUTLINED, onClick = { connectedTab = 0 })
                                    },
                                )
                            }
                        } else {
                            PlazaGroupsPickerBody(
                                snapshot = snapshot,
                                onPickModel = { g, m -> pendingPick = g to m },
                            )
                        }
                    }

                    snapshot.isOfficial -> {
                        if (connectedTab == 1 && account.signedIn) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .padding(bottom = 24.dp),
                            ) {
                                AccountKeysManagerSection(
                                    snapshot = snapshot,
                                    balanceHeadline = balanceHeadline,
                                    controller = controller,
                                    onConnected = { connectedTab = 0 },
                                )
                            }
                        } else {
                            OfficialModelPickerBody(
                                snapshot = snapshot,
                                onSelectModel = { model ->
                                    controller.selectModel(model)
                                    onDismiss()
                                },
                                onSwitchChannel = if (account.signedIn) ({ connectedTab = 1 }) else null,
                            )
                        }
                    }

                    account.signedIn -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .padding(bottom = 24.dp),
                        ) {
                            AccountKeysManagerSection(
                                snapshot = snapshot,
                                balanceHeadline = balanceHeadline,
                                controller = controller,
                                onConnected = onDismiss,
                            )
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .padding(bottom = 24.dp),
                        ) {
                            NativeLoginSection(snapshot = snapshot, controller = controller)
                        }
                    }
                }
            }
        }
    }

    if (showRedeemDialog) {
        RedeemCodeDialog(
            busy = snapshot.busy,
            onRedeem = { controller.redeemCode(it) },
            onDismiss = { showRedeemDialog = false },
        )
    }
    pendingPick?.let { (group, model) ->
        val meta = remember(model.name, model.provider, model.contextWindow) {
            ModelCatalog.inspect(model.name, model.provider, model.contextWindow)
        }
        StudioDialog(onDismiss = { pendingPick = null }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VendorMark(vendor = meta.vendor, size = 32.dp)
                Column {
                    Text(meta.displayName, color = colors.text, style = PortaType.titleMedium)
                    Text("${group.name} · ${formatGroupRate(group)}", color = colors.money, style = PortaType.bodySmall, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "计费说明：${formatModelRateNote(group, model)}\n\n切换分组将保留当前对话记录与上下文，后续消息将按新分组模型计费（以站点实际结算为准）。",
                color = colors.textSecondary,
                style = PortaType.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PortaButton("取消", variant = PortaButtonVariant.OUTLINED, modifier = Modifier.weight(1f)) { pendingPick = null }
                PortaButton("确认进入", modifier = Modifier.weight(1f)) {
                    controller.selectGroup(group.id, model.name)
                    pendingPick = null
                    onDismiss()
                }
            }
        }
    }
}
