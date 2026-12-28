package com.hlhaya.porta.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.Shader
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import androidx.core.app.NotificationCompat
import com.hlhaya.porta.PortaApplication
import com.hlhaya.porta.PortaUiState
import com.hlhaya.porta.ui.MainActivity
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.function.Consumer
import kotlin.math.abs

/**
 * Floating shortcut overlay service:
 * - iOS AssistiveTouch-inspired translucent edge-snapping dot with idle auto-dim & spring snap
 * - ReveriePaint QuickActionWindow-style GRID_3 frosted menu with 6 practical mobile actions
 * - Non-ghosting mini answer window removed from WindowManager whenever closed or hidden
 * - Single-frame Android 14+ MediaProjection capture with immediate stop & black-frame guard
 */
class FloatingOverlayService : Service() {
    companion object {
        const val ACTION_START = "com.hlhaya.porta.overlay.START"
        const val ACTION_STOP = "com.hlhaya.porta.overlay.STOP"
        const val ACTION_SHOW_ANSWER = "com.hlhaya.porta.overlay.SHOW_ANSWER"
        const val ACTION_HIDE_TEMP = "com.hlhaya.porta.overlay.HIDE_TEMP"
        const val ACTION_RESTORE_BALL = "com.hlhaya.porta.overlay.RESTORE_BALL"
        const val ACTION_CAPTURE_SCREEN = "com.hlhaya.porta.overlay.CAPTURE_SCREEN"
        private const val EXTRA_RC = "proj_rc"
        private const val EXTRA_DATA = "proj_data"
        private const val EXTRA_OPEN_FLOATING = "proj_open_floating"
        private const val CHANNEL_ID = "porta_overlay"
        private const val NOTIF_ID = 2010
        private const val IDLE_DIM_DELAY_MS = 2200L

        fun start(ctx: Context) = send(ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(ACTION_START))
        fun stop(ctx: Context) = runCatching { ctx.stopService(Intent(ctx, FloatingOverlayService::class.java)) }
        fun showAnswer(ctx: Context) = send(ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(ACTION_SHOW_ANSWER))
        fun hideTemporarily(ctx: Context) = send(ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(ACTION_HIDE_TEMP))
        fun restoreBall(ctx: Context) = send(ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(ACTION_RESTORE_BALL))

        fun requestScreenCapture(ctx: Context, resultCode: Int, data: Intent, openFloating: Boolean) = send(
            ctx, Intent(ctx, FloatingOverlayService::class.java).setAction(ACTION_CAPTURE_SCREEN)
                .putExtra(EXTRA_RC, resultCode).putExtra(EXTRA_DATA, data).putExtra(EXTRA_OPEN_FLOATING, openFloating)
        )
        private fun send(ctx: Context, intent: Intent) = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(intent) else ctx.startService(intent)
        }
    }

    private lateinit var wm: WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var ballView: View? = null
    private var ballParams: WindowManager.LayoutParams? = null
    private var snapAnimator: ValueAnimator? = null
    private var menuView: View? = null
    private var answerPanel: FloatingAnswerPanel? = null
    private var answerParams: WindowManager.LayoutParams? = null
    private var observer: Consumer<PortaUiState>? = null
    private var lastState: PortaUiState? = null
    private var activeProjection: MediaProjection? = null
    private var activeDisplay: VirtualDisplay? = null
    private var activeReader: ImageReader? = null

    private val dimOrbRunnable = Runnable {
        if (menuView == null) setOrbBlurred(true)
    }

    private fun setOrbBlurred(blurred: Boolean) {
        val v = ballView ?: return
        v.animate().cancel()
        if (blurred) {
            if (Build.VERSION.SDK_INT >= 31) {
                v.setRenderEffect(RenderEffect.createBlurEffect(dp(2).toFloat(), dp(2).toFloat(), Shader.TileMode.CLAMP))
            }
            v.animate().alpha(0.38f).scaleX(0.94f).scaleY(0.94f).setDuration(260L).start()
        } else {
            if (Build.VERSION.SDK_INT >= 31) v.setRenderEffect(null)
            v.alpha = 1.0f
            v.scaleX = 1.0f
            v.scaleY = 1.0f
        }
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
    private fun overlayType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        ensureChannel()
        enterForeground(mediaProjection = false)
        val obs = Consumer<PortaUiState> { s ->
            lastState = s
            answerPanel?.bind(s)
        }
        observer = obs
        PortaApplication.controller(this).addObserver(obs)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_HIDE_TEMP -> {
                hideMenu()
                closeAnswerWindow()
                ballView?.visibility = View.GONE
            }
            ACTION_RESTORE_BALL -> restoreBallSafe()
            ACTION_SHOW_ANSWER -> {
                if (OverlayPrefs.canDrawOverlays(this)) {
                    ensureBallAttached()
                    ballView?.visibility = View.VISIBLE
                    showAnswerWindow(autoFillClipboard = false)
                }
            }
            ACTION_CAPTURE_SCREEN -> {
                val rc = intent?.getIntExtra(EXTRA_RC, 0) ?: 0
                @Suppress("DEPRECATION")
                val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                else intent?.getParcelableExtra(EXTRA_DATA)
                val openFloat = intent?.getBooleanExtra(EXTRA_OPEN_FLOATING, true) ?: true
                if (data != null) captureSingleFrame(rc, data, openFloat)
                else restoreBallSafe()
            }
            else -> {
                if (!OverlayPrefs.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
                ensureBallAttached()
                ballView?.visibility = View.VISIBLE
                scheduleIdleDim()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        main.removeCallbacks(dimOrbRunnable)
        snapAnimator?.cancel(); snapAnimator = null
        releaseCapture()
        observer?.let { runCatching { PortaApplication.controller(this).removeObserver(it) } }
        hideMenu()
        closeAnswerWindow()
        removeViewSafe(ballView); ballView = null; ballParams = null
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "悬浮快捷球", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false); enableVibration(false); setSound(null, null)
            })
        }
    }

    private fun enterForeground(mediaProjection: Boolean) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(this, 1, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Porta 悬浮快捷球")
            .setContentText(if (mediaProjection) "识屏功能已就绪，关闭悬浮球即自动停止" else "快捷球运行中，点此打开主界面")
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            val type = if (mediaProjection) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            startForeground(NOTIF_ID, notif, type)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun wakeOrb() {
        main.removeCallbacks(dimOrbRunnable)
        setOrbBlurred(false)
    }

    private fun scheduleIdleDim() {
        main.removeCallbacks(dimOrbRunnable)
        if (menuView == null) main.postDelayed(dimOrbRunnable, IDLE_DIM_DELAY_MS)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureBallAttached() {
        if (ballView != null) return
        val dm = resources.displayMetrics
        val size = dp(52)
        val margin = dp(6)
        val rightSide = OverlayPrefs.isBallSideRight(this)
        val initY = OverlayMath.clampY((dm.heightPixels * OverlayPrefs.ballYFraction(this)).toInt(), dm.heightPixels, size, dp(48), dp(64))
        val initX = if (rightSide) dm.widthPixels - size - margin else margin

        val view = FloatingQuickMenu.createAssistiveOrbView(this).apply { alpha = 1.0f }
        val params = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = initX; y = initY }

        var sx = 0; var sy = 0; var dx = 0f; var dy = 0f; var moved = false
        view.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel(); snapAnimator = null
                    wakeOrb()
                    sx = params.x; sy = params.y; dx = ev.rawX; dy = ev.rawY; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = (ev.rawX - dx).toInt(); val my = (ev.rawY - dy).toInt()
                    if (abs(mx) > 8 || abs(my) > 8) { moved = true; hideMenu() }
                    params.x = sx + mx
                    params.y = OverlayMath.clampY(sy + my, dm.heightPixels, size, dp(36), dp(52))
                    runCatching { wm.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleMenu()
                    else {
                        val (snappedX, isRight) = OverlayMath.snapEdgeX(params.x, dm.widthPixels, size, margin)
                        OverlayPrefs.saveBallPosition(this, isRight, params.y.toFloat() / dm.heightPixels.coerceAtLeast(1))
                        animateSnapX(view, params, snappedX)
                        scheduleIdleDim()
                    }
                    true
                }
                else -> false
            }
        }
        runCatching { wm.addView(view, params); ballView = view; ballParams = params; scheduleIdleDim() }
    }

    private fun animateSnapX(view: View, params: WindowManager.LayoutParams, targetX: Int) {
        snapAnimator?.cancel()
        val startX = params.x
        if (startX == targetX) return
        snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = 220L
            interpolator = OvershootInterpolator(0.55f)
            addUpdateListener {
                if (ballView !== view) return@addUpdateListener
                params.x = it.animatedValue as Int
                runCatching { wm.updateViewLayout(view, params) }
            }
            start()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun toggleMenu() {
        if (menuView != null) { hideMenu(); return }
        val bp = ballParams ?: return
        val dm = resources.displayMetrics
        wakeOrb()
        val box = FloatingQuickMenu.createQuickMenuView(
            ctx = this,
            onAction = { handleMenuAction(it) },
            onCollapse = { hideMenu() },
            onCloseService = { hideMenu(); OverlayPrefs.setOverlayEnabled(this, false); stopSelf() },
        )
        val menuW = dp(FloatingQuickMenu.MENU_WIDTH_DP)
        val menuH = dp(FloatingQuickMenu.MENU_HEIGHT_DP)
        val ballHalf = dp(26)
        val (mx, my) = OverlayMath.clampRadialMenuOrigin(
            orbCenterX = bp.x + ballHalf, orbCenterY = bp.y + ballHalf,
            menuWidth = menuW, menuHeight = menuH,
            ringCenterX = dp(FloatingQuickMenu.RING_CENTER_X_DP), ringCenterY = dp(FloatingQuickMenu.RING_CENTER_Y_DP),
            screenWidth = dm.widthPixels, screenHeight = dm.heightPixels,
            marginX = dp(10), topInset = dp(44), bottomInset = dp(64),
        )
        val params = WindowManager.LayoutParams(
            menuW, menuH, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = mx; y = my }
        ballView?.visibility = View.INVISIBLE
        runCatching { wm.addView(box, params); menuView = box }
    }

    private fun openMainActivity() = startActivity(Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    })
    private fun detachReader(reader: ImageReader?) {
        runCatching { activeDisplay?.setSurface(null) }
        if (reader != null) runCatching { reader.close() }
        if (activeReader === reader) activeReader = null
    }
    private fun fallbackToConsent(openFloating: Boolean) {
        releaseCapture(); enterForeground(mediaProjection = false)
        startActivity(CaptureBridgeActivity.screenIntent(this, openFloating))
    }

    private fun handleMenuAction(action: FloatingQuickMenu.Action) {
        hideMenu()
        val ctrl = PortaApplication.controller(this)
        when (action) {
            FloatingQuickMenu.Action.SCREEN_ASK -> {
                if (!OverlayPrefs.isScreenCaptureEnabled(this)) ctrl.toast("请在「设置 → 悬浮窗与效率工具」开启屏幕框选识题。")
                else if (activeProjection != null && activeDisplay != null) captureFrameFromActiveSession(true)
                else startActivity(CaptureBridgeActivity.screenIntent(this, true))
            }
            FloatingQuickMenu.Action.CAMERA_ASK -> startActivity(CaptureBridgeActivity.cameraIntent(this, true))
            FloatingQuickMenu.Action.CLIPBOARD_ASK -> showAnswerWindow(autoFillClipboard = true)
            FloatingQuickMenu.Action.QUICK_CHAT -> showAnswerWindow(autoFillClipboard = false)
            FloatingQuickMenu.Action.NEW_CHAT -> { ctrl.newChat(); ctrl.toast("已开启新对话"); showAnswerWindow(false) }
            FloatingQuickMenu.Action.OPEN_MAIN -> { closeAnswerWindow(); openMainActivity() }
        }
    }

    private fun hideMenu() {
        removeViewSafe(menuView); menuView = null
        if (ballView != null && activeProjection == null) {
            ballView?.visibility = View.VISIBLE
            scheduleIdleDim()
        }
    }

    private fun showAnswerWindow(autoFillClipboard: Boolean) {
        val existing = answerPanel
        if (existing != null) {
            lastState?.let(existing::bind)
            if (autoFillClipboard) existing.triggerClipboardPrefill()
            return
        }
        val dm = resources.displayMetrics
        val panelW = (dm.widthPixels - dp(24)).coerceAtMost(dp(344))
        val params = WindowManager.LayoutParams(
            panelW, WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; x = 0; y = dp(86) }

        val panel = FloatingAnswerPanel(
            context = this,
            controller = PortaApplication.controller(this),
            autoFillClipboard = autoFillClipboard,
            onDragBy = { dx, dy ->
                params.x += dx
                params.y = OverlayMath.clampY(params.y + dy, dm.heightPixels, dp(160), dp(24), dp(80))
                runCatching { wm.updateViewLayout(answerPanel?.root ?: return@FloatingAnswerPanel, params) }
            },
            onOpenMain = { closeAnswerWindow(); openMainActivity() },
            onClose = { closeAnswerWindow() },
        )
        runCatching {
            wm.addView(panel.root, params)
            answerPanel = panel
            answerParams = params
            lastState?.let(panel::bind)
        }
    }

    /** Always detach focusable overlay window from WindowManager so no ghost window steals focus/touches. */
    private fun closeAnswerWindow() {
        removeViewSafe(answerPanel?.root)
        answerPanel = null
        answerParams = null
    }

    private fun captureSingleFrame(resultCode: Int, data: Intent, openFloating: Boolean) {
        enterForeground(mediaProjection = true)
        hideMenu(); closeAnswerWindow(); ballView?.visibility = View.GONE
        main.postDelayed({
            try {
                releaseCapture()
                val mgr = getSystemService(MediaProjectionManager::class.java) ?: throw IllegalStateException("no mgr")
                val proj = mgr.getMediaProjection(resultCode, data) ?: throw IllegalStateException("no projection")
                activeProjection = proj
                proj.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() {
                        releaseCapture()
                        enterForeground(mediaProjection = false)
                    }
                }, main)
                val dm = resources.displayMetrics
                activeDisplay = proj.createVirtualDisplay(
                    "porta-cap", dm.widthPixels, dm.heightPixels, dm.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, main
                )
                captureFrameFromActiveSession(openFloating, delayMs = 60L)
            } catch (e: Exception) {
                releaseCapture()
                enterForeground(mediaProjection = false)
                PortaApplication.controller(this).toast("截屏授权启动失败，请重试。")
                if (openFloating) restoreBallSafe()
            }
        }, 120L)
    }

    private fun captureFrameFromActiveSession(openFloating: Boolean, delayMs: Long = 160L) {
        if (activeProjection == null || activeDisplay == null) { startActivity(CaptureBridgeActivity.screenIntent(this, openFloating)); return }
        hideMenu(); closeAnswerWindow(); ballView?.visibility = View.GONE
        main.postDelayed({
            val curDisplay = activeDisplay ?: return@postDelayed fallbackToConsent(openFloating)
            if (activeProjection == null) return@postDelayed fallbackToConsent(openFloating)
            val dm = resources.displayMetrics
            val w = dm.widthPixels; val h = dm.heightPixels
            val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2).also { activeReader = it }
            try { curDisplay.setSurface(reader.surface) } catch (e: Exception) {
                runCatching { reader.close() }; activeReader = null; return@postDelayed fallbackToConsent(openFloating)
            }
            var handled = false
            reader.setOnImageAvailableListener({ r ->
                if (handled) return@setOnImageAvailableListener
                val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                handled = true
                try {
                    val plane = img.planes[0]
                    val pxStride = plane.pixelStride
                    val full = Bitmap.createBitmap(w + (plane.rowStride - pxStride * w) / pxStride, h, Bitmap.Config.ARGB_8888)
                    full.copyPixelsFromBuffer(plane.buffer)
                    val cropped = Bitmap.createBitmap(full, 0, 0, w, h)
                    if (cropped != full) full.recycle()
                    val sample = IntArray(400)
                    var idx = 0
                    for (sy in 0 until 20) for (sx in 0 until 20) {
                        sample[idx++] = cropped.getPixel(((sx + 0.5f) / 20f * (w - 1)).toInt(), ((sy + 0.5f) / 20f * (h - 1)).toInt())
                    }
                    if (OverlayMath.isLikelyBlackFrame(sample)) {
                        cropped.recycle()
                        PortaApplication.controller(this).toast("该应用禁止截屏，请改用拍照或系统截屏后分享给 Porta。")
                        if (openFloating) restoreBallSafe()
                    } else {
                        val file = File(File(cacheDir, "camera").apply { mkdirs() }, "screen-${UUID.randomUUID()}.jpg")
                        FileOutputStream(file).use { out -> cropped.compress(Bitmap.CompressFormat.JPEG, 88, out) }
                        cropped.recycle()
                        startActivity(CropRegionActivity.intent(this, file.absolutePath, openFloating))
                    }
                } catch (e: Exception) {
                    PortaApplication.controller(this).toast("截屏处理失败，请重试。")
                    if (openFloating) restoreBallSafe()
                } finally { img.close(); detachReader(reader) }
            }, main)
            main.postDelayed({
                if (!handled) { handled = true; detachReader(reader); PortaApplication.controller(this).toast("截屏超时，请重试。"); if (openFloating) restoreBallSafe() }
            }, 2500L)
        }, delayMs)
    }

    private fun restoreBallSafe() {
        if (OverlayPrefs.canDrawOverlays(this)) {
            ensureBallAttached()
            ballView?.visibility = View.VISIBLE
            scheduleIdleDim()
        }
    }

    private fun releaseCapture() {
        runCatching { activeDisplay?.release() }; activeDisplay = null
        runCatching { activeReader?.close() }; activeReader = null
        val p = activeProjection; activeProjection = null
        runCatching { p?.stop() }
    }

    private fun removeViewSafe(v: View?) {
        if (v != null) runCatching { wm.removeView(v) }
    }
}
