package com.hlhaya.porta.ui

import android.animation.ValueAnimator
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.drawer.CreateProjectDialog
import com.hlhaya.porta.ui.drawer.ImportProjectDialog
import com.hlhaya.porta.ui.drawer.ProjectDetailDialog
import com.hlhaya.porta.ui.drawer.WorkspaceDrawer
import com.hlhaya.porta.ui.personal.PersonalScreen
import com.hlhaya.porta.ui.plaza.PlazaSheet
import com.hlhaya.porta.ui.settings.MemoryManagerDialog
import com.hlhaya.porta.ui.settings.SettingsScreen
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaTheme
import com.hlhaya.porta.ui.theme.parseSnapshot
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

    PortaTheme(prefs = snapshot.appearance) {
        val colors = LocalPortaColors.current
        val motion = LocalPortaMotion.current
        val indication = remember(colors.isDark) { PortaLiquidIndication(colors.isDark) }

        CompositionLocalProvider(LocalIndication provides indication) {
            var route by remember { mutableStateOf(PortaRoute.CHAT) }
            var drawerOpen by remember { mutableStateOf(false) }
            var plazaOpen by remember { mutableStateOf(false) }
            var createProjectOpen by remember { mutableStateOf(false) }
            var importProjectOpen by remember { mutableStateOf(false) }
            var openProjectId by remember { mutableStateOf<String?>(null) }
            var memoryDialogState by remember { mutableStateOf<Pair<String, String?>?>(null) }

            // Opening ceremony state: plays once on cold launch if intro enabled & animations active
            var introStarted by remember { mutableStateOf(false) }
            var showOpening by remember { mutableStateOf(false) }
            var openingFull by remember { mutableStateOf(true) }
            var openingProgress by remember { mutableFloatStateOf(1f) }
            var homeAnchor by remember { mutableStateOf<Rect?>(null) }

            LaunchedEffect(snapshot.ready) {
                if (snapshot.ready && !introStarted) {
                    introStarted = true
                    if (snapshot.appearance.intro && ValueAnimator.areAnimatorsEnabled() && motion.enabled) {
                        openingFull = !snapshot.appearance.introSeen
                        openingProgress = 0f
                        showOpening = true
                    } else {
                        openingProgress = 1f
                    }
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
                    drawerOpen -> drawerOpen = false
                    route != PortaRoute.CHAT -> route = PortaRoute.CHAT
                }
            }

            Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
                if (!snapshot.ready) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PortaMarkStatic(modifier = Modifier.size(64.dp))
                            if (snapshot.event.isNotBlank()) {
                                Spacer(Modifier.height(14.dp))
                                Text(snapshot.event, color = colors.error, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    val stageAlpha = if (showOpening) openingProgress else 1f
                    Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = stageAlpha }) {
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
                                    onAnchorBounds = { homeAnchor = it },
                                    onOpenDrawer = { drawerOpen = true },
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
                                    onBack = { route = PortaRoute.CHAT },
                                    onReplayOpening = {
                                        route = PortaRoute.CHAT
                                        openingFull = true
                                        openingProgress = 0f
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

                    WorkspaceDrawer(
                        visible = drawerOpen,
                        snapshot = snapshot,
                        controller = controller,
                        onDismiss = { drawerOpen = false },
                        onOpenPersonal = { route = PortaRoute.PERSONAL },
                        onOpenSettings = { route = PortaRoute.SETTINGS },
                        onOpenProject = { openProjectId = it },
                        onCreateProject = { createProjectOpen = true },
                        onImportProject = { importProjectOpen = true },
                    )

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

                    if (showOpening) {
                        OpeningOverlay(
                            fullCeremony = openingFull,
                            targetRect = homeAnchor,
                            onProgress = { openingProgress = it },
                            onComplete = {
                                showOpening = false
                                openingProgress = 1f
                                val p = snapshot.appearance
                                if (!p.introSeen && !snapshot.isTemporary && !snapshot.busy) {
                                    controller.appearance(p.theme, p.contrast, p.speed, p.glass, p.terminalDark, p.intro, true)
                                }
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
                        .padding(top = 62.dp, start = 20.dp, end = 20.dp),
                ) {
                    val isErr = snapshot.event.contains("失败") || snapshot.event.contains("未完成") || snapshot.event.contains("无法")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .shadow(12.dp, RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.panel)
                            .clickable { controller.clearEvent() }
                            .padding(horizontal = 15.dp, vertical = 10.dp),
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
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
