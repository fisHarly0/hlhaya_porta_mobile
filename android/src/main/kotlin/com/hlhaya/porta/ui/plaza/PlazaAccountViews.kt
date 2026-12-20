package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.HexMark
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.MonoTag
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.personal.RedeemCodeDialog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import java.util.Locale

@Composable
internal fun NativeLoginSection(
    snapshot: PortaSnapshot,
    controller: PortaController,
) {
    val colors = LocalPortaColors.current
    val account = snapshot.account
    var authTab by remember { mutableIntStateOf(0) } // 0=账号登录, 1=注册账号, 2=个人密钥
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var totpCode by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var showAgreementModal by remember { mutableStateOf(false) }
    var agreementAction by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var awaitingAgreementPrompt by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { password = "" } }
    LaunchedEffect(Unit) {
        if (!account.agreement.loaded) controller.loadLoginAgreement()
    }
    LaunchedEffect(snapshot.isOfficial, account.signedIn, snapshot.groups.isNotEmpty()) {
        if (snapshot.isOfficial || account.signedIn || snapshot.groups.isNotEmpty()) password = ""
    }
    LaunchedEffect(account.agreement.enabled, account.agreement.revision, snapshot.event) {
        if (awaitingAgreementPrompt && account.agreement.enabled && account.agreement.documents.isNotEmpty() && snapshot.event.contains("条款")) {
            awaitingAgreementPrompt = false
            agreementAction = { rev ->
                awaitingAgreementPrompt = true
                controller.loginAccount(email.trim(), password, rev)
            }
            showAgreementModal = true
        }
    }

    // Brand hero banner
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PortaMarkStatic(modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            if (authTab == 1) "注册 hlhaya 账号" else "登录 hlhaya 账号",
            color = colors.text,
            style = PortaType.title,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (authTab == 1) "邮箱注册即自动登录，同步云端余额与模型目录" else "应用内原生登录，免建密钥直连官方模型广场",
            color = colors.subText,
            style = PortaType.caption,
        )
    }

    Spacer(Modifier.height(6.dp))

    if (account.requires2FA) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.panel)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.VerifiedUser, null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Text("两步验证（2FA）", color = colors.text, style = PortaType.body, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "账号 ${account.maskedEmail.ifBlank { "hlhaya" }} 已启用两步验证，请输入验证器中的 6 位动态验证码。",
                color = colors.subText,
                style = PortaType.caption,
            )
            Spacer(Modifier.height(14.dp))
            StudioTextField(
                value = totpCode,
                onValueChange = { next -> totpCode = next.filter { it.isDigit() }.take(6) },
                placeholder = "输入 6 位动态验证码",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton(
                    text = "返回",
                    primary = false,
                    enabled = !snapshot.busy,
                    modifier = Modifier.weight(1f),
                ) {
                    totpCode = ""
                    controller.cancelAccount2FA()
                }
                StudioPillButton(
                    text = if (snapshot.busy) "正在验证…" else "验证并登录",
                    enabled = totpCode.length == 6 && !snapshot.busy,
                    modifier = Modifier.weight(1.5f),
                ) {
                    val code = totpCode
                    totpCode = ""
                    controller.verifyAccount2FA(code)
                }
            }
        }
        return
    }

    PortaSlidingSegment(
        options = listOf(0 to "账号密码登录", 1 to "注册账号", 2 to "个人密钥登录"),
        selected = authTab,
        compact = true,
        onSelect = { authTab = it },
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(12.dp))

    when (authTab) {
        0 -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.panel)
                    .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                    .padding(20.dp),
            ) {
                Text("邮箱", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                StudioTextField(
                    value = email,
                    onValueChange = { email = it },
                    placeholder = "name@example.com",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                )
                Spacer(Modifier.height(14.dp))
                Text("密码", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioTextField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "输入 hlhaya 账号密码",
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        modifier = Modifier.weight(1f),
                    )
                    StudioIconButton(
                        icon = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                        onClick = { showPassword = !showPassword },
                        containerColor = colors.panelHi,
                        size = 44.dp,
                    )
                }
                Spacer(Modifier.height(18.dp))
                StudioPillButton(
                    text = if (snapshot.busy) "正在登录…" else "登录 hlhaya",
                    enabled = email.isNotBlank() && password.isNotEmpty() && !snapshot.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val em = email.trim()
                    if (!em.contains("@")) {
                        controller.toast("请输入有效的邮箱地址。")
                    } else if (account.agreement.enabled && account.agreement.documents.isNotEmpty()) {
                        agreementAction = { rev ->
                            awaitingAgreementPrompt = true
                            controller.loginAccount(em, password, rev)
                        }
                        showAgreementModal = true
                    } else {
                        awaitingAgreementPrompt = true
                        controller.loginAccount(em, password, "")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "会话令牌经 Android Keystore 硬件加密保存，重启应用自动保持登录；明文密码绝不落盘。",
                    color = colors.subText,
                    style = PortaType.caption,
                )
                if (account.agreement.enabled && account.agreement.documents.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "查看登录服务条款与免责声明（${account.agreement.updatedAt.ifBlank { "最新" }}）",
                        color = colors.accent,
                        style = PortaType.caption,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable {
                            agreementAction = null
                            showAgreementModal = true
                        },
                    )
                }
            }
        }
        1 -> {
            RegisterFormCard(
                snapshot = snapshot,
                controller = controller,
                onRequestAgreement = { onAccepted ->
                    agreementAction = onAccepted
                    showAgreementModal = true
                },
                onViewAgreement = {
                    agreementAction = null
                    showAgreementModal = true
                },
            )
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.panel)
                    .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Key, null, tint = colors.accent, modifier = Modifier.size(19.dp))
                    Text("直接粘贴个人密钥", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "如果你已在网站创建过 API Key，可直接在此粘贴 sk-... 密钥，无需登录密码即可拉取模型目录、实时余额与 90 天用量。",
                    color = colors.subText,
                    style = PortaType.caption,
                )
                Spacer(Modifier.height(12.dp))
                StudioTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    placeholder = "输入 hlhaya API Key（sk-...）",
                    visualTransformation = PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(14.dp))
                StudioPillButton(
                    text = if (snapshot.busy) "正在连接…" else "使用密钥连接",
                    enabled = apiKey.isNotBlank() && !snapshot.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val submitted = apiKey.trim()
                    apiKey = ""
                    controller.connectOfficial(submitted)
                }
            }
        }
    }

    if (showAgreementModal && account.agreement.documents.isNotEmpty()) {
        LoginAgreementDialog(
            agreement = account.agreement,
            forLogin = agreementAction != null,
            busy = snapshot.busy,
            onAccept = {
                showAgreementModal = false
                agreementAction?.invoke(account.agreement.revision)
            },
            onDismiss = {
                awaitingAgreementPrompt = false
                showAgreementModal = false
            },
        )
    }
}

