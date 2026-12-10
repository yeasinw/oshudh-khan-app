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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
internal fun DoseSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
internal fun DoseListCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(content = content)
    }
}

@Composable
internal fun PendingDoseRow(
    dose: TodayDose,
    timeFormat: DateTimeFormatter,
    filledAction: Boolean,
    onMarkTaken: ((TodayDose) -> Unit)?
) {
    val action: (@Composable () -> Unit)? = onMarkTaken?.let { mark ->
        {
            if (filledAction) {
                Button(onClick = { mark(dose) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Mark taken")
                }
            } else {
                OutlinedButton(onClick = { mark(dose) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("Mark taken")
                }
            }
        }
    }
    DashboardDoseRow(
        name = dose.medicine.name,
        detail = doseDetail(dose.time.format(timeFormat), dose.medicine.dosage),
        action = action
    )
}

internal fun doseDetail(time: String, dosage: String): String =
    if (dosage.isBlank()) time else "$time · $dosage"

@Composable
internal fun DashboardDoseRow(
    name: String,
    detail: String,
    action: (@Composable () -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val row = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 8.dp)
    if (action != null && LocalDensity.current.fontScale > 1.4f) {
        Column(row, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
            action()
        }
    } else {
        Row(
            row,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
            action?.invoke()
        }
    }
}

@Composable
internal fun TakenLabel() {
    val tint = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Default.Check, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text("Taken", style = MaterialTheme.typography.labelLarge, color = tint)
    }
}
