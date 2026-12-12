package com.yeasinx.oshudhkhan.ui.medicine

import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.data.DoseSchedule
import com.yeasinx.oshudhkhan.data.local.FrequencyType
import com.yeasinx.oshudhkhan.data.local.Medicine
import com.yeasinx.oshudhkhan.data.local.ReminderDuration
import com.yeasinx.oshudhkhan.data.local.ReminderDurationUnit
import com.yeasinx.oshudhkhan.data.validateReminderTimes
import com.yeasinx.oshudhkhan.ui.reminderClock
import com.yeasinx.oshudhkhan.ui.reminderDayLabel
import com.yeasinx.oshudhkhan.ui.reminderTimeFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.ZonedDateTime

private const val MAX_TIMES_PER_DAY = 4
private const val DEFAULT_INTERVAL_DAYS = "2"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMedicineScreen(viewModel: MedicineViewModel, medicineId: Int?, onNavigateBack: () -> Unit) {
    val isEditing = medicineId != null
    val nameField = key(medicineId) { rememberTextFieldState() }
    val doseField = key(medicineId) { rememberTextFieldState() }
    val name = nameField.text.toString()
    val dosage = doseField.text.toString()
    var limited by rememberSaveable(medicineId) { mutableStateOf(false) }
    var durationAmount by rememberSaveable(medicineId) { mutableStateOf("7") }
    var durationUnit by rememberSaveable(medicineId) { mutableStateOf(ReminderDurationUnit.DAYS) }
    var daily by rememberSaveable(medicineId) { mutableStateOf(true) }
    var intervalInput by rememberSaveable(medicineId) { mutableStateOf(DEFAULT_INTERVAL_DAYS) }
    var dailySlots by rememberSaveable(medicineId) { mutableStateOf(arrayListOf("")) }
    var intervalSlot by rememberSaveable(medicineId) { mutableStateOf("") }
    var initialized by rememberSaveable(medicineId) { mutableStateOf(false) }
    var editingTime by rememberSaveable(medicineId) { mutableStateOf<Int?>(null) }
    var original by remember(medicineId) { mutableStateOf<Medicine?>(null) }

    val now by remember { reminderClock() }.collectAsState(initial = ZonedDateTime.now())
    val timeFormat = reminderTimeFormat()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(medicineId) {
        if (medicineId == null) return@LaunchedEffect
        val medicine = viewModel.getMedicine(medicineId) ?: return@LaunchedEffect
        original = medicine
        if (!initialized) {
            nameField.setTextAndPlaceCursorAtEnd(medicine.name)
            doseField.setTextAndPlaceCursorAtEnd(medicine.dosage)
            medicine.reminderDuration?.let {
                limited = true
                durationAmount = it.amount.toString()
                durationUnit = it.unit
            }
            daily = medicine.frequencyType == FrequencyType.DAILY
            intervalInput = if (daily) DEFAULT_INTERVAL_DAYS else medicine.intervalDays.toString()
            val times = medicine.reminderTimes.split(",").map(String::trim)
            // Keep separate drafts so changing the repeat mode never discards entered times.
            dailySlots = ArrayList(if (daily) times else times.take(1))
            intervalSlot = times.firstOrNull().orEmpty()
            initialized = true
        }
    }

    val slots = if (daily) dailySlots else listOf(intervalSlot)
    val validation = validateReminderTimes(slots)
    val interval = if (daily) 1 else parseIntervalDays(intervalInput)
    val amount = durationAmount.toIntOrNull()?.takeIf { it in 1..durationUnit.maxAmount }

    fun durationStartingToday(today: LocalDate): ReminderDuration? {
        if (!limited) return null
        return ReminderDuration(
            // Ordinary edits cannot move an existing cutoff. Newly limited courses start today.
            startEpochDay = original?.reminderDuration?.startEpochDay ?: today.toEpochDay(),
            amount = amount ?: return null,
            unit = durationUnit
        )
    }

    val duration = durationStartingToday(now.toLocalDate())
    val canSave = name.isNotBlank() && dosage.isNotBlank() &&
        validation.isValid && interval != null && (!limited || duration != null) &&
        (!isEditing || original != null)

    fun makeMedicine(at: ZonedDateTime): Medicine? {
        if (!validation.isValid || (isEditing && original == null)) return null
        val frequency = if (daily) FrequencyType.DAILY else FrequencyType.EVERY_N_DAYS
        val times = validation.times.joinToString(",")
        val days = interval ?: return null
        val savedDuration = durationStartingToday(at.toLocalDate())
        if (limited && savedDuration == null) return null
        return original?.copy(
            name = name.trim(), dosage = dosage.trim(), frequencyType = frequency,
            timesPerDay = validation.times.size, intervalDays = days, reminderTimes = times,
            reminderDuration = savedDuration
        ) ?: Medicine(
            name = name.trim(), dosage = dosage.trim(), frequencyType = frequency,
            timesPerDay = validation.times.size, intervalDays = days, reminderTimes = times,
            createdAt = at.toInstant().toEpochMilli(), reminderDuration = savedDuration
        )
    }

    val preview = makeMedicine(now)?.let { DoseSchedule.nextReminder(it, now) }
    val previewLabel = when {
        interval == null -> "Enter a valid repeat interval."
        validation.duplicateIndices.isNotEmpty() -> "Choose a different time for each reminder."
        !validation.isValid -> "Set a time for each reminder."
        limited && duration == null -> "Enter a valid duration."
        duration?.endDate?.isBefore(now.toLocalDate()) == true -> "Reminders ended."
        original?.isActive == false -> "Reminders are paused."
        preview != null ->
            "${reminderDayLabel(preview.at.toLocalDate(), now.toLocalDate())} at ${preview.at.format(timeFormat)}"
        limited && canSave -> "No reminder before the end date."
        else -> "No scheduled reminder."
    }

    Scaffold(
        containerColor = colors.surface,
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Edit Medicine" else "Add Medicine", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Medicine")
                OutlinedTextField(
                    state = nameField,
                    label = { Text("Medicine name") },
                    labelPosition = TextFieldLabelPosition.Attached(alwaysMinimize = true),
                    placeholder = { Text("e.g., Napa") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    state = doseField,
                    label = { Text("Dose per reminder") },
                    labelPosition = TextFieldLabelPosition.Attached(alwaysMinimize = true),
                    placeholder = { Text("e.g., 1 tablet or 250 mg") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("Schedule")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val selectedColors = SegmentedButtonDefaults.colors(
                        activeContainerColor = colors.primaryContainer,
                        activeContentColor = colors.onPrimaryContainer,
                        inactiveContainerColor = colors.surfaceContainer
                    )
                    SegmentedButton(
                        selected = daily,
                        onClick = {
                            if (!daily && dailySlots.all { it.isEmpty() } && intervalSlot.isNotEmpty()) {
                                dailySlots = arrayListOf(intervalSlot)
                            }
                            daily = true
                        },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        colors = selectedColors,
                        label = { Text("Daily") }
                    )
                    SegmentedButton(
                        selected = !daily,
                        onClick = {
                            if (daily && intervalSlot.isEmpty()) intervalSlot = dailySlots.firstOrNull().orEmpty()
                            daily = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        colors = selectedColors,
                        label = { Text("Custom interval") }
                    )
                }
                if (!daily) {
                    OutlinedTextField(
                        value = intervalInput,
                        onValueChange = { intervalInput = it },
                        label = { Text("Repeat interval (days)") },
                        supportingText = {
                            Text(if (interval == null) "Enter a whole number of days (at least 2)." else "For example, 30 for every 30 days.")
                        },
                        isError = interval == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("Reminder times")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer)
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        slots.forEachIndexed { index, slot ->
                            val isDuplicate = index in validation.duplicateIndices
                            val time = runCatching { LocalTime.parse(slot).format(timeFormat) }.getOrNull()
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Reminder ${index + 1}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(
                                    onClick = { editingTime = index },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (isDuplicate) colors.error else colors.onSurface
                                    )
                                ) { Text(time ?: "Choose time") }
                                if (daily && slots.size > 1) {
                                    IconButton(onClick = { dailySlots = ArrayList(dailySlots).also { it.removeAt(index) } }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Remove reminder ${index + 1}")
                                    }
                                }
                            }
                            if (isDuplicate) {
                                Text("This time is already used.", color = colors.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (daily && slots.size < MAX_TIMES_PER_DAY) {
                            HorizontalDivider(Modifier.padding(top = 4.dp))
                            TextButton(onClick = { dailySlots = ArrayList(dailySlots + "") }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(7.dp))
                                Text("Add time")
                            }
                        }
                    }
                }
            }
            ReminderDurationFields(
                limited = limited,
                onLimitedChange = { limited = it },
                amount = durationAmount,
                onAmountChange = { durationAmount = it },
                unit = durationUnit,
                onUnitChange = { durationUnit = it },
                duration = duration
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(19.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (preview == null) colors.surfaceContainer else colors.primaryContainer,
                    contentColor = if (preview == null) colors.onSurface else colors.onPrimaryContainer
                )
            ) {
                Row(
                    Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Next reminder", style = MaterialTheme.typography.labelLarge)
                        Text(previewLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Button(
                onClick = {
                    if (canSave) {
                        val saved = makeMedicine(ZonedDateTime.now())
                        if (saved != null) {
                            val existing = original
                            if (existing != null) viewModel.updateMedicine(existing, saved)
                            else viewModel.addMedicine(saved)
                            onNavigateBack()
                        }
                    }
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(if (isEditing) "Save changes" else "Save medicine")
            }
        }
    }

    editingTime?.let { index ->
        val current = slots.getOrNull(index)?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
        val picker = rememberTimePickerState(
            initialHour = current?.hour ?: 8,
            initialMinute = current?.minute ?: 0,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { editingTime = null },
            title = { Text("Select time") },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(picker) } },
            confirmButton = {
                TextButton(onClick = {
                    val time = LocalTime.of(picker.hour, picker.minute).toString()
                    if (daily && index in dailySlots.indices) {
                        dailySlots = ArrayList(dailySlots).also { it[index] = time }
                    } else if (!daily) {
                        intervalSlot = time
                    }
                    editingTime = null
                }) { Text("Set time") }
            },
            dismissButton = { TextButton(onClick = { editingTime = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun ReminderDurationFields(
    limited: Boolean,
    onLimitedChange: (Boolean) -> Unit,
    amount: String,
    onAmountChange: (String) -> Unit,
    unit: ReminderDurationUnit,
    onUnitChange: (ReminderDurationUnit) -> Unit,
    duration: ReminderDuration?
) {
    val colors = MaterialTheme.colorScheme
    val amountField: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedTextField(
            value = amount,
            onValueChange = onAmountChange,
            label = { Text("Duration") },
            singleLine = true,
            isError = duration == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = modifier
        )
    }
    val unitField: @Composable (Modifier) -> Unit = { modifier ->
        ReminderMenu("Unit", unit, ReminderDurationUnit.entries, { it.label }, onUnitChange, modifier)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReminderMenu(
            label = "Reminders end",
            choice = limited,
            options = listOf(false, true),
            labelFor = { if (it) "After a duration" else "No end date" },
            onChoose = onLimitedChange,
            modifier = Modifier.fillMaxWidth()
        )
        if (limited) {
            if (LocalDensity.current.fontScale >= 1.4f) {
                amountField(Modifier.fillMaxWidth())
                unitField(Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    amountField(Modifier.weight(1f))
                    unitField(Modifier.weight(1f))
                }
            }
        }
        val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
        val hint = when {
            !limited -> "Continues until you turn reminders off."
            duration == null -> "Enter a whole number from 1 to ${unit.maxAmount}."
            else -> "Starts ${duration.startDate.format(formatter)} · Reminders through ${duration.endDate.format(formatter)}"
        }
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = if (limited && duration == null) colors.error else colors.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ReminderMenu(
    label: String,
    choice: T,
    options: List<T>,
    labelFor: (T) -> String,
    onChoose: (T) -> Unit,
    modifier: Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = labelFor(choice),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(labelFor(option)) }, onClick = {
                    onChoose(option)
                    expanded = false
                })
            }
        }
    }
}
