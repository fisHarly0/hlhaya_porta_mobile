package com.hlhaya.porta.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupNavRow
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.theme.ContrastLevel
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.MotionSpeed
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.glassHardwareSupported
import com.hlhaya.porta.ui.update.UpdateUiState

private enum class SettingsSubPage { HUB, APPEARANCE, SERVICE, ABOUT }

/**
 * Distilled 2-level Settings hub with calm drill-down sub-pages for Appearance,
 * Model & Service configuration, and About / GitHub Open-Source details.
 */
@Composable
fun SettingsScreen(
    snapshot: PortaSnapshot,
    controller: PortaController,
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onBack: () -> Unit,
    onReplayOpening: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenPersonal: () -> Unit,
    onOpenPlaza: () -> Unit,
    onImportProject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    var page by remember { mutableStateOf(SettingsSubPage.HUB) }
    var showServiceDialog by remember { mutableStateOf(false) }
    var showProtocolDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = page != SettingsSubPage.HUB) {
        page = SettingsSubPage.HUB
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(PortaTags.SETTINGS)
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (!motion.enabled) {
                    fadeIn() togetherWith fadeOut()
                } else {
                    val forward = targetState != SettingsSubPage.HUB
                    val dir = if (forward) 1 else -1
                    (fadeIn(motion.enterSpring()) + slideInHorizontally(motion.enterSpring()) { (it * 0.10f * dir).toInt() }) togetherWith
                        (fadeOut(motion.exitTween(140)) + slideOutHorizontally(motion.exitTween(140)) { (-it * 0.06f * dir).toInt() })
                }
            },
            label = "settings_subpage",
        ) { current ->
            when (current) {
                SettingsSubPage.HUB -> SettingsHubView(
                    snapshot = snapshot,
                    updateState = updateState,
                    onBack = onBack,
                    onNavigate = { page = it },
                    onOpenMemories = onOpenMemories,
                    onOpenPersonal = onOpenPersonal,
                    onOpenPlaza = onOpenPlaza,
                    onImportProject = onImportProject,
                )
                SettingsSubPage.APPEARANCE -> AppearanceSubPage(
                    prefs = snapshot.appearance,
                    controller = controller,
                    onBack = { page = SettingsSubPage.HUB },
                )
                SettingsSubPage.SERVICE -> ServiceSubPage(
                    snapshot = snapshot,
                    onBack = { page = SettingsSubPage.HUB },
                    onOpenService = { showServiceDialog = true },
                    onOpenProtocol = { showProtocolDialog = true },
                    onOpenPlaza = onOpenPlaza,
                )
                SettingsSubPage.ABOUT -> AboutSubPage(
                    updateState = updateState,
                    onCheckUpdate = onCheckUpdate,
                    onToggleAutoUpdate = onToggleAutoUpdate,
                    onBack = { page = SettingsSubPage.HUB },
                    onReplayOpening = onReplayOpening,
                    onToast = { controller.toast(it) },
                )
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

@Composable
private fun SettingsHubView(
    snapshot: PortaSnapshot,
    updateState: UpdateUiState,
    onBack: () -> Unit,
    onNavigate: (SettingsSubPage) -> Unit,
    onOpenMemories: () -> Unit,
    onOpenPersonal: () -> Unit,
    onOpenPlaza: () -> Unit,
    onImportProject: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val prefs = snapshot.appearance
    val themeSummary = buildString {
        append(
            when {
                prefs.theme == 1 -> "浅色"
                prefs.theme == 2 && prefs.terminalDark -> "终端黑夜"
                prefs.theme == 2 -> "深石墨"
                else -> "跟随系统"
            }
        )
        append(" · ")
        append(ContrastLevel.from(prefs.contrast).label)
        append("对比")
        if (prefs.glass && glassHardwareSupported) append(" · 毛玻璃")
        val speed = MotionSpeed.from(prefs.speed)
        if (speed != MotionSpeed.NORMAL) append(" · ${speed.label}动效")
    }
    val serviceSummary = buildString {
        append(snapshot.model.ifBlank { "未配置默认模型" })
        if (snapshot.profiles.isNotEmpty()) append(" · ${snapshot.profiles.size} 个协议配置")
    }
    val memTotal = snapshot.globalMemory.size + snapshot.projectMemory.size + snapshot.sessionMemory.size

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回对话",
                onClick = onBack,
                containerColor = colors.panel,
                size = 38.dp,
            )
            Spacer(Modifier.width(12.dp))
            Text("设置", color = colors.text, style = PortaType.title)
        }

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
                GroupSectionHeader("外观", terminalTag = "APPEARANCE", topPadding = PortaSpacing.space2)
                LinkedGroup {
                    GroupNavRow(
                        title = "外观与动效",
                        summary = themeSummary,
                        icon = Icons.Rounded.Palette,
                        onClick = { onNavigate(SettingsSubPage.APPEARANCE) },
                    )
                }

                GroupSectionHeader("模型与协议", terminalTag = "MODEL & SERVICE")
                LinkedGroup {
                    GroupNavRow(
                        title = "模型与服务",
                        summary = serviceSummary,
                        icon = Icons.Rounded.CloudQueue,
                        badge = if (snapshot.isOfficial) "官方" else "本机",
                        onClick = { onNavigate(SettingsSubPage.SERVICE) },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "官方模型广场",
                        summary = when {
                            snapshot.isOfficial -> snapshot.balance
                            snapshot.groups.isNotEmpty() -> "${snapshot.groups.size} 个官方分组 · ${snapshot.balance}"
                            snapshot.account.signedIn -> "${snapshot.account.displayName} · 待选择密钥"
                            else -> "应用内原生登录 · 免密钥模型广场"
                        },
                        icon = Icons.Rounded.Public,
                        badge = when {
                            snapshot.isOfficial -> "ONLINE"
                            snapshot.groups.isNotEmpty() -> "PLAZA"
                            snapshot.account.signedIn -> "已登录"
                            else -> null
                        },
                        badgeTint = if (snapshot.isOfficial || snapshot.groups.isNotEmpty()) colors.accent else colors.copperText,
                        monoBadge = snapshot.isOfficial || snapshot.groups.isNotEmpty(),
                        onClick = onOpenPlaza,
                    )
                }

                GroupSectionHeader("记忆与数据", terminalTag = "MEMORY & DATA")
                LinkedGroup {
                    GroupNavRow(
                        title = "显式记忆",
                        summary = "全局 ${snapshot.globalMemory.size} · 项目 ${snapshot.projectMemory.size} · 会话 ${snapshot.sessionMemory.size}",
                        icon = Icons.Rounded.AutoStories,
                        badge = if (memTotal > 0) "$memTotal 条" else null,
                        onClick = onOpenMemories,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "个人记录与预算",
                        summary = "个人中心 · 站点用量、兑换码与预算",
                        icon = Icons.Rounded.Insights,
                        onClick = onOpenPersonal,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "导入加密快照",
                        summary = "用恢复码导入 PORTA3 项目与对话",
                        icon = Icons.Rounded.EnhancedEncryption,
                        onClick = onImportProject,
                    )
                }

                GroupSectionHeader("关于", terminalTag = "ABOUT")
                LinkedGroup {
                    GroupNavRow(
                        title = "关于 Porta",
                        summary = if (updateState.hasUpdate && updateState.release != null) {
                            "发现新版本 v${updateState.release.version} · 点击更新"
                        } else {
                            "检查更新 · MIT 开源 · GitHub 仓库"
                        },
                        icon = Icons.Rounded.Info,
                        badge = if (updateState.hasUpdate) "新版本" else "v${updateState.currentVersion.substringBefore('-')}",
                        badgeTint = if (updateState.hasUpdate) colors.copperText else colors.subText,
                        monoBadge = !updateState.hasUpdate,
                        onClick = { onNavigate(SettingsSubPage.ABOUT) },
                    )
                }
            }
        }
    }
}
