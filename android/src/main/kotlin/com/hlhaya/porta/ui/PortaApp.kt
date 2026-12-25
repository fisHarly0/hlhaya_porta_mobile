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
import com.hlhaya.porta.ui.components.PortaSnackbar
import com.hlhaya.porta.ui.components.SwipeGuardRules
import com.hlhaya.porta.ui.components.portaDrawerOpenGesture
import com.hlhaya.porta.ui.components.portaSheen
import com.hlhaya.porta.ui.components.portaSlideTrailOverlay
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.hlhaya.porta.ui.drawer.CreateProjectDialog
import com.hlhaya.porta.ui.drawer.ImportProjectDialog
import com.hlhaya.porta.ui.drawer.ProjectDetailDialog
import com.hlhaya.porta.ui.drawer.WorkspaceDrawer
import com.hlhaya.porta.ui.personal.PersonalScreen
import com.hlhaya.porta.ui.personal.StartupPromptsHost
import com.hlhaya.porta.ui.plaza.PlazaSheet
import com.hlhaya.porta.ui.settings.MemoryManagerDialog
import com.hlhaya.porta.ui.settings.SettingsScreen
import com.hlhaya.porta.overlay.OverlayPrefs
import com.hlhaya.porta.ui.update.UpdateCoordinator
import com.hlhaya.porta.ui.update.UpdateDialog
import com.hlhaya.porta.ui.update.WhatsNewDialog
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

