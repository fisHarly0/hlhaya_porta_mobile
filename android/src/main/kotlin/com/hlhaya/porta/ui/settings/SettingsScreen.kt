package com.hlhaya.porta.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.LinkedCard
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.LinkedNavRow
import com.hlhaya.porta.ui.components.LinkedSegmentRow
import com.hlhaya.porta.ui.components.LinkedSwitchRow
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioSectionTitle
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.ContrastLevel
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.MotionSpeed
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.glassHardwareSupported

/**
 * Borderless linked-card Settings screen covering Appearance (theme, terminal night,
 * contrast, spring speed, Haze glass blur), Memories, Service & Multi-Protocol Models, and Data.
 */
@Composable
fun SettingsScreen(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onBack: () -> Unit,
    onReplayOpening: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenPersonal: () -> Unit,
    onOpenPlaza: () -> Unit,
    onImportProject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val prefs = snapshot.appearance
    var showServiceDialog by remember { mutableStateOf(false) }
    var showProtocolDialog by remember { mutableStateOf(false) }

    fun savePrefs(
        theme: Int = prefs.theme,
        contrast: Double = prefs.contrast,
        speed: Double = prefs.speed,
        glass: Boolean = prefs.glass,
        terminalDark: Boolean = prefs.terminalDark,
        intro: Boolean = prefs.intro,
        seen: Boolean = prefs.introSeen,
    ) {
        controller.appearance(theme, contrast, speed, glass, terminalDark, intro, seen)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(PortaTags.SETTINGS)
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Clean borderless page header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回对话", onBack, containerColor = colors.panel, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("设置与外观", color = colors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("无框工作室 · 液态物理与连接配置", color = colors.subText, fontSize = 12.sp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                StudioSectionTitle("外观与质感")
                LinkedCardGroup {
                    LinkedSegmentRow(
                        title = "色彩模式",
                        summary = "默认温润浅色，深色采用深石墨工作室色阶",
                        icon = Icons.Rounded.Brightness6,
                        options = listOf(1 to "浅色", 2 to "深色", 0 to "跟随系统"),
                        selected = prefs.theme,
                        shape = linkedCardShape(0, 6),
                        onSelect = { savePrefs(theme = it) },
                    )
                    LinkedSwitchRow(
                        title = "终端黑夜模式",
                        summary = "深色下切为纯黑与磷光绿终端质感",
                        icon = Icons.Rounded.Terminal,
                        checked = prefs.terminalDark,
                        shape = linkedCardShape(1, 6),
                        onCheckedChange = { savePrefs(terminalDark = it) },
                    )
                    LinkedSegmentRow(
                        title = "界面对比度",
                        summary = "调节卡片明度层次与正文深浅",
                        icon = Icons.Rounded.Contrast,
                        options = ContrastLevel.entries.map { it to it.label },
                        selected = ContrastLevel.from(prefs.contrast),
                        shape = linkedCardShape(2, 6),
                        onSelect = { savePrefs(contrast = it.encoded) },
                    )
                    LinkedSegmentRow(
                        title = "液态弹簧动效",
                        summary = "调节按压回弹与滑行指示器速度，并遵循系统减弱动效",
                        icon = Icons.Rounded.Speed,
                        options = MotionSpeed.entries.map { it to it.label },
                        selected = MotionSpeed.from(prefs.speed),
                        shape = linkedCardShape(3, 6),
                        onSelect = { savePrefs(speed = it.encoded) },
                    )
                    LinkedSwitchRow(
                        title = "实时毛玻璃浮岛",
                        summary = if (glassHardwareSupported) "Android 12+ RenderEffect 实时背景模糊" else "当前系统版本自动采用半透明质感降级",
                        icon = Icons.Rounded.BlurOn,
                        checked = prefs.glass && glassHardwareSupported,
                        enabled = glassHardwareSupported,
                        shape = linkedCardShape(4, 6),
                        onCheckedChange = { savePrefs(glass = it) },
                    )
                    LinkedNavRow(
                        title = "重播开场动画",
                        summary = "预览完整版 <H> → PORTA 彭罗斯仪式",
                        icon = Icons.Rounded.PlayCircleOutline,
                        badge = "V8.1",
                        shape = linkedCardShape(5, 6),
                        onClick = onReplayOpening,
                    )
                }

                StudioSectionTitle("模型与服务连接")
                LinkedCardGroup {
                    LinkedNavRow(
                        title = "自定义 HTTPS 服务",
                        summary = if (snapshot.model.isNotBlank()) "当前模型：${snapshot.model}" else "配置服务地址、个人 API Key 与默认模型",
                        icon = Icons.Rounded.CloudQueue,
                        badge = if (snapshot.isOfficial) "官方空间" else "本机空间",
                        shape = linkedCardShape(0, 3),
                        onClick = { showServiceDialog = true },
                    )
                    LinkedNavRow(
                        title = "多协议方言与单价",
                        summary = "支持 Chat / DeepSeek / Responses / Anthropic / Gemini 与 USD/M 估值",
                        icon = Icons.Rounded.Api,
                        badge = "${snapshot.profiles.size} 已配",
                        shape = linkedCardShape(1, 3),
                        onClick = { showProtocolDialog = true },
                    )
                    LinkedNavRow(
                        title = "hlhaya 官方模型广场",
                        summary = if (snapshot.isOfficial) snapshot.balance else "免建密钥分组直连入口与余额查看",
                        icon = Icons.Rounded.Public,
                        badge = if (snapshot.isOfficial) "已连接" else "广场",
                        badgeTint = colors.copper,
                        shape = linkedCardShape(2, 3),
                        onClick = onOpenPlaza,
                    )
                }

                StudioSectionTitle("对话、记忆与记录")
                LinkedCardGroup {
                    LinkedNavRow(
                        title = "显式记忆库",
                        summary = "全局 ${snapshot.globalMemory.size} · 项目 ${snapshot.projectMemory.size} · 会话 ${snapshot.sessionMemory.size}",
                        icon = Icons.Rounded.AutoStories,
                        shape = linkedCardShape(0, 3),
                        onClick = onOpenMemories,
                    )
                    LinkedNavRow(
                        title = "个人记录与 365 天预算",
                        summary = "热力图、真实覆盖率统计与日/月美元上限",
                        icon = Icons.Rounded.Insights,
                        shape = linkedCardShape(1, 3),
                        onClick = onOpenPersonal,
                    )
                    LinkedNavRow(
                        title = "导入加密项目快照",
                        summary = "使用恢复码安全导入 PORTA3 项目与对话",
                        icon = Icons.Rounded.EnhancedEncryption,
                        shape = linkedCardShape(2, 3),
                        onClick = onImportProject,
                    )
                }

                StudioSectionTitle("关于 Porta")
                LinkedCardGroup {
                    LinkedCard(shape = linkedCardShape(0, 1)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Porta Mobile · Studio Compose", color = colors.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Android 0.15.0-dev.2 (Build 13) · MIT License", color = colors.subText, fontSize = 12.sp)
                            Text("Jetpack Compose & Haze (Apache-2.0) · 本机零明文密钥存储", color = colors.subText, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }
    }

    if (showServiceDialog) {
        ServiceConfigDialog(snapshot = snapshot, controller = controller, onDismiss = { showServiceDialog = false })
    }
    if (showProtocolDialog) {
        ModelProtocolDialog(snapshot = snapshot, controller = controller, onDismiss = { showProtocolDialog = false })
    }
}
