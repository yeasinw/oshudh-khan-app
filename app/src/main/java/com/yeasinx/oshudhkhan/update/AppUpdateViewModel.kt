package com.yeasinx.oshudhkhan.update

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val AUTO_CHECK_MS = 12 * 60 * 60 * 1000L
private const val RETRY_DELAY_MS = 30 * 60 * 1000L

internal sealed interface UpdateDownload {
    data object Idle : UpdateDownload
    data class Progress(val percent: Int) : UpdateDownload
    data object Cancelling : UpdateDownload
    data object Failed : UpdateDownload
    data class Ready(val apk: File, val offerInstaller: Boolean = true) : UpdateDownload
}

internal data class AppUpdateState(
    val installed: AppVersion?,
    val release: AppRelease?,
    val dismissed: Set<String>,
    val checked: Boolean,
    val checking: Boolean = false,
    val checkFailed: Boolean = false,
    val download: UpdateDownload = UpdateDownload.Idle
) {
    val showBanner get() = canShowUpdateBanner(release, dismissed)
}

internal class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val client = ReleaseClient(application)
    private val prefs = application.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val installed = client.installedVersion
    private val cleanup = viewModelScope.launch { client.discardOldDownloads() }
    private val current = MutableStateFlow(
        AppUpdateState(
            installed = installed,
            release = cachedRelease(),
            dismissed = prefs.getStringSet("dismissed_versions", emptySet()).orEmpty().toSet(),
            checked = prefs.getBoolean("checked", false)
        )
    )
    val state = current.asStateFlow()
    private var downloadJob: Job? = null

    fun check(manual: Boolean = false) {
        val installed = installed ?: return
        if (current.value.checking || downloadJob?.isCompleted == false || current.value.download is UpdateDownload.Ready) return
        val time = System.currentTimeMillis()
        val sincePrevious = time - prefs.getLong("last_attempt", 0)
        val interval = if (prefs.getBoolean("last_failed", false)) RETRY_DELAY_MS else AUTO_CHECK_MS
        if (!manual && sincePrevious in 0 until interval) return

        prefs.edit().putLong("last_attempt", time).putBoolean("last_failed", true).apply()
        current.update { it.copy(checking = true, checkFailed = false) }
        viewModelScope.launch {
            try {
                val response = client.latest()
                val release = response?.let { parseRelease(it, installed) }
                prefs.edit().putBoolean("last_failed", false).putBoolean("checked", true)
                    .putString("cached_release", response.takeIf { release != null }).apply()
                current.update { it.copy(release = release, checked = true, checking = false, checkFailed = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failed check isn't "up to date". Leave the last known release visible.
                Log.w("AppUpdate", "Release check failed", e)
                current.update { it.copy(checking = false, checkFailed = true) }
            }
        }
    }

    fun later(version: AppVersion) {
        if (current.value.release?.version != version) return
        val value = current.value.dismissed + version.toString()
        prefs.edit().putStringSet("dismissed_versions", value).apply()
        current.update { it.copy(dismissed = value) }
    }

    fun download() {
        val state = current.value
        val release = state.release ?: return
        if (state.checking || downloadJob?.isCompleted == false || state.download is UpdateDownload.Ready) return
        current.update { it.copy(download = UpdateDownload.Progress(0)) }
        downloadJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                cleanup.join()
                val apk = client.download(release) { percent ->
                    current.update { if (it.download is UpdateDownload.Progress) it.copy(download = UpdateDownload.Progress(percent)) else it }
                }
                current.update { it.copy(download = UpdateDownload.Ready(apk)) }
            } catch (e: CancellationException) {
                current.update { it.copy(download = UpdateDownload.Idle) }
                throw e
            } catch (e: Exception) {
                // Do not include signed CDN redirect URLs in logs.
                Log.w("AppUpdate", "Update APK could not be downloaded or verified (" + e.javaClass.simpleName + ")")
                current.update { it.copy(download = UpdateDownload.Failed) }
            }
        }
    }

    fun cancelDownload() {
        if (current.value.download !is UpdateDownload.Progress) return
        current.update { it.copy(download = UpdateDownload.Cancelling) }
        downloadJob?.cancel()
    }

    fun consumeInstallerOffer() {
        current.update {
            val ready = it.download as? UpdateDownload.Ready ?: return@update it
            it.copy(download = ready.copy(offerInstaller = false))
        }
    }

    fun discardDownload() {
        if (current.value.download !is UpdateDownload.Ready) return
        current.update { it.copy(download = UpdateDownload.Idle) }
        // The app has granted this installer read-only access to this single file.
        // Leave cleanup to the next app process so an open system installer can finish reading it.
    }

    fun missingApk() {
        current.update { it.copy(download = UpdateDownload.Failed) }
    }

    private fun cachedRelease(): AppRelease? {
        val version = installed ?: return null
        return runCatching { prefs.getString("cached_release", null)?.let { parseRelease(it, version) } }.getOrNull()
    }
}
