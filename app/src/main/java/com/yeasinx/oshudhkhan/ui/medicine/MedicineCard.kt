package com.yeasinx.oshudhkhan.ui.medicine

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.data.local.Medicine

@Composable
fun MedicineCard(
    medicine: Medicine,
    schedule: String,
    ended: Boolean,
    onToggleActive: (Medicine) -> Unit,
    onEdit: (Medicine) -> Unit,
    onDelete: (Medicine) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val active = medicine.isActive && !ended

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (active) colors.surfaceContainer else colors.surfaceContainerLow,
            contentColor = colors.onSurface
        )
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 5.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) colors.primaryContainer else colors.surfaceContainerHighest,
                    contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                ) {
                    Icon(
                        Icons.Default.Medication,
                        contentDescription = null,
                        modifier = Modifier.padding(9.dp).size(22.dp)
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(medicine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        medicine.dosage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Options for ${medicine.name}")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit medicine") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onEdit(medicine)
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Delete medicine", color = colors.error) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = colors.error) },
                            onClick = {
                                menuOpen = false
                                onDelete(medicine)
                            }
                        )
                    }
                }
            }

            HorizontalDivider(Modifier.padding(top = 6.dp), color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.weight(1f).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = colors.onSurfaceVariant
                    )
                    Text(schedule, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                if (!ended) {
                    Text(
                        if (active) "On" else "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) colors.primary else colors.onSurfaceVariant
                    )
                    Switch(
                        checked = active,
                        onCheckedChange = { onToggleActive(medicine) },
                        modifier = Modifier.semantics {
                            contentDescription = "Reminders for ${medicine.name}"
                            stateDescription = if (active) "On" else "Paused"
                        }
                    )
                }
            }
        }
    }
}
