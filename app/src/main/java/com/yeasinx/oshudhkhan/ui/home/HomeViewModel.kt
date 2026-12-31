package com.yeasinx.oshudhkhan.ui.home

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yeasinx.oshudhkhan.data.DoseSchedule
import com.yeasinx.oshudhkhan.data.MedicineRepository
import com.yeasinx.oshudhkhan.data.UserRepository
import com.yeasinx.oshudhkhan.data.WhatsNewRepository
import com.yeasinx.oshudhkhan.data.local.DoseLog
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.data.local.remindersEndedOn
import com.yeasinx.oshudhkhan.notification.AlarmScheduler
import com.yeasinx.oshudhkhan.notification.NotificationHelper
import com.yeasinx.oshudhkhan.ui.reminderClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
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

data class HomeUiState(
    val now: ZonedDateTime = ZonedDateTime.now(),
    val isLoading: Boolean = true,
    val profileName: String = "",
    val hasMedicines: Boolean = false,
    val hasActiveMedicines: Boolean = false,
    val week: List<DaySummary> = emptyList(),
    val today: List<TodayDose> = emptyList(),
    val scheduled: Map<LocalDate, List<ScheduledDose>> = emptyMap(),
    val completed: Map<LocalDate, List<CompletedDose>> = emptyMap()
) {
    val hasProfile: Boolean get() = profileName.isNotBlank()

    val greeting: String
        get() {
            val salutation = when (now.hour) {
                in 5..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                in 17..20 -> "Good evening"
                else -> "Good night"
            }
            return if (hasProfile) "$salutation, ${profileName.trim()}" else salutation
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val medicineRepository: MedicineRepository,
    userRepository: UserRepository,
    private val appContext: Context
) : ViewModel() {
    private val sharing = SharingStarted.WhileSubscribed(5_000)
    private val whatsNew = WhatsNewRepository(appContext)
    internal val showWhatsNew = whatsNew.isVisible(REMINDER_END_DATES_NOTICE)
        .stateIn(viewModelScope, sharing, false)
    private val clock = reminderClock().stateIn(viewModelScope, sharing, ZonedDateTime.now())

    // Cold flow: opening Home alone must not load the entire log.
    internal val completedHistory = combine(
        medicineRepository.completedHistory(),
        clock.map { it.toLocalDate() to it.zone }.distinctUntilChanged()
    ) { logs, (today, zone) ->
        CompletedHistory(today, historyByDay(logs, zone))
    }.flowOn(Dispatchers.Default)

    private val history = clock
        .map { HomeLogWindow(it.toLocalDate(), it.zone) }
        .distinctUntilChanged()
        .flatMapLatest { window ->
            medicineRepository.homeLogs(
                from = window.firstDay,
                to = window.today,
                firstLoggedAt = window.firstLoggedAt,
                afterLastLoggedAt = window.afterLastLoggedAt
            ).map { window to it }
        }

    val uiState: StateFlow<HomeUiState> = combine(
        userRepository.profile,
        medicineRepository.allMedicine,
        clock,
        history
    ) { profile, medicines, now, (window, logs) ->
        val today = now.toLocalDate()
        if (window != HomeLogWindow(today, now.zone)) return@combine null
        val takenAtByKey = logs.associate { it.key() to it.takenAt }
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
        HomeUiState(
            now = now,
            isLoading = false,
            profileName = profile.name,
            hasMedicines = medicines.isNotEmpty(),
            hasActiveMedicines = medicines.any { it.isActive && !it.remindersEndedOn(today) },
            week = (0L until DASHBOARD_WINDOW_DAYS).map { offset ->
                val date = window.firstDay.plusDays(offset)
                DaySummary(date, countByDate[date.toString()] ?: 0)
            },
            today = doses,
            scheduled = scheduledDays(medicines, today, now.zone),
            completed = completedDays(medicines, logs, window)
        )
    }.filterNotNull().stateIn(viewModelScope, sharing, HomeUiState())

    internal fun dismissWhatsNew() {
        viewModelScope.launch {
            try {
                whatsNew.dismiss(REMINDER_END_DATES_NOTICE)
            } catch (error: IOException) {
                Log.w("HomeViewModel", "Could not dismiss What's new", error)
            }
        }
    }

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
