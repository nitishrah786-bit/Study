package com.example.ui.screens

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.model.DayPhase
import com.example.ui.model.MainUiState
import com.example.ui.model.PendingDeviceAction
import com.example.ui.model.SupportedAppInfo
import java.util.Locale

@Composable
fun ControlsScreen(
    uiState: MainUiState,
    onRefreshDevice: () -> Unit,
    onOpenSettings: (String, String) -> Unit,
    onLaunchApp: (SupportedAppInfo) -> Unit,
    onRequestAction: (PendingDeviceAction) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onRefreshDevice()
    }

    var showAlarmDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showCallDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Android Control Hub",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "सुरक्षित आधिकारिक Android APIs · ${uiState.deviceSnapshot.deviceLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Device Status Card
        item {
            val snap = uiState.deviceSnapshot
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(18.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val phaseIcon = when (snap.dayPhase) {
                            DayPhase.EARLY_MORNING -> Icons.Rounded.WbTwilight
                            DayPhase.MORNING, DayPhase.AFTERNOON -> Icons.Rounded.WbSunny
                            DayPhase.EVENING -> Icons.Rounded.WbTwilight
                            DayPhase.NIGHT -> Icons.Rounded.NightsStay
                            DayPhase.LATE_NIGHT -> Icons.Rounded.Bedtime
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = phaseIcon,
                                contentDescription = snap.dayPhase.labelEnglish,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${snap.dayPhase.labelHindi} · ${if (snap.dayPhase.isNight) "Night" else "Day"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = snap.timeText.ifBlank { "--:--" },
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = snap.dateText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (snap.isCharging) Icons.Rounded.BatteryChargingFull
                                else Icons.Rounded.BatteryStd,
                                contentDescription = "Battery",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${snap.batteryPercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(Locale.getDefault(), "%.1f°C · %s", snap.batteryTempC, if (snap.isCharging) "Charging" else "Battery"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions (Alarm, Timer, Reminder, Confirmed Call/SMS)
        item {
            SectionTitle("Reminders & Confirmed Actions")
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ControlActionCard(
                    icon = Icons.Rounded.Alarm,
                    title = "Alarm",
                    subtitle = "Clock app",
                    onClick = { showAlarmDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("control_alarm_card")
                )
                ControlActionCard(
                    icon = Icons.Rounded.Timer,
                    title = "5 Min Timer",
                    subtitle = "Quick focus",
                    onClick = {
                        onRequestAction(PendingDeviceAction.SetTimer(300, "My Wife Timer"))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("control_timer_card")
                )
                ControlActionCard(
                    icon = Icons.Rounded.Event,
                    title = "Reminder",
                    subtitle = "Calendar",
                    onClick = { showReminderDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("control_reminder_card")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ControlActionCard(
                    icon = Icons.Rounded.Call,
                    title = "Call (Confirm)",
                    subtitle = "Opens Dialer",
                    onClick = { showCallDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("control_call_card")
                )
                ControlActionCard(
                    icon = Icons.Rounded.Sms,
                    title = "SMS (Confirm)",
                    subtitle = "Draft only",
                    onClick = {
                        onRequestAction(
                            PendingDeviceAction.ComposeSms(
                                recipient = "",
                                body = "Namaste!"
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("control_sms_card")
                )
            }
        }

        // System Settings Shortcuts
        item {
            SectionTitle("System Settings Shortcuts")
            val shortcuts = listOf(
                Triple(Settings.ACTION_SETTINGS, "Settings", Icons.Rounded.Settings),
                Triple(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi", Icons.Rounded.Wifi),
                Triple(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth", Icons.Rounded.Bluetooth),
                Triple(Settings.ACTION_DISPLAY_SETTINGS, "Display", Icons.Rounded.Brightness6),
                Triple(Settings.ACTION_SOUND_SETTINGS, "Sound", Icons.Rounded.VolumeUp),
                Triple(Settings.ACTION_BATTERY_SAVER_SETTINGS, "Battery Saver", Icons.Rounded.PowerSettingsNew)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                shortcuts.chunked(3).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { (action, label, icon) ->
                            ControlActionCard(
                                icon = icon,
                                title = label,
                                subtitle = "Open",
                                onClick = { onOpenSettings(action, label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Supported Apps Launcher
        item {
            SectionTitle("Supported Installed Apps")
            if (uiState.installedApps.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No supported apps detected on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.installedApps.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            pair.forEach { app ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onLaunchApp(app) }
                                        .testTag("launch_app_${app.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Apps,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Transparent Optional Capabilities (Accessibility + Wake-Word)
        item {
            SectionTitle("Optional & Privacy Disclosures")
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Hearing,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Voice-Lock & \"Hi Madam\" Mode",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.wake_word_info),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Accessibility Service: Optional (Off)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.accessibility_info),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    onOpenSettings(
                                        Settings.ACTION_ACCESSIBILITY_SETTINGS,
                                        "Accessibility Settings"
                                    )
                                }
                            ) {
                                Text("Accessibility Settings देखें")
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAlarmDialog) {
        var hourText by remember { mutableStateOf("7") }
        var minuteText by remember { mutableStateOf("00") }
        var labelText by remember { mutableStateOf("Good Morning") }
        AlertDialog(
            onDismissRequest = { showAlarmDialog = false },
            title = { Text("Alarm सेट करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { hourText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Hour (0-23)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minuteText,
                            onValueChange = { minuteText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Min (0-59)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val h = (hourText.toIntOrNull() ?: 7).coerceIn(0, 23)
                        val m = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
                        showAlarmDialog = false
                        onRequestAction(
                            PendingDeviceAction.SetAlarm(h, m, labelText.ifBlank { "My Wife Alarm" })
                        )
                    }
                ) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showAlarmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showReminderDialog) {
        var titleText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text("नया Reminder") },
            text = {
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("क्या याद दिलाना है?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val t = titleText.trim().ifBlank { "My Wife Reminder" }
                        showReminderDialog = false
                        onRequestAction(
                            PendingDeviceAction.CreateReminder(t, "Created via My Wife")
                        )
                    }
                ) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCallDialog) {
        var phoneText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCallDialog = false },
            title = { Text("Phone Dialer खोलें") },
            text = {
                OutlinedTextField(
                    value = phoneText,
                    onValueChange = { phoneText = it.filter { c -> c.isDigit() || c == '+' }.take(16) },
                    label = { Text("Phone number (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCallDialog = false
                        onRequestAction(
                            PendingDeviceAction.OpenDialer(
                                number = phoneText,
                                reason = "Call सीधे नहीं लगेगी — केवल Phone Dialer खुलेगा।"
                            )
                        )
                    }
                ) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showCallDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun ControlActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
