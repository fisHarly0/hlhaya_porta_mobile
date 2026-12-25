package com.hlhaya.porta.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.content.FileProvider
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.PortaTurnExtras
import com.hlhaya.porta.overlay.OverlayPrefs
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates a scrubbed, non-content diagnostic bundle for troubleshooting user reports.
 * Never includes API keys, tokens, emails, or conversation messages.
 */
object DiagnosticsBundle {
    fun buildReport(ctx: Context, controller: PortaController): String {
        val pkg = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        val versionName = pkg?.versionName.orEmpty().ifBlank { "unknown" }
        val buildCode = pkg?.longVersionCode ?: 0L
        val pm = ctx.getSystemService(PowerManager::class.java)
        val ignoringBattery = pm?.isIgnoringBatteryOptimizations(ctx.packageName) ?: false
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())

        val raw = buildString {
            appendLine("Porta Mobile Diagnostics")
            appendLine("generated=$stamp")
            appendLine("version=$versionName ($buildCode)")
            appendLine("android=${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("overlayPermission=${OverlayPrefs.canDrawOverlays(ctx)}")
            appendLine("overlayEnabled=${OverlayPrefs.isOverlayEnabled(ctx)}")
            appendLine("screenCaptureEnabled=${OverlayPrefs.isScreenCaptureEnabled(ctx)}")
            appendLine("bgKeepAliveEnabled=${OverlayPrefs.isBgKeepAliveEnabled(ctx)}")
            appendLine("ignoringBatteryOptimizations=$ignoringBattery")
            appendLine("--- runtime ---")
            append(controller.diagnosticLines())
        }
        return PortaTurnExtras.scrubSensitive(raw)
    }

    fun shareReport(ctx: Context, controller: PortaController): Boolean {
        return runCatching {
            val dir = File(ctx.cacheDir, "diagnostics").apply { mkdirs() }
            dir.listFiles()?.forEach { if (it.isFile && it.name.startsWith("porta-diag-")) it.delete() }
            val name = "porta-diag-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
            val file = File(dir, name)
            file.writeText(buildReport(ctx, controller), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Porta 脱敏诊断报告")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "分享脱敏诊断包"))
            true
        }.getOrDefault(false)
    }
}
