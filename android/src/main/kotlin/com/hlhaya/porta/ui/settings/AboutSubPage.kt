package com.hlhaya.porta.ui.settings

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupNavRow
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.GroupSwitchRow
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.AppearancePrefs
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaThemeStore
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.update.UpdateStatus
import com.hlhaya.porta.ui.update.UpdateUiState
import com.hlhaya.porta.ui.update.WhatsNewDialog

private const val PORTA_GITHUB_URL = "https://github.com/fisHarly0"
private const val TERMINAL_UNLOCK_TAPS = 13

private data class OpenSourceCredit(
    val name: String,
    val license: String,
    val role: String,
    val url: String,
)

private val OPEN_SOURCE_CREDITS = listOf(
    OpenSourceCredit(
        name = "AndroidX Jetpack Compose",
        license = "Apache-2.0",
        role = "声明式原生界面、动效与无障碍框架",
        url = "https://developer.android.com/jetpack/compose",
    ),
    OpenSourceCredit(
        name = "Chris Banes / Haze",
        license = "Apache-2.0",
        role = "Android 12+ 实时背景折射引擎",
        url = "https://github.com/chrisbanes/haze",
    ),
    OpenSourceCredit(
        name = "Kotlin Standard Library",
        license = "Apache-2.0",
        role = "语言运行时、协程调度与核心类型支持",
        url = "https://github.com/JetBrains/kotlin",
    ),
    OpenSourceCredit(
        name = "Material Icons",
        license = "Apache-2.0",
        role = "圆角矢量图标集与多语言镜像支持",
        url = "https://github.com/google/material-design-icons",
    ),
)

private const val MIT_LICENSE_TEXT = """MIT License

Copyright (c) 2026 hlhaya_porta

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT."""

