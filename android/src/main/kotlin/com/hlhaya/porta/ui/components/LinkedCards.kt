package com.hlhaya.porta.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import kotlin.math.roundToInt

/**
 * Grouped card geometry mapped strictly to the 6-tier shape tokens (14dp outer / 6dp inner in Studio; 0dp in Terminal).
 */
@Composable
fun linkedCardShape(
    index: Int,
    total: Int,
    outer: Dp = LocalPortaShapes.current.cardOuterRadius,
    inner: Dp = LocalPortaShapes.current.cardInnerRadius,
): RoundedCornerShape = when {
    total <= 1 -> RoundedCornerShape(outer)
    index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
    index == total - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
    else -> RoundedCornerShape(inner)
}

@Composable
fun StudioSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    GroupSectionHeader(title = title, modifier = modifier)
}

@Composable
fun LinkedCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val gap = LocalPortaShapes.current.seamGap.takeIf { it > 0.dp } ?: 4.dp
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
fun LinkedCard(
    shape: RoundedCornerShape? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val resolvedShape = shape ?: shapes.m
    val src = remember { MutableInteractionSource() }
    val view = LocalView.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.portaPressScale(src, 0.97f) else Modifier)
            .clip(resolvedShape)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) {
                    Modifier.border(1.dp, colors.groupBorder, resolvedShape)
                } else {
                    Modifier
                }
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = src,
                        indication = PortaLiquidIndication(colors.isDark, colors.pressOverlay),
                        role = Role.Button,
                    ) {
                        PortaHaptics.tick(view)
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .padding(padding),
        content = content,
    )
}

@Composable
fun StudioSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val hasPrimaryOutline = colors.primaryFillBorder != Color.Transparent
    val trackTarget = when {
        checked && hasPrimaryOutline -> colors.primaryFill
        checked -> colors.primary
        else -> colors.surfaceContainerHigh
    }
    val track by animateColorAsState(
        targetValue = trackTarget,
        animationSpec = motion.enterSpring(),
        label = "swTrack",
    )
    val thumbPos by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = motion.springSnap(),
        label = "swThumb",
    )
    val switchSrc = remember { MutableInteractionSource() }
    val borderCol = when {
        checked && hasPrimaryOutline -> colors.primaryFillBorder
        !checked -> colors.outlineStrong
        else -> Color.Transparent
    }
    val thumbColor = when {
        checked && hasPrimaryOutline -> colors.primary
        checked -> colors.onPrimary
        else -> colors.textSecondary
    }
    Box(
        modifier = modifier
            .size(48.dp, 28.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(shapes.button)
            .background(track)
            .then(
                if (borderCol != Color.Transparent) Modifier.border(1.dp, borderCol, shapes.button) else Modifier
            )
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Switch,
                        interactionSource = switchSrc,
                        indication = null,
                    ) {
                        PortaHaptics.tick(view)
                        onCheckedChange(it)
                    }
                } else {
                    Modifier
                }
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((20.dp.toPx() * thumbPos).roundToInt(), 0) }
                .size(22.dp)
                .clip(shapes.button)
                .background(thumbColor),
        )
    }
}

@Composable
fun LinkedNavRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    badge: String? = null,
    badgeTint: Color? = null,
    shape: RoundedCornerShape? = null,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val hasSummary = summary.isNotBlank()
    LinkedCard(shape = shape, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                    Text(title, color = colors.text, style = if (hasSummary) PortaType.titleMedium else PortaType.bodyLarge)
                    if (hasSummary) {
                        Spacer(Modifier.height(2.dp))
                        Text(summary, color = colors.textSecondary, style = PortaType.bodyMedium)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!badge.isNullOrBlank()) {
                    val fg = badgeTint ?: colors.onPrimaryContainer
                    val bg = if (badgeTint != null) badgeTint.copy(alpha = 0.14f) else colors.primaryContainer
                    StudioBadge(badge, fg = fg, bg = bg)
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
}

@Composable
fun LinkedSwitchRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    checked: Boolean,
    enabled: Boolean = true,
    shape: RoundedCornerShape? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val resolvedShape = shape ?: shapes.m
    val view = LocalView.current
    val rowSrc = remember { MutableInteractionSource() }
    val hasSummary = summary.isNotBlank()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.portaPressScale(rowSrc, 0.97f) else Modifier)
            .clip(resolvedShape)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) {
                    Modifier.border(1.dp, colors.groupBorder, resolvedShape)
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = rowSrc,
                indication = PortaLiquidIndication(colors.isDark, colors.pressOverlay),
            ) {
                PortaHaptics.tick(view)
                onCheckedChange(it)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                        title,
                        color = if (enabled) colors.text else colors.textTertiary,
                        style = if (hasSummary) PortaType.titleMedium else PortaType.bodyLarge,
                    )
                    if (hasSummary) {
                        Spacer(Modifier.height(2.dp))
                        Text(summary, color = colors.textSecondary, style = PortaType.bodyMedium)
                    }
                }
            }
            StudioSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

@Composable
fun <T> LinkedSegmentRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    options: List<Pair<T, String>>,
    selected: T,
    shape: RoundedCornerShape? = null,
    onSelect: (T) -> Unit,
) {
    val colors = LocalPortaColors.current
    val hasSummary = summary.isNotBlank()
    LinkedCard(shape = shape) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
}

/**
 * Calm badge with `xs` (6dp) corner radius and `labelMedium` (DESIGN.md §4.2 & §3.2).
 */
@Composable
fun StudioBadge(
    text: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    val shapes = LocalPortaShapes.current
    val cleaned = text.trim().removePrefix("[").removeSuffix("]").trim()
    Box(
        modifier = modifier
            .clip(shapes.xs)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = cleaned,
            color = fg,
            style = PortaType.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun StudioPillButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    danger: Boolean = false,
    outlined: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val variant = when {
        danger -> PortaButtonVariant.DANGER
        outlined -> PortaButtonVariant.OUTLINED
        primary -> PortaButtonVariant.PRIMARY
        else -> PortaButtonVariant.TONAL
    }
    PortaButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        variant = variant,
        enabled = enabled,
        loading = loading,
    )
}

/**
 * 40dp circular icon button inside guaranteed >= 48dp touch target (DESIGN.md §6.2).
 */
@Composable
fun StudioIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    containerColor: Color = Color.Transparent,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    @Suppress("UNUSED_PARAMETER") lean: Boolean = false,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val hitSize = maxOf(size, PortaSpacing.touchTarget)
    val btnShape = if (containerColor != Color.Transparent) shapes.button else CircleShape
    Box(
        modifier = modifier
            .size(hitSize)
            .clickable(
                interactionSource = src,
                indication = null,
                role = Role.Button,
            ) {
                PortaHaptics.tick(view)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .portaPressScale(src, 0.95f)
                .clip(btnShape)
                .background(containerColor)
                .indication(src, PortaLiquidIndication(colors.isDark, colors.pressOverlay)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = tint ?: colors.textSecondary,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