@Composable
internal fun AccountKeysManagerSection(
    snapshot: PortaSnapshot,
    balanceHeadline: String,
    controller: PortaController,
    onConnected: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val account = snapshot.account
    val isOfficialConnected = snapshot.isOfficial
    val busy = snapshot.busy
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRedeemDialog by remember { mutableStateOf(false) }

    AccountWalletCard(
        snapshot = snapshot,
        balanceHeadline = balanceHeadline,
        onRefresh = { controller.refresh() },
        onLogout = { controller.logout() },
    ) {
        StudioPillButton(
            text = "兑换码充值",
            primary = true,
            enabled = !busy,
            modifier = Modifier.weight(1f),
        ) { showRedeemDialog = true }
        if (isOfficialConnected) {
            StudioTextButton(
                text = "选择模型",
                enabled = !busy,
                onClick = onConnected,
            )
        }
    }

    GroupSectionHeader(
        title = if (account.keys.isNotEmpty()) "连接通道（${account.keys.size}）" else "创建首个连接通道",
        terminalTag = if (account.keys.isNotEmpty()) "CHANNELS (${account.keys.size})" else "NEW CHANNEL",
    )
    if (account.keys.isNotEmpty()) {
        Text(
            text = "同账号下切换通道或模型均会自动保留全部历史记录与当前上下文。",
            color = colors.subText,
            style = PortaType.caption,
            modifier = Modifier.padding(start = PortaSpacing.space1, bottom = PortaSpacing.space2),
        )
    }

    if (account.keys.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PortaSpacing.shapeL)
                .background(colors.panel)
                .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
                .padding(PortaSpacing.space4),
        ) {
            Text(
                "当前账号下还没有启用中的调用密钥。选一个分组，一键创建 Porta 专用通道即可开始对话。",
                color = colors.subText,
                style = PortaType.caption,
            )
            if (account.availableGroups.isNotEmpty()) {
                Spacer(Modifier.height(PortaSpacing.space4))
                StudioPillButton(
                    text = "选择分组并创建通道",
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { showCreateDialog = true }
            }
        }
    } else {
        LinkedGroup {
            account.keys.forEachIndexed { idx, key ->
                val active = key.active && isOfficialConnected
                val rowSrc = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .clickable(
                            enabled = !busy,
                            interactionSource = rowSrc,
                            indication = PortaLiquidIndication(colors.isDark),
                            role = Role.Button,
                        ) {
                            PortaHaptics.tick(view)
                            controller.useAccountKey(key.id)
                            if (active) onConnected()
                        }
                        .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = PortaSpacing.space3)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2)) {
                            Text(
                                text = key.groupName.ifBlank { "默认分组" },
                                color = if (active) colors.accent else colors.text,
                                style = PortaType.label,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            MonoTag(
                                text = String.format(Locale.US, "%.2fx", key.rateMultiplier),
                                fg = colors.copperText,
                                bg = colors.copperSoft,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = key.name.ifBlank { "密钥 #${key.id}" },
                            color = colors.subText,
                            style = PortaType.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = key.masked,
                            color = colors.textMono.copy(alpha = 0.72f),
                            style = PortaType.mono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (active) {
                        HexMark(size = 20.dp, color = colors.accent, checked = true)
                    } else {
                        Icon(Icons.Rounded.ChevronRight, null, tint = colors.subText.copy(alpha = 0.55f), modifier = Modifier.size(18.dp))
                    }
                }
                if (idx < account.keys.lastIndex) {
                    GroupDivider(hasIcon = false)
                }
            }
        }

        if (account.availableGroups.isNotEmpty()) {
            Spacer(Modifier.height(PortaSpacing.space3))
            StudioTextButton(
                text = "新建分组专用通道",
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { showCreateDialog = true }
        }
    }

    if (showCreateDialog && account.availableGroups.isNotEmpty()) {
        CreateChannelKeyDialog(
            groups = account.availableGroups,
            busy = busy,
            onCreate = { name, gid ->
                showCreateDialog = false
                controller.createAccountKey(name, gid)
            },
            onDismiss = { showCreateDialog = false },
        )
    }
    if (showRedeemDialog) {
        RedeemCodeDialog(
            busy = busy,
            onRedeem = { controller.redeemCode(it) },
            onDismiss = { showRedeemDialog = false },
        )
    }
}
