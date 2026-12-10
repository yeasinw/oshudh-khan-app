package com.yeasinx.oshudhkhan.ui.home

import com.yeasinx.oshudhkhan.data.DoseSchedule
import com.yeasinx.oshudhkhan.data.local.DoseLog
import com.yeasinx.oshudhkhan.data.local.Medicine
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal const val DASHBOARD_WINDOW_DAYS = 7L

internal data class TodayDoseGroups(
    val due: List<TodayDose>,
    val upcoming: List<TodayDose>
) {
    val remainingCount: Int get() = due.size + upcoming.size
    val quickDose: TodayDose? get() = due.firstOrNull() ?: upcoming.firstOrNull()
}

internal fun groupTodayDoses(doses: List<TodayDose>, now: LocalTime): TodayDoseGroups {
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    val (due, upcoming) = doses.asSequence()
        .filterNot { it.taken }
        .sortedBy { it.time }
        .partition { !it.time.isAfter(minute) }
    return TodayDoseGroups(due, upcoming)
}

data class ScheduledDose(val medicine: Medicine, val time: LocalTime)

data class CompletedDose(val medicineName: String?, val loggedTime: LocalTime)

internal fun scheduledDays(
    medicines: List<Medicine>,
    today: LocalDate,
    zone: ZoneId
): Map<LocalDate, List<ScheduledDose>> =
    buildMap {
        for (offset in 1L..DASHBOARD_WINDOW_DAYS) {
            val date = today.plusDays(offset)
            val doses = medicines.flatMap { medicine ->
                DoseSchedule.dosesFor(medicine, date, zone).map { ScheduledDose(medicine, it) }
            }.sortedBy { it.time }
            if (doses.isNotEmpty()) put(date, doses)
        }
    }

// The 7-day strip keeps its scheduled-day semantics. Completed uses the actual
// local date the log was recorded, even for an old dose logged after midnight.
internal data class HomeLogWindow(val today: LocalDate, val zone: ZoneId) {
    val firstDay: LocalDate = today.minusDays(DASHBOARD_WINDOW_DAYS - 1)
    val firstLoggedAt: Long = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
    val afterLastLoggedAt: Long = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    fun containsLog(takenAt: Long): Boolean = takenAt >= firstLoggedAt && takenAt < afterLastLoggedAt
}

internal fun completedDays(
    medicines: List<Medicine>,
    logs: List<DoseLog>,
    window: HomeLogWindow
): Map<LocalDate, List<CompletedDose>> {
    val medicinesByUuid = medicines.associateBy { it.uuid }
    return logs.asSequence()
        .filter { window.containsLog(it.takenAt) }
        .sortedByDescending { it.takenAt }
        .map { log ->
            val loggedAt = Instant.ofEpochMilli(log.takenAt).atZone(window.zone)
            loggedAt.toLocalDate() to CompletedDose(
                medicineName = medicinesByUuid[log.medicineUuid]?.name,
                loggedTime = loggedAt.toLocalTime()
            )
        }.groupBy({ it.first }, { it.second })
}
