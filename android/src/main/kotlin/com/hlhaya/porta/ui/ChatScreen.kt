package com.hlhaya.porta.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.chat.BranchGraphSheet
import com.hlhaya.porta.ui.chat.ChatFloatingTopBar
import com.hlhaya.porta.ui.chat.ChatToolsDialog
import com.hlhaya.porta.ui.chat.CodeViewerOverlay
import com.hlhaya.porta.ui.chat.ContextControlDialog
import com.hlhaya.porta.ui.chat.DocumentPreviewDialog
import com.hlhaya.porta.ui.chat.EmptyHomeStage
import com.hlhaya.porta.ui.chat.FloatingComposer
import com.hlhaya.porta.ui.chat.FreeSelectOverlay
import com.hlhaya.porta.ui.chat.FullScreenComposerSheet
import com.hlhaya.porta.ui.chat.JumpToLatestPill
import com.hlhaya.porta.ui.chat.QuickModelDialog
import com.hlhaya.porta.ui.chat.TempExitConfirmDialog
import com.hlhaya.porta.ui.chat.ThinkingEffortDialog
import com.hlhaya.porta.ui.chat.TranscriptList
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.copyPlainText
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

private const val DEFAULT_HOME_GREETING = "今天想聊点什么？"

/**
 * Primary chat screen: floating frosted top bar, borderless empty state, streaming transcript,
 * and floating 2-tier frosted composer. Keeps conversation pure without exposing service details.
 */
