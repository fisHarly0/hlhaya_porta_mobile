package com.hlhaya.porta.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.hlhaya.porta.PortaApplication
import java.io.File
import java.util.UUID

/**
 * Translucent bridge Activity to launch either the zero-permission system camera or
 * Android MediaProjection screen-capture consent from FloatingOverlayService / Quick Tile.
 */
class CaptureBridgeActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_MODE = "porta_capture_mode"
        private const val EXTRA_OPEN_FLOATING = "porta_open_floating"
        private const val MODE_CAMERA = "camera"
        private const val MODE_SCREEN = "screen"

        fun cameraIntent(ctx: Context, openFloating: Boolean = true): Intent =
            Intent(ctx, CaptureBridgeActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_CAMERA)
                putExtra(EXTRA_OPEN_FLOATING, openFloating)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }

        fun screenIntent(ctx: Context, openFloating: Boolean = true): Intent =
            Intent(ctx, CaptureBridgeActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_SCREEN)
                putExtra(EXTRA_OPEN_FLOATING, openFloating)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
    }

    private var cameraFile: File? = null
    private var openFloating = true

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val file = cameraFile
        cameraFile = null
        if (res.resultCode == Activity.RESULT_OK && file != null && file.isFile && file.length() > 0L) {
            startActivity(CropRegionActivity.intent(this, file.absolutePath, openFloating))
        } else {
            runCatching { file?.delete() }
            if (openFloating) FloatingOverlayService.restoreBall(this)
        }
        finish()
    }

    private val screenLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null) {
            FloatingOverlayService.requestScreenCapture(this, res.resultCode, data, openFloating)
        } else {
            if (openFloating) FloatingOverlayService.restoreBall(this)
            PortaApplication.controller(this).toast("已取消屏幕截图授权")
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        openFloating = intent.getBooleanExtra(EXTRA_OPEN_FLOATING, true)
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_CAMERA
        if (openFloating) FloatingOverlayService.hideTemporarily(this)

        if (mode == MODE_SCREEN) {
            val mgr = getSystemService(MediaProjectionManager::class.java)
            if (mgr == null) {
                PortaApplication.controller(this).toast("当前设备不支持屏幕截图。")
                if (openFloating) FloatingOverlayService.restoreBall(this)
                finish()
                return
            }
            val consentIntent = if (Build.VERSION.SDK_INT >= 34) {
                mgr.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            } else {
                mgr.createScreenCaptureIntent()
            }
            runCatching { screenLauncher.launch(consentIntent) }.onFailure {
                PortaApplication.controller(this).toast("无法发起屏幕截图授权。")
                if (openFloating) FloatingOverlayService.restoreBall(this)
                finish()
            }
        } else {
            runCatching {
                val dir = File(cacheDir, "camera").apply { mkdirs() }
                val target = File(dir, "overlay-${UUID.randomUUID()}.jpg")
                cameraFile = target
                val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", target)
                val camIntent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
                    clipData = android.content.ClipData.newRawUri("photo", uri)
                    addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                cameraLauncher.launch(camIntent)
            }.onFailure {
                runCatching { cameraFile?.delete() }
                cameraFile = null
                PortaApplication.controller(this).toast("未找到可用的系统相机应用。")
                if (openFloating) FloatingOverlayService.restoreBall(this)
                finish()
            }
        }
    }
}
