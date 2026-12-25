package com.hlhaya.porta.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaType

enum class PortaNoticeTone { DANGER, WARNING, INFO }

/**
 * Inline status / error notice banner with optional action (DESIGN.md §6.6).
 */
@Composable
fun PortaInlineNotice(
    message: String,
    modifier: Modifier = Modifier,
    tone: PortaNoticeTone = PortaNoticeTone.DANGER,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val (bg, fg, icon) = when (tone) {
        PortaNoticeTone.DANGER -> Triple(colors.dangerContainer, colors.danger, Icons.Rounded.ErrorOutline)
        PortaNoticeTone.WARNING -> Triple(colors.warningContainer, colors.warning, Icons.Rounded.WarningAmber)
        PortaNoticeTone.INFO -> Triple(colors.infoContainer, colors.info, Icons.Rounded.Info)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.m)
            .background(bg)
            .then(
                if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, fg, shapes.m) else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            color = colors.text,
            style = PortaType.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = actionLabel,
                color = fg,
                style = PortaType.labelLarge,
                modifier = Modifier
                    .clip(shapes.xs)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/**
 * 1.2s breathing skeleton block replacing bare "正在读取…" loading text (DESIGN.md §6.6).
 */
@Composable
fun PortaSkeleton(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val motion = LocalPortaMotion.current
    val pulseAlpha = if (motion.enabled) {
        val inf = rememberInfiniteTransition(label = "porta_skeleton")
        inf.animateFloat(
            initialValue = 0.48f,
            targetValue = 0.96f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeleton_alpha",
        ).value
    } else {
        0.75f
    }
    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer { alpha = pulseAlpha }
            .clip(shapes.s)
            .background(colors.surfaceContainer),
    )
}

@Composable
fun PortaListSkeleton(
    rows: Int = 3,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(rows) {
            PortaSkeleton(modifier = Modifier.fillMaxWidth(), height = 64.dp)
        }
    }
}

/**
 * Calm empty state with optional leading icon, 1 title + 1 description + optional action (DESIGN.md §6.6).
 */
@Composable
fun PortaEmptyState(
    title: String,
    description: String = "",
    subtitle: String = "",
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val desc = description.ifBlank { subtitle }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(10.dp))
        }
        Text(
            text = title,
            color = colors.text,
            style = PortaType.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (desc.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = desc,
                color = colors.textSecondary,
                style = PortaType.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(16.dp))
            PortaButton(
                text = actionLabel,
                onClick = onAction,
                variant = PortaButtonVariant.TONAL,
            )
        }
    }
}

/**
 * Standard 56dp top bar for secondary screens (DESIGN.md §6.1).
 */
@Composable
fun PortaSubPageTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backIcon: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack,
    backDescription: String = "返回",
    largeTitle: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalPortaColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
    ) {
        StudioIconButton(
            icon = backIcon,
            contentDescription = backDescription,
            onClick = onBack,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            color = colors.text,
            style = if (largeTitle) PortaType.titleLarge else PortaType.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = trailing,
            )
        }
    }
}
