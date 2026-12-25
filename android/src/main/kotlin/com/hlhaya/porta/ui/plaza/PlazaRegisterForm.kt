package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import kotlinx.coroutines.delay

@Composable
internal fun RegisterFormCard(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onRequestAgreement: (onAccepted: (String) -> Unit) -> Unit,
    onViewAgreement: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val agreement = snapshot.account.agreement
    var email by remember { mutableStateOf("") }
    var verifyCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var promoCode by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) { onDispose { password = "" } }
    LaunchedEffect(snapshot.isOfficial, snapshot.account.signedIn, snapshot.groups.isNotEmpty()) {
        if (snapshot.isOfficial || snapshot.account.signedIn || snapshot.groups.isNotEmpty()) password = ""
    }
    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000L)
            countdown--
        }
    }

    val cardMod = Modifier
        .fillMaxWidth()
        .clip(shapes.l)
        .background(colors.surface)
        .then(if (colors.groupBorder.alpha > 0f) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier)
        .padding(20.dp)

    Column(modifier = cardMod) {
        if (!agreement.registrationEnabled) {
            Text(
                "当前站点暂未开放自助注册，请联系站点管理员或使用已有账号登录。",
                color = colors.textSecondary,
                style = PortaType.bodyMedium,
            )
            return
        }
        StudioTextField(
            value = email,
            onValueChange = { email = it },
            label = "注册邮箱",
            placeholder = "name@example.com",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )

        if (agreement.emailVerifyEnabled) {
            Spacer(Modifier.height(14.dp))
            Text("邮箱验证码", color = colors.textSecondary, style = PortaType.labelMedium)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StudioTextField(
                    value = verifyCode,
                    onValueChange = { verifyCode = it.trim().take(12) },
                    placeholder = "输入邮件验证码",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                )
                PortaButton(
                    text = if (countdown > 0) "${countdown}s" else "获取验证码",
                    variant = PortaButtonVariant.TONAL,
                    enabled = countdown == 0 && email.contains("@") && !snapshot.accountBusy,
                    onClick = {
                        controller.sendRegisterCode(email.trim()) { sec -> countdown = sec }
                    },
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        StudioTextField(
            value = password,
            onValueChange = { password = it },
            label = "设置密码（至少 6 位）",
            placeholder = "至少 6 位登录密码",
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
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

        if (agreement.promoCodeEnabled) {
            Spacer(Modifier.height(14.dp))
            StudioTextField(
                value = promoCode,
                onValueChange = { promoCode = it.trim().take(48) },
                label = "优惠码（选填）",
                placeholder = "如有优惠码可在此填写",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
        }

        Spacer(Modifier.height(20.dp))
        PortaButton(
            text = "注册并登录",
            loading = snapshot.accountBusy,
            enabled = !snapshot.accountBusy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val em = email.trim()
            if (em.isEmpty()) {
                controller.toast("请输入注册邮箱地址。")
            } else if (!em.contains("@")) {
                controller.toast("请输入有效的邮箱地址。")
            } else if (agreement.emailVerifyEnabled && verifyCode.isBlank()) {
                controller.toast("请输入邮件验证码。")
            } else if (password.length < 6) {
                controller.toast("密码至少需要 6 位。")
            } else if (agreement.enabled && agreement.documents.isNotEmpty()) {
                onRequestAgreement { rev ->
                    controller.registerAccount(em, password, verifyCode.trim(), promoCode.trim(), rev)
                }
            } else {
                controller.registerAccount(em, password, verifyCode.trim(), promoCode.trim(), "")
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "注册成功后将自动登录并加密保持会话状态，重启应用无需反复登录。",
            color = colors.textSecondary,
            style = PortaType.bodySmall,
        )
        if (agreement.enabled && agreement.documents.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "查看服务条款与免责声明（${agreement.updatedAt.ifBlank { "最新" }}）",
                color = colors.primary,
                style = PortaType.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onViewAgreement),
            )
        }
    }
}
