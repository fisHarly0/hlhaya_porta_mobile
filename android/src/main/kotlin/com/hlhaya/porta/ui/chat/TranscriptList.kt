package com.hlhaya.porta.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.ChatMsg
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.VersionMeta
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.portaGlassSurface
import com.hlhaya.porta.ui.theme.tnum
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * Editorial borderless conversation stream with smart auto-follow, collapsible thinking,
 * inline turn pin/exclude badges, version pagination, and long-press actions.
 */
@Composable
fun TranscriptList(
    snapshot: PortaSnapshot,
    listState: LazyListState,
    topPadding: PaddingValues,
    onOpenCodeViewer: (String, String) -> Unit,
    onSelectText: (String) -> Unit,
    onSaveMemory: (String) -> Unit,
    onQuote: (String) -> Unit,
    onShare: (String) -> Unit,
    onRegenerate: (Int) -> Unit,
    onSelectVersion: (Int, Int) -> Unit,
    onEditAndBranch: (Int, String) -> Unit,
    onBranchTurn: (Int) -> Unit,
    onMarkTurn: (Int, String) -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current

    var userMenuMsg by remember(snapshot.space, snapshot.index) { mutableStateOf<ChatMsg?>(null) }
    var editMsg by remember(snapshot.space, snapshot.index) { mutableStateOf<ChatMsg?>(null) }

    val nearBottom by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
            last.index >= layout.totalItemsCount - 2
        }
    }

    // Smooth auto-follow only when user has not scrolled away to read history
    LaunchedEffect(snapshot.messages.size, snapshot.stream.length, snapshot.thought.length) {
        if (nearBottom && !listState.isScrollInProgress) {
            val target = (snapshot.messages.size + if (snapshot.busy || snapshot.stream.isNotEmpty() || snapshot.thought.isNotEmpty()) 1 else 0).coerceAtLeast(1) - 1
            if (target >= 0) runCatching { listState.scrollToItem(target) }
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = topPadding,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier.fillMaxSize().imePadding(),
    ) {
        items(snapshot.messages, key = { "${snapshot.index}_${it.line}_${it.role}" }) { msg ->
            val turnIndex = msg.line / 2
            val turnMark = snapshot.pins[turnIndex] ?: "NORMAL"
            if (msg.role == "user") {
                UserTurnBubble(
                    msg = msg,
                    turnMark = turnMark,
                    onLongPress = {
                        PortaHaptics.hold(view)
                        userMenuMsg = msg
                    },
                )
            } else {
                AssistantTurnBlock(
                    msg = msg,
                    modelName = ModelCatalog.shortName(snapshot.model),
                    version = snapshot.versions[msg.line],
                    busy = snapshot.busy,
                    onOpenCodeViewer = onOpenCodeViewer,
                    onSelectText = { onSelectText(msg.content) },
                    onSaveMemory = { onSaveMemory(msg.content) },
                    onQuote = { onQuote(msg.content) },
                    onShare = { onShare(msg.content) },
                    onRegenerate = { onRegenerate(msg.line) },
                    onSelectVersion = { v -> onSelectVersion(msg.line, v) },
                    onBranch = { onBranchTurn(msg.line - 1) },
                    onCopyFeedback = onCopyFeedback,
                )
            }
        }

        if (snapshot.busy || snapshot.stream.isNotEmpty() || snapshot.thought.isNotEmpty()) {
            item(key = "live_stream") {
                LiveAssistantBlock(
                    modelName = ModelCatalog.shortName(snapshot.model),
                    thought = snapshot.thought,
                    stream = snapshot.stream,
                    onOpenCodeViewer = onOpenCodeViewer,
                    onCopyFeedback = onCopyFeedback,
                )
            }
        }
    }

    userMenuMsg?.let { target ->
        val turn = target.line / 2
        UserTurnActionsDialog(
            target = target,
            currentMark = snapshot.pins[turn] ?: "NORMAL",
            isTemporary = snapshot.isTemporary,
            onEditAndBranch = { editMsg = target },
            onMarkTurn = { mode -> onMarkTurn(turn, mode) },
            onSaveMemory = { onSaveMemory(target.content) },
            onCopyFeedback = onCopyFeedback,
            onDismiss = { userMenuMsg = null },
        )
    }

    editMsg?.let { target ->
        EditBranchDialog(
            target = target,
            onConfirm = { newText -> onEditAndBranch(target.line, newText) },
            onDismiss = { editMsg = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserTurnBubble(
    msg: ChatMsg,
    turnMark: String,
    onLongPress: () -> Unit,
) {
    val colors = LocalPortaColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.space4),
        horizontalAlignment = Alignment.End,
    ) {
        if (turnMark == "PIN" || turnMark == "EXCLUDE") {
            StudioBadge(
                text = if (turnMark == "PIN") "已固定上下文" else "已排除 · 不发送",
                fg = if (turnMark == "PIN") colors.accent else colors.subText,
                bg = if (turnMark == "PIN") colors.accentSoft else colors.panelHi,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                .background(if (turnMark == "EXCLUDE") colors.panelHi else colors.accentSoft)
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = msg.content,
                color = if (turnMark == "EXCLUDE") colors.subText else colors.text,
                style = PortaType.body,
            )
        }
    }
}

@Composable
private fun AssistantTurnBlock(
    msg: ChatMsg,
    modelName: String,
    version: VersionMeta?,
    busy: Boolean,
    onOpenCodeViewer: (String, String) -> Unit,
    onSelectText: () -> Unit,
    onSaveMemory: () -> Unit,
    onQuote: () -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit,
    onSelectVersion: (Int) -> Unit,
    onBranch: () -> Unit,
    onCopyFeedback: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val view = LocalView.current

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.space4),
    ) {
        // Minimal editorial author header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            PortaMarkStatic(modifier = Modifier.size(16.dp))
            Text(
                text = "PORTA",
                color = colors.subText,
                style = PortaType.monoMicro,
            )
            if (modelName.isNotBlank()) {
                Text("· $modelName", color = colors.subText.copy(alpha = 0.78f), style = PortaType.caption, maxLines = 1)
            }
        }

        // Collapsible thinking note (receive-only display)
        val thoughtText = msg.reasoningContent.ifBlank { msg.reasoningSummary }
        if (thoughtText.isNotBlank()) {
            ThoughtCard(
                label = if (msg.reasoningContent.isNotBlank()) "思考过程" else "思考摘要",
                text = thoughtText,
                streaming = false,
            )
            Spacer(Modifier.height(10.dp))
        }

        RichMessageBody(
            markdown = msg.content,
            streaming = false,
            onOpenCodeViewer = onOpenCodeViewer,
            onCopyFeedback = onCopyFeedback,
        )

        Spacer(Modifier.height(10.dp))

        // Subtle reply action row + version pagination
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (version != null && version.count > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.panel)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Icon(
                        Icons.Rounded.ChevronLeft,
                        "上一版本",
                        tint = if (version.selected > 0 && !busy) colors.text else colors.subText.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp).clickable(enabled = version.selected > 0 && !busy) {
                            PortaHaptics.tick(view)
                            onSelectVersion(version.selected - 1)
                        },
                    )
                    Text(
                        text = "${version.selected + 1}/${version.count}",
                        color = colors.subText,
                        style = PortaType.micro.tnum(),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        "下一版本",
                        tint = if (version.selected < version.count - 1 && !busy) colors.text else colors.subText.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp).clickable(enabled = version.selected < version.count - 1 && !busy) {
                            PortaHaptics.tick(view)
                            onSelectVersion(version.selected + 1)
                        },
                    )
                }
                Spacer(Modifier.width(4.dp))
            }

            ReplyActionChip(Icons.Rounded.ContentCopy, "复制回复") {
                copyPlainText(context, msg.content)
                PortaHaptics.confirm(view)
                onCopyFeedback("已复制回复")
            }
            ReplyActionChip(Icons.Rounded.FormatQuote, "引用回复") { onQuote() }
            ReplyActionChip(Icons.Rounded.Refresh, "重新生成", enabled = !busy) { onRegenerate() }
            ReplyActionChip(Icons.AutoMirrored.Rounded.CallSplit, "从这里分叉", enabled = !busy) { onBranch() }
            ReplyActionChip(Icons.Rounded.SelectAll, "自由选择文字") { onSelectText() }
            ReplyActionChip(Icons.Rounded.Share, "分享回复") { onShare() }
            ReplyActionChip(Icons.Rounded.BookmarkAdd, "存为记忆") { onSaveMemory() }
        }
    }
}

