package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors

@Composable
fun RedeemCodeDialog(
    busy: Boolean,
    onRedeem: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var code by remember { mutableStateOf("") }

    StudioDialog(onDismiss = onDismiss) {
        Text("兑换码充值", color = colors.text, fontSize = 17.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "输入 hlhaya 余额卡密、订阅兑换码或并发码，兑换成功后立即同步更新你的钱包余额。",
            color = colors.subText,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(14.dp))
        StudioTextField(
            value = code,
            onValueChange = { code = it.take(96) },
            placeholder = "粘贴或输入兑换码",
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
            StudioPillButton(
                text = if (busy) "正在兑换…" else "立即兑换",
                enabled = code.trim().isNotEmpty() && !busy,
                modifier = Modifier.weight(1.3f),
            ) {
                val cleaned = code.trim()
                onRedeem(cleaned)
                onDismiss()
            }
        }
    }
}
