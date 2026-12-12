package com.yeasinx.oshudhkhan.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

@Composable
internal fun HomeUpdateBanner(version: AppVersion, onView: () -> Unit, onLater: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerLow) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onView)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Download, contentDescription = null, tint = colors.primary)
                Column {
                    Text("Update available", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text("View update · v$version", style = MaterialTheme.typography.bodySmall, color = colors.primary)
                }
            }
            TextButton(onClick = onLater, modifier = Modifier.heightIn(min = 48.dp)) { Text("Later") }
        }
    }
}

@Composable
internal fun ProfileUpdatesRow(available: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Download, contentDescription = null, tint = colors.primary)
            Column(Modifier.weight(1f)) {
                Text("App updates", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    if (available) "Update available" else "Check for updates",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppUpdatesScreen(viewModel: AppUpdateViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    var sourceNeeded by remember { mutableStateOf(!canInstall(context)) }
    var handoffFailed by remember { mutableStateOf(false) }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        sourceNeeded = !canInstall(context)
    }

    fun offerInstall(apk: File, automatic: Boolean) {
        if (!apk.isFile) {
            viewModel.missingApk()
            return
        }
        handoffFailed = false
        if (!canInstall(context)) {
            sourceNeeded = true
            if (!automatic) {
                try {
                    settings.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                } catch (_: ActivityNotFoundException) {
                    handoffFailed = true
                } catch (_: SecurityException) {
                    handoffFailed = true
                }
            }
            return
        }
        sourceNeeded = false
        handoffFailed = !openInstaller(context, apk)
    }

    LaunchedEffect(Unit) { viewModel.check() }
    LaunchedEffect(state.download, lifecycleState) {
        val ready = state.download as? UpdateDownload.Ready ?: return@LaunchedEffect
        if (ready.offerInstaller && lifecycleState == Lifecycle.State.RESUMED) {
            viewModel.consumeInstallerOffer()
            offerInstall(ready.apk, automatic = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App updates", Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val release = state.release
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    VersionRow("Installed version", state.installed?.toString() ?: "Unknown")
                    if (release != null) {
                        HorizontalDivider()
                        VersionRow("Available version", release.version.toString())
                    }
                }
            }
            if (state.checking) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Checking for updates…", style = MaterialTheme.typography.bodyMedium)
            } else if (state.checkFailed) {
                Text("Couldn’t check for updates. Check your connection and try again.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { viewModel.check(manual = true) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Try again")
                }
            }

            when (val download = state.download) {
                is UpdateDownload.Progress -> {
                    UpdateHeading("Downloading update…")
                    LinearProgressIndicator(progress = { download.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("${download.percent}%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.End))
                    OutlinedButton(onClick = viewModel::cancelDownload, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel download")
                    }
                }
                UpdateDownload.Cancelling -> Text("Cancelling download…")
                is UpdateDownload.Ready -> {
                    UpdateHeading("Download complete", checked = true)
                    Text(
                        if (sourceNeeded) "Allow installs from Oshudh Khan in Android settings, then return to install the update."
                        else "Android will ask you to confirm the update.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = { offerInstall(download.apk, automatic = false) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (sourceNeeded) "Allow installs" else "Install update")
                    }
                    TextButton(onClick = {
                        handoffFailed = false
                        viewModel.discardDownload()
                    }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Not now") }
                    if (handoffFailed) Text("Couldn’t open Android’s installer. Try the official release instead.")
                }
                UpdateDownload.Failed -> {
                    UpdateHeading("Update couldn’t be downloaded or verified")
                    Text("No changes were made to your app.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = viewModel::download, enabled = !state.checking, modifier = Modifier.fillMaxWidth()) {
                        Text("Try downloading again")
                    }
                }
                UpdateDownload.Idle -> if (release != null) {
                    UpdateHeading("Update available")
                    Text("Download the new version of Oshudh Khan.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = viewModel::download, enabled = !state.checking, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download update")
                    }
                    Text(
                        "From the official GitHub release",
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (!state.checking && !state.checkFailed) {
                    if (state.installed == null) {
                        Text("This build doesn’t support in-app updates.")
                    } else {
                        if (state.checked) UpdateHeading("You’re up to date", checked = true)
                        OutlinedButton(onClick = { viewModel.check(manual = true) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Check for updates")
                        }
                    }
                }
            }
            if (state.installed == null || state.checkFailed || handoffFailed || state.download == UpdateDownload.Failed) {
                TextButton(onClick = { openOfficialRelease(context) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Open GitHub releases")
                }
            }
        }
    }
}

@Composable
private fun VersionRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun UpdateHeading(text: String, checked: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (checked) Icons.Default.CheckCircle else Icons.Default.Download,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun canInstall(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

@Suppress("DEPRECATION")
private fun openInstaller(context: Context, apk: File): Boolean = try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.app-updates", apk)
    context.startActivity(Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
        data = uri
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    })
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
} catch (_: IllegalArgumentException) {
    false
}

private fun openOfficialRelease(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASE_PAGE)))
    } catch (_: ActivityNotFoundException) {
        // No browser is available; the update screen remains usable.
    }
}
