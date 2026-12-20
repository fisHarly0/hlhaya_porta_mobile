package com.hlhaya.porta.ui

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.SwipeGuardRules
import com.hlhaya.porta.ui.components.TerminalStatusLine
import com.hlhaya.porta.ui.components.portaDrawerOpenGesture
import kotlinx.coroutines.launch
import com.hlhaya.porta.ui.drawer.CreateProjectDialog
import com.hlhaya.porta.ui.drawer.ImportProjectDialog
import com.hlhaya.porta.ui.drawer.ProjectDetailDialog
import com.hlhaya.porta.ui.drawer.WorkspaceDrawer
import com.hlhaya.porta.ui.personal.PersonalScreen
import com.hlhaya.porta.ui.plaza.PlazaSheet
import com.hlhaya.porta.ui.settings.MemoryManagerDialog
import com.hlhaya.porta.ui.settings.SettingsScreen
import com.hlhaya.porta.ui.update.UpdateCoordinator
import com.hlhaya.porta.ui.update.UpdateDialog
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaTheme
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.parseSnapshot
import java.time.LocalDate
import kotlinx.coroutines.delay

object PortaTags {
    const val OPENING = "porta_opening_overlay"
    const val HOME = "porta_home_mark"
    const val INPUT = "porta_composer_input"
    const val SEND = "porta_composer_send"
    const val DRAWER = "porta_drawer_root"
    const val SETTINGS = "porta_settings_screen"
    const val PERSONAL = "porta_personal_screen"
    const val PLAZA = "porta_plaza_sheet"
}

private enum class PortaRoute { CHAT, SETTINGS, PERSONAL }

/**
 * Root Compose host for Porta Studio Design System v2.
 * Observes PortaController once at root, injects global PortaLiquidIndication,
 * coordinates V8.1 opening handoff, drawer, modals, and floating feedback banner.
 */
