package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaType

@Composable
fun RedeemCodeDialog(
    busy: Boolean,
    initialCode: String = "",
    onRedeem: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    var code by remember(initialCode) { mutableStateOf(initialCode) }

    StudioDialog(onDismiss = onDismiss) {
        Text("兑换码充值", color = colors.text, style = PortaType.title)
        Spacer(Modifier.height(6.dp))
        Text(
            "仅支持通过兑换码充值：输入余额卡密、订阅兑换码、并发码或 CARD- 订阅卡码。",
            color = colors.subText,
            style = PortaType.caption,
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
