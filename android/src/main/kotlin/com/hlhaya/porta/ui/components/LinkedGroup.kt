package com.hlhaya.porta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

/**
 * Precision single-container grouped list (Visual Spec v1 §3.3):
 * One rounded `panel` container with `radiusL` (20dp) + `0.5dp` hairline border, zero shadows.
 * Internal rows sit flush and are separated by `GroupDivider` (0.5dp hairline indented to text start).
 */
@Composable
fun LinkedGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPortaColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL),
        content = content,
    )
}

/**
 * Hairline 0.5dp row divider indented to the start of row text (`52dp` when leading 20dp icon is present).
 */
@Composable
fun GroupDivider(
    hasIcon: Boolean = true,
    insetStart: Dp = if (hasIcon) 52.dp else PortaSpacing.space4,
) {
    val colors = LocalPortaColors.current
    HorizontalDivider(
        modifier = Modifier.padding(start = insetStart),
        thickness = PortaSpacing.hairline,
        color = colors.hairline,
    )
}

/**
 * Quiet section header above a `LinkedGroup` (Visual Spec v1 §3.3 & §6.5).
 * Uses neutral `subText` + Medium; switches to `monoMicro` + optional English label in Terminal Night.
 */
@Composable
fun GroupSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    terminalTag: String? = null,
    topPadding: Dp = PortaSpacing.space6,
) {
    val colors = LocalPortaColors.current
    val displayText = if (colors.isTerminalDark && !terminalTag.isNullOrBlank()) terminalTag else title
    Text(
        text = displayText,
        color = colors.subText,
        style = if (colors.isTerminalDark) PortaType.monoMicro else PortaType.caption,
        fontWeight = FontWeight.Medium,
        modifier = modifier.padding(
            start = PortaSpacing.space1,
            top = topPadding,
            bottom = PortaSpacing.space2,
        ),
    )
}

/**
 * Navigation row inside a `LinkedGroup`.
 * Minimum height 56dp (single-line) / 68dp (with summary), monochrome 20dp `colors.icon`.
 */
@Composable
fun GroupNavRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    badge: String? = null,
    badgeTint: Color? = null,
    monoBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val minH = if (summary.isNotBlank()) 68.dp else 56.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minH)
            .clickable(
                interactionSource = src,
                indication = PortaLiquidIndication(colors.isDark),
                role = Role.Button,
            ) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = PortaSpacing.space3),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.icon, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(PortaSpacing.space4))
            }
            Column {
                Text(
                    text = title,
                    color = colors.text,
                    style = PortaType.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (summary.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        color = colors.subText,
                        style = PortaType.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!badge.isNullOrBlank()) {
                val fg = badgeTint ?: colors.accent
                val bg = if (fg == colors.copperText) colors.copperSoft else fg.copy(alpha = 0.12f)
                if (monoBadge) {
                    MonoTag(badge, fg = fg, bg = bg)
                } else {
                    StudioBadge(badge, fg = fg, bg = bg)
                }
                Spacer(Modifier.width(PortaSpacing.space2))
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.subText.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Toggle switch row inside a `LinkedGroup` with single merged TalkBack switch semantics.
 */
@Composable
fun GroupSwitchRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val minH = if (summary.isNotBlank()) 68.dp else 56.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minH)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = src,
                indication = PortaLiquidIndication(colors.isDark),
            ) {
                PortaHaptics.tick(view)
                onCheckedChange(it)
            }
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = PortaSpacing.space3),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.icon, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(PortaSpacing.space4))
            }
            Column {
                Text(
                    text = title,
                    color = if (enabled) colors.text else colors.subText,
                    style = PortaType.label,
                )
                if (summary.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(text = summary, color = colors.subText, style = PortaType.caption)
                }
            }
        }
        StudioSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * Segmented control row inside a `LinkedGroup`.
 */
@Composable
fun <T> GroupSegmentRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val colors = LocalPortaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.icon, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(PortaSpacing.space4))
            }
            Column {
                Text(title, color = colors.text, style = PortaType.label)
                if (summary.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(summary, color = colors.subText, style = PortaType.caption)
                }
            }
        }
        Spacer(Modifier.height(PortaSpacing.space3))
        PortaSlidingSegment(
            options = options,
            selected = selected,
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
