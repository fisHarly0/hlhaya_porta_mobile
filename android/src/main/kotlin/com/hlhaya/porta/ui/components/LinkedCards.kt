package com.hlhaya.porta.ui.components

import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import kotlin.math.roundToInt

/**
 * Linked grouped card geometry (outer 18dp, inner seam 4dp, paired with 3dp physical gap).
 */
fun linkedCardShape(
    index: Int,
    total: Int,
    outer: Dp = 18.dp,
    inner: Dp = 4.dp,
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
    val colors = LocalPortaColors.current
    Text(
        text = title,
        color = colors.accent,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
fun LinkedCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        content = content,
    )
}

@Composable
fun LinkedCard(
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalPortaColors.current
    val src = remember { MutableInteractionSource() }
    val view = LocalView.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.portaPressScale(src, 0.99f) else Modifier)
            .clip(shape)
            .background(colors.panel)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark), role = Role.Button) {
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
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val track by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.panelHi,
        animationSpec = motion.enterSpring(),
        label = "swTrack",
    )
    val thumbPos by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = motion.springSnap(),
        label = "swThumb",
    )
    val switchSrc = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(48.dp, 28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(track.copy(alpha = if (enabled) 1f else 0.45f))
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
                .shadow(2.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.28f))
                .clip(CircleShape)
                .background(if (checked) colors.onAccent else colors.panel),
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
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    LinkedCard(shape = shape, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = colors.icon, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(14.dp))
                }
                Column {
                    Text(title, color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    if (summary.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(summary, color = colors.subText, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!badge.isNullOrBlank()) {
                    StudioBadge(badge, fg = badgeTint ?: colors.accent, bg = (badgeTint ?: colors.accent).copy(alpha = 0.14f))
                    Spacer(Modifier.width(8.dp))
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
}

@Composable
fun LinkedSwitchRow(
    title: String,
    summary: String = "",
    icon: ImageVector? = null,
    checked: Boolean,
    enabled: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val rowSrc = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.portaPressScale(rowSrc, 0.99f) else Modifier)
            .clip(shape)
            .background(colors.panel)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = rowSrc,
                indication = PortaLiquidIndication(colors.isDark),
            ) {
                PortaHaptics.tick(view)
                onCheckedChange(it)
            }
            .padding(horizontal = 18.dp, vertical = 14.dp),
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
                    Icon(icon, contentDescription = null, tint = colors.icon, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(14.dp))
                }
                Column {
                    Text(
                        title,
                        color = if (enabled) colors.text else colors.subText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (summary.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(summary, color = colors.subText, fontSize = 12.sp, lineHeight = 16.sp)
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
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    onSelect: (T) -> Unit,
) {
    val colors = LocalPortaColors.current
    LinkedCard(shape = shape) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = colors.icon, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(14.dp))
                }
                Column {
                    Text(title, color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    if (summary.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(summary, color = colors.subText, fontSize = 12.sp, lineHeight = 16.sp)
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

@Composable
fun StudioBadge(
    text: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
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
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val bg = when {
        danger -> colors.error
        primary -> colors.accent
        else -> colors.panelHi
    }
    val fg = when {
        danger -> Color.White
        primary -> colors.onAccent
        else -> colors.text
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .portaPressScale(src, 0.97f)
            .clip(RoundedCornerShape(14.dp))
            .background(bg.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = PortaLiquidIndication(isDark = primary || danger || colors.isDark),
                role = Role.Button,
            ) {
                PortaHaptics.tap(view)
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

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
    lean: Boolean = false,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .portaPressScale(src, 0.93f)
            .then(if (lean) Modifier.portaTouchLean(src, 2.dp) else Modifier)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark), role = Role.Button) {
                PortaHaptics.tick(view)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint ?: colors.icon, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val colors = LocalPortaColors.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.panelHi)
            .then(if (focused) Modifier.border(1.5.dp, colors.accent, shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = colors.subText, fontSize = 15.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            cursorBrush = SolidColor(colors.accent),
            textStyle = TextStyle(color = colors.text, fontSize = 15.sp, lineHeight = 20.sp),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused },
        )
    }
}

@Composable
fun StudioDialog(
    onDismiss: () -> Unit,
    secure: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPortaColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        if (secure) {
            val view = LocalView.current
            SideEffect {
                (view.parent as? DialogWindowProvider)?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.panel)
                .padding(22.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}
