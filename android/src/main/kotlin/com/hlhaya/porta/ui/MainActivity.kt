package com.hlhaya.porta.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.hlhaya.porta.PortaController

class MainActivity : ComponentActivity() {
    private lateinit var controller: PortaController
    private val external = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        controller.result(it.resultCode, it.data)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = PortaController(this) { request, code ->
            if (code == 0) startActivity(request) else external.launch(request)
        }
        controller.callback(intent.dataString)
        setContent { PortaApp(controller) }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        controller.callback(intent.dataString)
    }
    override fun onPause() { controller.pause(); super.onPause() }
    override fun onDestroy() { controller.close(); super.onDestroy() }
}
