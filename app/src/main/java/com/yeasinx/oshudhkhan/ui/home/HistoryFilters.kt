package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private fun doseLabel(count: Int) = if (count == 1) "1 dose" else "$count doses"

@Composable
internal fun HistoryFilters(
    query: String,
    onQueryChange: (String) -> Unit,
    range: HistoryRange?,
    count: Int,
    onPickDates: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            singleLine = true,
            placeholder = { Text("Search by medicine name") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear medicine name")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerHigh,
                unfocusedContainerColor = colors.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = range != null,
                onClick = onPickDates,
                label = { Text(range?.label() ?: "All time") },
                leadingIcon = {
                    Icon(Icons.Default.CalendarToday, contentDescription = "Date range", Modifier.size(18.dp))
                },
                trailingIcon = {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, Modifier.size(18.dp))
                }
            )
            Text(doseLabel(count), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryDateSheet(
    today: LocalDate,
    range: HistoryRange?,
    named: DoseDays,
    onDismiss: () -> Unit,
    onApply: (HistoryRange?) -> Unit
) {
    val lastDay = today.pickerMillis()
    val allowed = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= lastDay
        }
    }
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = range?.start?.pickerMillis(),
        initialSelectedEndDateMillis = range?.end?.pickerMillis(),
        initialDisplayedMonthMillis = (range?.start ?: today).pickerMillis(),
        yearRange = 1900..today.year,
        selectableDates = allowed
    )
    val start = picker.selectedStartDateMillis?.pickerDay()
    val end = picker.selectedEndDateMillis?.pickerDay()
    // A single tap can be applied as a one-day filter.
    val draft = start?.let { HistoryRange(it, end ?: it) }
    val count = remember(named, draft) { named.inRange(draft).doseCount }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Date range",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            val month = picker.displayedMonthMillis.pickerDay()
            IconButton(
                enabled = month.minusMonths(1).year in picker.yearRange,
                onClick = { picker.displayedMonthMillis = month.minusMonths(1).pickerMillis() }
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            IconButton(
                enabled = month.plusMonths(1) <= today,
                onClick = { picker.displayedMonthMillis = month.plusMonths(1).pickerMillis() }
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (length in listOf(0L, 7L, 30L)) {
                val preset = if (length == 0L) null else HistoryRange.lastDays(today, length)
                FilterChip(
                    selected = draft == preset,
                    onClick = {
                        picker.setSelection(preset?.start?.pickerMillis(), preset?.end?.pickerMillis())
                        picker.displayedMonthMillis = (preset?.start ?: today).pickerMillis()
                    },
                    label = { Text(if (preset == null) "All time" else "Last $length days") }
                )
            }
        }
        DateRangePicker(
            state = picker,
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 400.dp),
            title = null,
            headline = null,
            showModeToggle = false
        )
        HorizontalDivider()
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(draft?.label() ?: "All time", style = MaterialTheme.typography.titleMedium)
            if (draft != null) {
                Text(
                    if (draft.dayCount == 1L) "1 day selected" else "${draft.dayCount} days selected",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(onClick = { onApply(draft) }) { Text("Show ${doseLabel(count)}") }
            }
        }
    }
}
