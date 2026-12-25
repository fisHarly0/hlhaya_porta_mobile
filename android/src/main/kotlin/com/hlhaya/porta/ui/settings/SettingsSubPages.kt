package com.hlhaya.porta.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.*
import com.hlhaya.porta.ui.theme.*

@Composable
internal fun SettingsSubHeader(
    title: String,
    onBack: () -> Unit,
) {
    PortaSubPageTopBar(title = title, onBack = onBack)
}

@Composable
internal fun SettingsInfoNoticeCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .background(colors.surface)
            .then(if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier)
            .padding(16.dp),
    ) {
        Text(title, color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(body, color = colors.textSecondary, style = PortaType.bodyMedium)
    }
}

/**
 * Four-mode Appearance & Motion page:
 * - 白天 (Rounded warm paper + forest emerald)
 * - 黑夜 (Rounded warm graphite dark)
 * - 自定义 (8 famous named pigment presets incl. 克莱因蓝 + Light/Dark base + custom #RRGGBB Hex)
 * - 终端 (Hidden 4th mode — only shown after 13-tap unlock in About, with one-tap re-hide)
 */
@Composable
internal fun AppearanceSubPage(
    prefs: AppearancePrefs,
    controller: PortaController,
    onReplayOpening: () -> Unit,
    onBack: () -> Unit,
    onToast: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    remember(context) { PortaThemeStore.ensureLoaded(context) }
    val extra by PortaThemeStore.state.collectAsState()
    val activeMode = resolveActiveMode(prefs, extra, systemDark)
    val showTerminalOption = extra.terminalUnlocked || prefs.terminalDark

    var hexDraft by remember(extra.customHex) { mutableStateOf(extra.customHex) }

    fun applyBuiltin(theme: Int, terminal: Boolean) {
        PortaThemeStore.selectBuiltin(context)
        controller.appearance(theme, 1.0, prefs.speed, true, terminal, prefs.intro, prefs.introSeen)
    }

    fun applyCustom(hex: String = extra.customHex, dark: Boolean = extra.customDark) {
        val norm = normalizeHex(hex) ?: extra.customHex
        PortaThemeStore.updateCustom(context, enabled = true, hex = norm, dark = dark)
        controller.appearance(if (dark) 2 else 1, 1.0, prefs.speed, true, false, prefs.intro, prefs.introSeen)
    }

    fun saveMotion(speed: Double = prefs.speed, intro: Boolean = prefs.intro) {
        controller.appearance(prefs.theme, 1.0, speed, true, prefs.terminalDark, intro, prefs.introSeen)
    }

    val modeOptions = buildList {
        add(PortaThemeMode.DAY to "白天")
        add(PortaThemeMode.NIGHT to "黑夜")
        add(PortaThemeMode.CUSTOM to "自定义")
        if (showTerminalOption) add(PortaThemeMode.TERMINAL to "终端")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubHeader("外观与动效", onBack)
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
                GroupSectionHeader("主题模式", topPadding = 12.dp)
                PortaSlidingSegment(
                    options = modeOptions,
                    selected = activeMode,
                    onSelect = { mode ->
                        when (mode) {
                            PortaThemeMode.DAY -> applyBuiltin(theme = 1, terminal = false)
                            PortaThemeMode.NIGHT -> applyBuiltin(theme = 2, terminal = false)
                            PortaThemeMode.CUSTOM -> applyCustom()
                            PortaThemeMode.TERMINAL -> applyBuiltin(theme = 2, terminal = true)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                LiveThemePreviewCard(activeMode = activeMode, extra = extra)

                AnimatedVisibility(visible = activeMode == PortaThemeMode.CUSTOM) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GroupSectionHeader("自定义配色")
                        PortaSlidingSegment(
                            options = listOf(false to "浅色基底", true to "深色基底"),
                            selected = extra.customDark,
                            compact = true,
                            onSelect = { isDarkBase -> applyCustom(dark = isDarkBase) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FAMOUS_COLOR_PRESETS.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    pair.forEach { preset ->
                                        FamousColorTile(
                                            preset = preset,
                                            selected = extra.customHex.equals(preset.hex, ignoreCase = true),
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                hexDraft = preset.hex
                                                applyCustom(hex = preset.hex)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        val parsedHex = normalizeHex(hexDraft)
                        val swatchColor = parseHexColor(parsedHex ?: extra.customHex)
                        StudioTextField(
                            value = hexDraft,
                            onValueChange = { raw ->
                                val filtered = raw.take(7)
                                hexDraft = filtered
                                normalizeHex(filtered)?.let { valid -> applyCustom(hex = valid) }
                            },
                            label = "自定义色号（#RRGGBB）",
                            placeholder = "#002FA7",
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, LocalPortaColors.current.outlineStrong, CircleShape),
                                )
                            },
                            errorText = if (hexDraft.length >= 7 && parsedHex == null) "请输入 6 位十六进制色号，例如 #002FA7" else "",
                        )
                    }
                }

                AnimatedVisibility(visible = showTerminalOption && activeMode == PortaThemeMode.TERMINAL) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(12.dp))
                        PortaButton(
                            text = "重新隐藏终端模式",
                            variant = PortaButtonVariant.OUTLINED,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                PortaThemeStore.setTerminalUnlocked(context, false)
                                applyBuiltin(theme = 2, terminal = false)
                                onToast("已重新隐藏终端模式")
                            },
                        )
                    }
                }

                GroupSectionHeader("动效")
                LinkedGroup {
                    GroupSegmentRow(
                        title = "动效速度",
                        summary = "开启系统「移除动画」时将自动瞬切",
                        icon = Icons.Rounded.Speed,
                        options = MotionSpeed.entries.map { it to it.label },
                        selected = MotionSpeed.from(prefs.speed),
                        onSelect = { saveMotion(speed = it.encoded) },
                    )
                    GroupDivider()
                    GroupSwitchRow(
                        title = "开场动画",
                        summary = "每日首次打开播放完整几何入场，其余快速展开",
                        icon = Icons.Rounded.AutoAwesome,
                        checked = prefs.intro,
                        onCheckedChange = { saveMotion(intro = it) },
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "重播开场动画",
                        icon = Icons.Rounded.PlayCircleOutline,
                        onClick = onReplayOpening,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveThemePreviewCard(
    activeMode: PortaThemeMode,
    extra: ThemeExtraPrefs,
) {
    val c = LocalPortaColors.current
    val s = LocalPortaShapes.current
    val presetName = FAMOUS_COLOR_PRESETS.firstOrNull { it.hex.equals(extra.customHex, ignoreCase = true) }?.name
    val modeCaption = when (activeMode) {
        PortaThemeMode.DAY -> "圆角暖纸 · 深森绿（柔和联体无框卡片）"
        PortaThemeMode.NIGHT -> "圆角炭黑 · 薄荷绿（暗场柔和分层）"
        PortaThemeMode.CUSTOM -> "${presetName ?: extra.customHex} · ${if (extra.customDark) "深色基底" else "浅色基底"}"
        PortaThemeMode.TERMINAL -> "纯黑磷光 · 0dp 锐利直角 · 全等宽终端"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(s.l)
            .background(c.surface)
            .then(if (c.groupBorder != Color.Transparent) Modifier.border(1.dp, c.groupBorder, s.l) else Modifier)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(s.m)
                .background(c.bg)
                .border(1.dp, c.outline, s.m)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(s.userBubble)
                    .background(c.surfaceContainer)
                    .then(if (c.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, c.outline, s.userBubble) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text("解释量子隧穿效应的直觉图像", color = c.text, style = PortaType.bodySmall, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PortaMarkStatic(modifier = Modifier.size(14.dp))
                Text("Claude Sonnet 4.6", color = c.textSecondary, style = PortaType.labelSmall)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(s.s)
                    .background(c.surfaceContainer)
                    .then(if (c.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, c.outline, s.s) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("已思考 · 粒子波函数在势垒内呈指数衰减但非零", color = c.textSecondary, style = PortaType.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(s.button)
                        .background(c.primaryFill)
                        .then(if (c.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, c.primaryFillBorder, s.button) else Modifier)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("主按钮", color = c.onPrimaryFill, style = PortaType.labelSmall)
                }
                Box(
                    modifier = Modifier
                        .clip(s.button)
                        .background(c.surfaceContainer)
                        .then(if (c.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, c.outline, s.button) else Modifier)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("复制", color = c.textSecondary, style = PortaType.labelSmall)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(activeMode.label, color = c.text, style = PortaType.titleMedium)
            Text(modeCaption, color = c.textSecondary, style = PortaType.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FamousColorTile(
    preset: FamousColorPreset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .heightIn(min = 56.dp)
            .portaPressScale(src, 0.97f)
            .clip(shapes.m)
            .background(if (selected) colors.primaryContainer else colors.surface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.primary else colors.outline,
                shape = shapes.m,
            )
            .clickable(
                interactionSource = src,
                indication = PortaLiquidIndication(colors.isDark, colors.pressOverlay),
                role = Role.RadioButton,
            ) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(preset.swatch)
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = preset.name,
                color = if (selected) colors.onPrimaryContainer else colors.text,
                style = PortaType.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = preset.hex,
                color = colors.textSecondary,
                style = PortaType.labelSmall,
                maxLines = 1,
            )
        }
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = "已选", tint = colors.primary, modifier = Modifier.size(18.dp))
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
                .padding(horizontal = PortaSpacing.gutter)
                .padding(bottom = PortaSpacing.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                GroupSectionHeader("接口与协议", topPadding = 12.dp)
                LinkedGroup {
                    GroupNavRow(
                        title = "自定义 HTTPS 服务",
                        summary = if (snapshot.model.isNotBlank()) "当前模型：${snapshot.model}" else "填写服务地址、个人密钥与默认模型",
                        icon = Icons.Rounded.CloudQueue,
                        badge = if (snapshot.isOfficial) "官方空间" else "本机空间",
                        onClick = onOpenService,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "协议方言与单价",
                        summary = "Chat · DeepSeek · Responses · Anthropic · Gemini",
                        icon = Icons.Rounded.Api,
                        badge = if (snapshot.profiles.isNotEmpty()) "${snapshot.profiles.size} 项" else null,
                        onClick = onOpenProtocol,
                    )
                    GroupDivider()
                    GroupNavRow(
                        title = "官方账号与通道",
                        summary = when {
                            snapshot.isOfficial -> snapshot.balance
                            snapshot.groups.isNotEmpty() -> "${snapshot.groups.size} 个官方分组 · ${snapshot.balance}"
                            snapshot.account.signedIn -> "${snapshot.account.displayName} · 待连接通道"
                            else -> "应用内原生登录，直连官方通道与余额"
                        },
                        icon = Icons.Rounded.Public,
                        badge = when {
                            snapshot.isOfficial -> "已连接"
                            snapshot.groups.isNotEmpty() -> "模型广场"
                            snapshot.account.signedIn -> "已登录"
                            else -> "去登录"
                        },
                        badgeTint = if (snapshot.isOfficial || snapshot.groups.isNotEmpty()) colors.primary else colors.money,
                        onClick = onOpenPlaza,
                    )
                }

                Spacer(Modifier.height(PortaSpacing.space6))
                SettingsInfoNoticeCard(
                    title = "连接与计费安全",
                    body = "凭据通过 Android Keystore 硬件加密保存在本机，不会上传至第三方服务器。发生网络异常时应用不会静默重试计费请求。",
                )
            }
        }
    }
}