@Composable
fun ChatScreen(
    snapshot: PortaSnapshot,
    controller: PortaController,
    markAlpha: Float,
    openingActive: Boolean,
    onAnchorBounds: (Rect) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenMemories: (String?) -> Unit,
    onOpenPlaza: () -> Unit,
    onOpenSettings: () -> Unit,
    onShareText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState() }
    val listState = remember(snapshot.space, snapshot.index) { LazyListState() }
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottomDp = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    var measuredTopBarDp by remember { mutableStateOf(0.dp) }
    var measuredComposerDp by remember { mutableStateOf(0.dp) }

    // Local draft synchronized cleanly by (space, index) to avoid IME composition stutter.
    // While a new turn is in-flight (pendingPrompt non-empty), the composer visually clears immediately
    // like DeepSeek / ChatGPT while PortaController preserves the underlying draft for safe failure recovery.
    var localDraft by remember(snapshot.space, snapshot.index) { mutableStateOf(snapshot.draft) }
    var lastSentDraft by remember(snapshot.space, snapshot.index) { mutableStateOf(snapshot.draft) }
    LaunchedEffect(snapshot.draft, snapshot.pendingPrompt, snapshot.space, snapshot.index) {
        if (snapshot.pendingPrompt.isEmpty() && snapshot.draft != lastSentDraft) {
            localDraft = snapshot.draft
            lastSentDraft = snapshot.draft
        }
    }
    fun updateDraft(next: String) {
        localDraft = next
        lastSentDraft = next
        controller.draft(next)
    }
    val composerDraft = if (snapshot.pendingPrompt.isNotEmpty()) "" else localDraft

    var showTools by remember(snapshot.space) { mutableStateOf(false) }
    var showFullComposer by remember(snapshot.space) { mutableStateOf(false) }
    var showContextDialog by remember(snapshot.space) { mutableStateOf(false) }
    var showTempExitConfirm by remember(snapshot.space) { mutableStateOf(false) }
    var showModelPicker by remember(snapshot.space) { mutableStateOf(false) }
    var showThinkingDialog by remember(snapshot.space) { mutableStateOf(false) }
    var showBranchGraph by remember(snapshot.space) { mutableStateOf(false) }
    var greetingSeed by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var seenFirstResume = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (seenFirstResume) greetingSeed++ else seenFirstResume = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var codeViewer by remember(snapshot.space) { mutableStateOf<Pair<String, String>?>(null) }
    var selectTextContent by remember(snapshot.space) { mutableStateOf<String?>(null) }
    var previewDismissed by remember(snapshot.space, snapshot.previewPages) { mutableStateOf(false) }

    val hasConversation = snapshot.messages.isNotEmpty() ||
        snapshot.pendingPrompt.isNotBlank() ||
        snapshot.generating ||
        snapshot.stream.isNotEmpty() ||
        snapshot.thought.isNotEmpty() ||
        snapshot.runtime.interrupted != null
    val jumpThresholdPx = with(density) { 28.dp.toPx() }
    val showJumpLatest by remember(listState, jumpThresholdPx) {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastContentIndex = info.totalItemsCount - 2
            if (lastContentIndex < 0 || !listState.canScrollForward) {
                false
            } else {
                val lastVisible = info.visibleItemsInfo.lastOrNull { it.index <= lastContentIndex }
                if (lastVisible == null) {
                    true
                } else if (lastVisible.index < lastContentIndex) {
                    true
                } else {
                    val contentEnd = info.viewportEndOffset - info.afterContentPadding
                    (lastVisible.offset + lastVisible.size) > (contentEnd + jumpThresholdPx)
                }
            }
        }
    }
    var hasUnreadBelow by remember(snapshot.space, snapshot.index) { mutableStateOf(false) }
    LaunchedEffect(snapshot.stream.length, snapshot.messages.size) {
        if (showJumpLatest) hasUnreadBelow = true
    }
    LaunchedEffect(showJumpLatest) {
        if (!showJumpLatest) hasUnreadBelow = false
    }

    val activeHaze = if (hasConversation && !openingActive) hazeState else null
    // While the reader drags back through history, the floating chrome recedes slightly to give the text room.
    val motion = LocalPortaMotion.current
    val chromeRecede by animateFloatAsState(
        targetValue = if (hasConversation && listState.isScrollInProgress && listState.canScrollForward) 1f else 0f,
        animationSpec = motion.springSoft(),
        label = "chrome_recede",
    )

    val activePhotoPreviews = remember(snapshot.photoSeq, snapshot.hasPhoto, snapshot.photoCount) {
        if (snapshot.hasPhoto) controller.photoPreviews().map { it.asImageBitmap() } else emptyList()
    }
    val pendingPhotoPreviews = remember(snapshot.photoSeq, snapshot.pendingHasPhoto, snapshot.pendingPhotoCount) {
        if (snapshot.pendingHasPhoto) controller.pendingPhotoPreviews().map { it.asImageBitmap() } else emptyList()
    }
    Box(modifier = modifier.fillMaxSize().background(colors.bg)) {
        // Only engage Haze offscreen source capture when messages actually scroll under frosted islands
        Box(modifier = Modifier.fillMaxSize().then(if (activeHaze != null) Modifier.hazeSource(activeHaze) else Modifier)) {
            if (!hasConversation) {
                EmptyHomeStage(
                    defaultGreeting = DEFAULT_HOME_GREETING,
                    markAlpha = markAlpha,
                    // Only explicit new chat / resume reshuffle the greeting; a background account restore
                    // switching space must not swap the text while the opening hands off.
                    greetingKey = "greeting_$greetingSeed",
                    projectName = snapshot.currentProject?.name.orEmpty(),
                    displayName = snapshot.account.displayName,
                    canAttachPhoto = !snapshot.isPlaza,
                    onPrefillDraft = { prefill -> updateDraft(prefill) },
                    onTriggerPhoto = { controller.pickPhoto() },
                    onAnchorBounds = onAnchorBounds,
                )
            } else {
                val minTopPad = statusTopDp + (if (snapshot.currentProject != null) 88.dp else 68.dp)
                val composerAboveImeDp = (measuredComposerDp - imeBottomDp).coerceAtLeast(0.dp)
                val effectiveNavDp = (navBottomDp - imeBottomDp).coerceAtLeast(0.dp)
                val minBottomPad = effectiveNavDp + (if (snapshot.hasPhoto && snapshot.pendingPrompt.isEmpty()) 192.dp else 132.dp)
                TranscriptList(
                    snapshot = snapshot,
                    listState = listState,
                    topPadding = PaddingValues(
                        top = maxOf(minTopPad, measuredTopBarDp + 14.dp),
                        bottom = maxOf(minBottomPad, composerAboveImeDp + 20.dp),
                    ),
                    pendingPhotos = pendingPhotoPreviews,
                    loadSentPhoto = { id -> controller.sentPhoto(id) },
                    onOpenCodeViewer = { lang, code -> codeViewer = lang to code },
                    onSelectText = { selectTextContent = it },
                    onSaveMemory = { onOpenMemories(it) },
                    onQuote = { txt ->
                        val snippet = txt.lines().take(3).joinToString("\n> ")
                        updateDraft("> $snippet\n\n$localDraft")
                    },
                    onShare = onShareText,
                    onRegenerate = { controller.regenerate(it) },
                    onSelectVersion = { line, ver -> controller.selectVersion(line, ver) },
                    onEditAndBranch = { q, text -> controller.editQuestion(q, text) },
                    onBranchTurn = { q -> controller.branch(q) },
                    onMarkTurn = { turn, mode -> controller.mark(turn, mode) },
                    onCopyFeedback = { controller.toast(it) },
                    onContinueInterrupted = { controller.continueInterrupted() },
                    onDismissInterrupted = { controller.dismissInterrupted() },
                )
            }
        }

        ChatFloatingTopBar(
            snapshot = snapshot,
            hasConversation = hasConversation,
            hazeState = activeHaze,
            onAnchorBounds = onAnchorBounds,
            onOpenDrawer = onOpenDrawer,
            onTapModelPill = {
                when {
                    snapshot.isTemporary -> showTempExitConfirm = true
                    snapshot.isOfficial -> onOpenPlaza()
                    else -> showModelPicker = true
                }
            },
            onOpenBranches = { showBranchGraph = true },
            onNewChat = {
                greetingSeed++
                controller.newChat()
            },
            onOpenProject = onOpenProject,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { measuredTopBarDp = with(density) { it.height.toDp() } }
                .graphicsLayer {
                    translationY = -6.dp.toPx() * chromeRecede
                    alpha = 1f - 0.12f * chromeRecede
                },
        )

        // 40dp circular "Jump to latest" button centered cleanly above the live floating composer height
        val jumpBottomPad = if (measuredComposerDp > 0.dp) {
            measuredComposerDp + 8.dp
        } else {
            maxOf(navBottomDp, imeBottomDp) + (if (snapshot.hasPhoto && snapshot.pendingPrompt.isEmpty()) 164.dp else 112.dp)
        }
        JumpToLatestPill(
            visible = hasConversation && showJumpLatest,
            hazeState = activeHaze,
            hasUnread = hasUnreadBelow,
            onClick = {
                hasUnreadBelow = false
                scope.launch {
                    val last = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    listState.animateScrollToItem(last)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = jumpBottomPad),
        )

        // Floating frosted 2-tier composer
        FloatingComposer(
            draft = composerDraft,
            onDraftChange = ::updateDraft,
            hint = "给 Porta 发消息",
            generating = snapshot.generating,
            hasPhoto = snapshot.hasPhoto && snapshot.pendingPrompt.isEmpty(),
            photoPreview = activePhotoPreviews.firstOrNull(),
            photoCount = snapshot.photoCount,
            photoPreviews = activePhotoPreviews,
            reasoningEffort = snapshot.reasoningEffort,
            extended = snapshot.extended,
            extract = snapshot.extract,
            hazeState = activeHaze,
            onRemovePhoto = { controller.removePhoto() },
            onRemovePhotoAt = { controller.removePhotoAt(it) },
            onAddMorePhotos = { controller.pickPhoto() },
            onOpenTools = { showTools = true },
            onOpenThinkingEffort = { showThinkingDialog = true },
            onOpenFullScreen = { showFullComposer = true },
            onOpenContext = { showContextDialog = true },
            onSend = {
                controller.draft(localDraft)
                if (!snapshot.isOfficial && !snapshot.isTemporary && snapshot.model.isBlank()) {
                    controller.toast("请先登录 hlhaya，当前输入已为你保留")
                    onOpenPlaza()
                } else {
                    controller.send()
                }
            },
            onStop = { controller.stop() },
            queued = snapshot.runtime.queued,
            queuePaused = snapshot.runtime.queuePaused,
            onQueue = { txt -> localDraft = ""; lastSentDraft = ""; controller.queueMessage(txt) },
            onSendQueuedNow = { controller.sendQueuedNow(it) },
            onRemoveQueued = { controller.removeQueued(it) },
            onResumeQueued = { controller.resumeQueued() },
            onClearQueued = { controller.clearQueued() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { measuredComposerDp = with(density) { it.height.toDp() } }
                .graphicsLayer {
                    val c = chromeRecede
                    translationY = 10.dp.toPx() * c
                    scaleX = 1f - 0.025f * c
                    scaleY = 1f - 0.025f * c
                    alpha = 1f - 0.1f * c
                },
        )
    }

    if (showTools) {
        ChatToolsDialog(
            canAttachPhoto = !snapshot.isPlaza,
            isPlaza = snapshot.isPlaza,
            isTemporary = snapshot.isTemporary,
            hasMessages = snapshot.messages.isNotEmpty(),
            onCapturePhoto = { controller.capturePhoto() },
            onPickPhoto = { controller.pickPhoto() },
            onImportDoc = { controller.document() },
            onDictate = { controller.dictate() },
            onOpenContext = { showContextDialog = true },
            onOpenMemories = { onOpenMemories(null) },
            onOpenBranches = { showBranchGraph = true },
            onToggleTemporary = { if (snapshot.isTemporary) showTempExitConfirm = true else controller.temporary(true) },
            onExportMarkdown = {
                val md = controller.markdown()
                if (md.isNotBlank()) {
                    copyPlainText(context, md)
                    controller.toast("已复制整段对话 Markdown")
                }
            },
            onDismiss = { showTools = false },
        )
    }

    if (showModelPicker) {
        QuickModelDialog(
            snapshot = snapshot,
            onSelectModel = { controller.selectModel(it) },
            onOpenPlaza = onOpenPlaza,
            onOpenSettings = onOpenSettings,
            onDismiss = { showModelPicker = false },
        )
    }

    if (showThinkingDialog) {
        ThinkingEffortDialog(
            current = snapshot.reasoningEffort,
            isPlazaMode = snapshot.groups.isNotEmpty() && snapshot.isOfficial,
            onSelect = { controller.reasoningEffort(it) },
            onDismiss = { showThinkingDialog = false },
        )
    }

    if (showBranchGraph) {
        BranchGraphSheet(
            snapshot = snapshot,
            onOpenBranch = { controller.openChat(it) },
            onForkTurn = { controller.branch(it) },
            onSelectVersion = { line, ver -> controller.selectVersion(line, ver) },
            onDismiss = { showBranchGraph = false },
        )
    }

    if (showFullComposer) {
        FullScreenComposerSheet(
            draft = localDraft,
            onDraftChange = ::updateDraft,
            hasPhoto = snapshot.hasPhoto && snapshot.pendingPrompt.isEmpty(),
            photoCount = snapshot.photoCount,
            onImportDocument = { controller.document() },
            onDictate = { controller.dictate() },
            onSend = {
                controller.draft(localDraft)
                if (!snapshot.isOfficial && !snapshot.isTemporary && snapshot.model.isBlank()) {
                    controller.toast("请先登录 hlhaya，当前输入已为你保留")
                    onOpenPlaza()
                } else {
                    controller.send()
                }
            },
            onDismiss = { showFullComposer = false },
        )
    }

    if (showContextDialog) {
        ContextControlDialog(
            snapshot = snapshot,
            onSetExtended = { controller.extended(it) },
            onSetExtracts = { controller.extracts(it) },
            onMarkTurn = { turn, mode -> controller.mark(turn, mode) },
            onDismiss = { showContextDialog = false },
        )
    }

    if (showTempExitConfirm) {
        TempExitConfirmDialog(
            onConfirmExit = { controller.temporary(false) },
            onDismiss = { showTempExitConfirm = false },
        )
    }

    if (snapshot.previewPages.isNotEmpty() && !previewDismissed) {
        DocumentPreviewDialog(
            pages = snapshot.previewPages,
            onInsert = { page, start, end -> controller.insert(page, start, end) },
            onDismiss = { previewDismissed = true },
        )
    }

    codeViewer?.let { (lang, code) ->
        CodeViewerOverlay(
            lang = lang,
            code = code,
            onDismiss = { codeViewer = null },
            onCopied = { controller.toast("已复制代码") },
        )
    }

    selectTextContent?.let { txt ->
        FreeSelectOverlay(
            text = txt,
            canSaveMemory = !snapshot.isTemporary,
            onSaveMemory = { onOpenMemories(it) },
            onDismiss = { selectTextContent = null },
        )
    }
}
