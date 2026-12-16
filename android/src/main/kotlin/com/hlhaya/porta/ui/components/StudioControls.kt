package com.hlhaya.porta.ui.components

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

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
    val shape = PortaSpacing.shapeM
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceSunken)
            .border(
                width = if (focused) 1.5.dp else PortaSpacing.hairline,
                color = if (focused) colors.accent else colors.hairline,
                shape = shape,
            )
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = colors.subText, style = PortaType.label)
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
            textStyle = PortaType.label.copy(color = colors.text),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused },
        )
    }
}

/**
 * Quiet secondary text button with guaranteed 48dp minimum touch target (Visual Spec v1 §6.3).
 */
@Composable
fun StudioTextButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = PortaSpacing.touchTarget)
            .portaPressScale(src, 0.97f)
            .clip(PortaSpacing.shapeM)
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = PortaLiquidIndication(colors.isDark),
                role = Role.Button,
            ) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) colors.accent else colors.subText.copy(alpha = 0.5f),
            style = PortaType.label,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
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
                .padding(horizontal = PortaSpacing.space4)
                .widthIn(max = 420.dp)
                .clip(PortaSpacing.shapeL)
                .background(colors.panel)
                .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
                .padding(PortaSpacing.space6),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}
