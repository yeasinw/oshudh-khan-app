package com.yeasinx.oshudhkhan.ui.medicine

import com.yeasinx.oshudhkhan.data.DoseSchedule
import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.data.local.remindersEndedOn
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class MedicineSections(
    val active: List<Medicine>,
    val paused: List<Medicine>,
    val ended: List<Medicine>
)

internal fun List<Medicine>.toMedicineSections(today: LocalDate): MedicineSections {
    val (ended, ongoing) = partition { it.remindersEndedOn(today) }
    val (active, paused) = ongoing.partition { it.isActive }
    return MedicineSections(active, paused, ended)
}

internal fun scheduleText(medicine: Medicine, timeFormat: DateTimeFormatter): String {
    val repeat = when (medicine.frequencyType) {
        FrequencyType.DAILY -> "Daily"
        FrequencyType.EVERY_N_DAYS -> "Every ${medicine.intervalDays} days"
    }
    val times = DoseSchedule.reminderTimes(medicine).distinct().sorted()
        .joinToString(", ") { it.format(timeFormat) }
    return "$repeat · " + times.ifEmpty { "No reminder time" }
}
