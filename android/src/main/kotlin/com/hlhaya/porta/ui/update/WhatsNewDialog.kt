package com.hlhaya.porta.ui.update

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaType

private val WHATS_NEW_ITEMS = listOf(
    "全新主题与克莱因蓝预设" to "支持白天、黑夜与自定义主色模式（内置克莱因蓝等经典色彩预设与自由色值），全局统一精细排版与等宽数字。",
    "撕日历每日签到弹窗" to "对齐电脑端撕日历签到交互：支持多签到卡切换、撕页飘字动效、全周期日格条、入账回执与签后自动切卡。",
    "简约卡袋与五乘二福利抽卡" to "纯色齿封口卡袋左右滑动选池，支持限时余额优先抵扣与一键保留通用券；开包对齐线上 5×2 翻牌桌。",
    "站内信三路赠礼与余额直购" to "消息中心支持直接激活随信资格券、调用额度与订阅卡；商店支持主钱包余额直购与订阅直发生效（充值仅限兑换码）。",
    "悬浮球框选拍题与快捷磁贴" to "边缘虚化悬浮球支持拍照识题、屏幕框选识题、记忆选区与悬浮小窗流式解答；支持系统分享直入与下拉快捷磁贴。",
    "消息排队与断点续写" to "生成中可继续输入并排队发送，停止不误发队列；后台切回或断流时保留已生成正文，支持一键继续生成。",
)

@Composable
fun WhatsNewDialog(
    versionLabel: String,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    StudioDialog(onDismiss = onDismiss) {
        Text("本版更新亮点 · $versionLabel", color = colors.text, style = PortaType.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text("Porta 随身工作台新能力速览", color = colors.textSecondary, style = PortaType.bodySmall)
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WHATS_NEW_ITEMS.forEach { (title, desc) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = colors.primary, style = PortaType.titleMedium)
                    Text(desc, color = colors.textSecondary, style = PortaType.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        PortaButton("知道了", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}
