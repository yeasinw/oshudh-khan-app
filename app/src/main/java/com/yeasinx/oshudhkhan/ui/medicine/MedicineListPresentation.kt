package com.yeasinx.oshudhkhan.ui.medicine

import com.yeasinx.oshudhkhan.data.DoseSchedule
import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import java.time.format.DateTimeFormatter

internal data class MedicineSections(val active: List<Medicine>, val paused: List<Medicine>)

internal fun List<Medicine>.toMedicineSections(): MedicineSections {
    val (active, paused) = partition { it.isActive }
    return MedicineSections(active, paused)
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
