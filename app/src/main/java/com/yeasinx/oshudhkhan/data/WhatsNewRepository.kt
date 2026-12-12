package com.yeasinx.oshudhkhan.data

import android.content.Context
import android.content.pm.PackageManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.whatsNewDataStore by preferencesDataStore(name = "whats_new")
private val handledNotices = stringSetPreferencesKey("handled_notice_ids")

/** Announcement state stays separate from the user's profile and Oshudh Khan cloud backup. */
internal class WhatsNewRepository(
    private val dataStore: DataStore<Preferences>,
    private val isExistingInstall: () -> Boolean
) {
    constructor(context: Context) : this(
        context.applicationContext.whatsNewDataStore,
        context.applicationContext::isUpdatedInstall
    )

    fun isVisible(noticeId: String): Flow<Boolean> = flow {
        // Record a skip on fresh install, so its next hotfix won't advertise the same feature.
        if (!isExistingInstall()) dismiss(noticeId)
        emitAll(dataStore.data.map { noticeId !in it[handledNotices].orEmpty() })
    }.catch { error ->
        if (error is IOException) emit(false) else throw error
    }.distinctUntilChanged()

    suspend fun dismiss(noticeId: String) {
        dataStore.edit { prefs ->
            prefs[handledNotices] = prefs[handledNotices].orEmpty() + noticeId
        }
    }
}

@Suppress("DEPRECATION")
private fun Context.isUpdatedInstall(): Boolean = try {
    val info = packageManager.getPackageInfo(packageName, 0)
    info.firstInstallTime > 0 && info.firstInstallTime < info.lastUpdateTime
} catch (_: PackageManager.NameNotFoundException) {
    false
}
