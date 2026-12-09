package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

@Composable
internal fun rememberMarkTaken(viewModel: HomeViewModel, snackbar: SnackbarHostState): (TodayDose) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(viewModel, snackbar, scope) {
        { dose ->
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
    }
}

@Composable
internal fun DoseRows(
    doses: List<TodayDose>,
    timeFormat: DateTimeFormatter,
    onMarkTaken: (TodayDose) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            doses.forEachIndexed { index, dose ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(dose.medicine.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${dose.time.format(timeFormat)} · ${dose.medicine.dosage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    if (dose.taken) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Text("Taken", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onMarkTaken(dose) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("Mark taken") }
                    }
                }
            }
        }
    }
}
