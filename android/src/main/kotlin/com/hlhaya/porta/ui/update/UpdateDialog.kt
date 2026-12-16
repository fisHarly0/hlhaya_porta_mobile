package com.hlhaya.porta.ui.update

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import java.util.Locale

/**
 * Editorial Studio in-app update sheet showing changelog, SHA-256 verification status,
 * live download progress, permission guidance, and one-tap system installer handoff.
 */
@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallReady: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onOpenBrowserFallback: () -> Unit,
    onIgnoreVersion: () -> Unit,
    onDismiss: () -> Unit,
) {
    val release = state.release ?: return
    val colors = LocalPortaColors.current
    val dismissible = !state.mandatory &&
        state.status != UpdateStatus.DOWNLOADING &&
        state.status != UpdateStatus.VERIFYING

    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(colors.panel)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(22.dp),
        ) {
            // Header: Porta geometric prism + title + source badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PortaMarkStatic(modifier = Modifier.size(40.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (state.mandatory) "重要版本更新" else "发现新版本",
                            color = colors.text,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        StudioBadge(
                            text = if (release.source == "official") "官方源" else "GitHub",
                            fg = if (release.source == "official") colors.accent else colors.copper,
                            bg = if (release.source == "official") colors.accentSoft else colors.copperSoft,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = buildString {
                            append("v").append(state.currentVersion)
                            append("  →  v").append(release.version)
                            if (release.build > 0) append(" (Build ").append(release.build).append(")")
                        },
                        color = colors.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }

            // Compact integrity & size metadata strip
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (release.sizeBytes > 0) {
                    StudioBadge(
                        text = formatBytes(release.sizeBytes),
                        fg = colors.subText,
                        bg = colors.panelHi,
                    )
                }
                if (release.sha256.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accentSoft)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "SHA-256 校验",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (state.mandatory) {
                    StudioBadge("必须更新", fg = colors.error, bg = colors.error.copy(alpha = 0.12f))
                }
            }

            // Release notes card
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp, max = 210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.panelHi)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text(
                    text = release.notes.ifBlank { "包含界面体验优化、交互细节打磨与稳定性修复，建议及时更新。" },
                    color = colors.text,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            }

            Spacer(Modifier.height(16.dp))

            // Dynamic body & actions per state
            when (state.status) {
                UpdateStatus.DOWNLOADING -> {
                    val hasTotal = state.totalBytes > 0
                    val rawFrac = if (hasTotal) {
                        (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val animFrac by animateFloatAsState(targetValue = rawFrac, animationSpec = tween(180), label = "dl")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (hasTotal) {
                                "正在下载  ${formatBytes(state.downloadedBytes)} / ${formatBytes(state.totalBytes)}"
                            } else {
                                "正在下载  ${formatBytes(state.downloadedBytes)}"
                            },
                            color = colors.subText,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        if (hasTotal) {
                            Text(
                                text = "${(rawFrac * 100).toInt()}%",
                                color = colors.accent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (hasTotal) {
                        LinearProgressIndicator(
                            progress = { animFrac },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = colors.accent,
                            trackColor = colors.panelHi,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = colors.accent,
                            trackColor = colors.panelHi,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    StudioPillButton("取消下载", primary = false, modifier = Modifier.fillMaxWidth(), onClick = onCancelDownload)
                }

                UpdateStatus.VERIFYING -> {
                    Text(
                        text = "正在校验 SHA-256 摘要与应用签名证书…",
                        color = colors.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = colors.accent,
                        trackColor = colors.panelHi,
                    )
                }

                UpdateStatus.NEED_PERMISSION -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.copperSoft)
                            .padding(12.dp),
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = colors.copper, modifier = Modifier.size(18.dp))
                        Text(
                            text = "安装包已校验通过。请先在系统设置中开启「允许安装来自此来源的应用」，返回后将自动继续安装。",
                            color = colors.text,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!state.mandatory) {
                            StudioPillButton("稍后", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
                        }
                        StudioPillButton("前往开启权限", modifier = Modifier.weight(1.4f), onClick = onOpenPermissionSettings)
                    }
                }

                UpdateStatus.READY_TO_INSTALL -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.accentSoft)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "安装包完整性与签名校验通过，可直接安装升级",
                            color = colors.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!state.mandatory) {
                            StudioPillButton("稍后安装", primary = false, modifier = Modifier.weight(1f), onClick = onDismiss)
                        }
                        StudioPillButton("立即安装", modifier = Modifier.weight(1.4f), onClick = onInstallReady)
                    }
                }

                UpdateStatus.ERROR -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.error.copy(alpha = 0.11f))
                            .padding(12.dp),
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.error, modifier = Modifier.size(18.dp))
                        Text(
                            text = state.errorMessage.ifBlank { "更新下载未完成，请重试或改用浏览器下载。" },
                            color = colors.error,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StudioPillButton("浏览器下载", primary = false, modifier = Modifier.weight(1f), onClick = onOpenBrowserFallback)
                        StudioPillButton("重试下载", modifier = Modifier.weight(1f), onClick = onStartDownload)
                    }
                    if (!state.mandatory) {
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "暂不更新",
                                color = colors.subText,
                                fontSize = 12.5.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                else -> {
                    StudioPillButton("立即下载并安装", modifier = Modifier.fillMaxWidth(), onClick = onStartDownload)
                    if (!state.mandatory) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "忽略此版本",
                                color = colors.subText,
                                fontSize = 12.5.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onIgnoreVersion)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                            Text(
                                text = "稍后提醒",
                                color = colors.subText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.ROOT, "%.0f KB", kb)
    return String.format(Locale.ROOT, "%.2f MB", kb / 1024.0)
}
