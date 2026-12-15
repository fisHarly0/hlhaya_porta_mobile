package com.hlhaya.porta.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.chat.ChatFloatingTopBar
import com.hlhaya.porta.ui.chat.ChatToolsDialog
import com.hlhaya.porta.ui.chat.CodeViewerOverlay
import com.hlhaya.porta.ui.chat.ContextControlDialog
import com.hlhaya.porta.ui.chat.DocumentPreviewDialog
import com.hlhaya.porta.ui.chat.FloatingComposer
import com.hlhaya.porta.ui.chat.FreeSelectOverlay
import com.hlhaya.porta.ui.chat.FullScreenComposerSheet
import com.hlhaya.porta.ui.chat.JumpToLatestPill
import com.hlhaya.porta.ui.chat.QuickModelDialog
import com.hlhaya.porta.ui.chat.TempExitConfirmDialog
import com.hlhaya.porta.ui.chat.TranscriptList
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.copyPlainText
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

private val HOME_SHORTCUTS = listOf(
    Triple("写点东西", Icons.Rounded.EditNote, "帮我起草一段文字："),
    Triple("总结内容", Icons.Rounded.Summarize, "请帮我提炼以下内容的核心要点：\n"),
    Triple("找找灵感", Icons.Rounded.Lightbulb, "给我 5 个有创意的点子，关于："),
    Triple("翻译文字", Icons.Rounded.Translate, "请将下面这段文字自然地翻译成中文：\n"),
)

/**
 * Primary chat screen: floating frosted top bar, borderless empty state, streaming transcript,
 * and floating 2-tier frosted composer. Keeps conversation pure without exposing service details.
 */
@Composable
fun ChatScreen(
    snapshot: PortaSnapshot,
    controller: PortaController,
    markAlpha: Float,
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
    val view = LocalView.current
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

    Box(modifier = modifier.fillMaxSize().background(colors.bg)) {
        // Scrollable / Main content marked as hazeSource for real-time frosted top & bottom islands
        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
            if (!hasConversation) {
                EmptyHomeStage(
                    markAlpha = markAlpha,
                    onAnchorBounds = onAnchorBounds,
                    onPickShortcut = { prompt -> updateDraft(prompt) },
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
                    onMarkTurn = { turn, mode -> controller.mark(turn, mode) },
                    onCopyFeedback = { controller.toast(it) },
                )
            }
        }

        ChatFloatingTopBar(
            snapshot = snapshot,
            hasConversation = hasConversation,
            hazeState = hazeState,
            onAnchorBounds = onAnchorBounds,
            onOpenDrawer = onOpenDrawer,
            onTapModelPill = {
                when {
                    snapshot.isTemporary -> showTempExitConfirm = true
                    snapshot.isOfficial -> onOpenPlaza()
                    else -> showModelPicker = true
                }
            },
            onNewChat = { controller.newChat() },
            onOpenProject = onOpenProject,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Floating frosted "Jump to latest" pill rendered outside hazeSource for real RenderEffect blur
        JumpToLatestPill(
            visible = hasConversation && showJumpLatest,
            hazeState = hazeState,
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
            extended = snapshot.extended,
            extract = snapshot.extract,
            hazeState = hazeState,
            onRemovePhoto = { controller.removePhoto() },
            onOpenTools = { showTools = true },
            onOpenFullScreen = { showFullComposer = true },
            onOpenContext = { showContextDialog = true },
            onSend = {
                controller.draft(localDraft)
                controller.send()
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
            onOpenPlaza = onOpenPlaza,
            onOpenSettings = onOpenSettings,
            onDismiss = { showModelPicker = false },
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
                controller.send()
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
    onAnchorBounds: (Rect) -> Unit,
    onPickShortcut: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val markSrc = remember { MutableInteractionSource() }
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
                .padding(horizontal = 20.dp)
                .padding(top = 72.dp, bottom = 136.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PortaMarkStatic(
                alpha = markAlpha,
                modifier = Modifier
                    .size(68.dp)
                    .portaPressScale(markSrc, 0.90f)
                    .clickable(interactionSource = markSrc, indication = null) { PortaHaptics.tick(view) }
                    .testTag(PortaTags.HOME)
                    .onGloballyPositioned { onAnchorBounds(it.boundsInRoot()) },
            )
            Spacer(Modifier.height(18.dp))
            Text("今天想聊点什么？", color = colors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("轻盈、无干扰的随身思考空间", color = colors.subText, fontSize = 13.5.sp)
            Spacer(Modifier.height(24.dp))
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HOME_SHORTCUTS.chunked(2).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (title, icon, prompt) ->
                            ShortcutCard(title, icon, Modifier.weight(1f)) { onPickShortcut(prompt) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .portaPressScale(src, 0.96f)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.panel)
            .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark)) {
                PortaHaptics.tick(view)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, tint = colors.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = colors.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
    }
}
