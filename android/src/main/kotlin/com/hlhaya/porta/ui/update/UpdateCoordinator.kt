package com.hlhaya.porta.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.hlhaya.porta.AppUpdateModel
import com.hlhaya.porta.AppUpdater
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class UpdateStatus {
    IDLE,
    CHECKING,
    AVAILABLE,
    UP_TO_DATE,
    DOWNLOADING,
    VERIFYING,
    NEED_PERMISSION,
    READY_TO_INSTALL,
    ERROR,
}

data class UpdateUiState(
    val status: UpdateStatus = UpdateStatus.IDLE,
    val currentVersion: String = "0.15.0-dev.3",
    val currentBuild: Long = 14L,
    val release: AppUpdateModel.Release? = null,
    val mandatory: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val apkFile: File? = null,
    val errorMessage: String = "",
    val autoCheckEnabled: Boolean = true,
    val dialogVisible: Boolean = false,
) {
    val hasUpdate: Boolean
        get() = release != null && (
            status == UpdateStatus.AVAILABLE ||
                status == UpdateStatus.DOWNLOADING ||
                status == UpdateStatus.VERIFYING ||
                status == UpdateStatus.NEED_PERMISSION ||
                status == UpdateStatus.READY_TO_INSTALL ||
                status == UpdateStatus.ERROR
            )
}

/**
 * Coordinates automatic startup update checks, manual checks, verified APK downloads,
 * unknown-sources install permission handoff, and FileProvider installation.
 */
