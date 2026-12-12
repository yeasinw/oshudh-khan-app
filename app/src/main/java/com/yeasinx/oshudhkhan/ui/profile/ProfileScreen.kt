package com.yeasinx.oshudhkhan.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yeasinx.oshudhkhan.data.UserProfile
import com.yeasinx.oshudhkhan.ui.auth.AuthViewModel
import com.yeasinx.oshudhkhan.update.ProfileUpdatesRow

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    authViewModel: AuthViewModel,
    bottomPadding: Dp,
    onSignIn: () -> Unit,
    hasAvailableUpdate: Boolean,
    onAppUpdates: () -> Unit
) {
    val profile by viewModel.profile.collectAsState()
    val accountEmail by authViewModel.accountEmail.collectAsState()
    var confirmSignOut by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var errors by remember { mutableStateOf(ProfileErrors()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        // MainActivity already includes the floating bar and system navigation in bottomPadding.
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = bottomPadding)
        ) {
            Text(
                "Profile",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(24.dp))
            if (editing) {
                ProfileEditor(
                    name = name,
                    age = age,
                    email = email,
                    errors = errors,
                    onNameChange = { name = it },
                    onAgeChange = { input -> age = input.filter { it.isDigit() }.take(3) },
                    onEmailChange = { email = it },
                    onSave = {
                        errors = viewModel.save(name, age, email)
                        if (errors.isEmpty) editing = false
                    },
                    onCancel = { editing = false }
                )
            } else {
                ProfileDetails(
                    profile = profile,
                    accountEmail = accountEmail,
                    onEdit = {
                        name = profile.name
                        age = profile.age?.toString().orEmpty()
                        email = profile.email
                        errors = ProfileErrors()
                        editing = true
                    }
                )
                Spacer(Modifier.height(26.dp))
                CloudBackupCard(
                    accountEmail = accountEmail,
                    onSignIn = onSignIn,
                    onSignOut = { confirmSignOut = true }
                )
                Spacer(Modifier.height(20.dp))
                ProfileUpdatesRow(available = hasAvailableUpdate, onClick = onAppUpdates)
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = {
                Text(
                    "Your medicines and profile stay on this device. Signing in to a different " +
                        "account later replaces them with that account's data, so changes made " +
                        "while signed out would be lost."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    authViewModel.signOut()
                    confirmSignOut = false
                }) { Text("Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileDetails(profile: UserProfile, accountEmail: String?, onEdit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading("Personal details")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.clearAndSetSemantics { },
                        shape = RoundedCornerShape(15.dp),
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer
                    ) {
                        Box(Modifier.sizeIn(minWidth = 46.dp, minHeight = 46.dp), contentAlignment = Alignment.Center) {
                            Text(
                                profileInitials(profile.name),
                                modifier = Modifier.padding(6.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        profile.name.ifBlank { "Name not set" },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Edit")
                    }
                }
                HorizontalDivider(Modifier.padding(top = 14.dp), color = colors.outlineVariant)
                ProfileDetail("Age", profile.age?.toString() ?: "Not set")
                HorizontalDivider(color = colors.outlineVariant)
                ProfileDetail("Profile email", profileEmailLabel(profile.email, accountEmail))
            }
        }
    }
}

@Composable
private fun ProfileEditor(
    name: String,
    age: String,
    email: String,
    errors: ProfileErrors,
    onNameChange: (String) -> Unit,
    onAgeChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeading("Edit profile")
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Name") },
            isError = errors.name != null,
            supportingText = errors.name?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = age,
            onValueChange = onAgeChange,
            label = { Text("Age (optional)") },
            isError = errors.age != null,
            supportingText = errors.age?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text("Profile email (optional)") },
            isError = errors.email != null,
            supportingText = { Text(errors.email ?: "This doesn’t change your sign-in email.") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Save changes")
        }
        TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Cancel")
        }
    }
}

@Composable
private fun CloudBackupCard(accountEmail: String?, onSignIn: () -> Unit, onSignOut: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading("Cloud backup")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer
                    ) {
                        Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.padding(10.dp).size(23.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            if (accountEmail == null) "Not signed in" else "Signed in",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (accountEmail != null) {
                            Text(accountEmail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                Text(
                    if (accountEmail == null) "Sign in to back up medicines, dose history, and your profile."
                    else "Backup includes medicines, dose history, and your profile.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                if (accountEmail == null) {
                    Button(onClick = onSignIn) { Text("Sign in") }
                } else {
                    TextButton(onClick = onSignOut, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text("Sign out")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ProfileDetail(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.weight(0.8f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            modifier = Modifier.weight(1.2f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End
        )
    }
}
