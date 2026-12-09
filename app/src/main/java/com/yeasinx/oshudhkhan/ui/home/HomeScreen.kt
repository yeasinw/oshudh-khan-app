package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.ui.reminderDayLabel
import com.yeasinx.oshudhkhan.ui.reminderTimeFormat
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    bottomPadding: Dp,
    onSetUpProfile: () -> Unit,
    onAddMedicine: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val timeFormat = reminderTimeFormat()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun markTaken(dose: TodayDose) {
        viewModel.markTaken(dose)
        scope.launch {
            val result = snackbar.showSnackbar(
                "${dose.medicine.name} marked as taken",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoTaken(dose)
        }
    }

    val date = state.now.toLocalDate()
    val minute = state.now.toLocalTime().truncatedTo(ChronoUnit.MINUTES)
    val due = state.today.filter { !it.taken && !it.time.isAfter(minute) }
    val featured = due.firstOrNull()
    val next = state.next
    val nextToday = next?.let { upcoming ->
        state.today.firstOrNull {
            it.medicine.id == upcoming.medicine.id && it.date == upcoming.reminder.at.toLocalDate() &&
                it.time == upcoming.reminder.time && !it.taken
        }
    }
    val others = state.today.filter { it != featured && (featured != null || it != nextToday) }
    val status = when {
        !state.hasMedicines -> "No medicines yet"
        !state.hasActiveMedicines -> "All reminders paused"
        due.size == 1 -> "1 dose due now"
        due.isNotEmpty() -> "${due.size} doses due"
        state.today.isEmpty() -> "Nothing due today"
        state.today.all { it.taken } -> "All doses logged"
        else -> "Nothing due right now"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = bottomPadding)) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Today", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                }
            }
            if (state.isLoading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Icon(
                                if (due.isEmpty()) Icons.Default.Check else Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(5.dp).size(15.dp)
                            )
                        }
                        Text(status, style = MaterialTheme.typography.titleSmall)
                    }
                }
                when {
                    featured != null -> item {
                        FeaturedDose(
                            title = if (featured.time < minute) "Overdue" else "Due now",
                            time = featured.time.format(timeFormat),
                            medicine = featured.medicine.name,
                            dosage = featured.medicine.dosage,
                            markTaken = { markTaken(featured) }
                        )
                    }
                    next != null -> item {
                        FeaturedDose(
                            title = "Next scheduled dose",
                            time = next.reminder.at.format(timeFormat),
                            day = reminderDayLabel(next.reminder.at.toLocalDate(), date),
                            medicine = next.medicine.name,
                            dosage = next.medicine.dosage,
                            markTaken = nextToday?.let { dose -> { markTaken(dose) } },
                            showPrimaryAction = false
                        )
                    }
                    !state.hasMedicines -> item {
                        Button(onClick = onAddMedicine) { Text("Add medicine") }
                    }
                }
                items(others, key = { "${it.medicine.id}-${it.date}-${it.time}" }) { dose ->
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (dose.taken) Icon(Icons.Default.Check, contentDescription = null)
                            Column(Modifier.weight(1f)) {
                                Text(dose.medicine.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${dose.time.format(timeFormat)} · ${dose.medicine.dosage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (dose.taken) {
                                Text("Taken", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            } else {
                                TextButton(onClick = { markTaken(dose) }) { Text("Mark taken") }
                            }
                        }
                    }
                }
                item {
                    Column(Modifier.padding(top = 14.dp)) { WeekDoseLog(state.week, today = date) }
                }
                if (!state.hasProfile) {
                    item { TextButton(onClick = onSetUpProfile) { Text("Set up your profile") } }
                }
            }
        }
    }
}

@Composable
private fun FeaturedDose(
    title: String,
    time: String,
    medicine: String,
    dosage: String,
    day: String? = null,
    markTaken: (() -> Unit)? = null,
    showPrimaryAction: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer
        )
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(22.dp))
            }
            Text(time, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            if (day != null) {
                Text(day, style = MaterialTheme.typography.titleSmall)
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.onPrimaryContainer.copy(alpha = .25f))
            }
            Text(medicine, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(dosage, style = MaterialTheme.typography.bodyMedium)
            if (markTaken != null) {
                if (showPrimaryAction) {
                    Button(onClick = markTaken, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Mark taken")
                    }
                } else {
                    OutlinedButton(
                        onClick = markTaken,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onPrimaryContainer),
                        border = BorderStroke(1.dp, colors.onPrimaryContainer.copy(alpha = .75f))
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Mark taken")
                    }
                }
            }
        }
    }
}
