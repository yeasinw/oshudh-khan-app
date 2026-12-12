package com.yeasinx.oshudhkhan.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yeasinx.oshudhkhan.MedicineApp
import com.yeasinx.oshudhkhan.data.DoseSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_MEDICINE_ID = "medicine_id"
        const val EXTRA_HOUR = "hour"
        const val EXTRA_MINUTE = "minute"
        const val EXTRA_REQUEST_CODE = "request_code"
        // Present only on snoozed reminders: the date the dose originally belonged to.
        const val EXTRA_SNOOZE_DATE = "snooze_date"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val medicineId = intent.getIntExtra(EXTRA_MEDICINE_ID, -1)
        if (medicineId < 0) return
        val doseTime = runCatching {
            LocalTime.of(intent.getIntExtra(EXTRA_HOUR, 8), intent.getIntExtra(EXTRA_MINUTE, 0))
        }.getOrNull() ?: return
        val requestCode = intent.getIntExtra(EXTRA_REQUEST_CODE, medicineId)
        val snoozeDate = intent.getStringExtra(EXTRA_SNOOZE_DATE)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        val repository = (context.applicationContext as MedicineApp).repository
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Recheck Room at delivery, not the snapshot from when the alarm was created.
                val medicine = repository.getById(medicineId) ?: return@launch
                if (!medicine.isActive || doseTime !in DoseSchedule.reminderTimes(medicine)) return@launch
                val now = ZonedDateTime.now()
                val doseDate = snoozeDate ?: now.toLocalDate()
                if (snoozeDate == null) {
                    val after = maxOf(now, doseDate.atTime(doseTime).atZone(now.zone))
                    AlarmScheduler.scheduleNext(context, medicine, doseTime, requestCode, after)
                }
                if (DoseSchedule.canDeliverReminder(medicine, doseDate, doseTime, now) &&
                    !repository.isTaken(medicineId, doseDate, doseTime)
                ) {
                    NotificationHelper.showMedicineNotification(
                        context = context,
                        notificationId = requestCode,
                        medicineId = medicineId,
                        medicineName = medicine.name,
                        dosage = medicine.dosage,
                        doseDate = doseDate,
                        doseTime = doseTime
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
