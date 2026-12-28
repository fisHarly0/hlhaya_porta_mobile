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
    "单轮 20 张多图识别与九宫格预览" to "支持相册一次多选或系统批量分享最多 20 张图片（大批次智能紧凑压缩），超 9 张自动折叠为 3×3 九宫格并附 +N 角标，点击可左右滑动翻阅全图。",
    "同账号跨模型与跨通道无缝续聊" to "打通同一账号下官方模型广场与全部专用通道密钥的对话空间，同组一键直切模型，中途切换模型或切到识图通道均完整保留当前对话与上下文，历史回复独立标记各自作答模型。",
    "苹果风格环形悬浮快捷菜单" to "点击边缘虚化悬浮球即围绕中心核 360° 绽放六颗圆形快捷功能键（识屏问答、拍照识图、剪贴板、主界面、新建对话、悬浮快问），边缘自动向内夹紧，单手点按更顺手。",
    "挖孔屏顶栏防遮挡与滚动优化" to "按顶栏与输入岛实测高度加系统状态栏/软键盘余量动态避让，彻底解决首条消息被顶栏半遮无法下拉到顶及回底按钮压住操作栏的问题。",
    "主题模式零闪烁直切" to "移除分段切换按钮多余的白光扫掠动画，并将四模式主题状态升级为同帧原子快照，白天、黑夜、自定义与终端模式点击即刻切换。",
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