@Composable
fun PortaApp(controller: PortaController) {
    var uiState by remember(controller) { mutableStateOf(controller.state()) }
    DisposableEffect(controller) {
        controller.observe { uiState = it }
        onDispose { controller.observe(null) }
    }
    val snapshot = remember(uiState) { parseSnapshot(uiState) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val updateScope = rememberCoroutineScope()
    val updater = remember(context, controller) {
        UpdateCoordinator(context, updateScope) { controller.toast(it) }
    }

    DisposableEffect(lifecycleOwner, updater) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updater.onHostResumed()
                controller.syncBalanceOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PortaTheme(prefs = snapshot.appearance) {
        val colors = LocalPortaColors.current
        val motion = LocalPortaMotion.current
        val indication = remember(colors.isDark) { PortaLiquidIndication(colors.isDark) }

        CompositionLocalProvider(LocalIndication provides indication) {
            var route by remember { mutableStateOf(PortaRoute.CHAT) }
            var drawerOpen by remember { mutableStateOf(false) }
            var drawerMounted by remember { mutableStateOf(false) }
            var drawerDragging by remember { mutableStateOf(false) }
            var drawerDragProgress by remember { mutableFloatStateOf(0f) }
            val drawerAnim = remember { Animatable(0f) }
            val uiScope = rememberCoroutineScope()
            val density = LocalDensity.current

            LaunchedEffect(drawerOpen) {
                if (!drawerDragging) {
                    val target = if (drawerOpen) 1f else 0f
                    if (motion.enabled) {
                        drawerAnim.animateTo(target, if (drawerOpen) motion.enterSpring() else motion.exitTween(180))
                    } else {
                        drawerAnim.snapTo(target)
                    }
                }
            }
            val effectiveDrawerProgress = if (drawerDragging) drawerDragProgress else drawerAnim.value
            if ((drawerOpen || effectiveDrawerProgress > 0.002f) && !drawerMounted) drawerMounted = true

            fun settleDrawer(open: Boolean, fromProgress: Float = effectiveDrawerProgress) {
                drawerDragging = false
                drawerOpen = open
                uiScope.launch {
                    drawerAnim.snapTo(fromProgress.coerceIn(0f, 1f))
                    val target = if (open) 1f else 0f
                    if (motion.enabled) {
                        drawerAnim.animateTo(target, if (open) motion.enterSpring() else motion.exitTween(180))
                    } else {
                        drawerAnim.snapTo(target)
                    }
                }
            }

            var plazaOpen by remember { mutableStateOf(false) }
            var createProjectOpen by remember { mutableStateOf(false) }
            var importProjectOpen by remember { mutableStateOf(false) }
            var openProjectId by remember { mutableStateOf<String?>(null) }
            var memoryDialogState by remember { mutableStateOf<Pair<String, String?>?>(null) }

            // Opening ceremony state: plays full version once per calendar day, lite version on repeat opens
            var introStarted by remember { mutableStateOf(false) }
            var showOpening by remember { mutableStateOf(false) }
            var openingFull by remember { mutableStateOf(true) }
            val openingReveal = remember { mutableFloatStateOf(1f) }
            val homeAnchor = remember { mutableStateOf<Rect?>(null) }

            LaunchedEffect(snapshot.ready) {
                if (snapshot.ready && !introStarted) {
                    introStarted = true
                    if (snapshot.appearance.intro && ValueAnimator.areAnimatorsEnabled() && motion.enabled) {
                        val today = LocalDate.now().toString()
                        val uiPrefs = context.getSharedPreferences("porta_opening_prefs", Context.MODE_PRIVATE)
                        val isFirstToday = uiPrefs.getString("last_full_day", "") != today
                        openingFull = isFirstToday
                        if (isFirstToday) {
                            uiPrefs.edit().putString("last_full_day", today).apply()
                        }
                        openingReveal.floatValue = 0f
                        showOpening = true
                    } else {
                        openingReveal.floatValue = 1f
                    }
                }
            }

            // Silent auto-check once ready and after opening animation completes
            LaunchedEffect(snapshot.ready, showOpening) {
                if (snapshot.ready && !showOpening) {
                    updater.runAutoCheckIfDue()
                }
            }

            // Auto-dismiss transient feedback toast after 3.2s
            LaunchedEffect(snapshot.event) {
                if (snapshot.event.isNotBlank() && snapshot.ready) {
                    delay(3200)
                    controller.clearEvent()
                }
            }

            BackHandler(enabled = drawerOpen || route != PortaRoute.CHAT) {
                when {
                    drawerOpen -> settleDrawer(false)
                    route != PortaRoute.CHAT -> route = PortaRoute.CHAT
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize().background(colors.bg)) {
                val drawerWidth = (maxWidth * 0.84f).coerceAtMost(340.dp)
                val drawerWidthPx = with(density) { drawerWidth.toPx() }.coerceAtLeast(1f)
                val canSwipeOpenDrawer = snapshot.ready &&
                    route == PortaRoute.CHAT &&
                    !drawerOpen &&
                    !showOpening &&
                    !plazaOpen &&
                    !createProjectOpen &&
                    !importProjectOpen &&
                    openProjectId == null &&
                    memoryDialogState == null &&
                    !updater.state.dialogVisible

            if (!snapshot.ready) {
                Box(Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PortaMarkStatic(modifier = Modifier.size(60.dp))
                        Spacer(Modifier.height(PortaSpacing.space4))
                        if (snapshot.event.isNotBlank()) {
                            Text(snapshot.event, color = colors.error, style = PortaType.label)
                        } else {
                            TerminalStatusLine(label = "loading", color = colors.accent)
                        }
                    }
                }
            } else {
                    // Read openingReveal & drawer parallax strictly inside graphicsLayer for silky 120Hz tracking
                    val parallaxShiftPx = with(density) { 26.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .portaDrawerOpenGesture(
                                enabled = canSwipeOpenDrawer,
                                drawerWidthPx = drawerWidthPx,
                                onDragStart = {
                                    drawerMounted = true
                                    drawerDragging = true
                                    drawerDragProgress = 0f
                                },
                                onDragProgress = { p ->
                                    drawerDragging = true
                                    drawerDragProgress = p
                                },
                                onDragEnd = { commitOpen ->
                                    settleDrawer(commitOpen, drawerDragProgress)
                                },
                            )
                            .graphicsLayer {
                                alpha = if (showOpening) openingReveal.floatValue else 1f
                                val p = effectiveDrawerProgress
                                if (motion.enabled && p > 0.001f) {
                                    translationX = p * parallaxShiftPx
                                    val s = 1f - 0.024f * p
                                    scaleX = s
                                    scaleY = s
                                    shape = RoundedCornerShape((p * 22f).dp)
                                    clip = true
                                }
                            },
                    ) {
                        AnimatedContent(
                            targetState = route,
                            transitionSpec = {
                                if (!motion.enabled) {
                                    fadeIn() togetherWith fadeOut()
                                } else {
                                    val forward = targetState != PortaRoute.CHAT
                                    val dir = if (forward) 1 else -1
                                    (fadeIn(motion.enterSpring()) + slideInHorizontally(motion.enterSpring()) { (it * 0.08f * dir).toInt() }) togetherWith
                                        (fadeOut(motion.exitTween()) + slideOutHorizontally(motion.exitTween()) { (-it * 0.05f * dir).toInt() })
                                }
                            },
                            label = "porta_route",
                        ) { targetRoute ->
                            when (targetRoute) {
                                PortaRoute.CHAT -> ChatScreen(
                                    snapshot = snapshot,
                                    controller = controller,
                                    markAlpha = if (showOpening) 0f else 1f,
                                    openingActive = showOpening,
                                    onAnchorBounds = { homeAnchor.value = it },
                                    onOpenDrawer = { settleDrawer(true) },
                                    onOpenProject = { openProjectId = it },
                                    onOpenMemories = { prefill ->
                                        memoryDialogState = (if (snapshot.projectId.isNotEmpty()) "project" else "global") to prefill
                                    },
                                    onOpenPlaza = { plazaOpen = true },
                                    onOpenSettings = { route = PortaRoute.SETTINGS },
                                    onShareText = { text ->
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(share, "分享回复")) }
                                    },
                                )
                                PortaRoute.SETTINGS -> SettingsScreen(
                                    snapshot = snapshot,
                                    controller = controller,
                                    updateState = updater.state,
                                    onCheckUpdate = { updater.checkManually() },
                                    onToggleAutoUpdate = { updater.setAutoCheck(it) },
                                    onBack = { route = PortaRoute.CHAT },
                                    onReplayOpening = {
                                        route = PortaRoute.CHAT
                                        openingFull = true
                                        openingReveal.floatValue = 0f
                                        showOpening = true
                                    },
                                    onOpenMemories = { memoryDialogState = "global" to null },
                                    onOpenPersonal = { route = PortaRoute.PERSONAL },
                                    onOpenPlaza = { plazaOpen = true },
                                    onImportProject = { importProjectOpen = true },
                                )
                                PortaRoute.PERSONAL -> PersonalScreen(
                                    snapshot = snapshot,
                                    controller = controller,
                                    onBack = { route = PortaRoute.CHAT },
                                    onOpenPlaza = { plazaOpen = true },
                                    onOpenSettings = { route = PortaRoute.SETTINGS },
                                )
                            }
                        }
                    }

                    // Subtle tactile edge indicator pill during initial right-swipe reveal
                    if (drawerDragging && effectiveDrawerProgress in 0.01f..0.48f) {
                        val armed = effectiveDrawerProgress >= SwipeGuardRules.DRAWER_COMMIT_FRACTION
                        val cueAlpha = ((0.48f - effectiveDrawerProgress) / 0.34f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 6.dp)
                                .graphicsLayer {
                                    alpha = cueAlpha
                                    translationX = effectiveDrawerProgress * 22.dp.toPx()
                                }
                                .width(4.dp)
                                .height((36f + effectiveDrawerProgress * 44f).dp)
                                .clip(CircleShape)
                                .background(if (armed) colors.accent else colors.subText.copy(alpha = 0.55f)),
                        )
                    }

                    if (drawerMounted) {
                        WorkspaceDrawer(
                            progress = effectiveDrawerProgress,
                            drawerWidth = drawerWidth,
                            snapshot = snapshot,
                            controller = controller,
                            onDragProgress = { p ->
                                drawerDragging = true
                                drawerDragProgress = p
                            },
                            onDragEnd = { keepOpen ->
                                settleDrawer(keepOpen, drawerDragProgress)
                            },
                            onDismiss = { settleDrawer(false) },
                            onOpenPlaza = { plazaOpen = true },
                            onOpenPersonal = { route = PortaRoute.PERSONAL },
                            onOpenSettings = { route = PortaRoute.SETTINGS },
                            onOpenProject = { openProjectId = it },
                            onCreateProject = { createProjectOpen = true },
                            onImportProject = { importProjectOpen = true },
                        )
                    }

                    if (plazaOpen) {
                        PlazaSheet(
                            snapshot = snapshot,
                            controller = controller,
                            onDismiss = { plazaOpen = false },
                        )
                    }

                    if (createProjectOpen) {
                        CreateProjectDialog(
                            onCreate = { controller.createProject(it) },
                            onDismiss = { createProjectOpen = false },
                        )
                    }

                    if (importProjectOpen) {
                        ImportProjectDialog(
                            onImport = { controller.importProject(it) },
                            onDismiss = { importProjectOpen = false },
                        )
                    }

                    openProjectId?.let { pid ->
                        val proj = snapshot.projects.firstOrNull { it.id == pid }
                        if (proj != null) {
                            ProjectDetailDialog(
                                project = proj,
                                controller = controller,
                                onOpenMemories = { memoryDialogState = "project" to null },
                                onDismiss = { openProjectId = null },
                            )
                        } else {
                            openProjectId = null
                        }
                    }

                    memoryDialogState?.let { (scope, prefill) ->
                        MemoryManagerDialog(
                            snapshot = snapshot,
                            controller = controller,
                            prefillText = prefill,
                            initialScope = scope,
                            onDismiss = { memoryDialogState = null },
                        )
                    }

                    if (updater.state.dialogVisible) {
                        UpdateDialog(
                            state = updater.state,
                            onStartDownload = { updater.startDownload() },
                            onCancelDownload = { updater.cancelDownload() },
                            onInstallReady = { updater.installReadyApk() },
                            onOpenPermissionSettings = { updater.openInstallPermissionSettings() },
                            onOpenBrowserFallback = { updater.openFallbackInBrowser() },
                            onIgnoreVersion = { updater.ignoreCurrentRelease() },
                            onDismiss = { updater.dismissDialog() },
                        )
                    }

                    if (showOpening) {
                        OpeningOverlay(
                            fullCeremony = openingFull,
                            targetRectState = homeAnchor,
                            revealState = openingReveal,
                            onComplete = {
                                showOpening = false
                                openingReveal.floatValue = 1f
                            },
                        )
                    }
                }

                // Refined studio toast pill
                AnimatedVisibility(
                    visible = snapshot.ready && snapshot.event.isNotBlank(),
                    enter = fadeIn(motion.enterSpring()) + slideInVertically(motion.enterSpring()) { -it },
                    exit = fadeOut(motion.exitTween()) + slideOutVertically(motion.exitTween()) { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 62.dp, start = PortaSpacing.space4, end = PortaSpacing.space4),
                ) {
                    val isErr = snapshot.event.contains("失败") || snapshot.event.contains("未完成") ||
                        snapshot.event.contains("无法") || snapshot.event.contains("超时") ||
                        snapshot.event.contains("失效") || snapshot.event.contains("中断") ||
                        snapshot.event.contains("异常") || snapshot.event.contains("不正确")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
                        modifier = Modifier
                            .clip(PortaSpacing.shapeFull)
                            .background(colors.panel)
                            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeFull)
                            .clickable { controller.clearEvent() }
                            .padding(horizontal = PortaSpacing.space4, vertical = PortaSpacing.space3),
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isErr) colors.error else colors.accent)
                        )
                        Text(
                            text = snapshot.event,
                            color = colors.text,
                            style = PortaType.caption,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
