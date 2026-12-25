package com.hlhaya.porta.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import kotlinx.coroutines.delay

/** Pre-ready screen. Normally hidden behind the held system splash; only surfaces if decryption is slow or fails. */
@Composable
internal fun LaunchLoadingScreen(event: String) {
    val colors = LocalPortaColors.current
    var showLoading by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(900); showLoading = true }
    Box(Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.Center) {
        if (event.isNotBlank() || showLoading) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PortaMarkStatic(modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(PortaSpacing.space4))
                if (event.isNotBlank()) {
                    Text(event, color = colors.danger, style = PortaType.bodyMedium)
                } else {
                    CircularProgressIndicator(
                        color = colors.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