@Composable
internal fun AboutSubPage(
    prefs: AppearancePrefs,
    controller: PortaController,
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onBack: () -> Unit,
    onReplayOpening: () -> Unit,
    onToast: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    val uriHandler = LocalUriHandler.current
    remember(context) { PortaThemeStore.ensureLoaded(context) }
    val extra by PortaThemeStore.state.collectAsState()

    var showLicense by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(false) }
    var showTerminalSecret by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapMs by remember { mutableLongStateOf(0L) }

    val versionText = updateState.currentVersion
    val buildNumber = updateState.currentBuild

    fun openUrl(url: String) {
        val opened = runCatching { uriHandler.openUri(url) }.isSuccess
        if (!opened) {
            copyPlainText(context, url)
            onToast("已复制链接：$url")
        }
    }

    fun handleVersionRowTap() {
        val now = SystemClock.uptimeMillis()
        val consecutive = now - lastVersionTapMs <= 2200L
        lastVersionTapMs = now
        val nextCount = if (consecutive) versionTapCount + 1 else 1
        versionTapCount = nextCount

        if (nextCount >= TERMINAL_UNLOCK_TAPS) {
            versionTapCount = 0
            PortaHaptics.confirm(view)
            PortaThemeStore.setTerminalUnlocked(context, true)
            showTerminalSecret = true
            onToast("隐藏终端协议已解锁")
            return
        }

        if (!extra.terminalUnlocked && nextCount in 9 until TERMINAL_UNLOCK_TAPS) {
            val left = TERMINAL_UNLOCK_TAPS - nextCount
            onToast("再连续点击 $left 次解锁隐藏终端协议")
            return
        }

        if (nextCount == 1) {
            val diag = "Porta $versionText ($buildNumber) · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"
            copyPlainText(context, diag)
            if (extra.terminalUnlocked) {
                onToast("已复制版本与设备信息")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubHeader("关于 Porta", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PortaSpacing.gutter)
                .padding(bottom = PortaSpacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                Spacer(Modifier.height(8.dp))
                PortaBrandHeroCard(version = versionText, buildNumber = buildNumber)

                GroupSectionHeader("版本与更新")
                val updateSummary = when {
                    updateState.status == UpdateStatus.CHECKING -> "正在检测最新版本…"
                    updateState.hasUpdate && updateState.release != null ->
                        "发现新版本 v${updateState.release.version}，点击下载更新"
                    updateState.status == UpdateStatus.UP_TO_DATE -> "当前 v$versionText 已是最新版本"
                    else -> "检查官方源与版本发布"
                }
                val updateBadge = when {
                    updateState.status == UpdateStatus.CHECKING -> "检测中"
                    updateState.hasUpdate -> "发现新版"
                    updateState.status == UpdateStatus.UP_TO_DATE -> "已是最新"
                    else -> null
                }
                LinkedGroup {
                    GroupNavRow(
                        title = "检查更新",
                        summary = updateSummary,
                        icon = Icons.Rounded.SystemUpdate,
                        badge = updateBadge,
                        badgeTint = if (updateState.hasUpdate) colors.money else colors.primary,
                        onClick = onCheckUpdate,
                    )
                    GroupDivider()
                    GroupSwitchRow(
                        title = "自动检查更新",
                        summary = "每 12 小时静默检查新版本并进行 SHA-256 校验",
                        icon = Icons.Rounded.AutoMode,
                        checked = updateState.autoCheckEnabled,
                        onCheckedChange = onToggleAutoUpdate,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "版本信息",
                        summary = "v$versionText（构建号 $buildNumber）· Android ${Build.VERSION.RELEASE}",
                        icon = Icons.Rounded.Info,
                        onClick = ::handleVersionRowTap,
                    )
                    if (extra.terminalUnlocked || prefs.terminalDark) {
                        GroupDivider()
                        GroupNavRow(
                            title = "终端协议",
                            summary = "纯黑磷光直连终端模式管理与隐藏",
                            icon = Icons.Rounded.Terminal,
                            badge = if (prefs.terminalDark) "运行中" else "已解锁",
                            onClick = { showTerminalSecret = true },
                        )
                    }
                    GroupDivider()
                    GroupNavRow(
                        title = "更新说明",
                        summary = "查看当前版本新增能力与改进",
                        icon = Icons.Rounded.NewReleases,
                        onClick = { showWhatsNew = true },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "重播开场动画",
                        summary = "播放完整几何入场仪式",
                        icon = Icons.Rounded.PlayCircleOutline,
                        onClick = onReplayOpening,
                    )
                }

                GroupSectionHeader("开源与许可")
                LinkedGroup {
                    GroupNavRow(
                        title = "开源代码仓库",
                        summary = "github.com/fisHarly0",
                        icon = Icons.Rounded.Code,
                        onClick = { openUrl(PORTA_GITHUB_URL) },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "开源许可协议",
                        summary = "MIT 许可证，查看完整协议文本",
                        icon = Icons.Rounded.Gavel,
                        onClick = { showLicense = true },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "第三方开源致谢",
                        summary = "Jetpack Compose · Haze · Kotlin",
                        icon = Icons.Rounded.FavoriteBorder,
                        onClick = { showCredits = true },
                    )
                }

                Spacer(Modifier.height(PortaSpacing.space6))
                SettingsInfoNoticeCard(
                    title = "隐私与数据边界",
                    body = "Porta 采用 MIT 开源协议，不含任何统计遥测。所有对话历史、显式记忆与访问凭据均加密保存在你的设备本地。",
                )
            }
        }
    }

    if (showTerminalSecret) {
        TerminalProtocolDialog(
            prefs = prefs,
            activeTerminal = prefs.terminalDark,
            onActivateTerminal = {
                PortaThemeStore.selectBuiltin(context)
                controller.appearance(2, 1.0, prefs.speed, true, true, prefs.intro, prefs.introSeen)
            },
            onExitToNight = {
                PortaThemeStore.selectBuiltin(context)
                controller.appearance(2, 1.0, prefs.speed, true, false, prefs.intro, prefs.introSeen)
            },
            onRelockAndHide = {
                PortaThemeStore.setTerminalUnlocked(context, false)
                PortaThemeStore.selectBuiltin(context)
                val fallbackTheme = if (prefs.terminalDark) 2 else prefs.theme
                controller.appearance(fallbackTheme, 1.0, prefs.speed, true, false, prefs.intro, prefs.introSeen)
                onToast("已重新隐藏终端模式")
            },
            onDismiss = { showTerminalSecret = false },
        )
    }

    if (showWhatsNew) {
        WhatsNewDialog(versionLabel = "v$versionText", onDismiss = { showWhatsNew = false })
    }

    if (showLicense) {
        StudioDialog(onDismiss = { showLicense = false }) {
            Text("MIT 开源许可协议", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .clip(shapes.s)
                    .background(colors.codeBg)
                    .border(1.dp, colors.outline, shapes.s)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text(text = MIT_LICENSE_TEXT, color = colors.codeText, style = PortaType.code)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                StudioTextButton("关闭", onClick = { showLicense = false })
            }
        }
    }

    if (showCredits) {
        PortaBottomSheet(
            onDismiss = { showCredits = false },
            title = "第三方开源致谢",
            subtitle = "本应用构建所依赖的开源组件",
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OPEN_SOURCE_CREDITS.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.m)
                            .background(colors.surfaceContainer)
                            .clickable { openUrl(item.url) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(text = item.name, color = colors.text, style = PortaType.titleMedium, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "打开链接", tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        StudioBadge(item.license, fg = colors.onPrimaryContainer, bg = colors.primaryContainer)
                        Spacer(Modifier.height(6.dp))
                        Text(item.role, color = colors.textSecondary, style = PortaType.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PortaBrandHeroCard(version: String, buildNumber: Long) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .background(colors.surface)
            .then(if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PortaMarkStatic(modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Porta", color = colors.text, style = PortaType.titleLarge)
                StudioBadge(
                    text = "v${version.substringBefore('-')}",
                    fg = colors.onPrimaryContainer,
                    bg = colors.primaryContainer,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(text = "安静、克制的随身 AI 工作台", color = colors.textSecondary, style = PortaType.bodyMedium)
            Spacer(Modifier.height(2.dp))
            Text(text = "构建号 $buildNumber · MIT 开源协议", color = colors.textTertiary, style = PortaType.bodySmall)
        }
    }
}
