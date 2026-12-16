package com.hlhaya.porta.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.CursorMark
import com.hlhaya.porta.ui.chat.BranchGraphSheet
import com.hlhaya.porta.ui.chat.ChatFloatingTopBar
import com.hlhaya.porta.ui.chat.ChatToolsDialog
import com.hlhaya.porta.ui.chat.CodeViewerOverlay
import com.hlhaya.porta.ui.chat.ContextControlDialog
import com.hlhaya.porta.ui.chat.DocumentPreviewDialog
import com.hlhaya.porta.ui.chat.FloatingComposer
import com.hlhaya.porta.ui.chat.FreeSelectOverlay
import com.hlhaya.porta.ui.chat.FullScreenComposerSheet
import com.hlhaya.porta.ui.chat.HomeGreetings
import com.hlhaya.porta.ui.chat.JumpToLatestPill
import com.hlhaya.porta.ui.chat.QuickModelDialog
import com.hlhaya.porta.ui.chat.TempExitConfirmDialog
import com.hlhaya.porta.ui.chat.ThinkingEffortDialog
import com.hlhaya.porta.ui.chat.TranscriptList
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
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
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()

    // Local draft synchronized cleanly by (space, index) to avoid IME composition stutter
    var localDraft by remember(snapshot.space, snapshot.index) { mutableStateOf(snapshot.draft) }
    LaunchedEffect(snapshot.draft, snapshot.space, snapshot.index) {
        if (snapshot.draft != localDraft && snapshot.draft.isEmpty()) {
            localDraft = ""
        } else if (snapshot.draft.isNotEmpty() && localDraft.isEmpty()) {
            localDraft = snapshot.draft
        }
    }
    fun updateDraft(next: String) {
        localDraft = next
        controller.draft(next)
    }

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

    val hasConversation = snapshot.messages.isNotEmpty() || snapshot.stream.isNotEmpty() || snapshot.thought.isNotEmpty()
    val showJumpLatest by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            layout.totalItemsCount > 1 && last.index < layout.totalItemsCount - 1
        }
    }

    val activeHaze = if (hasConversation && !openingActive) hazeState else null

    Box(modifier = modifier.fillMaxSize().background(colors.bg)) {
        // Only engage Haze offscreen source capture when messages actually scroll under frosted islands
        Box(modifier = Modifier.fillMaxSize().then(if (activeHaze != null) Modifier.hazeSource(activeHaze) else Modifier)) {
            if (!hasConversation) {
                EmptyHomeStage(
                    markAlpha = markAlpha,
                    greetingKey = "${snapshot.space}_${snapshot.index}_${snapshot.account.displayName}_$greetingSeed",
                    projectName = snapshot.currentProject?.name.orEmpty(),
                    displayName = snapshot.account.displayName,
                    onAnchorBounds = onAnchorBounds,
                )
            } else {
                TranscriptList(
                    snapshot = snapshot,
                    listState = listState,
                    topPadding = PaddingValues(
                        top = if (snapshot.currentProject != null) 144.dp else 104.dp,
                        bottom = 176.dp,
                    ),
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
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Floating frosted "Jump to latest" pill rendered outside hazeSource for real RenderEffect blur
        JumpToLatestPill(
            visible = hasConversation && showJumpLatest,
            hazeState = activeHaze,
            onClick = {
                scope.launch {
                    val last = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    listState.animateScrollToItem(last)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .imePadding()
                .padding(end = 16.dp, bottom = if (snapshot.hasPhoto || snapshot.extended || snapshot.extract) 156.dp else 128.dp),
        )

        // Floating frosted 2-tier composer
        FloatingComposer(
            draft = localDraft,
            onDraftChange = ::updateDraft,
            hint = "给 Porta 发消息",
            busy = snapshot.busy,
            hasPhoto = snapshot.hasPhoto,
            reasoningEffort = snapshot.reasoningEffort,
            extended = snapshot.extended,
            extract = snapshot.extract,
            hazeState = activeHaze,
            onRemovePhoto = { controller.removePhoto() },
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
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showTools) {
        ChatToolsDialog(
            isOfficial = snapshot.isOfficial,
            isTemporary = snapshot.isTemporary,
            hasMessages = snapshot.messages.isNotEmpty(),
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

@Composable
private fun EmptyHomeStage(
    markAlpha: Float,
    greetingKey: String,
    projectName: String,
    displayName: String,
    onAnchorBounds: (Rect) -> Unit,
) {
    val colors = LocalPortaColors.current
    val greeting = remember(greetingKey, projectName, displayName) {
        HomeGreetings.next(
            defaultGreeting = DEFAULT_HOME_GREETING,
            projectName = projectName,
            displayName = displayName,
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PortaSpacing.space4)
                .padding(top = 72.dp, bottom = 148.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PortaMarkStatic(
                alpha = markAlpha,
                modifier = Modifier
                    .size(62.dp)
                    .testTag(PortaTags.HOME)
                    .onGloballyPositioned { onAnchorBounds(it.boundsInRoot()) },
            )
            Spacer(Modifier.height(22.dp))
            AnimatedContent(
                targetState = greeting,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(150)) },
                label = "homeGreeting",
            ) { text ->
                val greetingAnnotated = remember(text) {
                    buildAnnotatedString {
                        append(text)
                        append("\u2060")
                        appendInlineContent("porta_cursor", "_")
                    }
                }
                val inlineCursor = remember(colors.accent) {
                    mapOf(
                        "porta_cursor" to InlineTextContent(
                            Placeholder(
                                width = PortaType.title.fontSize * 0.56f,
                                height = PortaType.title.fontSize,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom,
                            )
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                                CursorMark(color = colors.accent)
                            }
                        }
                    )
                }
                Text(
                    text = greetingAnnotated,
                    inlineContent = inlineCursor,
                    color = colors.text,
                    style = PortaType.title,
                    textAlign = TextAlign.Center,
                )
            }
            if (projectName.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "项目空间 · $projectName",
                    color = colors.subText,
                    style = PortaType.caption,
                )
            }
        }
    }
}
