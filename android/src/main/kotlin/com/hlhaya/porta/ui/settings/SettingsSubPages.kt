package com.hlhaya.porta.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupNavRow
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.GroupSegmentRow
import com.hlhaya.porta.ui.components.GroupSwitchRow
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.theme.AppearancePrefs
import com.hlhaya.porta.ui.theme.ContrastLevel
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.MotionSpeed
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.glassHardwareSupported

@Composable
internal fun SettingsSubHeader(
    title: String,
    onBack: () -> Unit,
) {
    val colors = LocalPortaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudioIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "返回设置",
            onClick = onBack,
            containerColor = colors.panel,
            size = 38.dp,
        )
        Spacer(Modifier.width(12.dp))
        Text(title, color = colors.text, style = PortaType.title)
    }
}

@Composable
internal fun SettingsInfoNoticeCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
            .padding(PortaSpacing.space4),
    ) {
        Column {
            Text(title, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(PortaSpacing.space2))
            Text(body, color = colors.subText, style = PortaType.caption)
        }
    }
}

@Composable
internal fun AppearanceSubPage(
    prefs: AppearancePrefs,
    controller: PortaController,
    onBack: () -> Unit,
) {
    fun save(
        theme: Int = prefs.theme,
        contrast: Double = prefs.contrast,
        speed: Double = prefs.speed,
        glass: Boolean = prefs.glass,
        terminalDark: Boolean = prefs.terminalDark,
    ) {
        controller.appearance(theme, contrast, speed, glass, terminalDark, prefs.intro, prefs.introSeen)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubHeader("外观与动效", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PortaSpacing.space4)
                .padding(bottom = PortaSpacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                GroupSectionHeader("色彩与层次", terminalTag = "COLORS & CONTRAST", topPadding = PortaSpacing.space2)
                LinkedGroup {
                    GroupSegmentRow(
                        title = "主题模式",
                        summary = "默认温润浅色，深色采用深石墨色阶",
                        icon = Icons.Rounded.Brightness6,
                        options = listOf(1 to "浅色", 2 to "深色", 0 to "跟随系统"),
                        selected = prefs.theme,
                        onSelect = { save(theme = it) },
                    )
                    GroupDivider()
                    GroupSwitchRow(
                        title = "终端黑夜模式",
                        summary = "深色下切为纯黑与磷光绿终端质感",
                        icon = Icons.Rounded.Terminal,
                        checked = prefs.terminalDark,
                        onCheckedChange = { save(terminalDark = it) },
                    )
                    GroupDivider()
                    GroupSegmentRow(
                        title = "界面对比度",
                        summary = "调节卡片层次与正文墨色深浅",
                        icon = Icons.Rounded.Contrast,
                        options = ContrastLevel.entries.map { it to it.label },
                        selected = ContrastLevel.from(prefs.contrast),
                        onSelect = { save(contrast = it.encoded) },
                    )
                }

                GroupSectionHeader("触感与材质", terminalTag = "MOTION & MATERIAL")
                LinkedGroup {
                    GroupSegmentRow(
                        title = "过渡动效",
                        summary = "自动遵循系统减弱动态效果",
                        icon = Icons.Rounded.Speed,
                        options = MotionSpeed.entries.map { it to it.label },
                        selected = MotionSpeed.from(prefs.speed),
                        onSelect = { save(speed = it.encoded) },
                    )
                    GroupDivider()
                    GroupSwitchRow(
                        title = "实时毛玻璃浮岛",
                        summary = if (glassHardwareSupported) "Android 12+ 实时背景折射模糊" else "当前系统自动使用半透明降级",
                        icon = Icons.Rounded.BlurOn,
                        checked = prefs.glass && glassHardwareSupported,
                        enabled = glassHardwareSupported,
                        onCheckedChange = { save(glass = it) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ServiceSubPage(
    snapshot: PortaSnapshot,
    onBack: () -> Unit,
    onOpenService: () -> Unit,
    onOpenProtocol: () -> Unit,
    onOpenPlaza: () -> Unit,
) {
    val colors = LocalPortaColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubHeader("模型与服务", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PortaSpacing.space4)
                .padding(bottom = PortaSpacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                GroupSectionHeader("接口与协议", terminalTag = "ENDPOINT & PROTOCOL", topPadding = PortaSpacing.space2)
                LinkedGroup {
                    GroupNavRow(
                        title = "自定义 HTTPS 服务",
                        summary = if (snapshot.model.isNotBlank()) "当前模型：${snapshot.model}" else "填写服务地址、API Key 与默认模型",
                        icon = Icons.Rounded.CloudQueue,
                        badge = if (snapshot.isOfficial) "官方空间" else "本机空间",
                        onClick = onOpenService,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "多协议方言与单价",
                        summary = "Chat · DeepSeek · Responses · Anthropic · Gemini",
                        icon = Icons.Rounded.Api,
                        badge = "${snapshot.profiles.size} 已配",
                        onClick = onOpenProtocol,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "hlhaya 官方模型广场",
                        summary = when {
                            snapshot.isOfficial -> snapshot.balance
                            snapshot.groups.isNotEmpty() -> "${snapshot.groups.size} 个官方分组 · ${snapshot.balance}"
                            snapshot.account.signedIn -> "${snapshot.account.displayName} · 待选择密钥"
                            else -> "应用内原生登录，免建密钥直连分组与余额"
                        },
                        icon = Icons.Rounded.Public,
                        badge = when {
                            snapshot.isOfficial -> "ONLINE"
                            snapshot.groups.isNotEmpty() -> "PLAZA"
                            snapshot.account.signedIn -> "已登录"
                            else -> "登录"
                        },
                        badgeTint = if (snapshot.isOfficial || snapshot.groups.isNotEmpty()) colors.accent else colors.copperText,
                        monoBadge = snapshot.isOfficial || snapshot.groups.isNotEmpty(),
                        onClick = onOpenPlaza,
                    )
                }

                Spacer(Modifier.height(PortaSpacing.space6))
                SettingsInfoNoticeCard(
                    title = "连接与计费边界",
                    body = "凭据通过 Android Keystore AES-GCM 加密保存在本机，不会上传至第三方服务器。发生网络异常时应用不会静默重试计费请求。",
                )
            }
        }
    }
}
