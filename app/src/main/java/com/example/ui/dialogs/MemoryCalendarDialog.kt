package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.WidgetCacheStore
import com.example.data.model.Album
import com.example.data.model.INDONESIAN_DAYS_SHORT
import com.example.data.model.Memory
import com.example.data.model.SpecialDate
import com.example.data.model.monthLabel
import com.example.data.util.daysInMonth
import com.example.data.util.formatMemoryDate
import com.example.data.util.parseIsoDate
import com.example.data.util.todayKey
import com.example.ui.components.rememberThumbnailBitmap
import com.example.ui.icons.rounded.CalendarMonth
import com.example.ui.icons.rounded.ChevronLeft
import com.example.ui.icons.rounded.ChevronRight
import com.example.ui.icons.rounded.Widgets
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.Cream
import com.example.ui.theme.CreamSoft
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SageAccent
import com.example.ui.theme.SageSoft
import java.util.Calendar

private enum class DayWidgetState {
    NONE,
    PAST_ARCHIVE,
    TODAY_STATIC,
    TODAY_SCROLLING,
    FUTURE_STATIC,
    FUTURE_SCROLLING,
}

private data class SpecialMarker(
    val label: String,
    val emoji: String,
)

@Composable
fun MemoryCalendarDialog(
    album: Album,
    memories: List<Memory>,
    specialDates: List<SpecialDate>,
    onDismiss: () -> Unit,
    onMemoryClick: (Memory) -> Unit,
    onAddMemoryForDate: (day: Int, month: Int, year: Int) -> Unit,
) {
    val todayCal = remember { Calendar.getInstance() }
    val realTodayYear = todayCal.get(Calendar.YEAR)
    val realTodayMonth = todayCal.get(Calendar.MONTH) + 1
    val realTodayDay = todayCal.get(Calendar.DAY_OF_MONTH)
    val realTodayKey = remember { todayKey(todayCal.timeInMillis) }

    var displayedYear by remember { mutableIntStateOf(realTodayYear) }
    var displayedMonth by remember { mutableIntStateOf(realTodayMonth) }
    var selectedYear by remember { mutableIntStateOf(realTodayYear) }
    var selectedMonth by remember { mutableIntStateOf(realTodayMonth) }
    var selectedDay by remember { mutableIntStateOf(realTodayDay) }

    val annivParsed = remember(album.anniversaryDate) { parseIsoDate(album.anniversaryDate) }

    // Group memories strictly by exact YYYY-MM-DD key (ignoring legacy undated day == 0 entries)
    val memoriesByDateKey = remember(memories) {
        memories.mapNotNull { mem ->
            val key = WidgetCacheStore.exactDateKeyOf(mem.day, mem.month, mem.year)
                ?: return@mapNotNull null
            key to mem
        }.groupBy(keySelector = { it.first }, valueTransform = { it.second })
    }

    val totalDaysInMonth = remember(displayedYear, displayedMonth) {
        daysInMonth(displayedYear, displayedMonth)
    }

    val firstDayOffset = remember(displayedYear, displayedMonth) {
        Calendar.getInstance().apply {
            set(displayedYear, displayedMonth - 1, 1)
        }.get(Calendar.DAY_OF_WEEK) - 1 // Sunday = 0 .. Saturday = 6
    }

    // Build month special markers (Anniversary + SpecialDates)
    val specialMarkersByDay = remember(specialDates, annivParsed, displayedYear, displayedMonth) {
        val map = mutableMapOf<Int, MutableList<SpecialMarker>>()
        val (_, annivMonth, annivDay) = annivParsed
        if (annivMonth == displayedMonth && annivDay in 1..daysInMonth(displayedYear, displayedMonth)) {
            map.getOrPut(annivDay) { mutableListOf() }
                .add(SpecialMarker("Anniversary", "💞"))
        }
        specialDates.forEach { sd ->
            val matchesMonth = sd.month == displayedMonth
            val matchesYear = sd.repeatYearly || sd.year == 0 || sd.year == displayedYear
            if (matchesMonth && matchesYear && sd.day in 1..daysInMonth(displayedYear, displayedMonth)) {
                map.getOrPut(sd.day) { mutableListOf() }
                    .add(SpecialMarker(sd.title, sd.emoji.ifBlank { "🎉" }))
            }
        }
        map
    }

    // Compute concise month-level widget schedule counts
    val monthWidgetStats = remember(memoriesByDateKey, displayedYear, displayedMonth, totalDaysInMonth, realTodayKey) {
        var futureDatesCount = 0
        var futurePhotosCount = 0
        var pastDatesCount = 0
        for (d in 1..totalDaysInMonth) {
            val key = WidgetCacheStore.exactDateKeyOf(d, displayedMonth, displayedYear) ?: continue
            val count = memoriesByDateKey[key]?.size ?: 0
            if (count == 0) continue
            when {
                key > realTodayKey -> {
                    futureDatesCount++
                    futurePhotosCount += count
                }
                key < realTodayKey -> pastDatesCount++
            }
        }
        Triple(futureDatesCount, futurePhotosCount, pastDatesCount)
    }

    val isViewingCurrentMonth = displayedYear == realTodayYear && displayedMonth == realTodayMonth
    val todayPhotoCount = memoriesByDateKey[realTodayKey]?.size ?: 0

    val selectedDateKey = remember(selectedDay, selectedMonth, selectedYear) {
        WidgetCacheStore.exactDateKeyOf(selectedDay, selectedMonth, selectedYear).orEmpty()
    }
    val selectedMemories = remember(memoriesByDateKey, selectedDateKey) {
        memoriesByDateKey[selectedDateKey].orEmpty()
    }
    val selectedSpecialMarkers = remember(selectedDay, selectedMonth, selectedYear, specialDates, annivParsed) {
        buildList {
            val (_, annivMonth, annivDay) = annivParsed
            if (annivMonth == selectedMonth && annivDay == selectedDay) {
                add(SpecialMarker("Anniversary Kita", "💞"))
            }
            specialDates.forEach { sd ->
                val matchesMonth = sd.month == selectedMonth
                val matchesDay = sd.day == selectedDay
                val matchesYear = sd.repeatYearly || sd.year == 0 || sd.year == selectedYear
                if (matchesMonth && matchesDay && matchesYear) {
                    add(SpecialMarker(sd.title, sd.emoji.ifBlank { "🎉" }))
                }
            }
        }
    }

    val selectedWidgetState = remember(selectedDateKey, realTodayKey, selectedMemories.size) {
        classifyWidgetState(selectedDateKey, realTodayKey, selectedMemories.size)
    }

    fun moveMonth(delta: Int) {
        val cal = Calendar.getInstance().apply {
            set(displayedYear, displayedMonth - 1, 1)
            add(Calendar.MONTH, delta)
        }
        val nextYear = cal.get(Calendar.YEAR).coerceIn(1990, 2100)
        val nextMonth = cal.get(Calendar.MONTH) + 1
        displayedYear = nextYear
        displayedMonth = nextMonth
    }

    fun jumpToToday() {
        displayedYear = realTodayYear
        displayedMonth = realTodayMonth
        selectedYear = realTodayYear
        selectedMonth = realTodayMonth
        selectedDay = realTodayDay
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            color = Cream,
            border = BorderStroke(1.dp, PaperLine),
            shadowElevation = 10.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = RoseSoft,
                            border = BorderStroke(1.dp, RoseBorder),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = RoseBrand,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kalender Kenangan",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Indikator foto & jadwal gulir otomatis widget",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("calendar_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup kalender", tint = InkMuted)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Compact live widget summary banner
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (todayPhotoCount > 0) SageSoft else Ivory,
                        border = BorderStroke(
                            1.dp,
                            if (todayPhotoCount > 0) SageAccent.copy(alpha = 0.35f) else PaperLine,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calendar_widget_summary"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Widgets,
                                contentDescription = null,
                                tint = if (todayPhotoCount > 0) SageAccent else RoseDeep,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        todayPhotoCount >= 2 -> "Widget aktif: $todayPhotoCount foto hari ini sedang bergulir"
                                        todayPhotoCount == 1 -> "Widget aktif: 1 foto hari ini (tampil diam)"
                                        else -> "Widget hari ini diam (belum ada foto tanggal ini)"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (todayPhotoCount > 0) SageAccent else Ink,
                                )
                                val (futureDates, futurePhotos, pastDates) = monthWidgetStats
                                val subParts = buildList {
                                    if (futureDates > 0) {
                                        add("$futureDates tgl terjadwal ($futurePhotos foto)")
                                    }
                                    if (pastDates > 0) {
                                        add("$pastDates tgl arsip lalu")
                                    }
                                    if (isEmpty()) {
                                        add("Belum ada foto bertanggal di bulan ini")
                                    }
                                }
                                Text(
                                    text = subParts.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkMuted,
                                )
                            }
                        }
                    }

                    // Month/Year navigation + Calendar Grid Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Ivory,
                        border = BorderStroke(1.dp, PaperLine),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Navigation header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                IconButton(
                                    onClick = { moveMonth(-1) },
                                    enabled = displayedYear > 1990 || displayedMonth > 1,
                                    modifier = Modifier.testTag("calendar_prev_month_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = "Bulan sebelumnya",
                                        tint = Ink,
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${monthLabel(displayedMonth)} $displayedYear",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Ink,
                                        modifier = Modifier.testTag("calendar_month_title"),
                                    )
                                    if (!isViewingCurrentMonth || selectedDateKey != realTodayKey) {
                                        Surface(
                                            onClick = ::jumpToToday,
                                            shape = RoundedCornerShape(50),
                                            color = RoseSoft,
                                            border = BorderStroke(1.dp, RoseBorder),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("calendar_today_button"),
                                        ) {
                                            Text(
                                                text = "Hari ini",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = RoseDeep,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { moveMonth(1) },
                                    enabled = displayedYear < 2100 || displayedMonth < 12,
                                    modifier = Modifier.testTag("calendar_next_month_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Bulan berikutnya",
                                        tint = Ink,
                                    )
                                }
                            }

                            // Weekday labels
                            Row(modifier = Modifier.fillMaxWidth()) {
                                INDONESIAN_DAYS_SHORT.forEachIndexed { idx, dayName ->
                                    Text(
                                        text = dayName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (idx == 0) RoseDeep else InkMuted,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(vertical = 2.dp),
                                    )
                                }
                            }

                            // Calendar rows (6 max weeks, only render needed rows)
                            val totalCells = firstDayOffset + totalDaysInMonth
                            val rowCount = (totalCells + 6) / 7
                            for (week in 0 until rowCount) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    for (col in 0 until 7) {
                                        val cellIndex = week * 7 + col
                                        val dayNum = cellIndex - firstDayOffset + 1
                                        if (dayNum !in 1..totalDaysInMonth) {
                                            Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                        } else {
                                            val key = WidgetCacheStore.exactDateKeyOf(
                                                dayNum, displayedMonth, displayedYear
                                            ).orEmpty()
                                            val count = memoriesByDateKey[key]?.size ?: 0
                                            val state = classifyWidgetState(key, realTodayKey, count)
                                            val hasSpecial = !specialMarkersByDay[dayNum].isNullOrEmpty()
                                            val isToday = key == realTodayKey
                                            val isSelected = selectedYear == displayedYear &&
                                                selectedMonth == displayedMonth &&
                                                selectedDay == dayNum

                                            CalendarDayCell(
                                                day = dayNum,
                                                state = state,
                                                hasSpecial = hasSpecial,
                                                isToday = isToday,
                                                isSelected = isSelected,
                                                count = count,
                                                onClick = {
                                                    selectedYear = displayedYear
                                                    selectedMonth = displayedMonth
                                                    selectedDay = dayNum
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("calendar_day_$dayNum"),
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(
                                color = PaperLine.copy(alpha = 0.65f),
                                modifier = Modifier.padding(top = 4.dp),
                            )

                            // Compact dot legend
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LegendDotItem(color = SageAccent, label = "Widget hari ini")
                                LegendDotItem(color = AmberWarm, label = "Jadwal")
                                LegendDotItem(color = RoseBrand, label = "Arsip lalu")
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = RoseBrand,
                                        modifier = Modifier.size(9.dp),
                                    )
                                    Text(
                                        text = "Spesial",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted,
                                    )
                                }
                            }
                        }
                    }

                    // Selected date detail card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Ivory,
                        border = BorderStroke(1.dp, PaperLine),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calendar_selected_detail"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = formatMemoryDate(selectedDay, selectedMonth, selectedYear),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Ink,
                                    modifier = Modifier.weight(1f),
                                )
                                WidgetStatusPill(
                                    state = selectedWidgetState,
                                    count = selectedMemories.size,
                                )
                            }

                            if (selectedSpecialMarkers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    selectedSpecialMarkers.take(3).forEach { marker ->
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = RoseSoft,
                                            border = BorderStroke(1.dp, RoseBorder),
                                        ) {
                                            Text(
                                                text = "${marker.emoji} ${marker.label}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = RoseDeep,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            if (selectedMemories.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    selectedMemories.forEach { mem ->
                                        CalendarMemoryRow(
                                            memory = mem,
                                            onClick = { onMemoryClick(mem) },
                                        )
                                    }
                                }
                            }

                            // Helpful widget schedule note
                            val hintText = when (selectedWidgetState) {
                                DayWidgetState.TODAY_SCROLLING ->
                                    "Semua ${selectedMemories.size} foto ini sedang bergulir otomatis di widget pribadimu."
                                DayWidgetState.TODAY_STATIC ->
                                    "Tambahkan 1 foto lagi pada tanggal & tahun ini agar widget otomatis bergulir."
                                DayWidgetState.FUTURE_SCROLLING ->
                                    "Otomatis mulai bergulir di widget saat kalender nyata tiba di tanggal & tahun ini."
                                DayWidgetState.FUTURE_STATIC ->
                                    "Akan tampil diam di widget pada tanggal ini. Tambah 1 foto lagi agar ikut bergulir."
                                DayWidgetState.PAST_ARCHIVE ->
                                    "Foto tanggal sebelumnya tetap tersimpan di galeri dan tidak digulir di widget."
                                DayWidgetState.NONE -> when {
                                    selectedDateKey >= realTodayKey ->
                                        "Belum ada foto. Tambah minimal 2 foto agar otomatis bergulir di widget saat tanggalnya tiba."
                                    else ->
                                        "Tidak ada foto bertanggal ini."
                                }
                            }
                            Text(
                                text = hintText,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                            )

                            Button(
                                onClick = { onAddMemoryForDate(selectedDay, selectedMonth, selectedYear) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedDateKey >= realTodayKey) RoseBrand else CreamSoft,
                                    contentColor = if (selectedDateKey >= realTodayKey) Color.White else RoseDeep,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("calendar_add_memory_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (selectedDateKey > realTodayKey) {
                                        "Jadwalkan Foto di Tanggal Ini"
                                    } else {
                                        "Tambah Foto di Tanggal Ini"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun classifyWidgetState(
    dateKey: String,
    todayKey: String,
    count: Int,
): DayWidgetState {
    if (count <= 0 || dateKey.isBlank()) return DayWidgetState.NONE
    return when {
        dateKey == todayKey && count >= 2 -> DayWidgetState.TODAY_SCROLLING
        dateKey == todayKey -> DayWidgetState.TODAY_STATIC
        dateKey > todayKey && count >= 2 -> DayWidgetState.FUTURE_SCROLLING
        dateKey > todayKey -> DayWidgetState.FUTURE_STATIC
        else -> DayWidgetState.PAST_ARCHIVE
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    state: DayWidgetState,
    hasSpecial: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isSelected -> RoseSoft
        isToday -> SageSoft.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    val borderStroke = when {
        isSelected -> BorderStroke(1.5.dp, RoseBrand)
        isToday -> BorderStroke(1.dp, SageAccent.copy(alpha = 0.7f))
        else -> null
    }
    val textColor = when {
        isSelected -> RoseDeep
        isToday -> SageAccent
        else -> Ink
    }
    val semanticDesc = buildString {
        append("Tanggal $day")
        if (isToday) append(", hari ini")
        when (state) {
            DayWidgetState.TODAY_SCROLLING -> append(", $count foto bergulir di widget")
            DayWidgetState.TODAY_STATIC -> append(", 1 foto tampil diam di widget")
            DayWidgetState.FUTURE_SCROLLING -> append(", terjadwal $count foto bergulir di widget")
            DayWidgetState.FUTURE_STATIC -> append(", terjadwal 1 foto di widget")
            DayWidgetState.PAST_ARCHIVE -> append(", $count foto arsip lalu")
            DayWidgetState.NONE -> Unit
        }
        if (hasSpecial) append(", tanggal spesial")
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (borderStroke != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .semantics { contentDescription = semanticDesc },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            border = borderStroke,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasSpecial) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = RoseBrand,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 4.dp, end = 4.dp)
                            .size(9.dp),
                    )
                }
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = day.toString(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isToday || isSelected || state != DayWidgetState.NONE) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Normal
                            },
                        ),
                        color = textColor,
                    )
                    // Small colored indicator dots: double dot signals auto-scrolling (2+ photos)
                    when (state) {
                        DayWidgetState.TODAY_SCROLLING -> DotIndicatorRow(color = SageAccent, dotCount = 2)
                        DayWidgetState.TODAY_STATIC -> DotIndicatorRow(color = SageAccent, dotCount = 1)
                        DayWidgetState.FUTURE_SCROLLING -> DotIndicatorRow(color = AmberWarm, dotCount = 2)
                        DayWidgetState.FUTURE_STATIC -> DotIndicatorRow(color = AmberWarm, dotCount = 1)
                        DayWidgetState.PAST_ARCHIVE -> DotIndicatorRow(color = RoseBrand, dotCount = 1)
                        DayWidgetState.NONE -> Spacer(modifier = Modifier.height(5.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DotIndicatorRow(color: Color, dotCount: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(5.dp),
    ) {
        repeat(dotCount) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun LegendDotItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetStatusPill(state: DayWidgetState, count: Int) {
    val (bg, border, fg, label) = when (state) {
        DayWidgetState.TODAY_SCROLLING -> Quad(SageSoft, SageAccent.copy(alpha = 0.35f), SageAccent, "Bergulir · $count")
        DayWidgetState.TODAY_STATIC -> Quad(SageSoft, SageAccent.copy(alpha = 0.35f), SageAccent, "Diam · 1 foto")
        DayWidgetState.FUTURE_SCROLLING -> Quad(AmberSoft, AmberWarm.copy(alpha = 0.35f), AmberWarm, "Terjadwal · $count")
        DayWidgetState.FUTURE_STATIC -> Quad(AmberSoft, AmberWarm.copy(alpha = 0.35f), AmberWarm, "Jadwal · 1 foto")
        DayWidgetState.PAST_ARCHIVE -> Quad(RoseSoft, RoseBorder, RoseDeep, "Arsip lalu")
        DayWidgetState.NONE -> Quad(CreamSoft, PaperLine, InkMuted, "Kosong")
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

private data class Quad(
    val bg: Color,
    val border: Color,
    val fg: Color,
    val label: String,
)

@Composable
private fun CalendarMemoryRow(
    memory: Memory,
    onClick: () -> Unit,
) {
    val isLocked = remember(memory.id, memory.isTimeCapsule, memory.day, memory.month, memory.year) {
        memory.isLockedCapsule()
    }
    val thumb = if (isLocked) null else rememberThumbnailBitmap(memory.thumbDataUrl, cacheKey = memory.id, maxDisplayDim = 120)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CreamSoft.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, PaperLine),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("calendar_memory_item_${memory.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Cream),
                contentAlignment = Alignment.Center,
            ) {
                if (isLocked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Kapsul waktu terkunci",
                        tint = RoseDeep,
                        modifier = Modifier.size(19.dp),
                    )
                } else if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = memory.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = RoseBrand.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = if (isLocked) "Kapsul Waktu" else memory.title.ifBlank { "Kenangan" },
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isLocked) {
                        val days = memory.capsuleDaysRemaining()
                        if (days == 1) "Terkunci · terbuka besok" else "Terkunci · terbuka $days hr lagi"
                    } else {
                        buildString {
                            append(memory.uploadedBy.ifBlank { "Kita" })
                            if (memory.caption.isNotBlank()) {
                                append(" · ")
                                append(memory.caption.replace('\n', ' '))
                            }
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLocked) RoseDeep else InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Buka foto",
                tint = InkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
