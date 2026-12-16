package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.panel)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(20.dp),
    ) {
        if (!agreement.registrationEnabled) {
            Text("当前站点暂未开放自助注册，请联系站点管理员或使用已有账号登录。", color = colors.subText, style = PortaType.caption)
            return
        }
        Text("注册邮箱", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        StudioTextField(
            value = email,
            onValueChange = { email = it },
            placeholder = "name@example.com",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )

        if (agreement.emailVerifyEnabled) {
            Spacer(Modifier.height(12.dp))
            Text("邮箱验证码", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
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
                StudioPillButton(
                    text = if (countdown > 0) "${countdown}s" else "获取验证码",
                    primary = false,
                    enabled = countdown == 0 && email.contains("@") && !snapshot.busy,
                ) {
                    controller.sendRegisterCode(email.trim()) { sec -> countdown = sec }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("设置密码（至少 6 位）", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudioTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = "至少 6 位登录密码",
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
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

        if (agreement.promoCodeEnabled) {
            Spacer(Modifier.height(12.dp))
            Text("优惠码（选填）", color = colors.subText, style = PortaType.caption, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            StudioTextField(
                value = promoCode,
                onValueChange = { promoCode = it.trim().take(48) },
                placeholder = "如有优惠码可在此填写",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
        }

        Spacer(Modifier.height(18.dp))
        val canSubmit = email.isNotBlank() && password.length >= 6 &&
            (!agreement.emailVerifyEnabled || verifyCode.isNotBlank()) && !snapshot.busy
        StudioPillButton(
            text = if (snapshot.busy) "正在注册…" else "注册并登录",
            enabled = canSubmit,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val em = email.trim()
            if (!em.contains("@")) {
                controller.toast("请输入有效的邮箱地址。")
            } else if (agreement.enabled && agreement.documents.isNotEmpty()) {
                onRequestAgreement { rev ->
                    controller.registerAccount(em, password, verifyCode.trim(), promoCode.trim(), rev)
                }
            } else {
                controller.registerAccount(em, password, verifyCode.trim(), promoCode.trim(), "")
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "注册成功后将自动登录并加密保持会话状态，重启应用无需反复登录。",
            color = colors.subText,
            style = PortaType.caption,
        )
        if (agreement.enabled && agreement.documents.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "查看服务条款与免责声明（${agreement.updatedAt.ifBlank { "最新" }}）",
                color = colors.accent,
                style = PortaType.caption,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onViewAgreement),
            )
        }
    }
}