@Stable
class UpdateCoordinator(
    context: Context,
    private val scope: CoroutineScope,
    private val onToast: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var cancelFlag = AtomicBoolean(false)
    private var pendingInstallOnResume = false
    private var autoCheckTriggered = false

    var state by mutableStateOf(
        UpdateUiState(
            currentVersion = AppUpdater.readCurrentVersion(appContext),
            currentBuild = AppUpdater.readCurrentBuild(appContext),
            autoCheckEnabled = prefs.getBoolean(KEY_AUTO_CHECK, true),
        )
    )
        private set

    fun runAutoCheckIfDue() {
        if (autoCheckTriggered) return
        autoCheckTriggered = true
        val build = state.currentBuild
        scope.launch(Dispatchers.IO) {
            AppUpdater.cleanupInstalledCache(appContext, build)
        }
        if (!state.autoCheckEnabled) return
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_LAST_AUTO_CHECK, 0L)
        if (now - last < AUTO_CHECK_INTERVAL_MS) return
        prefs.edit().putLong(KEY_LAST_AUTO_CHECK, now).apply()
        launchCheck(manual = false)
    }

    fun checkManually() {
        if (state.status == UpdateStatus.DOWNLOADING || state.status == UpdateStatus.VERIFYING) {
            state = state.copy(dialogVisible = true)
            return
        }
        if (state.hasUpdate && state.release != null) {
            state = state.copy(dialogVisible = true)
            return
        }
        launchCheck(manual = true)
    }

    fun setAutoCheck(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK, enabled).apply()
        state = state.copy(autoCheckEnabled = enabled)
    }

    fun openDialog() {
        if (state.release != null) {
            state = state.copy(dialogVisible = true)
        }
    }

    fun dismissDialog() {
        if (state.mandatory) return
        state = state.copy(dialogVisible = false)
    }

    fun ignoreCurrentRelease() {
        val rel = state.release ?: return
        if (state.mandatory) return
        prefs.edit().putString(KEY_IGNORED_KEY, rel.uniqueKey()).apply()
        state = state.copy(dialogVisible = false)
        onToast("已忽略 v${rel.version}，可随时在「关于 Porta」重新检查")
    }

    fun startDownload() {
        val rel = state.release ?: return
        if (state.status == UpdateStatus.DOWNLOADING || state.status == UpdateStatus.VERIFYING) return
        val existing = state.apkFile
        if (existing != null && existing.exists()) {
            triggerInstall(existing)
            return
        }
        downloadJob?.cancel()
        val flag = AtomicBoolean(false)
        cancelFlag = flag
        state = state.copy(
            status = UpdateStatus.DOWNLOADING,
            downloadedBytes = 0L,
            totalBytes = rel.sizeBytes,
            errorMessage = "",
            dialogVisible = true,
        )
        val localBuild = state.currentBuild
        val localVer = state.currentVersion
        downloadJob = scope.launch {
            try {
                val apk = downloadOnce(rel, localBuild, flag)
                if (flag.get()) return@launch
                state = state.copy(
                    status = UpdateStatus.READY_TO_INSTALL,
                    apkFile = apk,
                    errorMessage = "",
                )
                triggerInstall(apk)
            } catch (stale: AppUpdater.StaleReleaseException) {
                if (flag.get()) return@launch
                // Cached manifest rolled forward (300s window); refresh latest once and seamlessly retry.
                val refreshed = withContext(Dispatchers.IO) { AppUpdater.checkLatest(localVer, localBuild) }
                if (flag.get()) return@launch
                val nextRel = refreshed.release
                if (refreshed.status == AppUpdater.CheckStatus.UPDATE_AVAILABLE && nextRel != null && nextRel.uniqueKey() != rel.uniqueKey()) {
                    state = state.copy(
                        status = UpdateStatus.DOWNLOADING,
                        release = nextRel,
                        mandatory = AppUpdateModel.isMandatory(nextRel, localBuild),
                        downloadedBytes = 0L,
                        totalBytes = nextRel.sizeBytes,
                        errorMessage = "",
                    )
                    try {
                        val apk = downloadOnce(nextRel, localBuild, flag)
                        if (flag.get()) return@launch
                        state = state.copy(status = UpdateStatus.READY_TO_INSTALL, apkFile = apk, errorMessage = "")
                        triggerInstall(apk)
                    } catch (e2: Exception) {
                        if (flag.get()) {
                            state = state.copy(status = UpdateStatus.AVAILABLE, downloadedBytes = 0L, errorMessage = "")
                        } else {
                            state = state.copy(
                                status = UpdateStatus.ERROR,
                                errorMessage = e2.message?.takeIf { it.isNotBlank() } ?: "下载更新失败，请重试",
                            )
                        }
                    }
                } else {
                    state = state.copy(
                        status = UpdateStatus.ERROR,
                        errorMessage = stale.message ?: "清单已更新，请重新检查版本",
                    )
                }
            } catch (e: Exception) {
                if (flag.get()) {
                    state = state.copy(status = UpdateStatus.AVAILABLE, downloadedBytes = 0L, errorMessage = "")
                } else {
                    state = state.copy(
                        status = UpdateStatus.ERROR,
                        errorMessage = e.message?.takeIf { it.isNotBlank() } ?: "下载更新失败，请重试",
                    )
                }
            }
        }
    }

    private suspend fun downloadOnce(
        rel: AppUpdateModel.Release,
        localBuild: Long,
        flag: AtomicBoolean,
    ): File = withContext(Dispatchers.IO) {
        AppUpdater.downloadAndVerify(
            appContext,
            rel,
            localBuild,
            flag,
            object : AppUpdater.ProgressListener {
                override fun onProgress(downloadedBytes: Long, totalBytes: Long) {
                    scope.launch(Dispatchers.Main.immediate) {
                        if (cancelFlag === flag && !flag.get()) {
                            state = state.copy(
                                status = UpdateStatus.DOWNLOADING,
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                            )
                        }
                    }
                }

                override fun onVerifying() {
                    scope.launch(Dispatchers.Main.immediate) {
                        if (cancelFlag === flag && !flag.get()) {
                            state = state.copy(status = UpdateStatus.VERIFYING)
                        }
                    }
                }
            },
        )
    }

    fun cancelDownload() {
        cancelFlag.set(true)
        downloadJob?.cancel()
        state = state.copy(
            status = if (state.release != null) UpdateStatus.AVAILABLE else UpdateStatus.IDLE,
            downloadedBytes = 0L,
            errorMessage = "",
        )
    }

    fun installReadyApk() {
        val file = state.apkFile
        if (file != null && file.exists()) {
            triggerInstall(file)
        } else {
            startDownload()
        }
    }

    fun openInstallPermissionSettings() {
        pendingInstallOnResume = true
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${appContext.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { appContext.startActivity(intent) }.isSuccess
        if (!opened) {
            onToast("请在系统设置中允许 Porta 安装未知来源应用")
        }
    }

    fun onHostResumed() {
        val file = state.apkFile ?: return
        if (!pendingInstallOnResume) return
        if (appContext.packageManager.canRequestPackageInstalls() && file.exists()) {
            pendingInstallOnResume = false
            state = state.copy(status = UpdateStatus.READY_TO_INSTALL, errorMessage = "")
            triggerInstall(file)
        }
    }

    fun openFallbackInBrowser() {
        val rel = state.release ?: return
        val url = rel.releaseUrl.ifBlank { rel.apkUrl }
        if (!AppUpdateModel.isAllowedUpdateHost(url)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { appContext.startActivity(intent) }.isFailure) {
            onToast("无法打开浏览器，请手动访问更新页")
        }
    }

    private fun launchCheck(manual: Boolean) {
        if (state.status == UpdateStatus.CHECKING) return
        checkJob?.cancel()
        if (manual) {
            state = state.copy(status = UpdateStatus.CHECKING, errorMessage = "")
        }
        val ver = state.currentVersion
        val build = state.currentBuild
        checkJob = scope.launch {
            val result = withContext(Dispatchers.IO) {
                AppUpdater.checkLatest(ver, build)
            }
            when (result.status) {
                AppUpdater.CheckStatus.UPDATE_AVAILABLE -> {
                    val rel = result.release
                    val mandatory = AppUpdateModel.isMandatory(rel, build)
                    val ignored = prefs.getString(KEY_IGNORED_KEY, "") == rel?.uniqueKey()
                    state = state.copy(
                        status = UpdateStatus.AVAILABLE,
                        release = rel,
                        mandatory = mandatory,
                        apkFile = null,
                        errorMessage = "",
                        dialogVisible = manual || mandatory || !ignored,
                    )
                }
                AppUpdater.CheckStatus.UP_TO_DATE -> {
                    state = state.copy(
                        status = UpdateStatus.UP_TO_DATE,
                        release = null,
                        mandatory = false,
                        errorMessage = "",
                    )
                    if (manual) {
                        onToast(result.message.ifBlank { "当前已是最新版本" })
                    }
                }
                AppUpdater.CheckStatus.ERROR -> {
                    state = state.copy(
                        status = if (state.release != null) UpdateStatus.AVAILABLE else UpdateStatus.IDLE,
                        errorMessage = result.message,
                    )
                    if (manual) {
                        onToast(result.message.ifBlank { "检查更新失败" })
                    }
                }
            }
        }
    }

    private fun triggerInstall(file: File) {
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            pendingInstallOnResume = true
            state = state.copy(status = UpdateStatus.NEED_PERMISSION, dialogVisible = true)
            return
        }
        val uri = runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }.getOrNull()
        if (uri == null) {
            state = state.copy(status = UpdateStatus.ERROR, errorMessage = "无法共享本地安装包路径")
            return
        }
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { appContext.startActivity(installIntent) }.isFailure) {
            state = state.copy(status = UpdateStatus.ERROR, errorMessage = "无法拉起系统安装器，请检查系统设置")
        }
    }

    companion object {
        private const val PREFS_NAME = "porta_update_prefs"
        private const val KEY_AUTO_CHECK = "auto_check"
        private const val KEY_LAST_AUTO_CHECK = "last_auto_check_ms"
        private const val KEY_IGNORED_KEY = "ignored_release_key"
        private const val AUTO_CHECK_INTERVAL_MS = 12L * 3600L * 1000L
    }
}
