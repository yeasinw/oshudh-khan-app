package com.yeasinx.oshudhkhan.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.ui.reminderTimeFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayDosesScreen(viewModel: HomeViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val groups = groupTodayDoses(state.today, state.now.toLocalTime())
    val timeFormat = reminderTimeFormat()
    val snackbar = remember { SnackbarHostState() }
    val markTaken = rememberMarkTaken(viewModel, snackbar)
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Today’s doses", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        state.now.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!state.isLoading) {
                        Text(
                            "${groups.taken.size} taken · ${groups.due.size + groups.upcoming.size} remaining",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
            when {
                state.isLoading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                state.today.isEmpty() -> item { Text("No doses scheduled today.", color = colors.onSurfaceVariant) }
                else -> {
                    for ((title, doses) in listOf("Due" to groups.due, "Upcoming" to groups.upcoming, "Taken" to groups.taken)) {
                        if (doses.isEmpty()) continue
                        item(key = title) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                DoseRows(doses, timeFormat, markTaken)
                            }
                        }
                    }
                }
            }
        }
    }
}
