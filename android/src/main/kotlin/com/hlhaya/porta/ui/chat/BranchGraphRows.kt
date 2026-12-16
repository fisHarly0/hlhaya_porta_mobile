package com.hlhaya.porta.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.BranchNode
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType

@Composable
internal fun AncestorBranchRow(
    parent: BranchNode,
    forkTurn: Int,
    parentColor: Color,
    childColor: Color,
    onOpen: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Canvas(modifier = Modifier.width(46.dp).fillMaxHeight()) {
            val px = 14.dp.toPx()
            val cx = 32.dp.toPx()
            val cy = size.height * 0.46f
            val stroke = 2.2.dp.toPx()
            val curve = Path().apply {
                moveTo(px, cy)
                cubicTo(px, size.height * 0.82f, cx, size.height * 0.60f, cx, size.height)
            }
            drawPath(curve, color = childColor, style = Stroke(width = stroke, cap = StrokeCap.Round))
            drawHexNode(Offset(px, cy), 8.5.dp.toPx(), parentColor.copy(alpha = 0.22f), filled = true)
            drawHexNode(Offset(px, cy), 5.dp.toPx(), parentColor, filled = true)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
                .portaPressScale(src, 0.985f)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.panel)
                .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                    PortaHaptics.tick(view)
                    onOpen()
                }
                .padding(horizontal = 13.dp, vertical = 10.dp),
        ) {
            Icon(Icons.Rounded.NorthWest, null, tint = parentColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("源自父分支 · ${parent.title}", color = colors.text, style = PortaType.caption, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("在第 ${(forkTurn.coerceAtLeast(0)) + 1} 轮处分叉 · 点击切回父分支", color = colors.subText, style = PortaType.caption)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = colors.subText.copy(alpha = 0.55f), modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
internal fun TurnMetroRow(
    turnIndex: Int,
    prompt: String,
    reply: String,
    mark: String,
    versionCount: Int,
    selectedVersion: Int,
    laneColor: Color,
    connectTop: Boolean,
    connectBottom: Boolean,
    isLatest: Boolean,
    canFork: Boolean,
    onFork: () -> Unit,
    onSelectVersion: (Int) -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Canvas(modifier = Modifier.width(34.dp).fillMaxHeight()) {
            val x = 14.dp.toPx()
            val cy = 24.dp.toPx().coerceAtMost(size.height * 0.5f)
            val stroke = 2.4.dp.toPx()
            if (connectTop) {
                drawLine(laneColor, Offset(x, 0f), Offset(x, cy), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            if (connectBottom) {
                drawLine(laneColor, Offset(x, cy), Offset(x, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            if (isLatest || mark == "PIN") {
                drawHexNode(Offset(x, cy), 10.dp.toPx(), laneColor.copy(alpha = 0.20f), filled = true)
            }
            drawHexNode(Offset(x, cy), 6.5.dp.toPx(), colors.bg, filled = true)
            drawHexNode(Offset(x, cy), 5.dp.toPx(), laneColor, filled = isLatest)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.panel)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "#${turnIndex + 1}",
                        color = laneColor,
                        style = PortaType.mono,
                        fontWeight = FontWeight.Bold,
                    )
                    if (mark == "PIN") StudioBadge("固定", colors.accent, colors.accentSoft)
                    if (mark == "EXCLUDE") StudioBadge("已排除", colors.subText, colors.panelHi)
                    if (isLatest) StudioBadge("当前节点", laneColor, laneColor.copy(alpha = 0.14f))
                }
                if (canFork) {
                    val fSrc = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .portaPressScale(fSrc, 0.95f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.panelHi)
                            .clickable(interactionSource = fSrc, indication = PortaLiquidIndication(colors.isDark)) {
                                PortaHaptics.tick(view)
                                onFork()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CallSplit, "从第 ${turnIndex + 1} 轮分叉", tint = colors.icon, modifier = Modifier.size(13.dp))
                        Text("分叉", color = colors.subText, style = PortaType.micro, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = prompt.replace('\n', ' ').trim().ifBlank { "（空提问）" },
                color = colors.text,
                style = PortaType.label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (reply.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                val cleanReply = remember(reply) {
                    reply.replace(Regex("(?m)^#{1,6}\\s+"), "")
                        .replace("**", "")
                        .replace("`", "")
                        .replace('\n', ' ')
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }
                Text(
                    text = cleanReply,
                    color = colors.subText,
                    style = PortaType.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (versionCount > 1) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    Text("回复版本", color = colors.subText, style = PortaType.micro)
                    for (v in 0 until versionCount) {
                        val active = v == selectedVersion
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) laneColor else colors.panelHi)
                                .clickable(enabled = !active && canFork) {
                                    PortaHaptics.tick(view)
                                    onSelectVersion(v)
                                }
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "v${v + 1}",
                                color = if (active) colors.onAccent else colors.subText,
                                style = PortaType.monoMicro,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ForkChildBranchRow(
    child: BranchNode,
    parentColor: Color,
    childColor: Color,
    continueParentRail: Boolean,
    onOpen: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val preview = child.turnPreviews.getOrNull(child.forkTurn.coerceAtLeast(0))?.ifBlank { child.draft }
        ?: child.draft.ifBlank { "点击进入此并行分支" }

    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Canvas(modifier = Modifier.width(50.dp).fillMaxHeight()) {
            val px = 14.dp.toPx()
            val cx = 36.dp.toPx()
            val cy = size.height * 0.44f
            val stroke = 2.2.dp.toPx()
            if (continueParentRail) {
                drawLine(parentColor, Offset(px, 0f), Offset(px, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            val forkPath = Path().apply {
                moveTo(px, 0f)
                cubicTo(px, cy * 0.88f, cx, cy * 0.22f, cx, cy)
            }
            drawPath(forkPath, color = childColor, style = Stroke(width = stroke, cap = StrokeCap.Round))
            drawHexNode(Offset(cx, cy), 8.dp.toPx(), childColor.copy(alpha = 0.20f), filled = true)
            drawHexNode(Offset(cx, cy), 4.8.dp.toPx(), childColor, filled = true)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
                .portaPressScale(src, 0.985f)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.panel)
                .border(1.dp, childColor.copy(alpha = 0.28f), RoundedCornerShape(15.dp))
                .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                    PortaHaptics.tick(view)
                    onOpen()
                }
                .padding(horizontal = 13.dp, vertical = 10.dp),
        ) {
            Box(Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(childColor))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = child.title,
                        color = colors.text,
                        style = PortaType.caption,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StudioBadge(
                        text = if (child.turns > 0) "${child.turns} 轮" else "草稿",
                        fg = childColor,
                        bg = childColor.copy(alpha = 0.14f),
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(preview, color = colors.subText, style = PortaType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.ChevronRight, null, tint = childColor.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun DraftMetroRow(
    draft: String,
    laneColor: Color,
    connectTop: Boolean,
) {
    val colors = LocalPortaColors.current
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Canvas(modifier = Modifier.width(34.dp).fillMaxHeight()) {
            val x = 14.dp.toPx()
            val cy = 22.dp.toPx().coerceAtMost(size.height * 0.5f)
            if (connectTop) {
                drawLine(
                    color = laneColor.copy(alpha = 0.65f),
                    start = Offset(x, 0f),
                    end = Offset(x, cy - 5.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
            }
            drawHexNode(Offset(x, cy), 5.5.dp.toPx(), laneColor, filled = false)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.panelHi)
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Text("当前未发送草稿", color = laneColor, style = PortaType.caption, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(draft.replace('\n', ' ').trim(), color = colors.text, style = PortaType.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun DrawScope.drawHexNode(
    center: Offset,
    radius: Float,
    color: Color,
    filled: Boolean,
) {
    val hex = Path().apply {
        for (i in 0 until 6) {
            val a = (-90.0 + i * 60.0) * PI / 180.0
            val hx = center.x + (radius * cos(a)).toFloat()
            val hy = center.y + (radius * sin(a)).toFloat()
            if (i == 0) moveTo(hx, hy) else lineTo(hx, hy)
        }
        close()
    }
    if (filled) {
        drawPath(hex, color = color, style = Fill)
    } else {
        drawPath(hex, color = color, style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
    }
}
