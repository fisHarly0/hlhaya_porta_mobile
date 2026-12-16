package com.hlhaya.porta.ui.settings

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.LinkedNavRow
import com.hlhaya.porta.ui.components.LinkedSwitchRow
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioSectionTitle
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.update.UpdateStatus
import com.hlhaya.porta.ui.update.UpdateUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val PORTA_GITHUB_URL = "https://github.com/fisHarly0"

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
        role = "声明式原生界面、动效系统与无障碍框架",
        url = "https://developer.android.com/jetpack/compose",
    ),
    OpenSourceCredit(
        name = "Chris Banes / Haze",
        license = "Apache-2.0",
        role = "Android 12+ RenderEffect 实时毛玻璃引擎",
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

/**
 * Clean-room About & Open-Source sub-page highlighting Porta's geometric identity,
 * GitHub repository presence, MIT license, and transparent open-source acknowledgments.
 */
@Composable
internal fun AboutSubPage(
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onBack: () -> Unit,
    onReplayOpening: () -> Unit,
    onToast: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var showLicense by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    val versionText = updateState.currentVersion
    val buildLabel = "Build ${updateState.currentBuild}"

    fun openUrl(url: String) {
        val opened = runCatching { uriHandler.openUri(url) }.isSuccess
        if (!opened) {
            copyPlainText(context, url)
            onToast("已复制链接：$url")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubHeader("关于 Porta", onBack)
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
                PortaBrandHeroCard(version = versionText, buildLabel = buildLabel)

                StudioSectionTitle("开源与项目")
                LinkedCardGroup {
                    LinkedNavRow(
                        title = "GitHub 开源项目",
                        summary = "github.com/fisHarly0 · MIT 开源主页",
                        icon = Icons.Rounded.Code,
                        badge = "GitHub",
                        shape = linkedCardShape(0, 3),
                        onClick = { openUrl(PORTA_GITHUB_URL) },
                    )
                    LinkedNavRow(
                        title = "MIT 开源许可协议",
                        summary = "自由使用、修改与分发 · 查看完整原文",
                        icon = Icons.Rounded.Gavel,
                        badge = "MIT",
                        shape = linkedCardShape(1, 3),
                        onClick = { showLicense = true },
                    )
                    LinkedNavRow(
                        title = "开源致谢与技术栈",
                        summary = "Jetpack Compose · Haze · Kotlin",
                        icon = Icons.Rounded.FavoriteBorder,
                        shape = linkedCardShape(2, 3),
                        onClick = { showCredits = true },
                    )
                }

                StudioSectionTitle("应用与更新")
                val updateSummary = when {
                    updateState.status == UpdateStatus.CHECKING -> "正在检测官方源与 GitHub Releases…"
                    updateState.hasUpdate && updateState.release != null ->
                        "发现新版本 v${updateState.release.version} · 点击查看并下载"
                    updateState.status == UpdateStatus.UP_TO_DATE -> "当前 v$versionText 已是最新版本"
                    else -> "优先官方 api.hlhaya.cn · GitHub 兜底"
                }
                val updateBadge = when {
                    updateState.status == UpdateStatus.CHECKING -> "检测中"
                    updateState.hasUpdate -> "新版本"
                    updateState.status == UpdateStatus.UP_TO_DATE -> "最新"
                    else -> "检查"
                }
                LinkedCardGroup {
                    LinkedNavRow(
                        title = "检查更新",
                        summary = updateSummary,
                        icon = Icons.Rounded.SystemUpdate,
                        badge = updateBadge,
                        badgeTint = if (updateState.hasUpdate) colors.copper else colors.accent,
                        shape = linkedCardShape(0, 4),
                        onClick = onCheckUpdate,
                    )
                    LinkedSwitchRow(
                        title = "启动时自动检查更新",
                        summary = "每 12 小时静默检查最新版本，支持 SHA-256 校验",
                        icon = Icons.Rounded.AutoMode,
                        checked = updateState.autoCheckEnabled,
                        shape = linkedCardShape(1, 4),
                        onCheckedChange = onToggleAutoUpdate,
                    )
                    LinkedNavRow(
                        title = "版本信息",
                        summary = "$versionText ($buildLabel) · Android ${Build.VERSION.RELEASE}",
                        icon = Icons.Rounded.Info,
                        badge = "复制",
                        shape = linkedCardShape(2, 4),
                        onClick = {
                            val diag = "Porta Mobile $versionText ($buildLabel) · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"
                            copyPlainText(context, diag)
                            onToast("已复制版本与环境信息")
                        },
                    )
                    LinkedNavRow(
                        title = "重播开场动画",
                        summary = "<H> → PORTA 彭罗斯几何入场仪式",
                        icon = Icons.Rounded.PlayCircleOutline,
                        badge = "V8.1",
                        shape = linkedCardShape(3, 4),
                        onClick = onReplayOpening,
                    )
                }

                Spacer(Modifier.height(16.dp))
                SettingsInfoNoticeCard(
                    title = "开源与隐私承诺",
                    body = "Porta 移动端采用 MIT 开源协议。应用不含任何统计遥测，所有对话、项目记忆与接口凭据均留在你自己的设备中加密保存。",
                )
            }
        }
    }

    if (showLicense) {
        StudioDialog(onDismiss = { showLicense = false }) {
            Text("MIT License", color = colors.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Porta Mobile · 净室原创开源实现", color = colors.subText, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.panelHi)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text(
                    text = MIT_LICENSE_TEXT,
                    color = colors.text,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(Modifier.height(16.dp))
            StudioPillButton("关闭", primary = false, modifier = Modifier.fillMaxWidth()) { showLicense = false }
        }
    }

    if (showCredits) {
        StudioDialog(onDismiss = { showCredits = false }) {
            Text("开源致谢与技术栈", color = colors.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("本应用构建所依赖的第三方开源组件与许可证", color = colors.subText, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OPEN_SOURCE_CREDITS.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.panelHi)
                            .clickable { openUrl(item.url) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.name,
                                color = colors.text,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "打开链接",
                                tint = colors.subText.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        StudioBadge(item.license, fg = colors.accent, bg = colors.accentSoft)
                        Spacer(Modifier.height(6.dp))
                        Text(item.role, color = colors.subText, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            StudioPillButton("完成", primary = false, modifier = Modifier.fillMaxWidth()) { showCredits = false }
        }
    }
}

@Composable
private fun PortaBrandHeroCard(version: String, buildLabel: String) {
    val colors = LocalPortaColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.panel),
    ) {
        // Subtle geometric prism backdrop honoring Porta's Penrose hexagon heritage
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.09f), Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.25f),
                    radius = w * 0.55f,
                ),
                center = Offset(w * 0.88f, h * 0.25f),
                radius = w * 0.55f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.copper.copy(alpha = if (colors.isDark) 0.10f else 0.07f), Color.Transparent),
                    center = Offset(w * 0.12f, h * 0.92f),
                    radius = w * 0.42f,
                ),
                center = Offset(w * 0.12f, h * 0.92f),
                radius = w * 0.42f,
            )
            val hexCenter = Offset(w * 0.88f, h * 0.52f)
            val outerR = h * 0.46f
            val hex = Path().apply {
                for (i in 0 until 6) {
                    val angle = (-90.0 + i * 60.0) * PI / 180.0
                    val x = hexCenter.x + (outerR * cos(angle)).toFloat()
                    val y = hexCenter.y + (outerR * sin(angle)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(
                path = hex,
                color = colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.11f),
                style = Stroke(width = 1.25.dp.toPx()),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PortaMarkStatic(modifier = Modifier.size(48.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "PORTA",
                        color = colors.text,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                    )
                    StudioBadge("v${version.substringBefore('-')}", fg = colors.accent, bg = colors.accentSoft)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "轻盈、开源的随身 AI 思考空间",
                    color = colors.subText,
                    fontSize = 12.5.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "$buildLabel · MIT Open Source",
                    color = colors.subText.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
