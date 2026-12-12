package com.yeasinx.oshudhkhan.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.yeasinx.oshudhkhan.data.DoseSchedule
import com.yeasinx.oshudhkhan.data.local.Medicine
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

object AlarmScheduler {

    private const val SNOOZE_MINUTES = 15L

    // Also the notification id for that dose slot (index = position in reminderTimes, max 4).
    fun requestCode(medicineId: Int, index: Int) = medicineId * 100 + index

    // Snooze alarms use their own slot so they never replace the recurring alarm.
    private fun snoozeRequestCode(requestCode: Int) = requestCode + 50

    fun scheduleMedicineAlarms(context: Context, medicine: Medicine) {
        val now = ZonedDateTime.now()
        val seenTimes = mutableSetOf<LocalTime>()
        medicine.reminderTimes.split(",").forEachIndexed { index, raw ->
            val time = runCatching { LocalTime.parse(raw.trim()) }.getOrNull() ?: return@forEachIndexed
            if (seenTimes.add(time)) scheduleNext(context, medicine, time, requestCode(medicine.id, index), now)
        }
    }

    internal fun scheduleNext(
        context: Context,
        medicine: Medicine,
        time: LocalTime,
        requestCode: Int,
        after: ZonedDateTime
    ) {
        val next = DoseSchedule.nextReminderAt(medicine, time, after) ?: return
        val alarm = alarmIntent(context, medicine.id, time, requestCode)
        setExact(context, next.toInstant().toEpochMilli(), pending(context, requestCode, alarm))
    }

    fun cancelMedicineAlarms(context: Context, medicine: Medicine) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        medicine.reminderTimes.split(",").indices.forEach { index ->
            val code = requestCode(medicine.id, index)
            listOf(code, snoozeRequestCode(code)).forEach { key ->
                alarmManager.cancel(pending(context, key, Intent(context, AlarmReceiver::class.java)))
            }
        }
    }

    // One-off repeat of a dose reminder; does not touch the recurring schedule.
    fun scheduleSnooze(
        context: Context,
        requestCode: Int,
        medicine: Medicine,
        date: LocalDate,
        time: LocalTime
    ) {
        val trigger = ZonedDateTime.now().plusMinutes(SNOOZE_MINUTES)
        if (!DoseSchedule.canDeliverReminder(medicine, date, time, trigger)) return
        val alarm = alarmIntent(context, medicine.id, time, requestCode)
            .putExtra(AlarmReceiver.EXTRA_SNOOZE_DATE, date.toString())
        setExact(context, trigger.toInstant().toEpochMilli(), pending(context, snoozeRequestCode(requestCode), alarm))
    }

    private fun alarmIntent(context: Context, medicineId: Int, time: LocalTime, requestCode: Int) =
        Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_MEDICINE_ID, medicineId)
            putExtra(AlarmReceiver.EXTRA_HOUR, time.hour)
            putExtra(AlarmReceiver.EXTRA_MINUTE, time.minute)
            putExtra(AlarmReceiver.EXTRA_REQUEST_CODE, requestCode)
        }

    private fun pending(context: Context, code: Int, intent: Intent) =
        PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun setExact(context: Context, triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) return
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
}
