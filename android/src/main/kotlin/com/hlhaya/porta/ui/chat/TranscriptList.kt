package com.hlhaya.porta.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.components.CursorMark
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.SwipeToQuoteContainer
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
import com.hlhaya.porta.ui.theme.tnum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Editorial borderless conversation stream with smart auto-follow, collapsible thinking,
 * inline turn pin/exclude badges, version pagination, and long-press actions.
 */
@Composable
fun TranscriptList(
    snapshot: PortaSnapshot,
    listState: LazyListState,
    topPadding: PaddingValues,
    pendingPhoto: ImageBitmap? = null,
    loadSentPhoto: (String) -> Bitmap? = { null },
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
    var zoomedPhoto by remember(snapshot.space, snapshot.index) { mutableStateOf<ImageBitmap?>(null) }
    var autoFollow by remember(snapshot.space, snapshot.index) { mutableStateOf(true) }

    LaunchedEffect(listState) {
        launch {
            listState.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) {
                    autoFollow = false
                }
            }
        }
        snapshotFlow { listState.canScrollForward }
            .collect { canForward ->
                if (!canForward) {
                    autoFollow = true
                }
            }
    }

    val showPendingUser = snapshot.pendingPrompt.isNotBlank()
    val showLiveAssistant = snapshot.generating || snapshot.stream.isNotEmpty() || snapshot.thought.isNotEmpty() || showPendingUser
    val bottomAnchorIndex = snapshot.messages.size + (if (showPendingUser) 1 else 0) + (if (showLiveAssistant) 1 else 0)

    // Immediately bring newly sent user bubble + thinking block into view (DeepSeek / ChatGPT pattern)
    LaunchedEffect(snapshot.pendingPrompt) {
        if (snapshot.pendingPrompt.isNotBlank()) {
            autoFollow = true
            runCatching { listState.animateScrollToItem(bottomAnchorIndex.coerceAtLeast(0)) }
        }
    }

    // Scroll to the 1dp bottom anchor so tall streaming responses never yank back to their top edge
    LaunchedEffect(snapshot.messages.size, snapshot.stream.length, snapshot.thought.length, showLiveAssistant) {
        if (autoFollow && !listState.isScrollInProgress) {
            runCatching { listState.scrollToItem(bottomAnchorIndex.coerceAtLeast(0)) }
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = topPadding,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier.fillMaxSize().imePadding(),
    ) {
        items(snapshot.messages, key = { "${snapshot.space}_${snapshot.index}_${it.line}_${it.role}" }) { msg ->
            val turnIndex = msg.line / 2
            val turnMark = snapshot.pins[turnIndex] ?: "NORMAL"
            if (msg.role == "user") {
                SwipeToQuoteContainer(
                    enabled = !snapshot.generating,
                    onQuote = {
                        onQuote(msg.content)
                        onCopyFeedback("已引用到输入框")
                    },
                ) {
                    UserTurnBubble(
                        msg = msg,
                        turnMark = turnMark,
                        loadSentPhoto = loadSentPhoto,
                        onZoomPhoto = { zoomedPhoto = it },
                        onLongPress = {
                            PortaHaptics.hold(view)
                            userMenuMsg = msg
                        },
                    )
                }
            } else {
                SwipeToQuoteContainer(
                    enabled = !snapshot.generating,
                    onQuote = {
                        onQuote(msg.content)
                        onCopyFeedback("已引用到输入框")
                    },
                ) {
                    AssistantTurnBlock(
                        msg = msg,
                        modelName = ModelCatalog.shortName(snapshot.model),
                        version = snapshot.versions[msg.line],
                        busy = snapshot.generating,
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
        }

        if (showPendingUser) {
            item(key = "pending_user_${snapshot.space}_${snapshot.index}") {
                PendingUserTurnBubble(content = snapshot.pendingPrompt, photo = pendingPhoto)
            }
        }

        if (showLiveAssistant) {
            item(key = "live_stream_${snapshot.space}_${snapshot.index}") {
                LiveAssistantBlock(
                    turnKey = snapshot.messages.size,
                    modelName = ModelCatalog.shortName(snapshot.model),
                    thought = snapshot.thought,
                    stream = snapshot.stream,
                    onOpenCodeViewer = onOpenCodeViewer,
                    onCopyFeedback = onCopyFeedback,
                )
            }
        }

        item(key = "bottom_anchor_${snapshot.space}_${snapshot.index}") {
            Spacer(Modifier.height(1.dp))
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

    zoomedPhoto?.let { bmp ->
        SentPhotoPreviewDialog(bitmap = bmp, onDismiss = { zoomedPhoto = null })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserTurnBubble(
    msg: ChatMsg,
    turnMark: String,
    loadSentPhoto: (String) -> Bitmap?,
    onZoomPhoto: (ImageBitmap) -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val photoBmp by produceState<ImageBitmap?>(initialValue = null, key1 = msg.photoId) {
        value = if (msg.photoId.isNotEmpty()) {
            withContext(Dispatchers.IO) { loadSentPhoto(msg.photoId)?.asImageBitmap() }
        } else null
    }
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
        val bubbleShape = RoundedCornerShape(
            topStart = PortaSpacing.radiusL,
            topEnd = PortaSpacing.radiusL,
            bottomStart = PortaSpacing.radiusL,
            bottomEnd = PortaSpacing.space1,
        )
        val bmp = photoBmp
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "已发送图片",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .heightIn(min = 96.dp, max = 220.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(PortaSpacing.hairline, colors.hairline, RoundedCornerShape(14.dp))
                    .combinedClickable(onClick = { onZoomPhoto(bmp) }, onLongClick = onLongPress),
            )
            val caption = formatUserBubbleText(msg.content, true)
            if (caption.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .clip(bubbleShape)
                        .background(if (turnMark == "EXCLUDE") colors.surfaceSunken else colors.panelHi)
                        .border(PortaSpacing.hairline, colors.hairline, bubbleShape)
                        .combinedClickable(onClick = {}, onLongClick = onLongPress)
                        .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                ) {
                    Text(
                        text = caption,
                        color = if (turnMark == "EXCLUDE") colors.subText else colors.text,
                        style = PortaType.body,
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(bubbleShape)
                    .background(if (turnMark == "EXCLUDE") colors.surfaceSunken else colors.panelHi)
                    .border(PortaSpacing.hairline, colors.hairline, bubbleShape)
                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                    .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
            ) {
                Text(
                    text = msg.content,
                    color = if (turnMark == "EXCLUDE") colors.subText else colors.text,
                    style = PortaType.body,
                )
            }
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
    var showMoreActions by remember { mutableStateOf(false) }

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
            ReplyActionChip(Icons.Rounded.Refresh, "重新生成", enabled = !busy) { onRegenerate() }
            ReplyActionChip(Icons.AutoMirrored.Rounded.CallSplit, "从这里分叉", enabled = !busy) { onBranch() }
            ReplyActionChip(Icons.Rounded.MoreHoriz, "更多回复操作") { showMoreActions = true }
        }
    }

    if (showMoreActions) {
        ReplyMoreActionsDialog(
            onQuote = onQuote,
            onSelectText = onSelectText,
            onShare = onShare,
            onSaveMemory = onSaveMemory,
            onDismiss = { showMoreActions = false },
        )
    }
}
