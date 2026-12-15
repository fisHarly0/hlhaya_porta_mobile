package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.LinkedCard
import com.hlhaya.porta.ui.components.LinkedCardGroup
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.components.linkedCardShape
import com.hlhaya.porta.ui.components.portaSheen
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PlazaGroup
import com.hlhaya.porta.ui.theme.PlazaModel
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import java.util.Locale

/**
 * Official hlhaya Model Plaza sheet: group-first browsing and cross-group same-model comparison.
 * Strictly honors mobile-core-0150: LOGIN_ENABLED remains false until production server deploys
 * PORTA_ENABLED=true and release-signed HTTPS App Link. Never auto-selects a paid group.
 */
object PlazaConfig {
    const val LOGIN_ENABLED: Boolean = false
}

@Composable
fun PlazaSheet(
    snapshot: PortaSnapshot,
    controller: PortaController,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    var mode by remember { mutableIntStateOf(0) } // 0=按分组浏览, 1=同名跨组对比
    var pickedGroupId by remember(snapshot.groups, snapshot.groupId) {
        mutableStateOf(snapshot.groupId.takeIf { id -> snapshot.groups.any { it.id == id } } ?: snapshot.groups.firstOrNull()?.id ?: 0L)
    }
    var query by remember { mutableStateOf("") }
    var pendingPick by remember { mutableStateOf<Pair<PlazaGroup, PlazaModel>?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(PortaTags.PLAZA)
                .background(colors.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioIconButton(Icons.Rounded.Close, "关闭模型广场", onDismiss, containerColor = colors.panel, size = 36.dp)
                    Column {
                        Text("hlhaya 模型广场", color = colors.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            snapshot.balance,
                            color = colors.copper,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                if (snapshot.groups.isNotEmpty()) {
                    StudioIconButton(Icons.Rounded.Refresh, "刷新目录", { controller.refresh() }, containerColor = colors.panel, size = 36.dp)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                if (snapshot.groups.isEmpty()) {
                    // Unlinked or pending server rollout state
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.panel)
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.Public, null, tint = colors.copper, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (PlazaConfig.LOGIN_ENABLED) "使用系统浏览器登录 hlhaya" else "官方浏览器授权待站点部署上线",
                            color = colors.text,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (PlazaConfig.LOGIN_ENABLED) {
                                "登录后将拉取你当前账号可调用的分组与文字模型目录，由你明确选组后进入独立隔离对话，无需手动创建 API 密钥。"
                            } else {
                                "Android 客户端 PKCE 授权与模型广场界面已就绪。当前等待 api.hlhaya.cn 生产环境开启 PORTA_ENABLED 与正式签名 App Link 验签；期间可在设置页继续使用个人 API 密钥或自定义 HTTPS 服务。"
                            },
                            color = colors.subText,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(18.dp))
                        if (PlazaConfig.LOGIN_ENABLED) {
                            StudioPillButton(
                                text = "前往浏览器授权登录",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { controller.login() },
                            )
                        } else {
                            StudioBadge("生产门禁开启中 · 个人密钥可用", colors.copper, colors.copperSoft)
                        }
                    }
                } else {
                    PortaSlidingSegment(
                        options = listOf(0 to "按分组浏览", 1 to "跨组模型对比"),
                        selected = mode,
                        compact = true,
                        onSelect = { mode = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    StudioTextField(value = query, onValueChange = { query = it }, placeholder = "搜索模型名称")
                    Spacer(Modifier.height(10.dp))

                    if (mode == 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            snapshot.groups.forEach { g ->
                                val active = g.id == pickedGroupId
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .portaSheen(active)
                                        .background(if (active) colors.accent else colors.panel)
                                        .clickable { PortaHaptics.tick(view); pickedGroupId = g.id }
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                ) {
                                    Text(
                                        g.name,
                                        color = if (active) colors.onAccent else colors.text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        formatGroupRate(g),
                                        color = if (active) colors.onAccent.copy(alpha = 0.85f) else colors.copper,
                                        fontSize = 11.5.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        val activeGroup = snapshot.groups.firstOrNull { it.id == pickedGroupId }
                        val filtered = activeGroup?.models.orEmpty().filter {
                            query.isBlank() || it.name.contains(query.trim(), ignoreCase = true)
                        }
                        if (activeGroup != null) {
                            LinkedCardGroup {
                                filtered.forEachIndexed { idx, model ->
                                    LinkedCard(
                                        shape = linkedCardShape(idx, filtered.size),
                                        onClick = { pendingPick = activeGroup to model },
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(model.name, color = colors.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                                Text(formatModelRateNote(activeGroup, model), color = colors.subText, fontSize = 12.sp)
                                            }
                                            if (snapshot.groupId == activeGroup.id && snapshot.model == model.name) {
                                                StudioBadge("当前", colors.accent, colors.accentSoft)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val pairs = remember(snapshot.groups, query) {
                            snapshot.groups.flatMap { g -> g.models.map { g to it } }
                                .filter { query.isBlank() || it.second.name.contains(query.trim(), ignoreCase = true) }
                                .sortedBy { it.second.name }
                        }
                        LinkedCardGroup {
                            pairs.forEachIndexed { idx, (g, m) ->
                                LinkedCard(
                                    shape = linkedCardShape(idx, pairs.size),
                                    onClick = { pendingPick = g to m },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(m.name, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text("${g.name} · ${formatModelRateNote(g, m)}", color = colors.subText, fontSize = 12.sp)
                                        }
                                        StudioBadge(formatGroupRate(g), colors.copper, colors.copperSoft)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingPick?.let { (group, model) ->
        StudioDialog(onDismiss = { pendingPick = null }) {
            Text("确认进入此分组？", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "分组：${group.name}（${formatGroupRate(group)}）\n模型：${model.name}\n计费提示：${formatModelRateNote(group, model)}\n\n切换分组将进入该分组的独立对话空间，不会带入旧组历史，费用按站点实际结算为准。",
                color = colors.subText,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("取消", primary = false, modifier = Modifier.weight(1f)) { pendingPick = null }
                StudioPillButton("确认使用", modifier = Modifier.weight(1f)) {
                    controller.selectGroup(group.id, model.name)
                    pendingPick = null
                    onDismiss()
                }
            }
        }
    }
}

private fun formatGroupRate(g: PlazaGroup): String {
    val userRate = g.userRateMultiplier
    return if (userRate != null) {
        String.format(Locale.US, "你的倍率 %.2fx", userRate)
    } else {
        String.format(Locale.US, "组倍率 %.2fx", g.rateMultiplier)
    }
}

private fun formatModelRateNote(g: PlazaGroup, m: PlazaModel): String = when {
    m.fixedSaleRate != null -> String.format(Locale.US, "固定售价倍率 %.2fx（不再乘组倍率）", m.fixedSaleRate)
    m.rateMultiplier != null -> String.format(Locale.US, "模型倍率 %.2fx · 组 %s", m.rateMultiplier, formatGroupRate(g))
    else -> "按站点实际调用定价（${formatGroupRate(g)}）"
}
