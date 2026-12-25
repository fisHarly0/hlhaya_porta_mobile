package com.hlhaya.porta.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.overlay.CaptureBridgeActivity
import com.hlhaya.porta.overlay.FloatingOverlayService
import com.hlhaya.porta.overlay.OverlayPrefs
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupNavRow
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.GroupSwitchRow
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

@Composable
internal fun OverlayAndToolsSubPage(
    controller: PortaController,
    onBack: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasOverlayPerm by remember { mutableStateOf(OverlayPrefs.canDrawOverlays(context)) }
    var overlayOn by remember { mutableStateOf(OverlayPrefs.isOverlayEnabled(context) && hasOverlayPerm) }
    var screenCapOn by remember { mutableStateOf(OverlayPrefs.isScreenCaptureEnabled(context)) }
    var keepAliveOn by remember { mutableStateOf(OverlayPrefs.isBgKeepAliveEnabled(context)) }
    var solvePrompt by remember { mutableStateOf(OverlayPrefs.solvePrompt(context)) }
    var ignoringBattery by remember {
        mutableStateOf(context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: false)
    }

    var showPromptDialog by remember { mutableStateOf(false) }
    var showDiagDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) controller.toast("未开启通知权限，后台完成提醒将不显示。")
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = OverlayPrefs.canDrawOverlays(context)
                if (hasOverlayPerm && OverlayPrefs.isOverlayEnabled(context)) {
                    overlayOn = true
                    FloatingOverlayService.start(context)
                } else if (!hasOverlayPerm) {
                    overlayOn = false
                }
                ignoringBattery = context.getSystemService(PowerManager::class.java)
                    ?.isIgnoringBatteryOptimizations(context.packageName) ?: false
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubHeader("悬浮窗与效率工具", onBack)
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
                GroupSectionHeader("悬浮窗拍题", topPadding = 12.dp)
                LinkedGroup {
                    GroupSwitchRow(
                        title = "悬浮快捷球",
                        summary = if (hasOverlayPerm) "类似小白点的边缘吸附快捷球，点击展开识屏问答、拍照识图、剪贴板快问与悬浮解答" else "点击后前往系统设置授予悬浮窗权限",
                        icon = Icons.Rounded.PictureInPictureAlt,
                        checked = overlayOn,
                        onCheckedChange = { want ->
                            if (want && !OverlayPrefs.canDrawOverlays(context)) {
                                OverlayPrefs.setOverlayEnabled(context, true)
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    )
                                }.onFailure { controller.toast("无法打开系统悬浮窗设置页。") }
                            } else {
                                OverlayPrefs.setOverlayEnabled(context, want)
                                overlayOn = want
                                if (want) FloatingOverlayService.start(context) else FloatingOverlayService.stop(context)
                            }
                        },
                    )
                    GroupDivider()
                    GroupSwitchRow(
                        title = "屏幕框选识题",
                        summary = "首次使用授权一次即可连续识屏，关闭悬浮快捷球自动释放；若目标应用禁止录屏，将引导改用拍照识题。",
                        icon = Icons.Rounded.Screenshot,
                        checked = screenCapOn,
                        onCheckedChange = {
                            screenCapOn = it
                            OverlayPrefs.setScreenCaptureEnabled(context, it)
                        },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "拍照识题",
                        summary = "调用系统相机 → 拖拽框选 → 识别解题",
                        icon = Icons.Rounded.PhotoCamera,
                        onClick = { context.startActivity(CaptureBridgeActivity.cameraIntent(context, openFloating = overlayOn)) },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "立即截屏识题",
                        summary = if (screenCapOn) "截取当前屏幕 → 拖拽框选 → 识别解题" else "请先开启上方「屏幕框选识题」开关",
                        icon = Icons.Rounded.Crop,
                        badge = if (screenCapOn) null else "已关闭",
                        onClick = {
                            if (screenCapOn) {
                                context.startActivity(CaptureBridgeActivity.screenIntent(context, openFloating = overlayOn))
                            } else {
                                controller.toast("请先开启「屏幕框选识题」开关。")
                            }
                        },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "默认拍题提示词",
                        summary = solvePrompt,
                        icon = Icons.Rounded.EditNote,
                        onClick = { showPromptDialog = true },
                    )
                }

                GroupSectionHeader("后台运行与诊断")
                LinkedGroup {
                    GroupSwitchRow(
                        title = "后台生成保活与完成通知",
                        summary = "切后台保持连接不断流，完成后发无横幅静默提醒",
                        icon = Icons.Rounded.NotificationsNone,
                        checked = keepAliveOn,
                        onCheckedChange = { want ->
                            keepAliveOn = want
                            OverlayPrefs.setBgKeepAliveEnabled(context, want)
                            if (want && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "防后台冻结 · 电池优化引导",
                        summary = if (ignoringBattery) "已允许后台无限制运行" else "一加/小米/vivo 等系统可能冻结后台生成，点击前往放行",
                        icon = Icons.Rounded.BatteryChargingFull,
                        badge = if (ignoringBattery) "已放行" else "建议",
                        badgeTint = if (ignoringBattery) colors.accent else colors.copperText,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                )
                            }.onFailure { controller.toast("无法打开应用详情设置。") }
                        },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "一键打包脱敏诊断信息",
                        summary = "不含 API Key、令牌、邮箱或任何对话正文",
                        icon = Icons.Rounded.BugReport,
                        onClick = { showDiagDialog = true },
                    )
                }

                Spacer(Modifier.height(PortaSpacing.space6))
                SettingsInfoNoticeCard(
                    title = "隐私与使用说明",
                    body = "悬浮快捷球仅在你主动点击时调用相机或按需抓帧，空闲时自动暂停采集，关闭悬浮球立即释放投屏权限。也可以在下拉快捷设置中添加「Porta 拍题」磁贴，或在任意 App 点「分享 → Porta」。",
                )
            }
        }
    }

    if (showPromptDialog) {
        var draft by remember(solvePrompt) { mutableStateOf(solvePrompt) }
        StudioDialog(onDismiss = { showPromptDialog = false }) {
            Text("默认拍题提示词", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(10.dp))
            StudioTextField(
                value = draft,
                onValueChange = { draft = it.take(400) },
                placeholder = OverlayPrefs.DEFAULT_SOLVE_PROMPT,
                singleLine = false,
                minLines = 3,
                maxLines = 6,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("恢复默认", primary = false, outlined = true, modifier = Modifier.weight(1f)) {
                    OverlayPrefs.setSolvePrompt(context, OverlayPrefs.DEFAULT_SOLVE_PROMPT)
                    solvePrompt = OverlayPrefs.DEFAULT_SOLVE_PROMPT
                    showPromptDialog = false
                }
                StudioPillButton("保存", primary = true, modifier = Modifier.weight(1f)) {
                    OverlayPrefs.setSolvePrompt(context, draft)
                    solvePrompt = OverlayPrefs.solvePrompt(context)
                    showPromptDialog = false
                }
            }
        }
    }

    if (showDiagDialog) {
        val preview = remember { DiagnosticsBundle.buildReport(context, controller) }
        StudioDialog(onDismiss = { showDiagDialog = false }) {
            Text("脱敏诊断预览", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("已自动剥离密钥、令牌、邮箱与全部对话内容。", color = colors.textSecondary, style = PortaType.bodyMedium)
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(PortaSpacing.shapeS)
                    .background(colors.codeBg)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                Text(preview, color = colors.codeText, style = PortaType.code)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("取消", primary = false, outlined = true, modifier = Modifier.weight(1f)) { showDiagDialog = false }
                StudioPillButton("分享报告", primary = true, modifier = Modifier.weight(1.3f)) {
                    val ok = DiagnosticsBundle.shareReport(context, controller)
                    if (!ok) controller.toast("诊断包导出失败。")
                    showDiagDialog = false
                }
            }
        }
    }
}
