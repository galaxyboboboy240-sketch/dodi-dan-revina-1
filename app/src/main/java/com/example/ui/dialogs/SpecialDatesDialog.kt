package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.INDONESIAN_MONTHS
import com.example.data.model.SPECIAL_DATE_EMOJIS
import com.example.data.model.SpecialDate
import com.example.data.model.monthLabel
import com.example.data.util.computeSpecialDateCountdown
import com.example.data.util.daysInMonth
import com.example.ui.components.activeDropdownColors
import com.example.ui.theme.Cream
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import java.util.Calendar

@Composable
fun SpecialDatesDialog(
    specialDates: List<SpecialDate>,
    onDismiss: () -> Unit,
    onAddDate: (title: String, day: Int, month: Int, year: Int, emoji: String, repeatYearly: Boolean, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteDate: (dateId: String) -> Unit,
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    var title by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf(SPECIAL_DATE_EMOJIS.first()) }
    var selectedDay by remember { mutableIntStateOf(14) }
    var selectedMonth by remember { mutableIntStateOf(2) }
    var repeatYearly by remember { mutableStateOf(true) }
    var dayMenuOpen by remember { mutableStateOf(false) }
    var monthMenuOpen by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val maxDays = remember(selectedMonth, currentYear) { daysInMonth(currentYear, selectedMonth) }
    LaunchedEffect(maxDays) {
        if (selectedDay > maxDays) selectedDay = maxDays
    }

    val sorted = remember(specialDates) {
        specialDates.map { item ->
            item to computeSpecialDateCountdown(item.day, item.month, item.year, item.repeatYearly)
        }.sortedWith(
            compareBy<Pair<SpecialDate, com.example.data.util.SpecialDateCountdown>> {
                it.second.isPastOneTime
            }.thenBy {
                if (it.second.isPastOneTime) -it.second.daysUntil else it.second.daysUntil
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 660.dp),
            shape = RoundedCornerShape(24.dp),
            color = Cream,
            border = BorderStroke(1.dp, PaperLine),
            shadowElevation = 10.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Tanggal Spesial", style = MaterialTheme.typography.headlineMedium, color = Ink)
                        Text(
                            "Tersinkronisasi otomatis ke akun pasangan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = InkMuted)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Add new special date form
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it.take(60)
                            errorText = ""
                        },
                        label = { Text("Nama momen") },
                        placeholder = { Text("Misal: Ultah kamu, Liburan Bali") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("special_date_title_input"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SPECIAL_DATE_EMOJIS.forEach { emoji ->
                            val sel = emoji == selectedEmoji
                            Surface(
                                onClick = { selectedEmoji = emoji },
                                shape = CircleShape,
                                color = if (sel) RoseSoft else Ivory,
                                border = BorderStroke(if (sel) 1.5.dp else 1.dp, if (sel) RoseBrand else PaperLine),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(text = emoji, fontSize = 18.sp)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(0.9f)) {
                            OutlinedTextField(
                                value = selectedDay.toString(),
                                onValueChange = {},
                                enabled = false,
                                colors = activeDropdownColors(),
                                label = { Text("Tgl") },
                                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(modifier = Modifier.matchParentSize().clickable { dayMenuOpen = true })
                            DropdownMenu(expanded = dayMenuOpen, onDismissRequest = { dayMenuOpen = false }) {
                                (1..maxDays).forEach { d ->
                                    DropdownMenuItem(
                                        text = { Text(d.toString()) },
                                        onClick = {
                                            selectedDay = d
                                            dayMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1.4f)) {
                            OutlinedTextField(
                                value = monthLabel(selectedMonth),
                                onValueChange = {},
                                enabled = false,
                                colors = activeDropdownColors(),
                                label = { Text("Bulan") },
                                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(modifier = Modifier.matchParentSize().clickable { monthMenuOpen = true })
                            DropdownMenu(expanded = monthMenuOpen, onDismissRequest = { monthMenuOpen = false }) {
                                INDONESIAN_MONTHS.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.label) },
                                        onClick = {
                                            selectedMonth = m.value
                                            monthMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ulangi setiap tahun", style = MaterialTheme.typography.bodyMedium, color = Ink)
                            Text(
                                "Cocok untuk ulang tahun & tanggal jadian",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                        Switch(
                            checked = repeatYearly,
                            onCheckedChange = { repeatYearly = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoseBrand),
                        )
                    }

                    if (errorText.isNotBlank()) {
                        Text(errorText, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                    }

                    Button(
                        onClick = {
                            if (title.trim().isBlank()) {
                                errorText = "Isi nama momen terlebih dahulu."
                                return@Button
                            }
                            isSaving = true
                            onAddDate(
                                title.trim(),
                                selectedDay,
                                selectedMonth,
                                if (repeatYearly) 0 else currentYear,
                                selectedEmoji,
                                repeatYearly,
                            ) { ok ->
                                isSaving = false
                                if (ok) {
                                    title = ""
                                    errorText = ""
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("special_date_save_button"),
                    ) {
                        Text(if (isSaving) "Menyimpan..." else "Tambah Tanggal Spesial", fontWeight = FontWeight.SemiBold)
                    }

                    if (sorted.isNotEmpty()) {
                        HorizontalDivider(color = PaperLine.copy(alpha = 0.7f))
                        Text(
                            text = "Daftar tersimpan (${sorted.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = InkMuted,
                        )
                        sorted.forEach { (item, cd) ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Ivory,
                                border = BorderStroke(1.dp, PaperLine),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(text = item.emoji, fontSize = 22.sp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${cd.formattedDate} · ${cd.badgeText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cd.isToday) RoseDeep else InkMuted,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteDate(item.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Hapus tanggal spesial",
                                            tint = DangerRed.copy(alpha = 0.8f),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
