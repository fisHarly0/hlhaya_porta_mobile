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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.HexAvatar
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaSnapshot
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
 * Account & Wallet summary card shared by PersonalScreen and PlazaSheet (DESIGN.md §7.6 & §7.7):
 * - Avatar + nickname + email/channel subtitle + overflow menu
 * - Balance in `displaySmall` (`money` color, `tnum`)
 * - Footer action slot (e.g., single primary "兑换码充值" button).
 */
@Composable
fun AccountWalletCard(
    snapshot: PortaSnapshot,
    balanceHeadline: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    footerActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val account = snapshot.account
    val parsed = ModelCatalog.parseBalance(balanceHeadline)
    val signed = snapshot.isOfficial || account.signedIn || snapshot.groups.isNotEmpty()
    val displayName = account.displayName.ifBlank {
        if (snapshot.isOfficial) "hlhaya 官方通道" else "hlhaya 官方账号"
    }
    val subtitle = when {
        account.email.isNotBlank() -> account.email
        snapshot.isOfficial -> "个人密钥通道已连接"
        else -> "登录以同步余额、卡包与专用通道"
    }
    val statusBadge = when {
        snapshot.isOfficial -> "已连接"
        snapshot.groups.isNotEmpty() -> "模型广场"
        account.signedIn -> "已登录"
        else -> null
    }
    var menuExpanded by remember { mutableStateOf(false) }
    val channelSummary = when {
        snapshot.currentGroup != null -> snapshot.currentGroup!!.name
        account.activeKey != null -> "${account.activeKey!!.groupName} · ${account.activeKey!!.name}"
        account.signedIn && account.keys.isNotEmpty() -> "可用密钥 ${account.keys.size} 把"
        snapshot.groups.isNotEmpty() -> "可用分组 ${snapshot.groups.size} 个"
        else -> ""
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier
            )
            .padding(if (compact) 14.dp else 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
                AccountAvatar(name = displayName, size = if (compact) 36.dp else 40.dp, official = signed)
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = displayName,
                            color = colors.text,
                            style = PortaType.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (statusBadge != null) {
                            StudioBadge(
                                text = statusBadge,
                                fg = colors.onPrimaryContainer,
                                bg = colors.primaryContainer,
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        style = PortaType.bodySmall,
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
                        size = 36.dp,
                        iconSize = 18.dp,
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colors.surface,
                    ) {
                        if (onRefresh != null) {
                            DropdownMenuItem(
                                text = { Text("刷新余额与目录", color = colors.text, style = PortaType.bodyMedium) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onRefresh()
                                },
                            )
                        }
                        if (onLogout != null) {
                            DropdownMenuItem(
                                text = { Text("退出当前账号", color = colors.danger, style = PortaType.bodyMedium) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = colors.danger, modifier = Modifier.size(18.dp)) },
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

        if (signed) {
            Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
            HorizontalDivider(thickness = 1.dp, color = colors.outline)
            Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(parsed.label, color = colors.textSecondary, style = PortaType.labelMedium)
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = parsed.amount,
                            color = if (parsed.available) colors.money else colors.textSecondary,
                            style = PortaType.displaySmall.tnum(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alignByBaseline(),
                        )
                        if (parsed.unit.isNotBlank()) {
                            Text(
                                text = parsed.unit,
                                color = colors.textSecondary,
                                style = PortaType.labelMedium,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                }
                if (channelSummary.isNotBlank()) {
                    Text(
                        text = channelSummary,
                        color = colors.textSecondary,
                        style = PortaType.bodySmall.tnum(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
                    )
                }
            }
        }

        if (footerActions != null) {
            Spacer(Modifier.height(if (compact) 10.dp else 14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = footerActions,
            )
        }
    }
}
