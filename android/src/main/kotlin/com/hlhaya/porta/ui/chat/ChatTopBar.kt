package com.hlhaya.porta.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioIconButton
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaGlass
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.LocalPortaThemeSpec
import com.hlhaya.porta.ui.theme.PortaGlass
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaType
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

/**
 * Clean 56dp conversation top bar (DESIGN.md §6.1):
 * - Left: menu icon button (48dp touch target)
 * - Center: borderless model title + chevron (opens model/channel bottom sheet)
 * - Right: up to 2 icon buttons (branch graph when forks exist, new chat)
 * - Frosted Haze applies strictly when scrolled conversation content passes underneath.
 */
@Composable
fun ChatFloatingTopBar(
    snapshot: PortaSnapshot,
    hasConversation: Boolean,
    hazeState: HazeState?,
    onAnchorBounds: (Rect) -> Unit,
    onOpenDrawer: () -> Unit,
    onTapModelPill: () -> Unit,
    onOpenBranches: () -> Unit,
    onNewChat: () -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val shapes = spec.shapes
    val view = LocalView.current
    val useGlass = LocalPortaGlass.current && spec.allowBlur && hazeState != null
    val hasForks = snapshot.branches.size > 1 || snapshot.versions.values.any { it.count > 1 }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    useGlass -> Modifier.hazeEffect(
                        state = hazeState,
                        style = PortaGlass.style(alpha = 0.86f, surface = colors.bg),
                    )
                    hasConversation -> Modifier.background(colors.bg.copy(alpha = 0.96f))
                    else -> Modifier
                }
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StudioIconButton(
                icon = Icons.Rounded.Menu,
                contentDescription = "打开侧栏",
                tint = colors.text,
                onClick = onOpenDrawer,
            )

            // Borderless center model selector
            val titleSrc = remember { MutableInteractionSource() }
            val cleanModel = ModelCatalog.shortName(snapshot.model)
            val titleText = when {
                snapshot.isTemporary -> "临时对话"
                snapshot.isOfficial -> cleanModel.ifBlank {
                    snapshot.currentGroup?.name ?: "选择模型"
                }
                else -> cleanModel.ifBlank { "Porta" }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .portaPressScale(titleSrc, 0.97f)
                    .clip(shapes.m)
                    .clickable(
                        interactionSource = titleSrc,
                        indication = PortaLiquidIndication(colors.isDark, colors.pressOverlay),
                        role = Role.Button,
                    ) {
                        PortaHaptics.tick(view)
                        onTapModelPill()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (hasConversation) {
                    PortaMarkStatic(
                        modifier = Modifier
                            .size(18.dp)
                            .testTag(PortaTags.HOME)
                            .onGloballyPositioned { onAnchorBounds(it.boundsInRoot()) },
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = titleText,
                            color = if (snapshot.isTemporary) colors.warning else colors.text,
                            style = PortaType.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (snapshot.isTemporary) colors.warning else colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    val proj = snapshot.currentProject
                    if (hasConversation && proj != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                PortaHaptics.tick(view)
                                onOpenProject(proj.id)
                            },
                        ) {
                            Icon(
                                Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = proj.name,
                                color = colors.textSecondary,
                                style = PortaType.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (hasConversation && !snapshot.isTemporary && hasForks) {
                    StudioIconButton(
                        icon = Icons.Rounded.AccountTree,
                        contentDescription = "分支图谱",
                        tint = colors.primary,
                        onClick = onOpenBranches,
                    )
                }
                StudioIconButton(
                    icon = Icons.Rounded.AddComment,
                    contentDescription = "新建对话",
                    tint = colors.text,
                    onClick = onNewChat,
                )
            }
        }
        if (hasConversation) {
            HorizontalDivider(thickness = 1.dp, color = colors.outline.copy(alpha = 0.65f))
        }
    }
}

/**
 * 40dp circular "Jump to latest" button centered 12dp above the floating composer (DESIGN.md §7.2).
 */
@Composable
fun JumpToLatestPill(
    visible: Boolean,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState?,
    onClick: () -> Unit,
    hasUnread: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val spec = LocalPortaThemeSpec.current
    val colors = spec.colors
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.enterSpring()) + scaleIn(initialScale = 0.88f, animationSpec = motion.enterSpring()),
        exit = fadeOut(motion.exitTween()) + scaleOut(targetScale = 0.88f, animationSpec = motion.exitTween()),
        modifier = modifier,
    ) {
        val src = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(interactionSource = src, indication = null, role = Role.Button) {
                    PortaHaptics.tick(view)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .portaPressScale(src, 0.95f)
                    .then(
                        if (spec.allowShadow) {
                            Modifier.shadow(
                                elevation = 6.dp,
                                shape = CircleShape,
                                spotColor = Color.Black.copy(alpha = 0.12f),
                                ambientColor = Color.Black.copy(alpha = 0.06f),
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(1.dp, colors.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ArrowDownward,
                    contentDescription = "回到最新",
                    tint = colors.text,
                    modifier = Modifier.size(18.dp),
                )
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 7.dp, end = 7.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.primary),
                    )
                }
            }
        }
    }
}