@Composable
private fun LiveAssistantBlock(
    modelName: String,
    thought: String,
    stream: String,
    onOpenCodeViewer: (String, String) -> Unit,
    onCopyFeedback: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val pulse = if (motion.enabled) {
        val inf = rememberInfiniteTransition(label = "stream_pulse")
        inf.animateFloat(
            initialValue = 0.56f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(920), RepeatMode.Reverse),
            label = "pulse_alpha",
        ).value
    } else 1f

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.space4)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            PortaMarkStatic(
                alpha = pulse,
                modifier = Modifier.size(16.dp).graphicsLayer {
                    val s = 0.94f + 0.10f * ((pulse - 0.56f) / 0.44f)
                    scaleX = s; scaleY = s
                },
            )
            Text(
                text = if (stream.isEmpty() && thought.isEmpty()) "正在思考…" else "PORTA · $modelName",
                color = colors.accent,
                style = PortaType.monoMicro,
            )
        }
        if (thought.isNotBlank()) {
            ThoughtCard(label = "思考中", text = thought, streaming = true)
            Spacer(Modifier.height(10.dp))
        }
        if (stream.isNotBlank()) {
            RichMessageBody(
                markdown = stream,
                streaming = true,
                onOpenCodeViewer = onOpenCodeViewer,
                onCopyFeedback = onCopyFeedback,
            )
        }
    }
}

@Composable
private fun ThoughtCard(label: String, text: String, streaming: Boolean) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    var expanded by remember(streaming) { mutableStateOf(streaming) }
    val chevronRot by animateFloatAsState(if (expanded) 180f else 0f, motion.springSnap(), label = "thought_rot")
    val preview = remember(text) { text.replace('\n', ' ').trim() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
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
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起思考" else "展开思考",
                tint = colors.subText,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronRot },
            )
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Text(text = text, color = colors.subText, style = PortaType.caption)
        }
    }
}

@Composable
private fun ReplyActionChip(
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
