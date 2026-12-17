package com.hlhaya.porta.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.plaza.VendorMark
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.portaGlassSurface
import dev.chrisbanes.haze.HazeState

/**
 * Floating frosted top island bar with soft status-bar fade scrim, drawer trigger,
 * interactive model/space capsule, new-chat trigger, and optional floating project badge.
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
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val topScrim = remember(colors.bg) {
        Brush.verticalGradient(
            0.00f to colors.bg,
            0.62f to colors.bg.copy(alpha = 0.94f),
            0.86f to colors.bg.copy(alpha = 0.6f),
            1.00f to Color.Transparent,
        )
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // Soft top scrim prevents scrolled text from colliding directly with status bar clock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(topScrim)
                .statusBarsPadding()
                .height(if (snapshot.currentProject != null) 120.dp else 84.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space2),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FloatingTopCircle(
                    icon = Icons.Rounded.Menu,
                    desc = "打开历史对话侧栏",
                    hazeState = hazeState,
                    onClick = onOpenDrawer,
                )

                val pillSrc = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 10.dp)
                        .portaPressScale(pillSrc, 0.97f)
                        .portaGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            hazeState = hazeState,
                            alpha = 0.86f,
                            elevation = 8.dp,
                            surfaceOverride = if (snapshot.isTemporary) colors.copperSoft else colors.panel,
                        )
                        .clickable(interactionSource = pillSrc, indication = PortaLiquidIndication(colors.isDark)) {
                            PortaHaptics.tick(view)
                            onTapModelPill()
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    if (hasConversation) {
                        PortaMarkStatic(
                            modifier = Modifier
                                .size(16.dp)
                                .testTag(PortaTags.HOME)
                                .onGloballyPositioned { onAnchorBounds(it.boundsInRoot()) },
                        )
                    } else if (!snapshot.isTemporary && snapshot.model.isNotBlank()) {
                        VendorMark(
                            vendor = ModelCatalog.inferVendor(snapshot.model),
                            size = 15.dp,
                            badgeStyle = false,
                        )
                    } else {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (snapshot.isTemporary) colors.copper else colors.subText.copy(alpha = 0.45f)
                                )
                        )
                    }
                    val cleanModel = ModelCatalog.shortName(snapshot.model)
                    Text(
                        text = when {
                            snapshot.isTemporary -> "临时对话 · 点此退出"
                            snapshot.isOfficial -> snapshot.currentGroup?.let { "${it.name} · ${cleanModel.ifBlank { snapshot.model }}" }
                                ?: cleanModel.ifBlank { "选择模型" }
                            else -> cleanModel.ifBlank { "Porta" }
                        },
                        color = if (snapshot.isTemporary) colors.copperText else colors.text,
                        style = PortaType.label,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (snapshot.isTemporary) colors.copper else colors.subText,
                        modifier = Modifier.size(16.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasConversation && !snapshot.isTemporary) {
                        val hasForks = snapshot.branches.size > 1 || snapshot.versions.values.any { it.count > 1 }
                        FloatingTopCircle(
                            icon = Icons.Rounded.AccountTree,
                            desc = "打开分支图谱",
                            hazeState = hazeState,
                            accentDot = hasForks,
                            onClick = onOpenBranches,
                        )
                    }
                    FloatingTopCircle(
                        icon = Icons.Rounded.AddComment,
                        desc = "新建对话",
                        hazeState = hazeState,
                        onClick = onNewChat,
                    )
                }
            }

            snapshot.currentProject?.let { proj ->
                Spacer(Modifier.height(6.dp))
                val pSrc = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .portaPressScale(pSrc, 0.97f)
                        .portaGlassSurface(RoundedCornerShape(14.dp), hazeState, alpha = 0.86f, elevation = 4.dp)
                        .clickable(interactionSource = pSrc, indication = PortaLiquidIndication(colors.isDark)) {
                            PortaHaptics.tick(view)
                            onOpenProject(proj.id)
                        }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Icon(Icons.Rounded.FolderOpen, null, tint = colors.copper, modifier = Modifier.size(13.dp))
                    Text(
                        text = "项目 · ${proj.name}",
                        color = colors.text,
                        style = PortaType.caption,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingTopCircle(
    icon: ImageVector,
    desc: String,
    hazeState: HazeState?,
    accentDot: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(PortaSpacing.touchTarget)
            .clickable(interactionSource = src, indication = null, role = Role.Button) {
                PortaHaptics.tick(view)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .portaPressScale(src, 0.93f)
                .portaGlassSurface(CircleShape, hazeState, alpha = 0.86f, elevation = 8.dp)
                .indication(src, PortaLiquidIndication(colors.isDark)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = desc, tint = if (accentDot) colors.accent else colors.icon, modifier = Modifier.size(20.dp))
            if (accentDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 7.dp, end = 7.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.copper),
                )
            }
        }
    }
}

/**
 * Floating frosted "Jump to latest" pill rendered OUTSIDE hazeSource to avoid recursive self-blur.
 */
@Composable
fun JumpToLatestPill(
    visible: Boolean,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.enterSpring()) + scaleIn(initialScale = 0.85f, animationSpec = motion.enterSpring()),
        exit = fadeOut(motion.exitTween()) + scaleOut(targetScale = 0.85f, animationSpec = motion.exitTween()),
        modifier = modifier,
    ) {
        val src = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .portaPressScale(src, 0.95f)
                .portaGlassSurface(RoundedCornerShape(20.dp), hazeState, alpha = 0.88f, elevation = 10.dp)
                .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                    PortaHaptics.tick(view)
                    onClick()
                }
                .padding(horizontal = 13.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Rounded.ArrowDownward, "回到最新", tint = colors.accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text("回到最新", color = colors.text, style = PortaType.caption, fontWeight = FontWeight.SemiBold)
        }
    }
}
