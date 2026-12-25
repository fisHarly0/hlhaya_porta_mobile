package com.hlhaya.porta

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import com.hlhaya.porta.overlay.BackgroundWorkService
import com.hlhaya.porta.overlay.FloatingOverlayService
import com.hlhaya.porta.overlay.OverlayPrefs

/**
 * Process-wide host owning the singleton PortaController so MainActivity, FloatingOverlayService,
 * CropRegionActivity, and BackgroundWorkService share one encrypted Vault and conversation stream.
 */
class PortaApplication : Application() {
    companion object {
        @Volatile private var instance: PortaApplication? = null
        @Volatile private var startedActivities = 0

        fun controller(ctx: Context): PortaController {
            val app = instance ?: (ctx.applicationContext as? PortaApplication)
            if (app != null) return app.getOrCreateController()
            return PortaController(ctx.applicationContext) { _, _ -> }
        }

        fun isInForeground(): Boolean = startedActivities > 0
    }

    @Volatile private var sharedController: PortaController? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        BackgroundWorkService.ensureChannels(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities++
                BackgroundWorkService.stopAndClearDone(this@PortaApplication)
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
                if (startedActivities == 0 && sharedController?.isGenerating() == true) {
                    BackgroundWorkService.ensureRunning(this@PortaApplication)
                }
            }

            override fun onActivityCreated(a: Activity, s: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, o: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
        if (OverlayPrefs.isOverlayEnabled(this) && OverlayPrefs.canDrawOverlays(this)) {
            FloatingOverlayService.start(this)
        }
    }

    private fun getOrCreateController(): PortaController {
        sharedController?.let { return it }
        synchronized(this) {
            sharedController?.let { return it }
            val created = PortaController(this) { _, _ -> }
            sharedController = created
            return created
        }
    }

    override fun onTerminate() {
        sharedController?.close()
        sharedController = null
        super.onTerminate()
    }
}
