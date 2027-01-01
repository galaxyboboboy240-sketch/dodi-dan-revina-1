package com.example.ui.dialogs

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.rounded.Fingerprint
import com.example.ui.icons.rounded.NotificationsActive
import com.example.ui.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.LocalPrefsState
import com.example.data.local.PinPreferences
import com.example.data.local.StreakReminderManager
import com.example.data.util.BiometricHelper
import com.example.ui.theme.Cream
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import kotlinx.coroutines.launch
import java.util.Locale

private val REMINDER_HOUR_PRESETS = listOf(18, 19, 20, 21, 22)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSettingsDialog(
    prefsState: LocalPrefsState,
    pinPrefs: PinPreferences,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val biometricAvailable = remember(context) { BiometricHelper.isAvailable(context) }

    var reminderEnabled by remember(prefsState.reminderEnabled) { mutableStateOf(prefsState.reminderEnabled) }
    var reminderHour by remember(prefsState.reminderHour) { mutableIntStateOf(prefsState.reminderHour) }
    var reminderMinute by remember(prefsState.reminderMinute) { mutableIntStateOf(prefsState.reminderMinute) }
    var secondEnabled by remember(prefsState.reminderSecondEnabled) { mutableStateOf(prefsState.reminderSecondEnabled) }
    var skipIfDone by remember(prefsState.reminderSkipIfDone) { mutableStateOf(prefsState.reminderSkipIfDone) }
    var biometricEnabled by remember(prefsState.biometricEnabled) { mutableStateOf(prefsState.biometricEnabled) }
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val formattedTime = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)
    val canHaveLateAlarm = StreakReminderManager.canScheduleLateAlarm(reminderHour, reminderMinute)

    fun persistAndSchedule(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        second: Boolean,
        skip: Boolean,
        toast: String? = null,
    ) {
        scope.launch {
            pinPrefs.saveReminderSettings(
                enabled = enabled,
                hour = hour,
                minute = minute,
                secondEnabled = second,
                skipIfDone = skip,
            )
            if (enabled) {
                StreakReminderManager.scheduleDaily(context, hour, minute, second)
            } else {
                StreakReminderManager.cancel(context)
            }
            if (toast != null) onFeedback(toast)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            reminderEnabled = true
            persistAndSchedule(
                enabled = true,
                hour = reminderHour,
                minute = reminderMinute,
                second = secondEnabled,
                skip = skipIfDone,
                toast = "Pengingat streak harian aktif pukul $formattedTime.",
            )
        } else {
            permissionDeniedNote = true
            reminderEnabled = false
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Cream,
            border = BorderStroke(1.dp, PaperLine),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Pengingat & Sidik Jari", style = MaterialTheme.typography.headlineSmall, color = Ink)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = InkMuted)
                    }
                }

                // Daily Streak Reminder section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = RoseBrand)
                        Column {
                            Text(
                                "Pengingat Streak Harian",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Ink,
                            )
                            Text(
                                text = if (reminderEnabled) "Aktif setiap hari sekitar $formattedTime"
                                else "Alarm kecil lokal supaya api streak tidak padam",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reminderEnabled) RoseDeep else InkMuted,
                            )
                        }
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { wantEnable ->
                            if (!wantEnable) {
                                reminderEnabled = false
                                permissionDeniedNote = false
                                persistAndSchedule(
                                    enabled = false,
                                    hour = reminderHour,
                                    minute = reminderMinute,
                                    second = secondEnabled,
                                    skip = skipIfDone,
                                    toast = "Pengingat streak dimatikan.",
                                )
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !StreakReminderManager.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                reminderEnabled = true
                                permissionDeniedNote = false
                                persistAndSchedule(
                                    enabled = true,
                                    hour = reminderHour,
                                    minute = reminderMinute,
                                    second = secondEnabled,
                                    skip = skipIfDone,
                                    toast = "Pengingat streak aktif pukul $formattedTime.",
                                )
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoseBrand),
                        modifier = Modifier.testTag("reminder_switch"),
                    )
                }

                if (permissionDeniedNote) {
                    Text(
                        text = "Izin notifikasi ditolak. Aktifkan izin notifikasi di Pengaturan HP jika ingin menerima pengingat.",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoseDeep,
                    )
                }

                if (reminderEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Current alarm time + custom TimePicker trigger
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = RoseSoft.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, RoseBorder),
                            onClick = { showTimePicker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reminder_custom_time_button"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = RoseBrand, modifier = Modifier.size(20.dp))
                                    Column {
                                        Text("Jam pengingat utama", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                                        Text(
                                            text = formattedTime,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Ink,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = RoseDeep, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Ubah jam",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = RoseDeep,
                                    )
                                }
                            }
                        }

                        // Quick presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            REMINDER_HOUR_PRESETS.forEach { hour ->
                                val selected = hour == reminderHour && reminderMinute == 0
                                Surface(
                                    onClick = {
                                        reminderHour = hour
                                        reminderMinute = 0
                                        persistAndSchedule(
                                            enabled = true,
                                            hour = hour,
                                            minute = 0,
                                            second = secondEnabled,
                                            skip = skipIfDone,
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) RoseBrand else Ivory,
                                    border = BorderStroke(1.dp, if (selected) RoseBrand else PaperLine),
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%02d:00", hour),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) Color.White else Ink,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }

                        // Smart skip if already uploaded today
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "Lewati jika sudah unggah hari ini",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Ink,
                                )
                                Text(
                                    "Tidak mengganggu kalau momen hari ini sudah tercatat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkMuted,
                                )
                            }
                            Switch(
                                checked = skipIfDone,
                                onCheckedChange = { next ->
                                    skipIfDone = next
                                    persistAndSchedule(
                                        enabled = true,
                                        hour = reminderHour,
                                        minute = reminderMinute,
                                        second = secondEnabled,
                                        skip = next,
                                    )
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoseBrand),
                                modifier = Modifier.testTag("reminder_skip_switch"),
                            )
                        }

                        // Optional late-night safety reminder (22:30)
                        if (canHaveLateAlarm) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Pengingat malam (22:30)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Ink,
                                    )
                                    Text(
                                        "Alarm cadangan kalau belum unggah menjelang tengah malam",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted,
                                    )
                                }
                                Switch(
                                    checked = secondEnabled,
                                    onCheckedChange = { next ->
                                        secondEnabled = next
                                        persistAndSchedule(
                                            enabled = true,
                                            hour = reminderHour,
                                            minute = reminderMinute,
                                            second = next,
                                            skip = skipIfDone,
                                        )
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoseBrand),
                                    modifier = Modifier.testTag("reminder_late_switch"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        OutlinedButton(
                            onClick = {
                                StreakReminderManager.showReminderNotification(
                                    context = context,
                                    isTest = true,
                                    streakCount = prefsState.cachedStreakCount,
                                    partnerName = prefsState.cachedPartnerName,
                                )
                                onFeedback("Notifikasi uji coba dikirim.")
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RoseBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reminder_test_button"),
                        ) {
                            Text("Kirim Notifikasi Uji Coba", color = RoseDeep)
                        }
                    }
                }

                HorizontalDivider(color = PaperLine.copy(alpha = 0.7f))

                // Biometric fingerprint unlock section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = RoseBrand)
                        Column {
                            Text(
                                "Buka dengan Sidik Jari",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Ink,
                            )
                            Text(
                                text = if (biometricAvailable) "Tetap bisa pakai PIN kapan saja"
                                else "Perangkat belum mengaktifkan sidik jari / biometrik",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                    Switch(
                        checked = biometricEnabled && biometricAvailable,
                        enabled = biometricAvailable && prefsState.isPinConfigured,
                        onCheckedChange = { enabled ->
                            biometricEnabled = enabled
                            scope.launch {
                                pinPrefs.saveBiometricEnabled(enabled)
                                onFeedback(if (enabled) "Kunci sidik jari diaktifkan." else "Kunci sidik jari dimatikan.")
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoseBrand),
                        modifier = Modifier.testTag("biometric_switch"),
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = Cream,
            title = {
                Text("Pilih Jam Pengingat", style = MaterialTheme.typography.titleMedium, color = Ink)
            },
            text = {
                TimePicker(state = pickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        reminderHour = pickerState.hour
                        reminderMinute = pickerState.minute
                        showTimePicker = false
                        val nextLabel = String.format(Locale.US, "%02d:%02d", pickerState.hour, pickerState.minute)
                        persistAndSchedule(
                            enabled = true,
                            hour = pickerState.hour,
                            minute = pickerState.minute,
                            second = secondEnabled,
                            skip = skipIfDone,
                            toast = "Pengingat harian diatur ke pukul $nextLabel.",
                        )
                    }
                ) {
                    Text("Simpan", color = RoseBrand, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Batal", color = InkMuted)
                }
            },
        )
    }
}
