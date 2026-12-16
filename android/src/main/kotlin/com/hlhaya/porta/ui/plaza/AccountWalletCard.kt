package com.hlhaya.porta.ui.plaza

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSnapshot

@Composable
fun AccountAvatar(
    name: String,
    size: Dp = 40.dp,
    official: Boolean = true,
) {
    val colors = LocalPortaColors.current
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "H"
    val bg = if (official) colors.accentSoft else colors.panelHi
    val fg = if (official) colors.accent else colors.text
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = fg,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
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
    val statusText = when {
        snapshot.groups.isNotEmpty() && snapshot.isOfficial -> "免密钥直连"
        snapshot.groups.isNotEmpty() -> "官方广场"
        snapshot.isOfficial -> "已连接"
        account.signedIn -> "已登录"
        else -> "未登录"
    }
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
            .clip(RoundedCornerShape(22.dp))
            .background(colors.panel)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(18.dp),
    ) {
        // Row 1: Identity header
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
                AccountAvatar(name = displayName, size = 42.dp, official = signed)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = displayName,
                            color = colors.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StudioBadge(
                            text = statusText,
                            fg = if (signed) colors.accent else colors.subText,
                            bg = if (signed) colors.accentSoft else colors.panelHi,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = colors.subText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (signed && (onRefresh != null || onLogout != null)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onRefresh != null) {
                        StudioIconButton(Icons.Rounded.Refresh, "刷新余额与目录", onRefresh, containerColor = colors.panelHi, size = 34.dp, iconSize = 17.dp)
                    }
                    if (onLogout != null) {
                        StudioIconButton(Icons.AutoMirrored.Rounded.Logout, "退出官方账号", onLogout, tint = colors.error, containerColor = colors.panelHi, size = 34.dp, iconSize = 17.dp)
                    }
                }
            }
        }

        // Row 2: Editorial Wallet Balance Hero (only when signed in)
        if (signed) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(parsed.label, color = colors.subText, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = parsed.amount,
                            color = if (parsed.available) colors.text else colors.subText,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        if (parsed.unit.isNotBlank()) {
                            Text(
                                text = parsed.unit,
                                color = colors.copper,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }
                if (channelLabel.isNotBlank() || modelCountText.isNotBlank()) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (channelLabel.isNotBlank()) {
                            Text(
                                text = channelLabel,
                                color = colors.text,
                                fontSize = 12.5.sp,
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
                                fontSize = 11.5.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }
        }

        if (footerActions != null) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = footerActions,
            )
        }
    }
}
