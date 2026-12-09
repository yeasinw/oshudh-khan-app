package com.yeasinx.oshudhkhan.ui.home

import java.time.LocalTime
import java.time.temporal.ChronoUnit

private const val HOME_DOSE_LIMIT = 3

internal data class TodayDoseGroups(
    val due: List<TodayDose>,
    val upcoming: List<TodayDose>,
    val taken: List<TodayDose>
)

internal fun groupTodayDoses(doses: List<TodayDose>, now: LocalTime): TodayDoseGroups {
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    val (taken, pending) = doses.sortedBy { it.time }.partition { it.taken }
    val (due, upcoming) = pending.partition { !it.time.isAfter(minute) }
    return TodayDoseGroups(due, upcoming, taken)
}

internal data class HomeDosePreview(
    val featuredDue: TodayDose?,
    val next: UpcomingDose?,
    val nextToday: TodayDose?,
    val otherDue: List<TodayDose>,
    val later: List<TodayDose>,
    val showAllDoses: Boolean
)

internal fun TodayDoseGroups.toHomePreview(nextReminder: UpcomingDose?): HomeDosePreview {
    val featuredDue = due.firstOrNull()
    val next = nextReminder.takeIf { featuredDue == null }
    val nextToday = next?.let { candidate ->
        upcoming.firstOrNull {
            it.medicine.id == candidate.medicine.id &&
                it.date == candidate.reminder.at.toLocalDate() &&
                it.time == candidate.reminder.time
        }
    }
    val featuredSlots = if (featuredDue != null || next != null) 1 else 0
    val slots = HOME_DOSE_LIMIT - featuredSlots
    val otherDue = due.drop(1).take(slots)
    val later = upcoming.filterNot { it == nextToday }.take(slots - otherDue.size)
    val shownToday = (if (featuredDue != null || nextToday != null) 1 else 0) + otherDue.size + later.size
    return HomeDosePreview(featuredDue, next, nextToday, otherDue, later, shownToday < due.size + upcoming.size + taken.size)
}
