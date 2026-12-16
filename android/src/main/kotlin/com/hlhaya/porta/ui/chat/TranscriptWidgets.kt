package com.hlhaya.porta.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.TerminalStatusLine
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

@Composable
internal fun ThoughtCard(label: String, text: String, streaming: Boolean) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    var expanded by remember(streaming) { mutableStateOf(streaming) }
    val chevronRot by animateFloatAsState(if (expanded) 180f else 0f, motion.springSnap(), label = "thought_rot")
    val preview = remember(text, streaming) {
        if (streaming) text.lines().lastOrNull { it.isNotBlank() }?.trim().orEmpty()
        else text.replace('\n', ' ').trim()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
            .animateContentSize(animationSpec = motion.enterSpring())
            .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
            .clickable(role = Role.Button) { PortaHaptics.tick(view); expanded = !expanded }
            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
                modifier = Modifier.weight(1f),
            ) {
                if (streaming) {
                    TerminalStatusLine(
                        label = label,
                        preview = if (!expanded) preview else "",
                        color = colors.copperText,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                } else {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = colors.copper, modifier = Modifier.size(15.dp))
                    Text(label, color = colors.text, style = PortaType.caption, fontWeight = FontWeight.SemiBold)
                    if (!expanded && preview.isNotBlank()) {
                        Text(
                            text = preview,
                            color = colors.subText.copy(alpha = 0.78f),
                            style = PortaType.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起思考" else "展开思考",
                tint = colors.subText,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronRot },
            )
        }
        if (expanded) {
            Spacer(Modifier.height(PortaSpacing.space2))
            Text(text = text, color = colors.subText, style = PortaType.caption)
        }
    }
}

@Composable
internal fun ReplyActionChip(
    icon: ImageVector,
    desc: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(PortaSpacing.touchTarget)
            .clickable(
                enabled = enabled,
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
                .size(32.dp)
                .portaPressScale(src, 0.88f)
                .clip(CircleShape)
                .indication(src, PortaLiquidIndication(colors.isDark)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = desc,
                tint = if (enabled) colors.subText else colors.subText.copy(alpha = 0.3f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
