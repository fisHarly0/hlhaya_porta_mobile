package com.hlhaya.porta.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.LinkedNavRow
import com.hlhaya.porta.ui.components.LinkedSegmentRow
import com.hlhaya.porta.ui.components.LinkedSwitchRow
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioSectionTitle
import com.hlhaya.porta.ui.components.linkedCardShape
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
            .clip(RoundedCornerShape(18.dp))
            .background(colors.panel)
            .padding(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.accent),
                )
                Spacer(Modifier.width(8.dp))
                Text(title, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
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
                StudioSectionTitle("色彩与层次")
                LinkedCardGroup {
                    LinkedSegmentRow(
                        title = "主题模式",
                        summary = "默认温润浅色，深色采用深石墨色阶",
                        icon = Icons.Rounded.Brightness6,
                        options = listOf(1 to "浅色", 2 to "深色", 0 to "跟随系统"),
                        selected = prefs.theme,
                        shape = linkedCardShape(0, 3),
                        onSelect = { save(theme = it) },
                    )
                    LinkedSwitchRow(
                        title = "终端黑夜模式",
                        summary = "深色下切为纯黑与磷光绿终端质感",
                        icon = Icons.Rounded.Terminal,
                        checked = prefs.terminalDark,
                        shape = linkedCardShape(1, 3),
                        onCheckedChange = { save(terminalDark = it) },
                    )
                    LinkedSegmentRow(
                        title = "界面对比度",
                        summary = "调节卡片层次与正文墨色深浅",
                        icon = Icons.Rounded.Contrast,
                        options = ContrastLevel.entries.map { it to it.label },
                        selected = ContrastLevel.from(prefs.contrast),
                        shape = linkedCardShape(2, 3),
                        onSelect = { save(contrast = it.encoded) },
                    )
                }

                StudioSectionTitle("触感与材质")
                LinkedCardGroup {
                    LinkedSegmentRow(
                        title = "过渡动效",
                        summary = "自动遵循系统减弱动态效果",
                        icon = Icons.Rounded.Speed,
                        options = MotionSpeed.entries.map { it to it.label },
                        selected = MotionSpeed.from(prefs.speed),
                        shape = linkedCardShape(0, 2),
                        onSelect = { save(speed = it.encoded) },
                    )
                    LinkedSwitchRow(
                        title = "实时毛玻璃浮岛",
                        summary = if (glassHardwareSupported) "Android 12+ 实时背景折射模糊" else "当前系统自动使用半透明降级",
                        icon = Icons.Rounded.BlurOn,
                        checked = prefs.glass && glassHardwareSupported,
                        enabled = glassHardwareSupported,
                        shape = linkedCardShape(1, 2),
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
                StudioSectionTitle("接口与协议")
                LinkedCardGroup {
                    LinkedNavRow(
                        title = "自定义 HTTPS 服务",
                        summary = if (snapshot.model.isNotBlank()) "当前模型：${snapshot.model}" else "填写服务地址、API Key 与默认模型",
                        icon = Icons.Rounded.CloudQueue,
                        badge = if (snapshot.isOfficial) "官方空间" else "本机空间",
                        shape = linkedCardShape(0, 3),
                        onClick = onOpenService,
                    )
                    LinkedNavRow(
                        title = "多协议方言与单价",
                        summary = "Chat · DeepSeek · Responses · Anthropic · Gemini",
                        icon = Icons.Rounded.Api,
                        badge = "${snapshot.profiles.size} 已配",
                        shape = linkedCardShape(1, 3),
                        onClick = onOpenProtocol,
                    )
                    LinkedNavRow(
                        title = "hlhaya 官方模型广场",
                        summary = when {
                            snapshot.isOfficial -> snapshot.balance
                            snapshot.groups.isNotEmpty() -> "${snapshot.groups.size} 个官方分组 · ${snapshot.balance}"
                            snapshot.account.signedIn -> "${snapshot.account.displayName} · 待选择密钥"
                            else -> "应用内原生登录，免建密钥直连分组与余额"
                        },
                        icon = Icons.Rounded.Public,
                        badge = when {
                            snapshot.isOfficial -> "已连接"
                            snapshot.groups.isNotEmpty() -> "免密钥"
                            snapshot.account.signedIn -> "已登录"
                            else -> "登录"
                        },
                        badgeTint = colors.copperText,
                        shape = linkedCardShape(2, 3),
                        onClick = onOpenPlaza,
                    )
                }

                Spacer(Modifier.height(16.dp))
                SettingsInfoNoticeCard(
                    title = "连接与计费边界",
                    body = "凭据通过 Android Keystore AES-GCM 加密保存在本机，不会上传至第三方服务器。发生网络异常时应用不会静默重试计费请求。",
                )
            }
        }
    }
}
