package com.hlhaya.porta.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.CursorMark
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.theme.AppearancePrefs
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaTheme
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.TerminalNightSpec

/**
 * Hidden Easter-egg page unlocked by tapping the Version row 13 times in About Porta.
 * Always rendered under pure `TerminalNightSpec` (#000000 OLED black, #00FF9C phosphor green,
 * 0dp sharp corners, monospace font, 1dp phosphor wireframe).
 */
@Composable
internal fun TerminalProtocolDialog(
    prefs: AppearancePrefs,
    activeTerminal: Boolean,
    onActivateTerminal: () -> Unit,
    onExitToNight: () -> Unit,
    onRelockAndHide: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        PortaTheme(prefs = prefs, specOverride = TerminalNightSpec) {
            val c = LocalPortaColors.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 440.dp)
                    .background(c.bg)
                    .border(1.dp, c.primary)
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp))
                        Text("终端协议 · 已解锁", color = c.onPrimaryContainer, style = PortaType.titleMedium)
                    }
                    StudioIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        onClick = onDismiss,
                        tint = c.textSecondary,
                        size = 36.dp,
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Sharp 0dp terminal telemetry panel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.surface)
                        .border(1.dp, c.outline)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortaMarkStatic(modifier = Modifier.size(20.dp))
                        Text("校验序列 13/13 通过", color = c.primary, style = PortaType.labelLarge)
                        CursorMark(color = c.primary)
                    }
                    Text("色板：#000000 纯黑底 · #00FF9C 磷光绿", color = c.text, style = PortaType.bodySmall)
                    Text("几何：0dp 锐利直角 · 1dp 线框 · 全等宽字体", color = c.textSecondary, style = PortaType.bodySmall)
                    Text("动效：110ms 阶跃切帧 · 零模糊零阴影", color = c.textSecondary, style = PortaType.bodySmall)
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "隐藏的第四模式「终端」已加入「设置 → 外观与动效」。你可以立即切入棱角分明的黑夜终端界面，或随时重新隐藏该入口。",
                    color = c.textSecondary,
                    style = PortaType.bodySmall,
                )

                Spacer(Modifier.height(18.dp))

                if (!activeTerminal) {
                    PortaButton(
                        text = "立即启用终端模式",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onActivateTerminal()
                            onDismiss()
                        },
                    )
                } else {
                    PortaButton(
                        text = "当前已启用 · 切回黑夜模式",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onExitToNight()
                            onDismiss()
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))

                PortaButton(
                    text = "重新隐藏终端入口",
                    variant = PortaButtonVariant.OUTLINED,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onRelockAndHide()
                        onDismiss()
                    },
                )
            }
        }
    }
}
