package com.hlhaya.porta.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.hlhaya.porta.PortaApplication
import com.hlhaya.porta.PortaUiState
import com.hlhaya.porta.ui.MainActivity
import java.util.function.Consumer
import org.json.JSONObject

/**
 * Silent foreground keep-alive service active only while a chat generation runs in the background.
 * Posts a non-heads-up completion notification when the turn finishes or is interrupted.
 */
class BackgroundWorkService : Service() {
    companion object {
        const val CHANNEL_WORK = "porta_bg_work"
        const val CHANNEL_DONE = "porta_bg_done"
        const val NOTIF_WORK_ID = 2001
        const val NOTIF_DONE_ID = 2002

        fun ensureRunning(ctx: Context) {
            if (!OverlayPrefs.isBgKeepAliveEnabled(ctx)) return
            val intent = Intent(ctx, BackgroundWorkService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(intent)
                else ctx.startService(intent)
            }
        }

        fun stopAndClearDone(ctx: Context) {
            runCatching {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                nm?.cancel(NOTIF_DONE_ID)
                ctx.stopService(Intent(ctx, BackgroundWorkService::class.java))
            }
        }

        fun ensureChannels(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_WORK) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_WORK, "后台生成保活", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "切后台时保持正在进行的 AI 回复不断流"
                        setShowBadge(false)
                        enableVibration(false)
                        setSound(null, null)
                    }
                )
            }
            if (nm.getNotificationChannel(CHANNEL_DONE) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_DONE, "回复完成提醒", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "后台回复完成或中断时的静默通知（不弹横幅）"
                        setShowBadge(false)
                        enableVibration(false)
                        setSound(null, null)
                    }
                )
            }
        }
    }

    private var wasGenerating = false
    private val observer = Consumer<PortaUiState> { state -> onStateChanged(state) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
        startOngoingForeground("Porta 正在后台生成回复…")
        PortaApplication.controller(this).addObserver(observer)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startOngoingForeground("Porta 正在后台生成回复…")
        if (!PortaApplication.controller(this).isGenerating()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { PortaApplication.controller(this).removeObserver(observer) }
        super.onDestroy()
    }

    private fun onStateChanged(state: PortaUiState) {
        val obj = runCatching { JSONObject(state.json) }.getOrNull() ?: return
        val generating = obj.optBoolean("generating", false)
        val hasInterrupted = obj.optJSONObject("runtime")?.optJSONObject("interrupted") != null
        if (generating) {
            wasGenerating = true
            return
        }
        if (wasGenerating && !PortaApplication.isInForeground()) {
            postSilentDone(if (hasInterrupted) "Porta 回复已中断，点此返回继续" else "Porta 回复已完成")
        }
        wasGenerating = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun openMainPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun startOngoingForeground(text: String) {
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_WORK)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Porta")
            .setContentText(text)
            .setContentIntent(openMainPendingIntent())
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_WORK_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_WORK_ID, notif)
        }
    }

    private fun postSilentDone(text: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Porta")
            .setContentText(text)
            .setContentIntent(openMainPendingIntent())
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        runCatching { nm.notify(NOTIF_DONE_ID, notif) }
    }
}
