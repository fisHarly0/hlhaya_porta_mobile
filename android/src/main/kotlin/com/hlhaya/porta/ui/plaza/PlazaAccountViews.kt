package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.*
import com.hlhaya.porta.ui.personal.RedeemCodeDialog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import java.util.Locale

@Composable
internal fun NativeLoginSection(
    snapshot: PortaSnapshot,
    controller: PortaController,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val account = snapshot.account
    var authTab by remember { mutableIntStateOf(0) } // 0=账号登录, 1=注册, 2=个人密钥
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var totpCode by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var showAgreementModal by remember { mutableStateOf(false) }
    var acceptedRevision by remember { mutableStateOf("") }
    var agreementAction by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var awaitingAgreementPrompt by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { password = "" } }
    LaunchedEffect(Unit) {
        if (!account.agreement.loaded) controller.loadLoginAgreement()
    }
    LaunchedEffect(snapshot.isOfficial, account.signedIn, snapshot.groups.isNotEmpty()) {
        if (snapshot.isOfficial || account.signedIn || snapshot.groups.isNotEmpty()) password = ""
    }
    LaunchedEffect(account.agreement.enabled, account.agreement.revision, snapshot.event, snapshot.accountBusy) {
        if (awaitingAgreementPrompt && account.agreement.enabled && account.agreement.documents.isNotEmpty() && snapshot.event.contains("条款")) {
                    awaitingAgreementPrompt = false
                    if (snapshot.event.contains("条款")) controller.clearEvent()
                    agreementAction = { rev ->
                        acceptedRevision = rev
                        awaitingAgreementPrompt = true
                        controller.loginAccount(email.trim(), password, rev)
                    }
                    showAgreementModal = true
        } else if (awaitingAgreementPrompt && !snapshot.accountBusy && !showAgreementModal && !snapshot.event.contains("条款")) {
            awaitingAgreementPrompt = false
        }
    }

    val cardMod = Modifier
        .fillMaxWidth()
        .clip(shapes.l)
        .background(colors.surface)
        .then(if (colors.groupBorder.alpha > 0f) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier)
        .padding(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PortaMarkStatic(modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            if (authTab == 1) "注册 hlhaya" else "登录 hlhaya",
            color = colors.text,
            style = PortaType.titleLarge,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (authTab == 1) "邮箱注册即自动登录，同步云端余额与模型目录" else "应用内原生登录，免建密钥直连官方模型广场",
            color = colors.textSecondary,
            style = PortaType.bodySmall,
        )
    }

    Spacer(Modifier.height(6.dp))

    if (account.requires2FA) {
        Column(modifier = cardMod) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.VerifiedUser, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                Text("两步验证（2FA）", color = colors.text, style = PortaType.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "账号 ${account.maskedEmail.ifBlank { "hlhaya" }} 已启用两步验证，请输入验证器中的 6 位动态验证码。",
                color = colors.textSecondary,
                style = PortaType.bodySmall,
            )
            Spacer(Modifier.height(14.dp))
            StudioTextField(
                value = totpCode,
                onValueChange = { next -> totpCode = next.filter { it.isDigit() }.take(6) },
                label = "动态验证码",
                placeholder = "输入 6 位动态验证码",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PortaButton(
                    text = "返回",
                    variant = PortaButtonVariant.OUTLINED,
                    enabled = !snapshot.accountBusy,
                    modifier = Modifier.weight(1f),
                ) {
                    totpCode = ""
                    controller.cancelAccount2FA()
                }
                PortaButton(
                    text = "验证并登录",
                    loading = snapshot.accountBusy,
                    enabled = !snapshot.accountBusy,
                    modifier = Modifier.weight(1.5f),
                ) {
                    if (totpCode.length != 6) { controller.toast("请输入 6 位动态验证码。") }
                    else { val code = totpCode; totpCode = ""; controller.verifyAccount2FA(code) }
                }
            }
        }
        return
    }

    PortaSlidingSegment(
        options = listOf(0 to "账号登录", 1 to "注册", 2 to "个人密钥"),
        selected = authTab,
        compact = true,
        onSelect = { authTab = it },
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(12.dp))

    when (authTab) {
        0 -> {
            Column(modifier = cardMod) {
                StudioTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "邮箱",
                    placeholder = "name@example.com",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                )
                Spacer(Modifier.height(14.dp))
                StudioTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "密码",
                    placeholder = "输入 hlhaya 账号密码",
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    trailing = {
                        Icon(
                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .clip(shapes.full)
                                .clickable { showPassword = !showPassword }
                                .padding(6.dp)
                                .size(20.dp),
                        )
                    },
                )
                Spacer(Modifier.height(20.dp))
                PortaButton(
                    text = "登录 hlhaya",
                    loading = snapshot.accountBusy,
                    enabled = !snapshot.accountBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val em = email.trim()
                    if (em.isEmpty()) {
                        controller.toast("请输入 hlhaya 账号邮箱。")
                    } else if (!em.contains("@")) {
                        controller.toast("请输入有效的邮箱地址。")
                    } else if (password.isEmpty()) {
                        controller.toast("请输入账号密码。")
                    } else if (account.agreement.enabled && account.agreement.documents.isNotEmpty() && acceptedRevision != account.agreement.revision) {
                        agreementAction = { rev ->
                            acceptedRevision = rev
                            awaitingAgreementPrompt = true
                            controller.loginAccount(em, password, rev)
                        }
                        showAgreementModal = true
                    } else {
                        val rev = if (account.agreement.enabled && acceptedRevision == account.agreement.revision) acceptedRevision else ""
                        awaitingAgreementPrompt = true
                        controller.loginAccount(em, password, rev)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "会话令牌经 Android Keystore 硬件加密保存，重启应用自动保持登录；明文密码绝不落盘。",
                    color = colors.textSecondary,
                    style = PortaType.bodySmall,
                )
                if (account.agreement.enabled && account.agreement.documents.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "查看登录服务条款与免责声明（${account.agreement.updatedAt.ifBlank { "最新" }}）",
                        color = colors.primary,
                        style = PortaType.bodySmall,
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
            Column(modifier = cardMod) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Key, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                    Text("直接粘贴个人密钥", color = colors.text, style = PortaType.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "如已在站点创建过 API Key，可直接在此粘贴 sk-... 密钥，无需登录密码即可拉取模型目录、实时余额与 90 天用量。",
                    color = colors.textSecondary,
                    style = PortaType.bodySmall,
                )
                Spacer(Modifier.height(14.dp))
                StudioTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = "个人密钥",
                    placeholder = "输入 hlhaya API Key（sk-...）",
                    visualTransformation = PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(18.dp))
                PortaButton(
                    text = "使用密钥连接",
                    loading = snapshot.accountBusy,
                    enabled = !snapshot.accountBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val submitted = apiKey.trim()
                    if (submitted.isEmpty()) controller.toast("请输入有效的 API Key。")
                    else { apiKey = ""; controller.connectOfficial(submitted) }
                }
            }
        }
    }

    if (showAgreementModal && account.agreement.documents.isNotEmpty()) {
        LoginAgreementDialog(
            agreement = account.agreement,
            forLogin = agreementAction != null,
            busy = snapshot.accountBusy,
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
    val shapes = LocalPortaShapes.current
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
        PortaButton(
            text = "兑换码充值",
            enabled = !busy,
            modifier = Modifier.weight(1f),
        ) { showRedeemDialog = true }
        if (isOfficialConnected) {
            PortaButton(
                text = "选择模型",
                variant = PortaButtonVariant.OUTLINED,
                enabled = !busy,
                onClick = onConnected,
            )
        }
    }

    GroupSectionHeader(
        title = if (account.keys.isNotEmpty()) "当前通道（${account.keys.size}）" else "创建首个连接通道",
    )
    if (account.keys.isNotEmpty()) {
        Text(
            text = "同账号下切换通道或模型均会自动保留全部历史记录与当前上下文。",
            color = colors.textSecondary,
            style = PortaType.bodySmall,
            modifier = Modifier.padding(start = PortaSpacing.space1, bottom = PortaSpacing.space2),
        )
    }

    if (account.keys.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.l)
                .background(colors.surface)
                .then(if (colors.groupBorder.alpha > 0f) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier)
                .padding(PortaSpacing.space4),
        ) {
            Text(
                "当前账号下还没有启用中的调用密钥。选一个分组，一键创建专用通道即可开始对话。",
                color = colors.textSecondary,
                style = PortaType.bodyMedium,
            )
            if (account.availableGroups.isNotEmpty()) {
                Spacer(Modifier.height(PortaSpacing.space4))
                PortaButton(
                    text = "新建专用通道",
                    variant = PortaButtonVariant.TONAL,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { showCreateDialog = true }
            }
        }
    } else {
        LinkedGroup {
            account.keys.forEachIndexed { idx, key ->
                val active = key.active && isOfficialConnected && !snapshot.isPlaza
                val rowSrc = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .portaGroupRow()
                        .heightIn(min = 68.dp)
                        .clickable(
                            enabled = !busy,
                            interactionSource = rowSrc,
                            indication = androidx.compose.foundation.LocalIndication.current,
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
                                color = if (active) colors.primary else colors.text,
                                style = PortaType.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            StudioBadge(
                                text = String.format(Locale.US, "%.2fx", key.rateMultiplier),
                                fg = colors.money,
                                bg = colors.moneyContainer,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = key.name.ifBlank { "密钥 #${key.id}" },
                            color = colors.textSecondary,
                            style = PortaType.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = key.masked,
                            color = colors.textTertiary,
                            style = PortaType.code,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (active) {
                        Icon(Icons.Rounded.Check, contentDescription = "当前通道", tint = colors.primary, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(20.dp))
                    }
                }
                if (idx < account.keys.lastIndex) {
                    GroupDivider(hasIcon = false)
                }
            }
        }

        if (account.availableGroups.isNotEmpty()) {
            Spacer(Modifier.height(PortaSpacing.space3))
            PortaButton(
                text = "新建专用通道",
                variant = PortaButtonVariant.OUTLINED,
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
