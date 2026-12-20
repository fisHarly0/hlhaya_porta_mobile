package com.hlhaya.porta.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.components.CursorMark
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import kotlinx.coroutines.launch
import kotlin.math.tanh

/**
 * Editorial empty chat stage with calm greeting transitions and passive, non-consuming
 * finger-presence magnetic lean on the central Porta emblem.
 */
@Composable
internal fun EmptyHomeStage(
    defaultGreeting: String,
    markAlpha: Float,
    greetingKey: String,
    projectName: String,
    displayName: String,
    onAnchorBounds: (Rect) -> Unit,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val greeting = remember(greetingKey, projectName, displayName) {
        HomeGreetings.next(
            defaultGreeting = defaultGreeting,
            projectName = projectName,
            displayName = displayName,
        )
    }

    // Passive, non-consuming finger presence lean on the home emblem (zero interference with scroll/drawer)
    val maxLeanPx = with(density) { 8.dp.toPx() }
    var fingerActive by remember { mutableStateOf(false) }
    var targetLeanX by remember { mutableFloatStateOf(0f) }
    var targetLeanY by remember { mutableFloatStateOf(0f) }
    val settleX = remember { Animatable(0f) }
    val settleY = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!motion.enabled) Modifier
                else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.45f
                        val denomX = (size.width * 0.45f).coerceAtLeast(1f)
                        val denomY = (size.height * 0.45f).coerceAtLeast(1f)
                        var released = false
                        fingerActive = true
                        targetLeanX = (maxLeanPx * tanh(((down.position.x - cx) / denomX).toDouble())).toFloat()
                        targetLeanY = (maxLeanPx * tanh(((down.position.y - cy) / denomY).toDouble())).toFloat()
                        try {
                            while (true) {
                                val ev = awaitPointerEvent(pass = PointerEventPass.Final)
                                val ch = ev.changes.firstOrNull { it.id == down.id }
                                if (ch == null || !ch.pressed || ev.changes.count { it.pressed } > 1) {
                                    val lx = targetLeanX
                                    val ly = targetLeanY
                                    released = true
                                    fingerActive = false
                                    targetLeanX = 0f
                                    targetLeanY = 0f
                                    scope.launch {
                                        launch { settleX.snapTo(lx); settleX.animateTo(0f, motion.springJelly()) }
                                        launch { settleY.snapTo(ly); settleY.animateTo(0f, motion.springJelly()) }
                                    }
                                    break
                                }
                                targetLeanX = (maxLeanPx * tanh(((ch.position.x - cx) / denomX).toDouble())).toFloat()
                                targetLeanY = (maxLeanPx * tanh(((ch.position.y - cy) / denomY).toDouble())).toFloat()
                            }
                        } finally {
                            if (!released && fingerActive) {
                                fingerActive = false
                                targetLeanX = 0f
                                targetLeanY = 0f
                            }
                        }
                    }
                }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        val leanX = if (fingerActive) targetLeanX else settleX.value
        val leanY = if (fingerActive) targetLeanY else settleY.value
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
                    .graphicsLayer {
                        if (motion.enabled) {
                            translationX = leanX
                            translationY = leanY
                            val s = if (fingerActive) 1.035f else 1f
                            scaleX = s
                            scaleY = s
                        }
                    }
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
