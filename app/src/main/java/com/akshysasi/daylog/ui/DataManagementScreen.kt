package com.akshysasi.daylog.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.data.backup.BackupPreview
import com.akshysasi.daylog.data.backup.BackupValidation
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import com.akshysasi.daylog.data.backup.RestoreMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataManagementScreen(viewModel: DaylogViewModel, onBack: () -> Unit) {
    val colors = daylogColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val entries by viewModel.journalHistory().collectAsState(initial = null)
    val routines by viewModel.routines().collectAsState(initial = null)
    val completions by viewModel.allCompletions().collectAsState(initial = null)
    val lastBackupAt by viewModel.lastBackupAt.collectAsState(initial = null)

    var status by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<DaylogBackupFile?>(null) }
    var pendingPreview by remember { mutableStateOf<BackupPreview?>(null) }
    var restoreModeName by remember { mutableStateOf(RestoreMode.MERGE.name) }
    var confirmReplace by remember { mutableStateOf(false) }
    var dangerAction by remember { mutableStateOf<String?>(null) }
    var exportFrom by remember { mutableStateOf<LocalDate?>(null) }
    var exportTo by remember { mutableStateOf<LocalDate?>(null) }
    var pickingFor by remember { mutableStateOf<String?>(null) }
    var showVaultCreateDialog by remember { mutableStateOf(false) }
    var pendingVaultPassword by remember { mutableStateOf<CharArray?>(null) }
    var pendingVaultBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showVaultRestoreDialog by remember { mutableStateOf(false) }

    val today = LocalDate.now()
    val exportRangeInvalid = exportFrom != null && exportTo != null && exportFrom!!.isAfter(exportTo)
    val dbSizeBytes = remember(context) {
        val dbFile = context.getDatabasePath("daylog.db")
        listOf(dbFile, File(dbFile.path + "-wal"), File(dbFile.path + "-shm"))
            .sumOf { if (it.exists()) it.length() else 0L }
    }

    fun setStatus(success: Boolean, message: String) {
        busy = false
        status = success to message
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) {
            status = false to "Backup cancelled."
        } else {
            busy = true
            viewModel.createBackupToUri(uri) { success, message -> setStatus(success, message) }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            status = false to "Restore cancelled."
        } else {
            busy = true
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    }
                    if (json.isNullOrBlank()) {
                        setStatus(false, "Could not read the selected file.")
                    } else {
                        viewModel.validateBackupJson(json) { result ->
                            busy = false
                            when (result) {
                                is BackupValidation.Valid -> {
                                    pendingRestore = result.backup
                                    pendingPreview = result.preview
                                    restoreModeName = RestoreMode.MERGE.name
                                }
                                is BackupValidation.Invalid -> {
                                    status = false to ("This file can't be restored. " + result.errors.joinToString(" "))
                                }
                            }
                        }
                    }
                } catch (error: Exception) {
                    setStatus(false, "Could not read the selected file. ${error.message ?: ""}")
                }
            }
        }
    }
    val vaultCreateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = pendingVaultPassword
        pendingVaultPassword = null
        if (uri == null) {
            password?.fill('\u0000')
            status = false to "Vault backup cancelled."
        } else if (password == null) {
            status = false to "Vault backup cancelled."
        } else {
            busy = true
            viewModel.createVaultBackupToUri(uri, password) { success, message -> setStatus(success, message) }
        }
    }
    val vaultOpenLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            status = false to "Restore cancelled."
        } else {
            busy = true
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    }
                    busy = false
                    if (bytes == null || bytes.isEmpty()) {
                        status = false to "Could not read the selected file."
                    } else {
                        pendingVaultBytes = bytes
                        showVaultRestoreDialog = true
                    }
                } catch (error: Exception) {
                    setStatus(false, "Could not read the selected file. ${error.message ?: ""}")
                }
            }
        }
    }
    val exportTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) {
            status = false to "Export cancelled."
        } else {
            busy = true
            viewModel.exportTextToUri(uri, exportFrom, exportTo) { success, message -> setStatus(success, message) }
        }
    }
    val exportPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) {
            status = false to "Export cancelled."
        } else {
            busy = true
            viewModel.exportPdfToUri(uri, exportFrom, exportTo) { success, message -> setStatus(success, message) }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.accent)
            }
            Text("Data Management", color = Color.White, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(20.dp))

        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = colors.accent, modifier = Modifier.padding(end = 12.dp))
                Text("Working…", color = colors.muted, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
        }
        status?.let { (success, message) ->
            Text(message, color = if (success) colors.accent else colors.danger, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(16.dp))
        }

        SectionLabel("BACKUP")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Text("JSON backup (unencrypted)", color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Contains all journal entries, routines, completion history and settings. Anyone with this file can read it.",
                color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Last backup: ${formatBackupDate(lastBackupAt)}",
                color = colors.muted, fontSize = 13.sp
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "Create JSON backup",
                onClick = { backupLauncher.launch("Daylog_Backup_$today.json") },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = { showVaultCreateDialog = true },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Create Vault backup · password protected", color = colors.accent, fontSize = 14.sp) }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("RESTORE")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Text("Restore from JSON backup", color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Choose a backup file to preview its contents. Nothing changes until you confirm.",
                color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "Choose backup file",
                onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = { vaultOpenLauncher.launch(arrayOf("*/*")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Restore Vault backup", color = colors.accent, fontSize = 14.sp) }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("EXPORT")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Text("Journal export", color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text(exportRangeLabel(exportFrom, exportTo), color = colors.muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { pickingFor = "from" }) { Text("From date", color = colors.accent, fontSize = 13.sp) }
                TextButton(onClick = { pickingFor = "to" }) { Text("To date", color = colors.accent, fontSize = 13.sp) }
                if (exportFrom != null || exportTo != null) {
                    TextButton(onClick = { exportFrom = null; exportTo = null }) { Text("All dates", color = colors.muted, fontSize = 13.sp) }
                }
            }
            if (exportRangeInvalid) {
                Text("The “From” date is after the “To” date.", color = colors.danger, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "Export TXT",
                    onClick = { exportTxtLauncher.launch("Daylog_Journal_Export_$today.txt") },
                    enabled = !busy && !exportRangeInvalid,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = "Export PDF",
                    onClick = { exportPdfLauncher.launch("Daylog_Journal_$today.pdf") },
                    enabled = !busy && !exportRangeInvalid,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("STORAGE")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            StorageRow("Journal entries", entries?.size?.toString() ?: "…")
            HorizontalDivider(color = colors.border)
            StorageRow("Routines", routines?.size?.toString() ?: "…")
            HorizontalDivider(color = colors.border)
            StorageRow("Completion records", completions?.size?.toString() ?: "…")
            HorizontalDivider(color = colors.border)
            StorageRow("Approximate database size", formatBytes(dbSizeBytes))
        }

        Spacer(Modifier.height(28.dp))
        Text("DANGER ZONE", color = colors.danger, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                DangerRow("Clear journal entries", "Deletes every journal entry. Routines are kept.") { dangerAction = "journal" }
                HorizontalDivider(color = colors.border)
                DangerRow("Clear routine history", "Deletes all completion records and streaks. Routines are kept.") { dangerAction = "history" }
                HorizontalDivider(color = colors.border)
                DangerRow("Clear all data", "Deletes entries, routines, history and resets settings.") { dangerAction = "all" }
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    pickingFor?.let { target ->
        val initial = (if (target == "from") exportFrom else exportTo) ?: today
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingFor = null },
            confirmButton = {
                TextButton(onClick = {
                    val millis = dateState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        if (target == "from") exportFrom = picked else exportTo = picked
                    }
                    pickingFor = null
                }) { Text("Set date", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pickingFor = null }) { Text("Cancel", color = colors.muted) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (pendingRestore != null && pendingPreview != null) {
        val preview = pendingPreview!!
        val mode = if (restoreModeName == RestoreMode.REPLACE.name) RestoreMode.REPLACE else RestoreMode.MERGE
        AlertDialog(
            onDismissRequest = { pendingRestore = null; pendingPreview = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Restore this backup?", color = Color.White) },
            text = {
                Column {
                    Text("Backup created: ${formatBackupDate(preview.createdAt)}", color = colors.muted, fontSize = 14.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Journal entries: ${preview.journalEntryCount}", color = colors.muted, fontSize = 14.sp)
                    Text("Routines: ${preview.routineCount}", color = colors.muted, fontSize = 14.sp)
                    Text("Routine completion records: ${preview.completionCount}", color = colors.muted, fontSize = 14.sp)
                    Text("Settings included: ${if (preview.settingsIncluded) "Yes" else "No"}", color = colors.muted, fontSize = 14.sp)
                    if (preview.reflectionCount > 0) {
                        Text("Reflection responses: ${preview.reflectionCount}", color = colors.muted, fontSize = 14.sp)
                    }
                    if (preview.goalCount > 0) {
                        Text("Goals: ${preview.goalCount}", color = colors.muted, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    RestoreModeRow(
                        title = "Merge backup",
                        description = "Adds what's new and keeps everything already here. Existing entries and routines are never overwritten.",
                        selected = mode == RestoreMode.MERGE,
                        onClick = { restoreModeName = RestoreMode.MERGE.name }
                    )
                    RestoreModeRow(
                        title = "Replace existing data",
                        description = "Deletes all current entries, routines and history, then restores only what's in the backup.",
                        selected = mode == RestoreMode.REPLACE,
                        onClick = { restoreModeName = RestoreMode.REPLACE.name }
                    )
                    if (mode == RestoreMode.REPLACE) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Warning: replacing cannot be undone. Consider creating a backup of your current data first.",
                            color = colors.danger, fontSize = 13.sp, lineHeight = 19.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (mode == RestoreMode.REPLACE) {
                        confirmReplace = true
                    } else {
                        val backup = pendingRestore!!
                        pendingRestore = null; pendingPreview = null
                        busy = true
                        viewModel.restoreBackup(backup, mode) { success, message -> setStatus(success, message) }
                    }
                }) { Text("Restore", color = if (mode == RestoreMode.REPLACE) colors.danger else colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null; pendingPreview = null }) { Text("Cancel", color = colors.muted) }
            }
        )
    }

    if (confirmReplace && pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Replace all current data?", color = Color.White) },
            text = {
                Text(
                    "Every journal entry, routine and completion record currently in Daylog will be permanently deleted and replaced with the backup contents. This cannot be undone.",
                    color = colors.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val backup = pendingRestore!!
                    confirmReplace = false
                    pendingRestore = null; pendingPreview = null
                    busy = true
                    viewModel.restoreBackup(backup, RestoreMode.REPLACE) { success, message -> setStatus(success, message) }
                }) { Text("Replace everything", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplace = false }) { Text("Cancel", color = colors.muted) }
            }
        )
    }

    if (showVaultCreateDialog) {
        VaultPasswordDialog(
            title = "Create Vault backup",
            confirmLabel = "Continue",
            requireConfirmation = true,
            onDismiss = { showVaultCreateDialog = false },
            onConfirm = { passwordText ->
                showVaultCreateDialog = false
                pendingVaultPassword = passwordText.toCharArray()
                vaultCreateLauncher.launch("Daylog_Vault_$today.daylogvault")
            }
        )
    }

    if (showVaultRestoreDialog && pendingVaultBytes != null) {
        VaultPasswordDialog(
            title = "Enter Vault password",
            confirmLabel = "Unlock backup",
            requireConfirmation = false,
            onDismiss = {
                showVaultRestoreDialog = false
                pendingVaultBytes = null
            },
            onConfirm = { passwordText ->
                val bytes = pendingVaultBytes ?: return@VaultPasswordDialog
                showVaultRestoreDialog = false
                pendingVaultBytes = null
                busy = true
                viewModel.readVaultBackup(bytes, passwordText.toCharArray()) { result ->
                    busy = false
                    when (result) {
                        is BackupValidation.Valid -> {
                            pendingRestore = result.backup
                            pendingPreview = result.preview
                            restoreModeName = RestoreMode.MERGE.name
                        }
                        is BackupValidation.Invalid -> {
                            status = false to ("This Vault backup can't be restored. " + result.errors.joinToString(" "))
                        }
                    }
                }
            }
        )
    }

    when (dangerAction) {
        "journal" -> DangerConfirmDialog(
            title = "Clear journal entries?",
            body = "This permanently deletes every journal entry. Routines and settings are kept. This cannot be undone.",
            confirmLabel = "Clear entries",
            onDismiss = { dangerAction = null },
            onConfirm = {
                dangerAction = null; busy = true
                viewModel.clearJournalEntries { success, message -> setStatus(success, message) }
            }
        )
        "history" -> DangerConfirmDialog(
            title = "Clear routine history?",
            body = "This permanently deletes all routine completion records and streaks. Your routines themselves are kept. This cannot be undone.",
            confirmLabel = "Clear history",
            onDismiss = { dangerAction = null },
            onConfirm = {
                dangerAction = null; busy = true
                viewModel.clearRoutineHistory { success, message -> setStatus(success, message) }
            }
        )
        "all" -> DangerConfirmDialog(
            title = "Clear all Daylog data?",
            body = "This permanently deletes every journal entry, routine and completion record, and resets settings and reminders. This cannot be undone.",
            confirmLabel = "Continue",
            onDismiss = { dangerAction = null },
            onConfirm = { dangerAction = "all2" }
        )
        "all2" -> DangerConfirmDialog(
            title = "Are you absolutely sure?",
            body = "All Daylog data on this device will be permanently deleted. There is no undo. If you have not made a backup, cancel and create one first.",
            confirmLabel = "Delete everything",
            onDismiss = { dangerAction = null },
            onConfirm = {
                dangerAction = null; busy = true
                viewModel.clearAllData { success, message -> setStatus(success, message) }
            }
        )
    }
}

@Composable
private fun StorageRow(label: String, value: String) {
    val colors = daylogColors()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = colors.muted, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DangerRow(title: String, subtitle: String, onClick: () -> Unit) {
    val colors = daylogColors()
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.danger, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = colors.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.muted)
    }
}

@Composable
private fun RestoreModeRow(title: String, description: String, selected: Boolean, onClick: () -> Unit) {
    val colors = daylogColors()
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = colors.accent, unselectedColor = colors.muted)
        )
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(description, color = colors.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun VaultPasswordDialog(
    title: String,
    confirmLabel: String,
    requireConfirmation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = daylogColors()
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmation by remember { mutableStateOf(false) }
    val mismatch = requireConfirmation && confirmation.isNotEmpty() && password != confirmation
    val tooShort = password.length in 1..5

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, color = Color.White) },
        text = {
            Column {
                if (requireConfirmation) {
                    Text(
                        "Choose a password for this encrypted backup. If you forget it, the backup can never be restored — there is no recovery.",
                        color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(14.dp))
                }
                PasswordField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Password",
                    visible = showPassword,
                    onToggleVisibility = { showPassword = !showPassword }
                )
                if (requireConfirmation) {
                    Spacer(Modifier.height(12.dp))
                    PasswordField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        label = "Confirm password",
                        visible = showConfirmation,
                        onToggleVisibility = { showConfirmation = !showConfirmation }
                    )
                }
                if (mismatch) {
                    Spacer(Modifier.height(10.dp))
                    Text("Passwords do not match.", color = colors.danger, fontSize = 13.sp)
                }
                if (tooShort) {
                    Spacer(Modifier.height(10.dp))
                    Text("Use at least 6 characters.", color = colors.muted, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = password.length >= 6 && (!requireConfirmation || password == confirmation)
            ) { Text(confirmLabel, color = colors.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.muted) }
        }
    )
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit
) {
    val colors = daylogColors()
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, color = colors.muted) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = daylogFieldColors(),
        visualTransformation = if (visible) androidx.compose.ui.text.input.VisualTransformation.None
            else androidx.compose.ui.text.input.PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password",
                    tint = colors.muted
                )
            }
        }
    )
}

@Composable
private fun DangerConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = daylogColors()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, color = Color.White) },
        text = { Text(body, color = colors.muted) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = colors.danger) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.accent) }
        }
    )
}

private fun formatBackupDate(iso: String?): String {
    if (iso.isNullOrBlank()) return "Never"
    val parsed = runCatching { LocalDateTime.parse(iso).toLocalDate() }.getOrElse {
        runCatching { LocalDate.parse(iso) }.getOrNull()
    } ?: return iso
    return parsed.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
}

private fun exportRangeLabel(from: LocalDate?, to: LocalDate?): String {
    val fmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    return when {
        from != null && to != null -> "Range: ${from.format(fmt)} – ${to.format(fmt)}"
        from != null -> "Range: from ${from.format(fmt)}"
        to != null -> "Range: up to ${to.format(fmt)}"
        else -> "Range: all dates"
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
}
