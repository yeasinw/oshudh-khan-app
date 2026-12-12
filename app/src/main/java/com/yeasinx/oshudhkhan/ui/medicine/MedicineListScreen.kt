package com.yeasinx.oshudhkhan.ui.medicine

import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.ui.reminderClock
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun MedicineListScreen(
    viewModel: MedicineViewModel,
    bottomPadding: Dp,
    onEditMedicine: (Medicine) -> Unit
) {
    val medicines by viewModel.medicine.collectAsState()
    val now by remember { reminderClock() }.collectAsState(initial = ZonedDateTime.now())
    val today = now.toLocalDate()
    val sections = remember(medicines, today) { medicines.toMedicineSections(today) }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    var medicineToDeleteId by rememberSaveable { mutableStateOf<Int?>(null) }
    val colors = MaterialTheme.colorScheme
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val locale = Locale.getDefault()
    val timeFormat = remember(is24Hour, locale) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
    }

    Scaffold(containerColor = colors.surface) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "My Medicines",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (medicines.isNotEmpty()) {
                        Text(
                            buildString {
                                append("${sections.active.size} active · ${sections.paused.size} paused")
                                if (sections.ended.isNotEmpty()) append(" · ${sections.ended.size} ended")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            if (medicines.isEmpty()) {
                item(key = "empty") {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer)
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MedicalServices, contentDescription = null, tint = colors.primary)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("No medicines yet", style = MaterialTheme.typography.titleMedium)
                                Text("Tap + below to add your first medicine.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else {
                val groups = listOf(
                    "Active" to sections.active, "Paused" to sections.paused, "Ended" to sections.ended
                )
                groups.forEach { (label, group) ->
                    if (group.isNotEmpty()) {
                        item(key = "group-$label") {
                            Text(
                                label,
                                modifier = Modifier.padding(top = 10.dp).semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        items(group, key = { it.id }) { medicine ->
                            val durationEnd = medicine.reminderDuration?.endDate
                            val ended = durationEnd?.isBefore(today) == true
                            val schedule = when {
                                ended -> "Reminders ended ${durationEnd.format(dateFormat)}"
                                durationEnd != null -> "${scheduleText(medicine, timeFormat)} · Through ${durationEnd.format(dateFormat)}"
                                else -> scheduleText(medicine, timeFormat)
                            }
                            MedicineCard(
                                medicine = medicine,
                                schedule = schedule,
                                ended = ended,
                                onToggleActive = viewModel::toggleActive,
                                onEdit = onEditMedicine,
                                onDelete = { medicineToDeleteId = it.id }
                            )
                        }
                    }
                }
            }
        }
    }

    medicines.firstOrNull { it.id == medicineToDeleteId }?.let { medicine ->
        AlertDialog(
            onDismissRequest = { medicineToDeleteId = null },
            title = { Text("Delete medicine?") },
            text = { Text("Delete “${medicine.name}”? Its reminders will be cancelled.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMedicine(medicine)
                        medicineToDeleteId = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { medicineToDeleteId = null }) { Text("Cancel") }
            }
        )
    }
}
