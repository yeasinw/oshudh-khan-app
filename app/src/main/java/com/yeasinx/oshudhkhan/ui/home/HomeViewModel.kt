package com.yeasinx.oshudhkhan.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yeasinx.oshudhkhan.data.DoseSchedule
import com.yeasinx.oshudhkhan.data.MedicineRepository
import com.yeasinx.oshudhkhan.data.ScheduledReminder
import com.yeasinx.oshudhkhan.data.UserRepository
import com.yeasinx.oshudhkhan.data.local.DoseLog
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.notification.AlarmScheduler
import com.yeasinx.oshudhkhan.notification.NotificationHelper
import com.yeasinx.oshudhkhan.ui.reminderClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

data class DaySummary(val date: LocalDate, val taken: Int)

data class TodayDose(
    val medicine: Medicine,
    val date: LocalDate,
    val time: LocalTime,
    val takenAt: Long?,
    val notificationId: Int
) {
    val taken get() = takenAt != null
}

data class UpcomingDose(val medicine: Medicine, val reminder: ScheduledReminder)

data class HomeUiState(
    val now: ZonedDateTime = ZonedDateTime.now(),
    val isLoading: Boolean = true,
    val hasProfile: Boolean = false,
    val hasMedicines: Boolean = false,
    val hasActiveMedicines: Boolean = false,
    val week: List<DaySummary> = emptyList(),
    val today: List<TodayDose> = emptyList(),
    val next: UpcomingDose? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val medicineRepository: MedicineRepository,
    userRepository: UserRepository,
    private val appContext: Context
) : ViewModel() {
    private val sharing = SharingStarted.WhileSubscribed(5_000)
    private val clock = reminderClock().stateIn(viewModelScope, sharing, ZonedDateTime.now())
    private val history = clock.map { it.toLocalDate() }.distinctUntilChanged().flatMapLatest { date ->
        medicineRepository.doseLogsBetween(date.minusDays(6), date).map { date to it }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        userRepository.profile,
        medicineRepository.allMedicine,
        clock,
        history
    ) { profile, medicines, now, (historyDate, logs) ->
        val today = now.toLocalDate()
        if (historyDate != today) return@combine null
        val takenAtByKey = logs.associate { it.key() to it.takenAt }
        val weekStart = today.minusDays(6)
        val countByDate = logs.groupingBy { it.date }.eachCount()
        val doses = medicines.flatMap { medicine ->
            val times = DoseSchedule.reminderTimes(medicine)
            DoseSchedule.dosesFor(medicine, today, now.zone).map { time ->
                TodayDose(
                    medicine = medicine,
                    date = today,
                    time = time,
                    takenAt = takenAtByKey[Triple(medicine.id, today.toString(), time.toString())],
                    notificationId = AlarmScheduler.requestCode(medicine.id, times.indexOf(time))
                )
            }
        }.sortedBy { it.time }
        val next = medicines.mapNotNull { medicine ->
            DoseSchedule.nextReminder(medicine, now) { date, time ->
                takenAtByKey.containsKey(Triple(medicine.id, date.toString(), time.toString()))
            }?.let { UpcomingDose(medicine, it) }
        }.minByOrNull { it.reminder.at.toInstant() }
        HomeUiState(
            now = now,
            isLoading = false,
            hasProfile = profile.name.isNotBlank(),
            hasMedicines = medicines.isNotEmpty(),
            hasActiveMedicines = medicines.any { it.isActive },
            week = (0L..6L).map { offset ->
                val date = weekStart.plusDays(offset)
                DaySummary(date, countByDate[date.toString()] ?: 0)
            },
            today = doses,
            next = next
        )
    }.filterNotNull().stateIn(viewModelScope, sharing, HomeUiState())

    fun markTaken(dose: TodayDose) {
        viewModelScope.launch {
            medicineRepository.markTaken(dose.medicine.id, dose.date, dose.time)
            NotificationHelper.cancel(appContext, dose.notificationId)
        }
    }

    // Use the occurrence's date even if the snackbar is undone after midnight.
    fun undoTaken(dose: TodayDose) {
        viewModelScope.launch {
            medicineRepository.unmarkTaken(dose.medicine.id, dose.date, dose.time)
        }
    }

    private fun DoseLog.key() = Triple(medicineId, date, time)
}

class HomeViewModelFactory(
    private val medicineRepository: MedicineRepository,
    private val userRepository: UserRepository,
    private val appContext: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            return HomeViewModel(medicineRepository, userRepository, appContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
