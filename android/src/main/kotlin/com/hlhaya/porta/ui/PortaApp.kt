package com.hlhaya.porta.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.hlhaya.porta.PortaController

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

@Composable
fun PortaApp(controller: PortaController) {
    var state by remember(controller) { mutableStateOf(controller.state()) }
    DisposableEffect(controller) {
        controller.observe { state = it }
        onDispose { controller.observe(null) }
    }
    MaterialTheme {
        Surface {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (state.ready) Text("Porta", Modifier.testTag(PortaTags.HOME))
                else Text(state.event.ifBlank { "正在打开…" })
            }
        }
    }
}
