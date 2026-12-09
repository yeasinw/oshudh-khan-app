package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.ui.reminderDayLabel
import com.yeasinx.oshudhkhan.ui.reminderTimeFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    bottomPadding: Dp,
    onSetUpProfile: () -> Unit,
    onAddMedicine: () -> Unit,
    onSeeAllDoses: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val timeFormat = reminderTimeFormat()
    val snackbar = remember { SnackbarHostState() }
    val markTaken = rememberMarkTaken(viewModel, snackbar)

    val date = state.now.toLocalDate()
    val minute = state.now.toLocalTime().truncatedTo(ChronoUnit.MINUTES)
    val groups = groupTodayDoses(state.today, minute)
    val preview = groups.toHomePreview(state.next)
    val due = groups.due
    val featured = preview.featuredDue
    val next = preview.next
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
                        CompactNextDose(
                            time = next.reminder.at.format(timeFormat),
                            day = reminderDayLabel(next.reminder.at.toLocalDate(), date),
                            medicine = next.medicine.name,
                            dosage = next.medicine.dosage,
                            markTaken = preview.nextToday?.let { dose -> { markTaken(dose) } }
                        )
                    }
                    !state.hasMedicines -> item {
                        Button(onClick = onAddMedicine) { Text("Add medicine") }
                    }
                }
                if (preview.otherDue.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DoseSectionHeader(
                                title = "Also due",
                                allCount = state.today.size.takeIf { preview.showAllDoses },
                                onSeeAll = onSeeAllDoses
                            )
                            DoseRows(preview.otherDue, timeFormat, markTaken)
                        }
                    }
                }
                if (preview.later.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DoseSectionHeader(
                                title = "Later today",
                                allCount = state.today.size.takeIf { preview.showAllDoses && preview.otherDue.isEmpty() },
                                onSeeAll = onSeeAllDoses
                            )
                            DoseRows(preview.later, timeFormat, markTaken)
                        }
                    }
                }
                if (preview.showAllDoses && preview.otherDue.isEmpty() && preview.later.isEmpty()) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            SeeAllDosesButton(state.today.size, onSeeAllDoses)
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
    markTaken: () -> Unit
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
            Text(medicine, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(dosage, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = markTaken, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text("Mark taken")
            }
        }
    }
}

@Composable
private fun CompactNextDose(
    time: String,
    day: String,
    medicine: String,
    dosage: String,
    markTaken: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Next dose", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surfaceContainer,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(.58f)) {
                        Text(medicine, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(dosage, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Column(Modifier.weight(.42f), horizontalAlignment = Alignment.End) {
                        Text(time, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
                        Text(day, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.End)
                    }
                }
                if (markTaken != null) {
                    OutlinedButton(onClick = markTaken) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Mark taken")
                    }
                }
            }
        }
    }
}

@Composable
private fun DoseSectionHeader(title: String, allCount: Int?, onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (allCount != null) SeeAllDosesButton(allCount, onSeeAll)
    }
}

@Composable
private fun SeeAllDosesButton(count: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(start = 8.dp, end = 0.dp)) {
        Text(if (count == 1) "See today’s dose" else "See all $count doses")
        Spacer(Modifier.width(2.dp))
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}
