package com.akshysasi.daylog.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.Image
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.akshysasi.daylog.DaylogViewModel
import com.akshysasi.daylog.R
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ReminderTarget { JOURNAL, ROUTINE, DAILY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: DaylogViewModel, onOpenDataManagement: () -> Unit = {}) {
    val colors = daylogColors()
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    var pickerTarget by remember { mutableStateOf<ReminderTarget?>(null) }
    var pendingReminderEnable by remember { mutableStateOf<(() -> Unit)?>(null) }
    var permissionNote by remember { mutableStateOf<String?>(null) }

    fun notificationsPermitted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val pending = pendingReminderEnable
        pendingReminderEnable = null
        if (granted) {
            permissionNote = null
            pending?.invoke()
        } else {
            permissionNote = "Notifications are off for SOHO, so reminders cannot be shown. You can allow them in system Settings."
        }
    }

    fun enableWithPermission(action: () -> Unit) {
        if (notificationsPermitted()) {
            action()
        } else {
            pendingReminderEnable = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Text("Settings", color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text("Make SOHO feel like yours.", color = colors.muted, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(32.dp))

        SectionLabel("APPEARANCE")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            val selected = DaylogThemeChoice.fromName(settings.themeName)
            DaylogThemeChoice.entries.forEachIndexed { index, choice ->
                if (index > 0) {
                    HorizontalDivider(color = colors.border)
                    Spacer(Modifier.height(4.dp))
                }
                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.setTheme(choice) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(18.dp)
                            .clip(CircleShape)
                            .background(colorsFor(choice).accent)
                            .border(1.dp, colors.border, CircleShape)
                    )
                    Text(choice.label, color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                    if (choice == selected) {
                        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))
        SectionLabel("REMINDERS")
        Spacer(Modifier.height(12.dp))
        ReminderRow(
            title = "Journal reminder",
            subtitle = "“Take a moment for yourself.”",
            enabled = settings.journalReminderEnabled,
            hour = settings.journalReminderHour,
            minute = settings.journalReminderMinute,
            onEnabledChange = { enabled ->
                if (enabled) {
                    enableWithPermission { viewModel.setJournalReminder(true, settings.journalReminderHour, settings.journalReminderMinute) }
                } else {
                    viewModel.setJournalReminder(false, settings.journalReminderHour, settings.journalReminderMinute)
                }
            },
            onTimeClick = { pickerTarget = ReminderTarget.JOURNAL }
        )
        Spacer(Modifier.height(10.dp))
        ReminderRow(
            title = "Routine reminder",
            subtitle = "“Small steps matter.”",
            enabled = settings.routineReminderEnabled,
            hour = settings.routineReminderHour,
            minute = settings.routineReminderMinute,
            onEnabledChange = { enabled ->
                if (enabled) {
                    enableWithPermission { viewModel.setRoutineReminder(true, settings.routineReminderHour, settings.routineReminderMinute) }
                } else {
                    viewModel.setRoutineReminder(false, settings.routineReminderHour, settings.routineReminderMinute)
                }
            },
            onTimeClick = { pickerTarget = ReminderTarget.ROUTINE }
        )
        Spacer(Modifier.height(10.dp))
        ReminderRow(
            title = "Daily check-in",
            subtitle = "“Still waiting today: your diary, gratitude, routines.”",
            enabled = settings.dailyReminderEnabled,
            hour = settings.dailyReminderHour,
            minute = settings.dailyReminderMinute,
            onEnabledChange = { enabled ->
                if (enabled) {
                    enableWithPermission { viewModel.setDailyReminder(true, settings.dailyReminderHour, settings.dailyReminderMinute) }
                } else {
                    viewModel.setDailyReminder(false, settings.dailyReminderHour, settings.dailyReminderMinute)
                }
            },
            onTimeClick = { pickerTarget = ReminderTarget.DAILY }
        )
        if (permissionNote != null) {
            Spacer(Modifier.height(10.dp))
            Text(permissionNote!!, color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Reminders use battery-friendly scheduling and may arrive a little after the set time. They only run when enabled.",
            color = colors.faint, fontSize = 12.sp, lineHeight = 18.sp
        )

        Spacer(Modifier.height(32.dp))
        SectionLabel("PRIVACY · INSIGHTS")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Journal text analysis", color = Color.White, fontSize = 16.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Simple word patterns on Insights, processed only on this device.",
                        color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
                Switch(
                    checked = settings.textAnalysisEnabled,
                    onCheckedChange = { viewModel.setTextAnalysisEnabled(it) },
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                        checkedBorderColor = colors.accent,
                        uncheckedThumbColor = colors.muted,
                        uncheckedTrackColor = colors.surface,
                        uncheckedBorderColor = colors.border
                    )
                )
            }
        }

        Spacer(Modifier.height(32.dp))
        SectionLabel("YOUR DATA")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().clickable { onOpenDataManagement() }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Data Management", color = Color.White, fontSize = 16.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Backup, restore, export and storage", color = colors.muted, fontSize = 13.sp)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = "Open Data Management", tint = colors.muted)
            }
        }

        Spacer(Modifier.height(32.dp))
        SectionLabel("ABOUT")
        Spacer(Modifier.height(12.dp))
        NoirCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Image(
                    painter = painterResource(R.drawable.soho_logo),
                    contentDescription = "SOHO logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(18.dp))
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("About SOHO", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "SOHO — named after Takuan Sōhō — is a quiet, offline-first space for reflection, gratitude, habits and learning. Everything stays on this device.",
                color = colors.muted, fontSize = 14.sp, lineHeight = 21.sp
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Version", color = colors.muted, fontSize = 14.sp)
                Text("0.7.1", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    pickerTarget?.let { target ->
        val initialHour = when (target) {
            ReminderTarget.JOURNAL -> settings.journalReminderHour
            ReminderTarget.ROUTINE -> settings.routineReminderHour
            ReminderTarget.DAILY -> settings.dailyReminderHour
        }
        val initialMinute = when (target) {
            ReminderTarget.JOURNAL -> settings.journalReminderMinute
            ReminderTarget.ROUTINE -> settings.routineReminderMinute
            ReminderTarget.DAILY -> settings.dailyReminderMinute
        }
        val timeState = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { pickerTarget = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    when (target) {
                        ReminderTarget.JOURNAL -> "Journal reminder time"
                        ReminderTarget.ROUTINE -> "Routine reminder time"
                        ReminderTarget.DAILY -> "Daily check-in time"
                    },
                    color = Color.White
                )
            },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    when (target) {
                        ReminderTarget.JOURNAL ->
                            viewModel.setJournalReminder(settings.journalReminderEnabled, timeState.hour, timeState.minute)
                        ReminderTarget.ROUTINE ->
                            viewModel.setRoutineReminder(settings.routineReminderEnabled, timeState.hour, timeState.minute)
                        ReminderTarget.DAILY ->
                            viewModel.setDailyReminder(settings.dailyReminderEnabled, timeState.hour, timeState.minute)
                    }
                    pickerTarget = null
                }) { Text("Set time", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pickerTarget = null }) { Text("Cancel", color = colors.muted) }
            }
        )
    }
}

@Composable
private fun ReminderRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onEnabledChange: (Boolean) -> Unit,
    onTimeClick: () -> Unit
) {
    val colors = daylogColors()
    NoirCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 16.sp)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = colors.muted, fontSize = 13.sp)
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    checkedBorderColor = colors.accent,
                    uncheckedThumbColor = colors.muted,
                    uncheckedTrackColor = colors.surface,
                    uncheckedBorderColor = colors.border
                )
            )
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
                    .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())),
                color = colors.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
            )
            TextButton(onClick = onTimeClick) { Text("Change", color = colors.accent) }
        }
    }
}
