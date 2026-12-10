package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.ui.reminderDayLabel
import com.yeasinx.oshudhkhan.ui.reminderTimeFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun TodayDosesScreen(
    viewModel: HomeViewModel,
    snackbar: SnackbarHostState,
    onMarkTaken: (TodayDose) -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val groups = groupTodayDoses(state.today, state.now.toLocalTime())
    val timeFormat = reminderTimeFormat()
    DoseScreen(
        title = "Today",
        subtitle = "${state.now.toLocalDate().displayDate()} · ${groups.remainingCount} remaining",
        loading = state.isLoading,
        snackbar = snackbar,
        onBack = onBack
    ) {
        if (groups.remainingCount == 0) {
            emptyDoses(if (state.today.isEmpty()) "No doses scheduled today." else "All doses logged for today.")
        }
        for ((title, doses) in listOf("Due now" to groups.due, "Later today" to groups.upcoming)) {
            if (doses.isEmpty()) continue
            item(key = title) {
                DoseSection(title) {
                    DoseListCard {
                        doses.forEachIndexed { index, dose ->
                            if (index > 0) DoseDivider()
                            PendingDoseRow(dose, timeFormat, title == "Due now", onMarkTaken)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScheduledDosesScreen(
    viewModel: HomeViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val timeFormat = reminderTimeFormat()
    val today = state.now.toLocalDate()
    val count = state.scheduled.values.sumOf { it.size }
    DoseScreen(
        title = "Scheduled",
        subtitle = "Next 7 days, starting tomorrow · $count upcoming",
        loading = state.isLoading,
        snackbar = snackbar,
        onBack = onBack
    ) {
        if (count == 0) emptyDoses("No doses scheduled in the next 7 days.")
        for ((date, doses) in state.scheduled) {
            item(key = date.toString()) {
                DoseSection(reminderDayLabel(date, today)) {
                    DoseListCard {
                        doses.forEachIndexed { index, dose ->
                            if (index > 0) DoseDivider()
                            DashboardDoseRow(dose.medicine.name, doseDetail(dose.time.format(timeFormat), dose.medicine.dosage))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompletedDosesScreen(
    viewModel: HomeViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val timeFormat = reminderTimeFormat()
    val today = state.now.toLocalDate()
    val count = state.completed.values.sumOf { it.size }
    DoseScreen(
        title = "Completed",
        subtitle = "Last 7 days · $count logged",
        loading = state.isLoading,
        snackbar = snackbar,
        onBack = onBack
    ) {
        if (count == 0) emptyDoses("No doses logged in the last 7 days.")
        for ((date, doses) in state.completed) {
            item(key = date.toString()) {
                DoseSection(if (date == today) "Today · ${date.displayDate()}" else reminderDayLabel(date, today)) {
                    DoseListCard {
                        doses.forEachIndexed { index, dose ->
                            if (index > 0) DoseDivider()
                            DashboardDoseRow(
                                name = dose.medicineName ?: "Medicine unavailable",
                                detail = "Logged at ${dose.loggedTime.format(timeFormat)}",
                                action = { TakenLabel() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DoseScreen(
    title: String,
    subtitle: String,
    loading: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (loading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else {
                item { Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
                content()
            }
        }
    }
}

private fun LazyListScope.emptyDoses(message: String) {
    item {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DoseDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 14.dp))
}

private fun LocalDate.displayDate(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
