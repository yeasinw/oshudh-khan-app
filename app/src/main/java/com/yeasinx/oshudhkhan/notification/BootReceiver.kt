package com.yeasinx.oshudhkhan.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.yeasinx.oshudhkhan.data.local.MedicineDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!shouldRestoreReminderAlarms(intent.action)) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MedicineDatabase.getDatabase(appContext)
                val activeMedicines = db.medicineDao().getActiveMedicines()
                activeMedicines.forEach { medicine ->
                    AlarmScheduler.scheduleMedicineAlarms(appContext, medicine)
                }
            } catch (error: Exception) {
                Log.e("BootReceiver", "Could not restore reminder alarms", error)
            } finally {
                pending.finish()
            }
        }
    }
}

internal fun shouldRestoreReminderAlarms(action: String?): Boolean =
    action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED
