package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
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
    val history by viewModel.completedHistory.collectAsState(initial = null)
    val timeFormat = reminderTimeFormat()
    val today = history?.today ?: LocalDate.now()
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
    var range by rememberSaveable { mutableStateOf<HistoryRange?>(null) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val named = remember(history, query) { history?.days.orEmpty().matchingName(query) }
    val days = remember(named, range) { named.inRange(range) }
    val sections = remember(days) { days.entries.toList() }

    DoseScreen(
        title = "Completed",
        loading = history == null,
        snackbar = snackbar,
        onBack = onBack,
        listState = listState,
        actions = {
            if (query.isNotEmpty() || range != null) {
                TextButton(onClick = {
                    focus.clearFocus()
                    query = ""
                    range = null
                    listState.requestScrollToItem(0)
                }) { Text("Clear filters") }
            }
        }
    ) {
        item(key = "filters") {
            HistoryFilters(
                query = query,
                onQueryChange = { query = it },
                range = range,
                count = days.doseCount,
                onPickDates = {
                    focus.clearFocus()
                    showPicker = true
                }
            )
        }
        if (days.isEmpty()) {
            emptyDoses(
                if (history?.days.isNullOrEmpty()) "No doses logged yet."
                else "No matching doses. Try another medicine or date range."
            )
        }
        items(sections, key = { it.key.toString() }) { (date, doses) ->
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
    if (showPicker && history != null) {
        HistoryDateSheet(
            today = today,
            range = range,
            named = named,
            onDismiss = { showPicker = false },
            onApply = {
                range = it
                showPicker = false
                listState.requestScrollToItem(0)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DoseScreen(
    title: String,
    subtitle: String? = null,
    loading: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                actions = actions,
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
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (loading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else {
                if (subtitle != null) {
                    item { Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
                }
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
