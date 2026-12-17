package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.core.DateTimeUtils
import com.example.core.LocalAppPreferences
import com.example.data.model.UserProfile
import com.example.ui.components.OrivelleCard
import com.example.ui.components.OrivellePillBadge
import com.example.ui.components.OrivelleSubpageTopBar
import com.example.ui.viewmodel.DeleteAccountUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAndSettingsScreen(
    currentUserId: String,
    profile: UserProfile?,
    localPrefs: LocalAppPreferences,
    onUpdateSettings: (
        displayName: String?,
        phoneNumber: String?,
        language: String?,
        timeZone: String?,
        themeMode: String?,
        notifyTaskReminders: Boolean?,
        notifyDeadlines: Boolean?,
        notifyProcessing: Boolean?
    ) -> Unit,
    onOpenPrivacyStorage: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onSignOut: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var nameInput by remember(profile) { mutableStateOf(profile?.displayName ?: "") }
    var phoneInput by remember(profile) { mutableStateOf(profile?.phoneNumber ?: "") }
    var showLangMenu by remember { mutableStateOf(false) }
    var showTzMenu by remember { mutableStateOf(false) }

    val activeTheme = profile?.themeMode ?: localPrefs.themeMode
    val activeLang = profile?.language ?: localPrefs.language
    val activeTz = profile?.timeZone ?: localPrefs.timeZone

    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "Profile & Settings", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                OrivelleCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val initial = profile?.displayName?.trim()?.take(1)?.uppercase()?.ifBlank { "O" } ?: "O"
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile?.displayName?.ifBlank { "ORIVELLE User" } ?: "ORIVELLE User", style = MaterialTheme.typography.titleMedium)
                            Text(profile?.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            OrivellePillBadge(text = "${(profile?.planTier ?: "free").uppercase()} PLAN")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(currentUserId))
                            onCopyMessage("User ID copied for Life Circles sharing")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copy User ID: ${currentUserId.take(10)}...")
                    }
                }
            }

            item {
                OrivelleCard {
                    Text("Account Details", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Phone (+91 or international)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onUpdateSettings(nameInput, phoneInput, null, null, null, null, null, null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Profile Info")
                    }
                }
            }

            item {
                OrivelleCard {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
                            FilterChip(
                                selected = activeTheme == key,
                                onClick = { onUpdateSettings(null, null, null, null, key, null, null, null) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            item {
                Box {
                    OrivelleCard(onClick = { showLangMenu = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Language", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(DateTimeUtils.languageDisplayName(activeLang), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                    DropdownMenu(expanded = showLangMenu, onDismissRequest = { showLangMenu = false }) {
                        DateTimeUtils.supportedLanguages.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    onUpdateSettings(null, null, code, null, null, null, null, null)
                                    showLangMenu = false
                                }
                            )
                        }
                    }
                }
            }

            item {
                Box {
                    OrivelleCard(onClick = { showTzMenu = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Time Zone", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    DateTimeUtils.supportedTimeZones.firstOrNull { it.first == activeTz }?.second ?: activeTz,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    }
                    DropdownMenu(expanded = showTzMenu, onDismissRequest = { showTzMenu = false }) {
                        DateTimeUtils.supportedTimeZones.forEach { (tzId, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    onUpdateSettings(null, null, null, tzId, null, null, null, null)
                                    showTzMenu = false
                                }
                            )
                        }
                    }
                }
            }

            item {
                OrivelleCard {
                    Text("Notification Preferences", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = "Task Reminders",
                        checked = profile?.notifyTaskReminders ?: true,
                        onCheckedChange = { onUpdateSettings(null, null, null, null, null, it, null, null) }
                    )
                    SettingSwitchRow(
                        title = "Deadline Alerts",
                        checked = profile?.notifyDeadlines ?: true,
                        onCheckedChange = { onUpdateSettings(null, null, null, null, null, null, it, null) }
                    )
                    SettingSwitchRow(
                        title = "Document Processing Updates",
                        checked = profile?.notifyProcessing ?: true,
                        onCheckedChange = { onUpdateSettings(null, null, null, null, null, null, null, it) }
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrivelleCard(onClick = onOpenPrivacyStorage) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Privacy, Storage & Data Export", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    OrivelleCard(onClick = onOpenPermissions) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Device Permissions", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    OrivelleCard(onClick = onOpenHelp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.Help, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Help Center & Plan Tiers", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    OrivelleCard(onClick = onOpenDeleteAccount) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Delete Account & All Data", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun PrivacyAndStorageScreen(
    profile: UserProfile?,
    documentsCount: Int,
    exportedJson: String?,
    onExportData: () -> Unit,
    onClearExport: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val usedBytes = profile?.storageUsedBytes ?: 0L
    val freeQuotaBytes = 100L * 1024L * 1024L // 100 MB Free Tier Vault capacity
    val ratio = (usedBytes.toFloat() / freeQuotaBytes.toFloat()).coerceIn(0.02f, 1f)

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = exportedJson
        if (uri != null && !json.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to write JSON file")
            }.onSuccess {
                onCopyMessage("Personal data JSON saved to device storage")
                onClearExport()
            }.onFailure { err ->
                onCopyMessage(err.localizedMessage ?: "Failed to save JSON file")
            }
        }
    }

    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "Privacy & Storage", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OrivelleCard {
                Text("Vault Storage Management", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${DateTimeUtils.formatBytes(usedBytes)} used across $documentsCount document(s) • Free Plan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
            }

            OrivelleCard {
                Text("AI Privacy & Data Isolation", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• Every Vault document, task, note, and AI conversation is strictly isolated to your authenticated Google account.\n• ORIVELLE never uses your personal documents for advertising.\n• Suggested actions always require your explicit confirmation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onExportData,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export All Personal Data (JSON)")
            }
        }
    }

    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = onClearExport,
            title = { Text("Exported Data Ready") },
            text = {
                Text(
                    text = exportedJson.take(900) + if (exportedJson.length > 900) "\n... (${exportedJson.length} chars total)" else "",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        saveFileLauncher.launch("orivelle_export_${System.currentTimeMillis()}.json")
                    }) { Text("Save File") }
                    Button(onClick = {
                        clipboard.setText(AnnotatedString(exportedJson))
                        onCopyMessage("Full JSON export copied to clipboard")
                        onClearExport()
                    }) { Text("Copy JSON") }
                }
            },
            dismissButton = { TextButton(onClick = onClearExport) { Text("Close") } }
        )
    }
}

@Composable
fun HelpCenterScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "Help & Plans", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OrivelleCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Text("How ORIVELLE Works", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. Capture PDFs, photos, links, or notes.\n2. Life Intelligence extracts dates & summarizes facts.\n3. Review and approve suggested actions.\n4. Track tasks, reminders, and shared Circles.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            item {
                OrivelleCard {
                    Text("Membership Architecture", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Free Plan: Core Vault storage, tasks, reminders, personal search, and standard AI intelligence.\n• Premium Plan: Expanded storage, higher AI processing limits, and advanced semantic workflows.\n• Family Plan: Multi-member Life Circles with shared responsibilities.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AccountDeleteScreen(
    deleteState: DeleteAccountUiState = DeleteAccountUiState.Idle,
    onConfirmDelete: () -> Unit,
    onReauthAndDelete: () -> Unit = {},
    onBack: () -> Unit
) {
    var confirmText by remember { mutableStateOf("") }
    val isDeleting = deleteState is DeleteAccountUiState.Deleting

    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "Delete Account", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OrivelleCard {
                Text("Permanent Account Deletion", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "This permanently deletes your Vault documents, tasks, reminders, notes, AI conversations, owned Life Circles, and Firebase Auth account. This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (deleteState is DeleteAccountUiState.Error) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = deleteState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (deleteState is DeleteAccountUiState.RequiresReauth) {
                OrivelleCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Recent Google Sign-In Required",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "For security, Firebase requires a fresh Google verification before deleting your account. No data was erased yet—tap below to verify your Google account and finish deletion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onReauthAndDelete,
                        enabled = !isDeleting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reauth_delete_button")
                    ) {
                        Text("Verify with Google & Delete Account")
                    }
                }
            }

            OutlinedTextField(
                value = confirmText,
                onValueChange = { confirmText = it },
                enabled = !isDeleting,
                label = { Text("Type DELETE to confirm") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onConfirmDelete,
                enabled = !isDeleting && confirmText.trim().equals("DELETE", ignoreCase = true),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_delete_account_button")
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onError,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Deleting Account & Data...")
                } else {
                    Text("Permanently Delete My Account")
                }
            }
        }
    }
}
