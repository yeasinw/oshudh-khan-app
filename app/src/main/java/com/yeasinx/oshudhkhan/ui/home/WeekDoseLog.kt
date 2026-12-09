package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun WeekDoseLog(days: List<DaySummary>, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Last 7 days", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                days.forEach { day ->
                    val tracked = day.taken > 0
                    val label = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    val shape = RoundedCornerShape(8.dp)
                    Column(
                        modifier = Modifier.weight(1f).clearAndSetSemantics {
                            val dayLabel = if (day.date == today) "$label, today" else label
                            val logged = when (day.taken) {
                                0 -> "no doses logged"
                                1 -> "one dose logged"
                                else -> "${day.taken} doses logged"
                            }
                            contentDescription = "$dayLabel: $logged"
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (day.date == today) FontWeight.Bold else FontWeight.Normal
                        )
                        Box(
                            Modifier.size(28.dp)
                                .background(if (tracked) colors.primaryContainer else colors.surfaceContainer, shape)
                                .then(if (day.date == today) Modifier.border(1.dp, colors.primary, shape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (tracked) Icons.Default.Check else Icons.Default.Remove,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = if (tracked) colors.onPrimaryContainer else colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
            Text("Logged", style = MaterialTheme.typography.labelSmall)
            Icon(Icons.Default.Remove, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(15.dp))
            Text("No log", style = MaterialTheme.typography.labelSmall)
        }
    }
}
