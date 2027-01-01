package com.example.ui.dialogs

import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDropDown
import com.example.ui.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Album
import com.example.data.model.INDONESIAN_MONTHS
import com.example.data.model.monthLabel
import com.example.data.remote.friendlyFirestoreErrorMessage
import com.example.data.util.ImageUtils
import com.example.data.util.OriginalPhotoPayload
import com.example.data.util.daysInMonth
import com.example.data.util.formatMemoryDate
import com.example.data.util.todayKey
import com.example.ui.components.activeDropdownColors
import com.example.ui.theme.Cream
import com.example.ui.theme.CreamSoft
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

private data class PickedPreview(
    val uri: Uri,
    val preview: ImageBitmap?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadMemoryDialog(
    album: Album,
    availableYears: List<Int>,
    isOwner: Boolean,
    prefillTitle: String = "",
    prefillCaption: String = "",
    sourceBucketLabel: String = "",
    prefillDay: Int? = null,
    prefillMonth: Int? = null,
    prefillYear: Int? = null,
    onDismiss: () -> Unit,
    onSaveOne: suspend (title: String, caption: String, day: Int, month: Int, year: Int, uploadedBy: String, payload: OriginalPhotoPayload, isTimeCapsule: Boolean, onProgress: (String) -> Unit) -> Result<String>,
    onFirstMemorySaved: (memoryId: String) -> Unit = {},
    onBatchComplete: (successCount: Int, failCount: Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cal = remember { Calendar.getInstance() }
    val initialYear = (prefillYear ?: cal.get(Calendar.YEAR)).coerceIn(1990, 2100)
    val initialMonth = (prefillMonth ?: (cal.get(Calendar.MONTH) + 1)).coerceIn(1, 12)
    val initialMaxDay = remember(initialYear, initialMonth) { daysInMonth(initialYear, initialMonth) }
    val initialDay = (prefillDay ?: cal.get(Calendar.DAY_OF_MONTH)).coerceIn(1, initialMaxDay)
    val yearChoices = remember(availableYears, initialYear) {
        (availableYears + cal.get(Calendar.YEAR) + initialYear).distinct().sortedDescending()
    }

    var selectedDay by remember(initialDay) { mutableIntStateOf(initialDay) }
    var selectedMonth by remember(initialMonth) { mutableIntStateOf(initialMonth) }
    var selectedYear by remember(initialYear) { mutableIntStateOf(initialYear) }
    var dayMenuOpen by remember { mutableStateOf(false) }
    var monthMenuOpen by remember { mutableStateOf(false) }
    var yearMenuOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val uploaderOptions = remember(album) { album.uploaderOptions }
    var uploadedBy by remember(album, isOwner) {
        mutableStateOf(if (isOwner) album.ownerNickname else album.partnerNickname)
    }

    var title by remember(prefillTitle) { mutableStateOf(prefillTitle.take(70)) }
    var caption by remember(prefillCaption) { mutableStateOf(prefillCaption.take(1000)) }
    var isTimeCapsule by remember { mutableStateOf(false) }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var previews by remember { mutableStateOf<List<PickedPreview>>(emptyList()) }

    var isUploading by remember { mutableStateOf(false) }
    var uploadIndex by remember { mutableIntStateOf(0) }
    var uploadStatusText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    LaunchedEffect(pickedUris) {
        previews = pickedUris.map { uri ->
            PickedPreview(uri = uri, preview = ImageUtils.decodePreviewThumbnail(context, uri))
        }
    }

    // Zero-permission Android Photo Picker (max 10 images)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            pickedUris = (pickedUris + uris).distinct().take(10)
            errorText = ""
        }
    }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 680.dp),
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
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (sourceBucketLabel.isNotBlank()) "Abadikan Impian" else "Tambah Kenangan",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink,
                        )
                        Text(
                            text = "Pilih hingga 10 foto sekaligus (kualitas asli terjaga, maks 15 MB/foto).",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                    IconButton(
                        onClick = { if (!isUploading) onDismiss() },
                        enabled = !isUploading,
                    ) {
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
                    if (sourceBucketLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoseSoft,
                            border = BorderStroke(1.dp, RoseBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "✨ Mewujudkan impian: $sourceBucketLabel",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = RoseDeep,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }

                    // Photo Picker Button
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RoseBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("upload_pick_photos_button"),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = RoseBrand)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (pickedUris.isEmpty()) "Pilih Foto dari Galeri" else "Tambah / Ubah Foto (${pickedUris.size}/10)",
                            color = RoseDeep,
                        )
                    }

                    // Selected preview strip
                    if (previews.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            previews.forEach { item ->
                                Box(
                                    modifier = Modifier
                                        .size(78.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(CreamSoft),
                                ) {
                                    if (item.preview != null) {
                                        Image(
                                            bitmap = item.preview,
                                            contentDescription = "Pratinjau foto",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    if (!isUploading) {
                                        IconButton(
                                            onClick = { pickedUris = pickedUris.filterNot { it == item.uri } },
                                            modifier = Modifier.align(Alignment.TopEnd),
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.Black.copy(alpha = 0.6f),
                                                modifier = Modifier.size(22.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Hapus foto",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Full date selector: Kalender button + Tgl / Bulan / Tahun dropdowns
                    val maxDays = remember(selectedYear, selectedMonth) { daysInMonth(selectedYear, selectedMonth) }
                    LaunchedEffect(maxDays) {
                        if (selectedDay > maxDays) selectedDay = maxDays
                    }

                    Surface(
                        onClick = { if (!isUploading) showDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = Ivory,
                        border = BorderStroke(1.dp, PaperLine),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_open_datepicker_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = RoseBrand,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = "Tanggal kenangan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted,
                                    )
                                    Text(
                                        text = formatMemoryDate(selectedDay, selectedMonth, selectedYear),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Ink,
                                    )
                                }
                            }
                            Text(
                                text = "Pilih",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = RoseBrand,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(0.8f)) {
                            OutlinedTextField(
                                value = selectedDay.toString(),
                                onValueChange = {},
                                readOnly = true,
                                enabled = false,
                                colors = activeDropdownColors(!isUploading),
                                label = { Text("Tgl") },
                                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable(enabled = !isUploading) { dayMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = dayMenuOpen,
                                onDismissRequest = { dayMenuOpen = false },
                            ) {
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

                        Box(modifier = Modifier.weight(1.25f)) {
                            OutlinedTextField(
                                value = monthLabel(selectedMonth).take(3),
                                onValueChange = {},
                                readOnly = true,
                                enabled = false,
                                colors = activeDropdownColors(!isUploading),
                                label = { Text("Bulan") },
                                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable(enabled = !isUploading) { monthMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = monthMenuOpen,
                                onDismissRequest = { monthMenuOpen = false },
                            ) {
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

                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = selectedYear.toString(),
                                onValueChange = {},
                                readOnly = true,
                                enabled = false,
                                colors = activeDropdownColors(!isUploading),
                                label = { Text("Tahun") },
                                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable(enabled = !isUploading) { yearMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = yearMenuOpen,
                                onDismissRequest = { yearMenuOpen = false },
                            ) {
                                yearChoices.forEach { y ->
                                    DropdownMenuItem(
                                        text = { Text(y.toString()) },
                                        onClick = {
                                            selectedYear = y
                                            yearMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Title
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it.take(70)
                            errorText = ""
                        },
                        enabled = !isUploading,
                        label = { Text("Judul singkat") },
                        placeholder = { Text("Misal: Kopi sore hujan") },
                        supportingText = {
                            if (pickedUris.size > 1) {
                                Text("Otomatis diberi nomor (1)..(${pickedUris.size})")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_title_input"),
                    )

                    // Caption
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(1000) },
                        enabled = !isUploading,
                        label = { Text("Cerita di balik foto (opsional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_caption_input"),
                    )

                    // Optional Time Capsule lock when picking a future date
                    val selectedDateKey = remember(selectedYear, selectedMonth, selectedDay) {
                        String.format(java.util.Locale.US, "%04d-%02d-%02d", selectedYear, selectedMonth, selectedDay)
                    }
                    val isFutureDate = selectedDateKey > todayKey()
                    if (isFutureDate) {
                        Surface(
                            onClick = { if (!isUploading) isTimeCapsule = !isTimeCapsule },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isTimeCapsule) RoseSoft else Ivory,
                            border = BorderStroke(1.dp, if (isTimeCapsule) RoseBrand else PaperLine),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("upload_time_capsule_toggle"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (isTimeCapsule) RoseBrand else InkMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Kunci sebagai Kapsul Waktu",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isTimeCapsule) RoseDeep else Ink,
                                    )
                                    Text(
                                        text = if (isTimeCapsule) {
                                            "Foto & cerita disembunyikan sampai ${formatMemoryDate(selectedDay, selectedMonth, selectedYear)}"
                                        } else {
                                            "Ketuk agar terkunci sampai tanggal pilihan tiba"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted,
                                    )
                                }
                                Text(
                                    text = if (isTimeCapsule) "Aktif" else "Off",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isTimeCapsule) RoseBrand else InkMuted,
                                )
                            }
                        }
                    }

                    // Uploader selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Diunggah oleh",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            uploaderOptions.forEach { option ->
                                val selected = uploadedBy == option
                                Surface(
                                    onClick = { if (!isUploading) uploadedBy = option },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) RoseBrand else Ivory,
                                    border = BorderStroke(1.dp, if (selected) RoseBrand else PaperLine),
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else Ink,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (isUploading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val total = pickedUris.size.coerceAtLeast(1)
                            LinearProgressIndicator(
                                progress = { uploadIndex.toFloat() / total.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = RoseBrand,
                                trackColor = RoseSoft,
                            )
                            Text(
                                text = uploadStatusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseDeep,
                            )
                        }
                    }

                    if (errorText.isNotBlank()) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed,
                        )
                    }
                }

                // Footer save button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isUploading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            if (pickedUris.isEmpty()) {
                                errorText = "Pilih minimal 1 foto terlebih dahulu."
                                return@Button
                            }
                            val baseTitle = title.trim().ifBlank { "Kenangan" }
                            scope.launch {
                                isUploading = true
                                errorText = ""
                                var okCount = 0
                                var failCount = 0
                                var firstSavedId: String? = null
                                var lastErrorMessage = ""
                                pickedUris.forEachIndexed { idx, uri ->
                                    uploadIndex = idx
                                    uploadStatusText = "Memproses foto ${idx + 1} dari ${pickedUris.size}..."
                                    try {
                                        val payload = ImageUtils.prepareLosslessOriginalUpload(context, uri)
                                        val itemTitle = if (pickedUris.size > 1) "$baseTitle (${idx + 1})" else baseTitle
                                        val effectiveDateKey = String.format(java.util.Locale.US, "%04d-%02d-%02d", selectedYear, selectedMonth, selectedDay)
                                        val effectiveCapsule = isTimeCapsule && effectiveDateKey > todayKey()
                                        val res = onSaveOne(
                                            itemTitle, caption, selectedDay, selectedMonth, selectedYear, uploadedBy, payload, effectiveCapsule
                                        ) { status ->
                                            uploadStatusText = "Foto ${idx + 1}/${pickedUris.size}: $status"
                                        }
                                        if (res.isSuccess) {
                                            okCount++
                                            val savedId = res.getOrNull()
                                            if (firstSavedId == null && !savedId.isNullOrBlank()) {
                                                firstSavedId = savedId
                                                onFirstMemorySaved(savedId)
                                            }
                                        } else {
                                            failCount++
                                            val err = res.exceptionOrNull()
                                            if (err != null) {
                                                Log.e("UploadMemory", "Save failed for index $idx", err)
                                                lastErrorMessage = friendlyFirestoreErrorMessage(err)
                                            }
                                        }
                                    } catch (e: Exception) {
                                        failCount++
                                        Log.e("UploadMemory", "Compress/upload failed for index $idx", e)
                                        lastErrorMessage = e.message?.takeIf { it.isNotBlank() }
                                            ?: "File foto tidak dapat dibaca atau terlalu besar."
                                    }
                                    uploadIndex = idx + 1
                                }
                                isUploading = false
                                if (okCount == 0 && failCount > 0) {
                                    errorText = lastErrorMessage.ifBlank { "Gagal mengunggah foto. Silakan coba lagi." }
                                } else {
                                    onBatchComplete(okCount, failCount)
                                }
                            }
                        },
                        enabled = !isUploading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("upload_save_button"),
                    ) {
                        Text(
                            text = if (isUploading) "Mengunggah..." else "Simpan Kenangan",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = remember(selectedYear, selectedMonth, selectedDay) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(selectedYear, selectedMonth - 1, selectedDay)
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            selectedYear = picked.get(Calendar.YEAR).coerceIn(1990, 2100)
                            selectedMonth = picked.get(Calendar.MONTH) + 1
                            selectedDay = picked.get(Calendar.DAY_OF_MONTH)
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih", color = RoseBrand, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
