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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.BranchNode
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics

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
            drawCircle(color = parentColor.copy(alpha = 0.22f), radius = 8.5.dp.toPx(), center = Offset(px, cy))
            drawCircle(color = parentColor, radius = 4.5.dp.toPx(), center = Offset(px, cy))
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
                Text("源自父分支 · ${parent.title}", color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("在第 ${(forkTurn.coerceAtLeast(0)) + 1} 轮处分叉 · 点击切回父分支", color = colors.subText, fontSize = 11.5.sp)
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
                drawCircle(laneColor.copy(alpha = 0.22f), radius = 9.5.dp.toPx(), center = Offset(x, cy))
            }
            drawCircle(colors.bg, radius = 6.dp.toPx(), center = Offset(x, cy))
            drawCircle(laneColor, radius = 4.6.dp.toPx(), center = Offset(x, cy))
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
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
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
                        Text("分叉", color = colors.subText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = prompt.replace('\n', ' ').trim().ifBlank { "（空提问）" },
                color = colors.text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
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
                    fontSize = 12.sp,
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
                    Text("回复版本", color = colors.subText, fontSize = 11.sp)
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
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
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
            drawCircle(childColor.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = Offset(cx, cy))
            drawCircle(childColor, radius = 4.2.dp.toPx(), center = Offset(cx, cy))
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
                        fontSize = 13.sp,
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
                Text(preview, color = colors.subText, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            drawCircle(laneColor, radius = 5.dp.toPx(), center = Offset(x, cy), style = Stroke(width = 2.dp.toPx()))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.panelHi)
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Text("当前未发送草稿", color = laneColor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(draft.replace('\n', ' ').trim(), color = colors.text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