private const val LANDING_SETTLE_MS = 420L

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
    // Before the vault decrypts, render with the last known appearance so dark-theme users never see a light flash.
    val launchAppearance = remember(context) { LaunchContinuity.loadAppearance(context) }
    val effectiveAppearance = if (snapshot.ready) snapshot.appearance else launchAppearance
    LaunchedEffect(snapshot.ready, snapshot.appearance) {
        if (snapshot.ready) {
            LaunchContinuity.saveAppearance(context, snapshot.appearance)
            (context as? android.app.Activity)?.let { LaunchContinuity.syncSplashTheme(it, snapshot.appearance) }
        }
    }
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

    PortaTheme(prefs = effectiveAppearance) {
        val colors = LocalPortaColors.current
        val motion = LocalPortaMotion.current
        val indication = remember(colors.isDark, colors.pressOverlay, motion.isStepStyle) {
            PortaLiquidIndication(colors.isDark, colors.pressOverlay, flatTerminal = motion.isStepStyle)
        }

        CompositionLocalProvider(LocalIndication provides indication) {
            var route by remember { mutableStateOf(PortaRoute.CHAT) }
            var drawerOpen by remember { mutableStateOf(false) }
            var drawerMounted by remember { mutableStateOf(false) }
            var drawerDragging by remember { mutableStateOf(false) }
            var drawerTouchYPx by remember { mutableFloatStateOf(-1f) }
            val drawerAnim = remember { Animatable(0f) }
            var drawerAnimJob by remember { mutableStateOf<Job?>(null) }
            val uiScope = rememberCoroutineScope()
            val density = LocalDensity.current

            LaunchedEffect(drawerOpen, drawerDragging) {
                if ((drawerOpen || drawerDragging) && !drawerMounted) drawerMounted = true
            }
            val effectiveDrawerProgress = drawerAnim.value

            fun updateDrawerDrag(progress: Float) {
                drawerAnimJob?.cancel()
                drawerDragging = true
                if (!drawerMounted) drawerMounted = true
                val clamped = progress.coerceIn(0f, 1f)
                drawerAnimJob = uiScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    drawerAnim.snapTo(clamped)
                }
            }

            fun settleDrawer(open: Boolean) {
                drawerAnimJob?.cancel()
                drawerDragging = false
                drawerOpen = open
                if (open && !drawerMounted) drawerMounted = true
                drawerAnimJob = uiScope.launch {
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
            var showWhatsNew by remember { mutableStateOf(false) }
            val currentBuild = remember(context) { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt() }.getOrDefault(0) }
            val currentVerName = remember(context) { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }.getOrDefault("0.15.0") }

            // Opening ceremony state: plays full version once per calendar day, lite version on repeat opens
            var introStarted by remember { mutableStateOf(false) }
            var showOpening by remember { mutableStateOf(false) }
            var openingFull by remember { mutableStateOf(true) }
            val openingReveal = remember { mutableFloatStateOf(1f) }
            val homeAnchor = remember { mutableStateOf<Rect?>(null) }
            // Same-frame guard: the first ready frame must not paint the home screen before the overlay mounts.
            val introPending = snapshot.ready && !introStarted && snapshot.appearance.intro &&
                ValueAnimator.areAnimatorsEnabled() && motion.enabled
            val openingActive = showOpening || introPending
            // Dialogs and prompts wait until the mark has landed so nothing pops over the handoff.
            var landingSettled by remember { mutableStateOf(false) }
            LaunchedEffect(snapshot.ready, openingActive) {
                if (snapshot.ready && !openingActive) {
                    if (introStarted) delay(LANDING_SETTLE_MS)
                    landingSettled = true
                } else {
                    landingSettled = false
                }
            }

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
            LaunchedEffect(snapshot.ready, landingSettled) {
                if (snapshot.ready && landingSettled) {
                    updater.runAutoCheckIfDue()
                    if (currentBuild > 0 && OverlayPrefs.lastWhatsNewBuild(context) < currentBuild) {
                        OverlayPrefs.markWhatsNewSeen(context, currentBuild)
                        showWhatsNew = true
                    }
                }
            }

            // Auto-dismiss transient feedback snackbar after 3s (DESIGN.md §6.6)
            LaunchedEffect(snapshot.event, openingActive) {
                if (snapshot.event.isNotBlank() && snapshot.ready && !openingActive) {
                    delay(3000)
                    controller.clearEvent()
                }
            }

            BackHandler(enabled = drawerOpen || route != PortaRoute.CHAT) {
                when {
                    drawerOpen -> settleDrawer(false)
                    route != PortaRoute.CHAT -> route = PortaRoute.CHAT
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize().background(colors.bg).portaSlideTrailOverlay(enabled = !openingActive)) {
                val wideDocked = maxWidth >= 840.dp && route == PortaRoute.CHAT && snapshot.ready
                val maxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val drawerWidth = (maxWidth * 0.84f).coerceAtMost(320.dp)
                val drawerWidthPx = with(density) { drawerWidth.toPx() }.coerceAtLeast(1f)
                val imeVisible = WindowInsets.ime.getBottom(density) > 0
                val canSwipeOpenDrawer = snapshot.ready && !wideDocked && route == PortaRoute.CHAT && !drawerOpen &&
                    !imeVisible && !showOpening && !plazaOpen && !createProjectOpen && !importProjectOpen &&
                    openProjectId == null && memoryDialogState == null && !updater.state.dialogVisible

            if (!snapshot.ready) {
                LaunchLoadingScreen(event = snapshot.event)
            } else {
                    // Read openingReveal & drawer parallax strictly inside graphicsLayer for silky 120Hz tracking
                    val parallaxShiftPx = with(density) { 26.dp.toPx() }
                    Row(Modifier.fillMaxSize()) {
                        if (wideDocked) {
                            WorkspaceDrawer(
                                progress = 1f, drawerWidth = 280.dp, snapshot = snapshot, controller = controller,
                                onDragProgress = {}, onDragEnd = {}, onDismiss = {}, onOpenPlaza = { plazaOpen = true },
                                onOpenPersonal = { route = PortaRoute.PERSONAL }, onOpenSettings = { route = PortaRoute.SETTINGS },
                                onOpenProject = { openProjectId = it }, onCreateProject = { createProjectOpen = true },
                                onImportProject = { importProjectOpen = true }, docked = true,
                            )
                        }
                        Box(
                        modifier = Modifier
                            .weight(1f).fillMaxHeight()
                            .portaDrawerOpenGesture(
                                enabled = canSwipeOpenDrawer,
                                drawerWidthPx = drawerWidthPx,
                                onDragStart = { updateDrawerDrag(0f) },
                                onDragProgress = { p -> updateDrawerDrag(p) },
                                onDragEnd = { commitOpen -> drawerTouchYPx = -1f; settleDrawer(commitOpen) },
                                onDragTouchY = { y -> drawerTouchYPx = y },
                            )
                            .graphicsLayer {
                                alpha = when {
                                    introPending -> 0f
                                    showOpening -> openingReveal.floatValue
                                    else -> 1f
                                }
                                val p = effectiveDrawerProgress
                                if (motion.enabled && p > 0.001f) {
                                    translationX = p * parallaxShiftPx
                                    val s = 1f - 0.02f * p
                                    scaleX = s
                                    scaleY = s
                                    if (!motion.isStepStyle) {
                                        shape = RoundedCornerShape((p * 20f).dp)
                                        clip = true
                                    }
                                }
                            },
                    ) {
                        AnimatedContent(
                            targetState = route,
                            transitionSpec = {
                                if (!motion.enabled) {
                                    fadeIn() togetherWith fadeOut()
                                } else if (motion.isStepStyle) {
                                    fadeIn(motion.pageEnter()) togetherWith fadeOut(motion.exitTween())
                                } else {
                                    val forward = targetState != PortaRoute.CHAT
                                    val dir = if (forward) 1 else -1
                                    val enterSpecFloat = motion.pageEnter<Float>(forward)
                                    val enterSpecOffset = motion.pageEnter<androidx.compose.ui.unit.IntOffset>(forward)
                                    (fadeIn(enterSpecFloat) + slideInHorizontally(enterSpecOffset) { (it * 0.08f * dir).toInt() }) togetherWith
                                        (fadeOut(motion.exitTween()) + slideOutHorizontally(motion.exitTween()) { (-it * 0.05f * dir).toInt() })
                                }
                            },
                            label = "porta_route",
                        ) { targetRoute ->
                            when (targetRoute) {
                                PortaRoute.CHAT -> ChatScreen(
                                    snapshot = snapshot,
                                    controller = controller,
                                    markAlpha = if (openingActive) 0f else 1f,
                                    openingActive = openingActive,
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
                    }

                    // Finger-Y-tracked elastic edge indicator pill during right-swipe reveal
                    if (drawerDragging && effectiveDrawerProgress in 0.01f..0.52f) {
                        val armed = effectiveDrawerProgress >= SwipeGuardRules.DRAWER_COMMIT_FRACTION
                        val cueAlpha = ((0.52f - effectiveDrawerProgress) / 0.36f).coerceIn(0f, 1f)
                        val pillH = 38f + effectiveDrawerProgress * 46f
                        val centerOffsetY = if (drawerTouchYPx > 0f) (drawerTouchYPx - maxHeightPx * 0.5f).coerceIn(-maxHeightPx * 0.32f, maxHeightPx * 0.32f) else 0f
                        Box(
                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp)
                                .graphicsLayer { alpha = cueAlpha; translationX = effectiveDrawerProgress * 22.dp.toPx(); translationY = centerOffsetY }
                                .width(if (armed) 5.dp else 4.dp).height(pillH.dp).clip(CircleShape)
                                .background(if (armed) colors.primary else colors.subText.copy(alpha = 0.55f)).portaSheen(armed),
                        )
                    }

                    if (drawerMounted && !wideDocked) {
                        WorkspaceDrawer(
                            progress = effectiveDrawerProgress,
                            drawerWidth = drawerWidth,
                            snapshot = snapshot,
                            controller = controller,
                            onDragProgress = { p -> updateDrawerDrag(p) },
                            onDragEnd = { keepOpen -> settleDrawer(keepOpen) },
                            onDismiss = { settleDrawer(false) },
                            onOpenPlaza = { plazaOpen = true },
                            onOpenPersonal = { route = PortaRoute.PERSONAL },
                            onOpenSettings = { route = PortaRoute.SETTINGS },
                            onOpenProject = { openProjectId = it },
                            onCreateProject = { createProjectOpen = true },
                            onImportProject = { importProjectOpen = true },
                            dragging = drawerDragging,
                        )
                    }

                    if (plazaOpen) { PlazaSheet(snapshot = snapshot, controller = controller, onDismiss = { plazaOpen = false }) }
                    if (createProjectOpen) { CreateProjectDialog(onCreate = { controller.createProject(it) }, onDismiss = { createProjectOpen = false }) }
                    if (importProjectOpen) { ImportProjectDialog(onImport = { controller.importProject(it) }, onDismiss = { importProjectOpen = false }) }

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

                    if (showWhatsNew) {
                        WhatsNewDialog(versionLabel = "v$currentVerName", onDismiss = { showWhatsNew = false })
                    }

                    StartupPromptsHost(
                        snapshot = snapshot,
                        controller = controller,
                        blocked = !landingSettled || showWhatsNew || updater.state.dialogVisible || plazaOpen,
                        onOpenSubscriptions = { route = PortaRoute.PERSONAL },
                    )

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

                // Bottom Snackbar sitting above floating composer on CHAT route, 16dp from bottom elsewhere (DESIGN.md §6.6)
                val snackBottom = if (route == PortaRoute.CHAT) 84.dp else 16.dp
                AnimatedVisibility(
                    visible = snapshot.ready && snapshot.event.isNotBlank() && !openingActive,
                    enter = fadeIn(motion.enterSpring()) + slideInVertically(motion.enterSpring()) { it / 2 },
                    exit = fadeOut(motion.exitTween()) + slideOutVertically(motion.exitTween()) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(bottom = snackBottom, start = PortaSpacing.gutter, end = PortaSpacing.gutter),
                ) {
                    PortaSnackbar(
                        message = snapshot.event,
                        onDismiss = { controller.clearEvent() },
                    )
                }
            }
        }
    }
}
