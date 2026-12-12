package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.ui.reminderTimeFormat
import com.yeasinx.oshudhkhan.update.AppVersion
import com.yeasinx.oshudhkhan.update.HomeUpdateBanner
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    bottomPadding: Dp,
    snackbar: SnackbarHostState,
    onMarkTaken: (TodayDose) -> Unit,
    onSetUpProfile: () -> Unit,
    onAddMedicine: () -> Unit,
    updateVersion: AppVersion?,
    onViewUpdate: () -> Unit,
    onLaterUpdate: (AppVersion) -> Unit,
    onToday: () -> Unit,
    onScheduled: () -> Unit,
    onCompleted: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val showNotice by viewModel.showWhatsNew.collectAsState()
    var showNoticeSheet by rememberSaveable { mutableStateOf(false) }
    val timeFormat = reminderTimeFormat()
    val date = state.now.toLocalDate()
    val minute = state.now.toLocalTime().truncatedTo(ChronoUnit.MINUTES)
    val groups = groupTodayDoses(state.today, minute)
    val quick = groups.quickDose
    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.surface,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = bottomPadding)) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = state.greeting,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            if (state.isLoading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else {
                item {
                    DoseTiles(
                        remaining = groups.remainingCount,
                        scheduled = state.scheduled.values.sumOf { it.size },
                        completed = state.completed.values.sumOf { it.size },
                        onToday = onToday,
                        onScheduled = onScheduled,
                        onCompleted = onCompleted
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        when {
                            quick != null -> {
                                val isDue = groups.due.isNotEmpty()
                                val title = when {
                                    !isDue -> "Next dose"
                                    quick.time < minute -> "Overdue"
                                    else -> "Due now"
                                }
                                DoseSection(title) {
                                    DoseListCard {
                                        PendingDoseRow(
                                            dose = quick,
                                            timeFormat = timeFormat,
                                            filledAction = isDue,
                                            onMarkTaken = onMarkTaken.takeIf { isDue }
                                        )
                                    }
                                }
                            }
                            !state.hasMedicines -> {
                                DoseSection("No medicines yet") {
                                    Button(onClick = onAddMedicine) { Text("Add medicine") }
                                }
                            }
                            else -> {
                                Text(
                                    when {
                                        !state.hasActiveMedicines -> "No active reminders"
                                        state.today.isNotEmpty() -> "All doses logged for today"
                                        else -> "Nothing due today"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        if (updateVersion != null) {
                            HomeUpdateBanner(updateVersion, onViewUpdate, onLater = { onLaterUpdate(updateVersion) })
                        }
                    }
                }
                if (showNotice) {
                    item(key = "whats-new") {
                        WhatsNewRow(
                            onOpen = { showNoticeSheet = true },
                            onDismiss = viewModel::dismissWhatsNew
                        )
                    }
                }
                item { WeekDoseLog(state.week, today = date) }
                if (!state.hasProfile) {
                    item { TextButton(onClick = onSetUpProfile) { Text("Set up your profile") } }
                }
            }
        }
    }

    if (showNotice && showNoticeSheet) {
        ReminderEndDatesSheet(
            onClose = { showNoticeSheet = false },
            onDismissNotice = {
                showNoticeSheet = false
                viewModel.dismissWhatsNew()
            }
        )
    }
}

private data class Tile(
    val label: String,
    val count: Int,
    val period: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun DoseTiles(
    remaining: Int,
    scheduled: Int,
    completed: Int,
    onToday: () -> Unit,
    onScheduled: () -> Unit,
    onCompleted: () -> Unit
) {
    val tiles = listOf(
        Tile("Today", remaining, "Remaining", Icons.Default.CalendarToday, onToday),
        Tile("Scheduled", scheduled, "Next 7 days", Icons.Default.Schedule, onScheduled),
        Tile("Completed", completed, "Last 7 days", Icons.Default.CheckCircle, onCompleted)
    )
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 292.dp || fontScale > 1.25f) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.forEachIndexed { index, tile ->
                    DoseTile(tile, highlighted = index == 0, modifier = Modifier.fillMaxWidth())
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tiles.forEachIndexed { index, tile ->
                    DoseTile(tile, highlighted = index == 0, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun DoseTile(tile: Tile, highlighted: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val foreground = if (highlighted) colors.onPrimaryContainer else colors.onSurface
    Surface(
        onClick = tile.onClick,
        modifier = modifier.heightIn(min = 98.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) colors.primaryContainer else colors.surfaceContainer,
        contentColor = foreground,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(tile.icon, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    tile.count.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(tile.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(
                tile.period,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) foreground else colors.onSurfaceVariant
            )
        }
    }
}
