package com.hlhaya.porta.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.PortaMarkStatic
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

/**
 * Pure, minimal conversation-first empty home stage:
 * Only the Porta hexagonal emblem and natural Chinese greeting — zero cluttered suggestion cards.
 */
@Composable
internal fun EmptyHomeStage(
    defaultGreeting: String,
    markAlpha: Float,
    greetingKey: String,
    projectName: String,
    displayName: String,
    @Suppress("UNUSED_PARAMETER") canAttachPhoto: Boolean = true,
    @Suppress("UNUSED_PARAMETER") onPrefillDraft: (String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onTriggerPhoto: () -> Unit = {},
    onAnchorBounds: (Rect) -> Unit,
) {
    val colors = LocalPortaColors.current
    val greeting = remember(greetingKey, projectName) {
        HomeGreetings.next(
            defaultGreeting = defaultGreeting,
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
        val topBiasSpacer = (maxHeight * 0.12f).coerceIn(48.dp, 120.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PortaSpacing.gutter)
                .padding(top = topBiasSpacer, bottom = 152.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PortaMarkStatic(
                alpha = markAlpha,
                modifier = Modifier
                    .size(44.dp)
                    .testTag(PortaTags.HOME)
                    .onGloballyPositioned { onAnchorBounds(it.boundsInRoot()) },
            )
            Spacer(Modifier.height(18.dp))
            AnimatedContent(
                targetState = greeting,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                label = "homeGreeting",
            ) { text ->
                Text(
                    text = text,
                    color = colors.text,
                    style = PortaType.headlineSmall,
                    textAlign = TextAlign.Center,
                )
            }
            if (projectName.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "项目 · $projectName",
                    color = colors.textSecondary,
                    style = PortaType.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
