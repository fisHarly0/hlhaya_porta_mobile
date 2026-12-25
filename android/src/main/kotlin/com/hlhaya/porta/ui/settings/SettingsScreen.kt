package com.hlhaya.porta.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupNavRow
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.PortaSubPageTopBar
import com.hlhaya.porta.ui.theme.FAMOUS_COLOR_PRESETS
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.MotionSpeed
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaThemeMode
import com.hlhaya.porta.ui.theme.PortaThemeStore
import com.hlhaya.porta.ui.theme.resolveActiveMode
import com.hlhaya.porta.ui.update.UpdateUiState

private enum class SettingsSubPage { HUB, APPEARANCE, SERVICE, OVERLAY_TOOLS, ABOUT }

/**
 * Clean 2-level Settings hub (DESIGN.md §7.5):
 * Groups: 账号 -> 外观 -> 效率 -> 数据 -> 关于.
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
            .navigationBarsPadding(),
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (!motion.enabled) {
                    fadeIn() togetherWith fadeOut()
                } else if (motion.isStepStyle) {
                    fadeIn(motion.pageEnter()) togetherWith fadeOut(motion.exitTween())
                } else {
                    val forward = targetState != SettingsSubPage.HUB
                    val dir = if (forward) 1 else -1
                    val enterF = motion.pageEnter<Float>(forward)
                    val enterO = motion.pageEnter<IntOffset>(forward)
                    (fadeIn(enterF) + slideInHorizontally(enterO) { (it * 0.08f * dir).toInt() }) togetherWith
                        (fadeOut(motion.exitTween()) + slideOutHorizontally(motion.exitTween()) { (-it * 0.05f * dir).toInt() })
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
                    onReplayOpening = onReplayOpening,
                    onBack = { page = SettingsSubPage.HUB },
                    onToast = { controller.toast(it) },
                )
                SettingsSubPage.SERVICE -> ServiceSubPage(
                    snapshot = snapshot,
                    onBack = { page = SettingsSubPage.HUB },
                    onOpenService = { showServiceDialog = true },
                    onOpenProtocol = { showProtocolDialog = true },
                    onOpenPlaza = onOpenPlaza,
                )
                SettingsSubPage.OVERLAY_TOOLS -> OverlayAndToolsSubPage(
                    controller = controller,
                    onBack = { page = SettingsSubPage.HUB },
                )
                SettingsSubPage.ABOUT -> AboutSubPage(
                    prefs = snapshot.appearance,
                    controller = controller,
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
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    remember(context) { PortaThemeStore.ensureLoaded(context) }
    val extra by PortaThemeStore.state.collectAsState()
    val prefs = snapshot.appearance
    val activeMode = resolveActiveMode(prefs, extra, systemDark)
    val themeSummary = buildString {
        append(activeMode.label)
        if (activeMode == PortaThemeMode.CUSTOM) {
            val preset = FAMOUS_COLOR_PRESETS.firstOrNull { it.hex.equals(extra.customHex, ignoreCase = true) }?.name ?: extra.customHex
            append(" · ").append(preset)
        }
        val speed = MotionSpeed.from(prefs.speed)
        if (speed != MotionSpeed.NORMAL) append(" · 动效${speed.label}")
    }
    val serviceSummary = buildString {
        append(snapshot.model.ifBlank { "未配置默认模型" })
        if (snapshot.profiles.isNotEmpty()) append(" · ${snapshot.profiles.size} 项协议配置")
    }
    val memTotal = snapshot.globalMemory.size + snapshot.projectMemory.size + snapshot.sessionMemory.size

    Column(modifier = Modifier.fillMaxSize()) {
        PortaSubPageTopBar(
            title = "设置",
            onBack = onBack,
            largeTitle = true,
        )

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
                GroupSectionHeader("账号", topPadding = 12.dp)
                LinkedGroup {
                    GroupNavRow(
                        title = "官方账号与通道",
                        summary = when {
                            snapshot.isOfficial -> "${snapshot.account.displayName.ifBlank { "官方空间" }} · ${snapshot.balance}"
                            snapshot.groups.isNotEmpty() -> "${snapshot.groups.size} 个分组 · ${snapshot.balance}"
                            snapshot.account.signedIn -> "${snapshot.account.displayName} · 待连接通道"
                            else -> "登录 hlhaya 账号，管理专用通道与余额"
                        },
                        icon = Icons.Rounded.AccountCircle,
                        badge = when {
                            snapshot.isOfficial -> "已连接"
                            snapshot.groups.isNotEmpty() -> "模型广场"
                            snapshot.account.signedIn -> "已登录"
                            else -> null
                        },
                        badgeTint = if (snapshot.isOfficial || snapshot.groups.isNotEmpty()) colors.primary else colors.money,
                        onClick = onOpenPlaza,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "模型与服务",
                        summary = serviceSummary,
                        icon = Icons.Rounded.CloudQueue,
                        badge = if (snapshot.isOfficial) "官方" else "本机",
                        onClick = { onNavigate(SettingsSubPage.SERVICE) },
                    )
                }

                GroupSectionHeader("外观")
                LinkedGroup {
                    GroupNavRow(
                        title = "外观与动效",
                        summary = themeSummary,
                        icon = Icons.Rounded.Palette,
                        onClick = { onNavigate(SettingsSubPage.APPEARANCE) },
                    )
                }

                GroupSectionHeader("效率")
                LinkedGroup {
                    GroupNavRow(
                        title = "悬浮窗与效率工具",
                        summary = "悬浮快捷球、框选拍题、后台保活与诊断",
                        icon = Icons.Rounded.PictureInPictureAlt,
                        onClick = { onNavigate(SettingsSubPage.OVERLAY_TOOLS) },
                    )
                }

                GroupSectionHeader("数据")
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
                        title = "个人中心与记录",
                        summary = "卡包激活、商店、抽卡、用量与预算",
                        icon = Icons.Rounded.Insights,
                        onClick = onOpenPersonal,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "导入加密快照",
                        summary = "使用恢复码导入 .porta 项目与对话快照",
                        icon = Icons.Rounded.EnhancedEncryption,
                        onClick = onImportProject,
                    )
                }

                GroupSectionHeader("关于")
                LinkedGroup {
                    GroupNavRow(
                        title = "关于 Porta",
                        summary = if (updateState.hasUpdate && updateState.release != null) {
                            "发现新版本 v${updateState.release.version}，点击更新"
                        } else {
                            "版本更新、开源协议与项目仓库"
                        },
                        icon = Icons.Rounded.Info,
                        badge = if (updateState.hasUpdate) "发现新版" else "v${updateState.currentVersion.substringBefore('-')}",
                        badgeTint = if (updateState.hasUpdate) colors.money else colors.textSecondary,
                        onClick = { onNavigate(SettingsSubPage.ABOUT) },
                    )
                }
            }
        }
    }
}
