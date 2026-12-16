package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.HexAvatar
import com.hlhaya.porta.ui.components.MonoTag
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum

@Composable
fun AccountAvatar(
    name: String,
    size: Dp = 40.dp,
    official: Boolean = true,
) {
    HexAvatar(name = name, size = size, official = official)
}

/**
 * Editorial Studio Account & Wallet card shared by PlazaSheet and PersonalScreen.
 * Clean typographic hierarchy: monogram identity, crisp tabular balance hero, hairline meta strip.
 */
@Composable
fun AccountWalletCard(
    snapshot: PortaSnapshot,
    balanceHeadline: String,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    footerActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalPortaColors.current
    val account = snapshot.account
    val parsed = ModelCatalog.parseBalance(balanceHeadline)
    val signed = snapshot.isOfficial || account.signedIn || snapshot.groups.isNotEmpty()
    val displayName = account.displayName.ifBlank { if (snapshot.isOfficial) "hlhaya 官方密钥" else "hlhaya 官方服务" }
    val subtitle = when {
        account.email.isNotBlank() -> account.email
        snapshot.isOfficial -> "api.hlhaya.cn · 个人密钥直连"
        else -> "应用内原生登录 · api.hlhaya.cn"
    }
    val statusTag = when {
        snapshot.groups.isNotEmpty() && snapshot.isOfficial -> "PLAZA"
        snapshot.groups.isNotEmpty() -> "PLAZA"
        snapshot.isOfficial -> "ONLINE"
        account.signedIn -> "ONLINE"
        else -> "OFFLINE"
    }
    var menuExpanded by remember { mutableStateOf(false) }
    val channelLabel = when {
        snapshot.currentGroup != null -> snapshot.currentGroup!!.name
        account.activeKey != null -> "${account.activeKey!!.groupName} · ${account.activeKey!!.name}"
        snapshot.groups.isNotEmpty() -> "${snapshot.groups.size} 个可用分组"
        account.signedIn && account.keys.isNotEmpty() -> "${account.keys.size} 把可用密钥"
        snapshot.isOfficial -> "个人密钥通道"
        else -> ""
    }
    val modelCountText = when {
        snapshot.groups.isNotEmpty() -> "${snapshot.groups.sumOf { it.models.size }} 个广场模型"
        snapshot.models.isNotEmpty() -> "${snapshot.models.size} 个可用模型"
        else -> ""
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
            .padding(PortaSpacing.space4),
    ) {
        // Row 1: Hexagonal monogram identity + overflow menu (Refresh / Logout tucked cleanly into "⋯")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space3),
                modifier = Modifier.weight(1f).padding(end = PortaSpacing.space2),
            ) {
                AccountAvatar(name = displayName, size = 42.dp, official = signed)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2)) {
                        Text(
                            text = displayName,
                            color = colors.text,
                            style = PortaType.body,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        MonoTag(
                            text = statusTag,
                            fg = if (signed) colors.accent else colors.subText,
                            bg = if (signed) colors.accentSoft else colors.panelHi,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = colors.subText,
                        style = PortaType.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (signed && (onRefresh != null || onLogout != null)) {
                Box {
                    StudioIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "账号更多操作",
                        onClick = { menuExpanded = true },
                        containerColor = colors.surfaceSunken,
                        size = 36.dp,
                        iconSize = 18.dp,
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colors.panel,
                    ) {
                        if (onRefresh != null) {
                            DropdownMenuItem(
                                text = { Text("刷新余额与目录", color = colors.text, style = PortaType.label) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = colors.icon, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onRefresh()
                                },
                            )
                        }
                        if (onLogout != null) {
                            DropdownMenuItem(
                                text = { Text("退出官方账号", color = colors.error, style = PortaType.label) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = colors.error, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onLogout()
                                },
                            )
                        }
                    }
                }
            }
        }

        // Row 2: Sole visual focal point — Editorial Tabular Wallet Balance Hero
        if (signed) {
            val stackedMeta = LocalDensity.current.fontScale >= 1.15f
            Spacer(Modifier.height(PortaSpacing.space4))
            Box(Modifier.fillMaxWidth().height(PortaSpacing.hairline).background(colors.hairline))
            Spacer(Modifier.height(PortaSpacing.space4))
            if (stackedMeta) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(parsed.label, color = colors.subText, style = PortaType.caption)
                    Spacer(Modifier.height(PortaSpacing.space1))
                    Row(horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2)) {
                        Text(
                            text = parsed.amount,
                            color = if (parsed.available) colors.text else colors.subText,
                            style = PortaType.display,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alignByBaseline(),
                        )
                        if (parsed.unit.isNotBlank()) {
                            Text(
                                text = parsed.unit,
                                color = colors.copperText,
                                style = PortaType.micro,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                    if (channelLabel.isNotBlank() || modelCountText.isNotBlank()) {
                        Spacer(Modifier.height(PortaSpacing.space2))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (channelLabel.isNotBlank()) {
                                Text(
                                    text = channelLabel,
                                    color = colors.text,
                                    style = PortaType.caption,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = PortaSpacing.space2),
                                )
                            }
                            if (modelCountText.isNotBlank()) {
                                Text(
                                    text = modelCountText,
                                    color = colors.subText,
                                    style = PortaType.caption.tnum(),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(parsed.label, color = colors.subText, style = PortaType.caption)
                        Spacer(Modifier.height(PortaSpacing.space1))
                        Row(horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2)) {
                            Text(
                                text = parsed.amount,
                                color = if (parsed.available) colors.text else colors.subText,
                                style = PortaType.display,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.alignByBaseline(),
                            )
                            if (parsed.unit.isNotBlank()) {
                                Text(
                                    text = parsed.unit,
                                    color = colors.copperText,
                                    style = PortaType.micro,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.alignByBaseline(),
                                )
                            }
                        }
                    }
                    if (channelLabel.isNotBlank() || modelCountText.isNotBlank()) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(1f).padding(start = PortaSpacing.space3),
                        ) {
                            if (channelLabel.isNotBlank()) {
                                Text(
                                    text = channelLabel,
                                    color = colors.text,
                                    style = PortaType.caption,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (modelCountText.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = modelCountText,
                                    color = colors.subText,
                                    style = PortaType.caption.tnum(),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (footerActions != null) {
            Spacer(Modifier.height(PortaSpacing.space4))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
                content = footerActions,
            )
        }
    }
}
