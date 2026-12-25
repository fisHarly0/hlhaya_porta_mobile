package com.hlhaya.porta.ui.chat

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.SwipeToQuoteContainer
import com.hlhaya.porta.ui.theme.ChatMsg
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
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
 * Conversation transcript stream (DESIGN.md §7.2):
 * - User turn: right-aligned `surfaceContainer` bubble, `l` radius (6dp bottom-end), 14x10dp padding, max 80% width; image above bubble (`s` radius, max 220dp).
 * - Assistant turn: full-width borderless `bodyLarge`, zero repeated `PORTA · modelName` header.
 * - Action row: 4 crisp 20dp icons (Copy, Regenerate, Share, More) + version switcher `‹ 2/3 ›` on the right; hidden while generating.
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
    onContinueInterrupted: () -> Unit = {},
    onDismissInterrupted: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current

    var userMenuMsg by remember(snapshot.space, snapshot.index) { mutableStateOf<ChatMsg?>(null) }
    var editMsg by remember(snapshot.space, snapshot.index) { mutableStateOf<ChatMsg?>(null) }
    var zoomedPhoto by remember(snapshot.space, snapshot.index) { mutableStateOf<ImageBitmap?>(null) }
    var autoFollow by remember(snapshot.space, snapshot.index) { mutableStateOf(true) }
    var userDragging by remember(listState) { mutableStateOf(false) }

    LaunchedEffect(listState) {
        launch {
            listState.interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is DragInteraction.Start -> { autoFollow = false; userDragging = true }
                    is DragInteraction.Stop, is DragInteraction.Cancel -> userDragging = false
                }
            }
        }
        launch {
            snapshotFlow { listState.canScrollBackward to listState.canScrollForward }
                .collect { (back, fwd) ->
                    if (userDragging && (!back || !fwd)) PortaHaptics.tick(view)
                }
        }
        snapshotFlow { listState.canScrollForward }
            .collect { canForward ->
                if (!canForward) {
                    autoFollow = true
                }
            }
    }

    val motion = LocalPortaMotion.current
    val showPendingUser = snapshot.pendingPrompt.isNotBlank()
    var revealedPrompt by remember(snapshot.space, snapshot.index) { mutableStateOf("") }
    LaunchedEffect(snapshot.pendingPrompt, motion.enabled, motion.speed) {
        val current = snapshot.pendingPrompt
        if (current.isBlank()) {
            revealedPrompt = ""
        } else if (revealedPrompt != current) {
            val leadMs = if (!motion.enabled) 0L else (LIVE_REVEAL_DELAY_MS / motion.speed.encoded.coerceIn(0.5, 2.0)).toLong()
            if (leadMs > 0L) delay(leadMs)
            revealedPrompt = current
        }
    }
    val userBubbleLanded = !showPendingUser || !motion.enabled || revealedPrompt == snapshot.pendingPrompt
    val liveActive = snapshot.generating || snapshot.stream.isNotEmpty() || snapshot.thought.isNotEmpty() || showPendingUser
    val showLiveAssistant = liveActive && userBubbleLanded
    val interrupted = if (!showLiveAssistant) snapshot.runtime.interrupted else null
    val bottomAnchorIndex = snapshot.messages.size +
        (if (showPendingUser) 1 else 0) +
        (if (showLiveAssistant) 1 else 0) +
        (if (interrupted != null) 1 else 0)

    LaunchedEffect(snapshot.pendingPrompt) {
        if (snapshot.pendingPrompt.isNotBlank()) {
            autoFollow = true
            runCatching { listState.animateScrollToItem(bottomAnchorIndex.coerceAtLeast(0)) }
        }
    }

    LaunchedEffect(snapshot.messages.size, snapshot.stream.length, snapshot.thought.length, showLiveAssistant) {
        if (autoFollow && !listState.isScrollInProgress) {
            runCatching { listState.scrollToItem(bottomAnchorIndex.coerceAtLeast(0)) }
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = topPadding,
        verticalArrangement = Arrangement.spacedBy(20.dp),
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
                        modelName = snapshot.model,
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
                LiveAssistantEntrance {
                    LiveAssistantBlock(
                        turnKey = snapshot.messages.size,
                        modelName = snapshot.model,
                        thought = snapshot.thought,
                        stream = snapshot.stream,
                        turnStartedMs = snapshot.runtime.turnStartedMs,
                        onOpenCodeViewer = onOpenCodeViewer,
                        onCopyFeedback = onCopyFeedback,
                    )
                }
            }
        }

        if (interrupted != null) {
            item(key = "interrupted_${snapshot.space}_${snapshot.index}") {
                InterruptedTurnCard(
                    turn = interrupted,
                    busy = snapshot.generating,
                    onContinue = onContinueInterrupted,
                    onDismiss = onDismissInterrupted,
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
    val shapes = LocalPortaShapes.current
    val hasBorder = colors.primaryFillBorder != Color.Transparent
    val photoBmp by produceState<ImageBitmap?>(initialValue = null, key1 = msg.photoId) {
        value = if (msg.photoId.isNotEmpty()) {
            withContext(Dispatchers.IO) { loadSentPhoto(msg.photoId)?.asImageBitmap() }
        } else null
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.gutter),
        contentAlignment = Alignment.CenterEnd,
    ) {
        val maxBubbleWidth = maxWidth * 0.80f
        Column(horizontalAlignment = Alignment.End) {
            if (turnMark == "PIN" || turnMark == "EXCLUDE") {
                StudioBadge(
                    text = if (turnMark == "PIN") "已固定上下文" else "已排除上下文",
                    fg = if (turnMark == "PIN") colors.onPrimaryContainer else colors.textSecondary,
                    bg = if (turnMark == "PIN") colors.primaryContainer else colors.surfaceContainer,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            val bmp = photoBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "已发送图片",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .heightIn(min = 96.dp, max = 220.dp)
                        .clip(shapes.s)
                        .border(1.dp, colors.outline, shapes.s)
                        .combinedClickable(onClick = { onZoomPhoto(bmp) }, onLongClick = onLongPress),
                )
                val caption = formatUserBubbleText(msg.content, true)
                if (caption.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .widthIn(max = maxBubbleWidth)
                            .clip(shapes.userBubble)
                            .background(colors.surfaceContainer)
                            .then(
                                if (hasBorder) Modifier.border(1.dp, colors.outline, shapes.userBubble) else Modifier
                            )
                            .combinedClickable(onClick = {}, onLongClick = onLongPress)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = caption,
                            color = if (turnMark == "EXCLUDE") colors.textSecondary else colors.text,
                            style = PortaType.bodyLarge,
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .widthIn(max = maxBubbleWidth)
                        .clip(shapes.userBubble)
                        .background(colors.surfaceContainer)
                        .then(
                            if (hasBorder) Modifier.border(1.dp, colors.outline, shapes.userBubble) else Modifier
                        )
                        .combinedClickable(onClick = {}, onLongClick = onLongPress)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = msg.content,
                        color = if (turnMark == "EXCLUDE") colors.textSecondary else colors.text,
                        style = PortaType.bodyLarge,
                    )
                }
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
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    val hasBorder = colors.primaryFillBorder != Color.Transparent
    var showMoreActions by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PortaSpacing.gutter),
    ) {
        AssistantModelHeader(modelName = modelName)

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

        if (!busy) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReplyActionChip(Icons.Rounded.ContentCopy, "复制回复", label = "复制") {
                        copyPlainText(context, msg.content)
                        PortaHaptics.confirm(view)
                        onCopyFeedback("已复制回复")
                    }
                    ReplyActionChip(Icons.Rounded.Refresh, "重新生成", label = "重试") { onRegenerate() }
                    ReplyActionChip(Icons.AutoMirrored.Rounded.CallSplit, "从这里分叉", label = "分叉") { onBranch() }
                    ReplyActionChip(Icons.Rounded.MoreHoriz, "更多操作") { showMoreActions = true }
                }

                if (version != null && version.count > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(shapes.button)
                            .background(colors.surface)
                            .then(if (hasBorder) Modifier.border(1.dp, colors.outline, shapes.button) else Modifier)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = "上一版本",
                            tint = if (version.selected > 0) colors.text else colors.textTertiary.copy(alpha = 0.45f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(enabled = version.selected > 0) {
                                    PortaHaptics.tick(view)
                                    onSelectVersion(version.selected - 1)
                                },
                        )
                        Text(
                            text = "${version.selected + 1}/${version.count}",
                            color = colors.textSecondary,
                            style = PortaType.labelMedium.tnum(),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = "下一版本",
                            tint = if (version.selected < version.count - 1) colors.text else colors.textTertiary.copy(alpha = 0.45f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(enabled = version.selected < version.count - 1) {
                                    PortaHaptics.tick(view)
                                    onSelectVersion(version.selected + 1)
                                },
                        )
                    }
                }
            }
        }
    }

    if (showMoreActions) {
        ReplyMoreActionsDialog(
            onQuote = onQuote,
            onSelectText = onSelectText,
            onBranch = onBranch,
            onShare = onShare,
            onSaveMemory = onSaveMemory,
            onDismiss = { showMoreActions = false },
        )
    }
}
