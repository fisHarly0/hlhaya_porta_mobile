package com.hlhaya.porta.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.hlhaya.porta.PortaApplication
import com.hlhaya.porta.PortaController

class MainActivity : ComponentActivity() {
    private lateinit var controller: PortaController
    private val external = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        controller.result(it.resultCode, it.data)
    }

    private fun bindLauncher() {
        controller.setLaunch { request, code ->
            if (code == 0) startActivity(request) else external.launch(request)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = PortaApplication.controller(this)
        LaunchContinuity.install(this, controller)
        bindLauncher()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        setContent { PortaApp(controller) }
    }

    override fun onResume() {
        super.onResume()
        bindLauncher()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> controller.callback(intent.dataString)
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                if (!intent.getBooleanExtra("porta_share_consumed", false)) {
                    intent.putExtra("porta_share_consumed", true)
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    val uris = LinkedHashSet<Uri>()
                    if (intent.action == Intent.ACTION_SEND) {
                        getStreamUri(intent, Intent.EXTRA_STREAM)?.let { uris.add(it) }
                    } else {
                        getStreamUriList(intent)?.let { uris.addAll(it) }
                    }
                    collectClipUris(intent, uris)
                    intent.removeExtra(Intent.EXTRA_TEXT)
                    intent.removeExtra(Intent.EXTRA_STREAM)
                    intent.clipData = null
                    if (!text.isNullOrBlank() || uris.isNotEmpty()) {
                        controller.importSharedImages(text, ArrayList(uris))
                    }
                }
            }
        }
        if (intent.getStringExtra("porta_action") == "new_chat") {
            intent.removeExtra("porta_action")
            controller.newChat()
        }
    }

    private fun collectClipUris(intent: Intent, sink: MutableSet<Uri>) {
        val clip = intent.clipData ?: return
        for (i in 0 until clip.itemCount.coerceAtMost(48)) {
            clip.getItemAt(i)?.uri?.let { sink.add(it) }
        }
    }

    @Suppress("DEPRECATION")
    private fun getStreamUri(intent: Intent, key: String): Uri? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(key, Uri::class.java)
        else intent.getParcelableExtra(key)

    @Suppress("DEPRECATION")
    private fun getStreamUriList(intent: Intent): ArrayList<Uri>? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)

    override fun onPause() {
        controller.pause()
        super.onPause()
    }

    override fun onDestroy() {
        controller.setLaunch(null)
        super.onDestroy()
    }
}
