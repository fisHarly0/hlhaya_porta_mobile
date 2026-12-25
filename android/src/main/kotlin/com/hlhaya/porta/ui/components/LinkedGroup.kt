package com.hlhaya.porta.ui.components

import androidx.compose.foundation.LocalIndication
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

/**
 * Adaptive grouped card stack:
 * - In Day / Night / Custom (`shapes.seamGap > 0.dp`): Frameless linked cards — outer `l` (20dp) corners,
 *   inner `seamShape` (4dp) corners per row via `portaGroupRow()`, and `3dp` physical background gap (`GroupDivider`), zero `1dp` borders!
 * - In Hidden Terminal (`shapes.seamGap == 0.dp`): Sharp `0dp` `surface` container with `1dp` phosphor `groupBorder` and `1dp` `outline` dividers.
 */
@Composable
fun LinkedGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val isFramelessLinked = shapes.seamGap > 0.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .then(
                if (isFramelessLinked) Modifier
                else Modifier
                    .background(colors.surface)
                    .then(
                        if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l)
                        else Modifier
                    )
            ),
        content = content,
    )
}

/**
 * Applies the `4dp` inner-seam card slice surface in rounded modes (intersecting with `LinkedGroup`'s outer `20dp` clip
 * so first/last outer corners are 20dp and inner seams are 4dp!), while remaining transparent inside Terminal's 1dp box.
 */
fun Modifier.portaGroupRow(): Modifier = composed {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    if (shapes.seamGap > 0.dp) {
        this.clip(shapes.seamShape).background(colors.surface)
    } else {
        this
    }
}

/**
 * In Day / Night / Custom: `3.dp` physical background gap separating frameless linked card slices.
 * In Hidden Terminal: `1.dp` `outline` phosphor horizontal rule.
 */
@Composable
fun GroupDivider(
    hasIcon: Boolean = true,
    insetStart: Dp = if (hasIcon) 56.dp else PortaSpacing.gutter,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    if (shapes.seamGap > 0.dp) {
        Spacer(Modifier.fillMaxWidth().height(shapes.seamGap))
    } else {
        HorizontalDivider(
            modifier = Modifier.padding(start = insetStart),
            thickness = 1.dp,
            color = colors.outline,
        )
    }
}

@Composable
fun GroupSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") terminalTag: String? = null,
    topPadding: Dp = PortaSpacing.sectionGap,
) {
    val colors = LocalPortaColors.current
    Text(
        text = title,
        color = colors.textSecondary,
        style = PortaType.labelMedium,
        modifier = modifier.padding(
            start = 4.dp,
            top = topPadding,
            bottom = PortaSpacing.headerToContent,
        ),
    )
}

@Composable
fun GroupNavRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    badge: String? = null,
    badgeTint: Color? = null,
    @Suppress("UNUSED_PARAMETER") monoBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    val hasSummary = summary.isNotBlank()
    val minH = if (hasSummary) 64.dp else 56.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .portaGroupRow()
            .heightIn(min = minH)
            .clickable(
                interactionSource = src,
                indication = indication,
                role = Role.Button,
            ) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = PortaSpacing.gutter, vertical = PortaSpacing.rowPaddingV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
            }
            Column {
                Text(
                    text = title,
                    color = colors.text,
                    style = if (hasSummary) PortaType.titleMedium else PortaType.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasSummary) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        color = colors.textSecondary,
                        style = PortaType.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!badge.isNullOrBlank()) {
                val fg = badgeTint ?: colors.primary
                val bg = when (fg) {
                    colors.money -> colors.moneyContainer
                    colors.primary -> colors.primaryContainer
                    colors.danger -> colors.dangerContainer
                    else -> fg.copy(alpha = 0.14f)
                }
                val resolvedFg = if (fg == colors.primary) colors.onPrimaryContainer else fg
                StudioBadge(badge, fg = resolvedFg, bg = bg)
                Spacer(Modifier.width(PortaSpacing.inline))
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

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
    val indication = LocalIndication.current
    val hasSummary = summary.isNotBlank()
    val minH = if (hasSummary) 64.dp else 56.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .portaGroupRow()
            .heightIn(min = minH)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = src,
                indication = indication,
            ) {
                PortaHaptics.tick(view)
                onCheckedChange(it)
            }
            .padding(horizontal = PortaSpacing.gutter, vertical = PortaSpacing.rowPaddingV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
            }
            Column {
                Text(
                    text = title,
                    color = if (enabled) colors.text else colors.textTertiary,
                    style = if (hasSummary) PortaType.titleMedium else PortaType.bodyLarge,
                )
                if (hasSummary) {
                    Spacer(Modifier.height(2.dp))
                    Text(text = summary, color = colors.textSecondary, style = PortaType.bodyMedium)
                }
            }
        }
        StudioSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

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
    val hasSummary = summary.isNotBlank()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .portaGroupRow()
            .padding(horizontal = PortaSpacing.gutter, vertical = PortaSpacing.rowPaddingV),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
            }
            Column {
                Text(title, color = colors.text, style = if (hasSummary) PortaType.titleMedium else PortaType.bodyLarge)
                if (hasSummary) {
                    Spacer(Modifier.height(2.dp))
                    Text(summary, color = colors.textSecondary, style = PortaType.bodyMedium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PortaSlidingSegment(
            options = options,
            selected = selected,
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
