package com.hlhaya.porta.ui.components

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

enum class PortaButtonVariant { PRIMARY, TONAL, OUTLINED, TEXT, DANGER }

/**
 * Unified 5-tier button system (DESIGN.md §6.2):
 * - Primary: `primaryFill` capsule (48dp), max 1 per screen. In Terminal, automatically renders 1dp primary border + 8% wash.
 * - Tonal: `primaryContainer` fill.
 * - Outlined: 1dp `outlineStrong` border.
 * - Text: borderless `primary` text.
 * - Disabled: 38% alpha without hue shift. Loading: 16dp spinner inside steady bounds.
 */
@Composable
fun PortaButton(
    text: String,
    modifier: Modifier = Modifier,
    variant: PortaButtonVariant = PortaButtonVariant.PRIMARY,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val hasPrimaryOutline = colors.primaryFillBorder != Color.Transparent

    val bg = when (variant) {
        PortaButtonVariant.PRIMARY -> colors.primaryFill
        PortaButtonVariant.TONAL -> colors.primaryContainer
        PortaButtonVariant.OUTLINED, PortaButtonVariant.TEXT -> Color.Transparent
        PortaButtonVariant.DANGER -> if (hasPrimaryOutline) colors.dangerContainer else colors.danger
    }
    val fg = when (variant) {
        PortaButtonVariant.PRIMARY -> colors.onPrimaryFill
        PortaButtonVariant.TONAL -> colors.onPrimaryContainer
        PortaButtonVariant.OUTLINED -> colors.text
        PortaButtonVariant.TEXT -> colors.primary
        PortaButtonVariant.DANGER -> if (hasPrimaryOutline) colors.danger else Color.White
    }
    val borderCol = when (variant) {
        PortaButtonVariant.PRIMARY -> colors.primaryFillBorder
        PortaButtonVariant.TONAL -> if (hasPrimaryOutline) colors.outlineStrong else Color.Transparent
        PortaButtonVariant.OUTLINED -> colors.outlineStrong
        PortaButtonVariant.TEXT -> Color.Transparent
        PortaButtonVariant.DANGER -> if (hasPrimaryOutline) colors.danger else Color.Transparent
    }
    val interactive = enabled && !loading

    Box(
        modifier = modifier
            .heightIn(min = PortaSpacing.touchTarget)
            .alpha(if (enabled) 1f else 0.38f)
            .portaPressScale(src, 0.97f)
            .clip(shapes.button)
            .background(bg)
            .then(
                if (borderCol != Color.Transparent) Modifier.border(1.dp, borderCol, shapes.button) else Modifier
            )
            .clickable(
                enabled = interactive,
                interactionSource = src,
                indication = PortaLiquidIndication(colors.isDark, colors.pressOverlay),
                role = Role.Button,
            ) {
                PortaHaptics.tap(view)
                onClick()
            }
            .padding(
                horizontal = if (variant == PortaButtonVariant.TEXT) 12.dp else 20.dp,
                vertical = 12.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Keep invisible label when loading so button width never jumps
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PortaSpacing.inline),
            modifier = Modifier.alpha(if (loading) 0f else 1f),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                color = fg,
                style = PortaType.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (loading) {
            CircularProgressIndicator(
                color = fg,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Input field (DESIGN.md §6.3):
 * 52dp min height, `surfaceContainer` fill, `m` shape, 1.5dp `primary` focus border,
 * optional external top label (`labelMedium textSecondary`) and bottom `danger` error message.
 */
@Composable
fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String = "",
    errorText: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val shapes = spec.shapes
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val tapSource = remember { MutableInteractionSource() }
    val hasError = errorText.isNotBlank()
    val borderColor = when {
        hasError -> colors.danger
        focused -> colors.primary
        colors.primaryFillBorder != Color.Transparent -> colors.outline
        else -> Color.Transparent
    }
    val borderWidth = if (hasError || focused) 1.5.dp else 1.dp

    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                color = colors.textSecondary,
                style = PortaType.labelMedium,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Row(
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(shapes.m)
                .background(colors.surfaceContainer)
                .then(
                    if (borderColor != Color.Transparent) {
                        Modifier.border(width = borderWidth, color = borderColor, shape = shapes.m)
                    } else {
                        Modifier
                    }
                )
                .clickable(interactionSource = tapSource, indication = null) {
                    focusRequester.requestFocus()
                }
                .padding(horizontal = 16.dp, vertical = 13.dp),
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(PortaSpacing.inline))
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = colors.textTertiary,
                        style = PortaType.bodyLarge,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    maxLines = maxLines,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    cursorBrush = SolidColor(colors.primary),
                    textStyle = PortaType.bodyLarge.copy(
                        color = colors.text,
                        fontFamily = spec.typeFamily,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(PortaSpacing.inline))
                trailing()
            }
        }
        if (hasError) {
            Text(
                text = errorText,
                color = colors.danger,
                style = PortaType.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
fun StudioTextButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    PortaButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        variant = PortaButtonVariant.TEXT,
        enabled = enabled,
    )
}

/**
 * Decision dialog reserved strictly for destructive / confirmation choices (DESIGN.md §6.6).
 * Selection lists and menus must use `PortaBottomSheet` instead.
 */
@Composable
fun StudioDialog(
    onDismiss: () -> Unit,
    secure: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val shapes = spec.shapes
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
                .padding(horizontal = PortaSpacing.gutter)
                .widthIn(max = 420.dp)
                .then(
                    if (spec.allowShadow) {
                        Modifier.shadow(
                            elevation = 12.dp,
                            shape = shapes.xl,
                            spotColor = Color.Black.copy(alpha = 0.12f),
                            ambientColor = Color.Black.copy(alpha = 0.06f),
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(shapes.xl)
                .background(colors.surface)
                .then(
                    if (!spec.allowShadow) Modifier.border(1.dp, colors.outline, shapes.xl) else Modifier
                )
                .padding(24.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}
