package com.example.ui.dialogs

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import com.example.ui.icons.rounded.CalendarMonth
import com.example.ui.icons.rounded.ChatBubbleOutline
import com.example.ui.icons.rounded.ChevronLeft
import com.example.ui.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import com.example.ui.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import com.example.ui.icons.rounded.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Album
import com.example.data.model.INDONESIAN_MONTHS
import com.example.data.model.MEMORY_REACTION_EMOJIS
import com.example.data.model.Memory
import com.example.data.model.MemoryComment
import com.example.data.model.monthLabel
import com.example.data.util.DecodedDataUrlImage
import com.example.data.util.ImageUtils
import com.example.data.util.OriginalPhotoData
import com.example.data.util.PhotoShareUtils
import com.example.data.util.daysInMonth
import com.example.data.util.formatMemoryDate
import com.example.ui.components.activeDropdownColors
import com.example.ui.components.rememberThumbnailBitmap
import com.example.ui.theme.CaveatFont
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LightboxDialog(
    album: Album,
    memories: List<Memory>,
    initialMemoryId: String,
    currentUserId: String,
    currentUserNickname: String,
    availableYears: List<Int>,
    onDismiss: () -> Unit,
    onLoadOriginalPhoto: suspend (memoryId: String) -> OriginalPhotoData?,
    onObserveComments: (memoryId: String) -> Flow<List<MemoryComment>>,
    onToggleFavorite: (Memory) -> Unit,
    onToggleReaction: (Memory, String) -> Unit,
    onAddComment: (memoryId: String, authorName: String, text: String, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteComment: (memoryId: String, commentId: String) -> Unit,
    onUpdateMemory: (memoryId: String, title: String, caption: String, day: Int, month: Int, year: Int, uploadedBy: String, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteMemory: (memoryId: String, onDone: (Boolean) -> Unit) -> Unit,
    onStartSlideshow: (startMemoryId: String) -> Unit,
    onFeedback: (String) -> Unit,
) {
    if (memories.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val context = LocalContext.current
    val initialPage = remember(initialMemoryId) {
        memories.indexOfFirst { it.id == initialMemoryId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { memories.size })
    val scope = rememberCoroutineScope()

    val currentMemory = memories.getOrNull(pagerState.currentPage) ?: memories.first()
    val commentsFlow = remember(currentMemory.id) { onObserveComments(currentMemory.id) }
    val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var isZoomed by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var pendingSafImage by remember { mutableStateOf<DecodedDataUrlImage?>(null) }
    var inlineFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(inlineFeedback) {
        if (inlineFeedback != null) {
            kotlinx.coroutines.delay(2400L)
            inlineFeedback = null
        }
    }

    fun showLightboxMessage(msg: String) {
        inlineFeedback = msg
        onFeedback(msg)
    }

    // Zero-permission SAF fallback for Android 7–9 (API 24–28)
    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { targetUri ->
        val img = pendingSafImage
        pendingSafImage = null
        if (targetUri != null && img != null) {
            scope.launch {
                val ok = PhotoShareUtils.writeImageToUri(context, targetUri, img)
                showLightboxMessage(if (ok) "Foto berhasil disimpan!" else "Gagal menyimpan foto.")
            }
        }
    }

    // Edit form state
    var editTitle by remember(currentMemory.id, isEditing) { mutableStateOf(currentMemory.title) }
    var editCaption by remember(currentMemory.id, isEditing) { mutableStateOf(currentMemory.caption) }
    var editDay by remember(currentMemory.id, isEditing) { mutableIntStateOf(currentMemory.day) }
    var editMonth by remember(currentMemory.id, isEditing) { mutableIntStateOf(currentMemory.month) }
    var editYear by remember(currentMemory.id, isEditing) { mutableIntStateOf(currentMemory.year) }
    var editUploader by remember(currentMemory.id, isEditing) { mutableStateOf(currentMemory.uploadedBy) }
    var dayMenuOpen by remember { mutableStateOf(false) }
    var monthMenuOpen by remember { mutableStateOf(false) }
    var yearMenuOpen by remember { mutableStateOf(false) }
    var showEditDatePicker by remember { mutableStateOf(false) }
    val yearChoices = remember(availableYears, currentMemory.year) {
        (availableYears + currentMemory.year + Calendar.getInstance().get(Calendar.YEAR)).distinct().sortedDescending()
    }

    val partnerUid = if (album.ownerUid == currentUserId) album.partnerUid else album.ownerUid
    val myReaction = currentMemory.reactions[currentUserId]
    val partnerReaction = partnerUid.takeIf { it.isNotBlank() }?.let { currentMemory.reactions[it] }
    val partnerName = if (album.ownerUid == currentUserId) album.partnerNickname else album.ownerNickname

    suspend fun resolveBestOriginalImage(memory: Memory): DecodedDataUrlImage? {
        val original = onLoadOriginalPhoto(memory.id)
        if (original != null && original.bytes.isNotEmpty()) {
            val fromOrig = withContext(Dispatchers.Default) {
                PhotoShareUtils.fromOriginalBytes(original.bytes, original.mimeType)
            }
            if (fromOrig != null) return fromOrig
        }
        return memory.thumbDataUrl.takeIf { it.isNotBlank() }?.let { thumb ->
            withContext(Dispatchers.Default) { PhotoShareUtils.decodeDataUrl(thumb) }
        }
    }

    Dialog(
        onDismissRequest = {
            if (showComments) showComments = false else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF0251C19))
                .safeDrawingPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${memories.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Download photo
                        IconButton(
                            onClick = {
                                if (!isProcessingPhoto) {
                                    scope.launch {
                                        isProcessingPhoto = true
                                        val decoded = resolveBestOriginalImage(currentMemory)
                                        isProcessingPhoto = false
                                        if (decoded == null) {
                                            showLightboxMessage("Foto belum tersedia untuk diunduh.")
                                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            val ok = PhotoShareUtils.saveToMediaStore(context, decoded, currentMemory.title)
                                            showLightboxMessage(if (ok) "Foto disimpan ke Galeri." else "Gagal menyimpan foto.")
                                        } else {
                                            pendingSafImage = decoded
                                            val name = "${PhotoShareUtils.sanitizeFileName(currentMemory.title)}.${decoded.extension}"
                                            createDocLauncher.launch(name)
                                        }
                                    }
                                }
                            },
                            enabled = !isProcessingPhoto,
                            modifier = Modifier.testTag("lightbox_download_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Simpan ke galeri", tint = Color.White)
                        }

                        // Share photo
                        IconButton(
                            onClick = {
                                if (!isProcessingPhoto) {
                                    scope.launch {
                                        isProcessingPhoto = true
                                        val decoded = resolveBestOriginalImage(currentMemory)
                                        isProcessingPhoto = false
                                        if (decoded == null) {
                                            showLightboxMessage("Foto belum tersedia untuk dibagikan.")
                                        } else {
                                            val dateStr = formatMemoryDate(currentMemory.day, currentMemory.month, currentMemory.year)
                                            val shareCaption = buildString {
                                                append(currentMemory.title)
                                                append(" ($dateStr)")
                                                if (currentMemory.caption.isNotBlank()) {
                                                    append("\n")
                                                    append(currentMemory.caption)
                                                }
                                            }
                                            val ok = PhotoShareUtils.sharePhoto(context, decoded, currentMemory.title, shareCaption)
                                            if (!ok) showLightboxMessage("Gagal membagikan foto.")
                                        }
                                    }
                                }
                            },
                            enabled = !isProcessingPhoto,
                            modifier = Modifier.testTag("lightbox_share_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Bagikan foto", tint = Color.White)
                        }

                        IconButton(
                            onClick = { onToggleFavorite(currentMemory) },
                            modifier = Modifier.testTag("lightbox_favorite_button"),
                        ) {
                            Icon(
                                imageVector = if (currentMemory.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (currentMemory.favorite) "Hapus dari favorit" else "Favoritkan",
                                tint = if (currentMemory.favorite) Color(0xFFFF8FAB) else Color.White,
                            )
                        }
                        IconButton(
                            onClick = { isEditing = !isEditing },
                            modifier = Modifier.testTag("lightbox_edit_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit kenangan", tint = Color.White)
                        }
                        IconButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.testTag("lightbox_delete_button"),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus kenangan", tint = Color(0xFFFFB4B4))
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("lightbox_close_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                    }
                }

                // Swipeable & zoomable full image pager
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !isZoomed,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val mem = memories[page]
                        ZoomableMemoryPhoto(
                            memory = mem,
                            isCurrentPage = pagerState.currentPage == page,
                            onLoadOriginalPhoto = onLoadOriginalPhoto,
                            onZoomStateChanged = { zoomed ->
                                if (pagerState.currentPage == page) isZoomed = zoomed
                            },
                        )
                    }

                    if (!isZoomed && pagerState.currentPage > 0) {
                        IconButton(
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            },
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f), modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Sebelumnya", tint = Color.White)
                                }
                            }
                        }
                    }
                    if (!isZoomed && pagerState.currentPage < memories.lastIndex) {
                        IconButton(
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        ) {
                            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f), modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Berikutnya", tint = Color.White)
                                }
                            }
                        }
                    }

                    // Subtle zoom hint pill when zoomed in
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isZoomed,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            Text(
                                text = "Ketuk 2× untuk kembali",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                // Bottom info / reaction / comments / edit sheet
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = Cream,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!isEditing) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = currentMemory.title,
                                    fontFamily = CaveatFont,
                                    fontSize = 27.sp,
                                    lineHeight = 29.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Ink,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(shape = RoundedCornerShape(50), color = RoseSoft) {
                                    Text(
                                        text = currentMemory.uploadedBy,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = RoseBrand,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = formatMemoryDate(currentMemory.day, currentMemory.month, currentMemory.year),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkMuted,
                                )
                                if (memories.size > 1) {
                                    Surface(
                                        onClick = { onStartSlideshow(currentMemory.id) },
                                        shape = RoundedCornerShape(50),
                                        color = Ivory,
                                        border = BorderStroke(1.dp, PaperLine),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("lightbox_slideshow_button"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Slideshow,
                                                contentDescription = null,
                                                tint = RoseBrand,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = "Slideshow",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = RoseDeep,
                                            )
                                        }
                                    }
                                }
                            }

                            if (currentMemory.caption.isNotBlank()) {
                                Text(
                                    text = currentMemory.caption,
                                    fontFamily = CaveatFont,
                                    fontSize = 20.sp,
                                    color = Ink.copy(alpha = 0.88f),
                                    maxLines = 3,
                                )
                            }

                            // Partner reactions bar + comments button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MEMORY_REACTION_EMOJIS.forEach { emoji ->
                                        val isSelected = myReaction == emoji
                                        Surface(
                                            onClick = { onToggleReaction(currentMemory, emoji) },
                                            shape = CircleShape,
                                            color = if (isSelected) RoseSoft else Ivory,
                                            border = BorderStroke(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) RoseBrand else PaperLine,
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("reaction_emoji_$emoji"),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            ) {
                                                Text(text = emoji, fontSize = 16.sp)
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.size(6.dp))

                                Surface(
                                    onClick = { showComments = true },
                                    shape = RoundedCornerShape(50),
                                    color = RoseSoft,
                                    border = BorderStroke(1.dp, RoseBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("lightbox_comments_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = "Buka komentar",
                                            tint = RoseDeep,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = comments.size.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = RoseDeep,
                                        )
                                    }
                                }
                            }

                            if (!partnerReaction.isNullOrBlank()) {
                                Text(
                                    text = "$partnerName bereaksi $partnerReaction",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoseDeep,
                                )
                            }
                        }
                    } else {
                        val maxDays = remember(editYear, editMonth) { daysInMonth(editYear, editMonth) }
                        LaunchedEffect(maxDays) {
                            if (editDay > maxDays) editDay = maxDays
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Edit Kenangan", style = MaterialTheme.typography.titleLarge, color = Ink)
                                TextButton(onClick = { showEditDatePicker = true }) {
                                    Icon(Icons.Rounded.CalendarMonth, null, tint = RoseBrand, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Kalender", color = RoseBrand)
                                }
                            }
                            OutlinedTextField(
                                value = editTitle,
                                onValueChange = { editTitle = it.take(80) },
                                label = { Text("Judul") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = editCaption,
                                onValueChange = { editCaption = it.take(1000) },
                                label = { Text("Cerita") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.weight(0.8f)) {
                                    OutlinedTextField(
                                        value = if (editDay in 1..31) editDay.toString() else "-",
                                        onValueChange = {},
                                        enabled = false,
                                        colors = activeDropdownColors(),
                                        label = { Text("Tgl") },
                                        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Box(modifier = Modifier.matchParentSize().clickable { dayMenuOpen = true })
                                    DropdownMenu(expanded = dayMenuOpen, onDismissRequest = { dayMenuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Tanpa tgl") },
                                            onClick = { editDay = 0; dayMenuOpen = false },
                                        )
                                        (1..maxDays).forEach { d ->
                                            DropdownMenuItem(
                                                text = { Text(d.toString()) },
                                                onClick = { editDay = d; dayMenuOpen = false },
                                            )
                                        }
                                    }
                                }
                                Box(modifier = Modifier.weight(1.25f)) {
                                    OutlinedTextField(
                                        value = monthLabel(editMonth).take(3),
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
                                                onClick = { editMonth = m.value; monthMenuOpen = false },
                                            )
                                        }
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = editYear.toString(),
                                        onValueChange = {},
                                        enabled = false,
                                        colors = activeDropdownColors(),
                                        label = { Text("Tahun") },
                                        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Box(modifier = Modifier.matchParentSize().clickable { yearMenuOpen = true })
                                    DropdownMenu(expanded = yearMenuOpen, onDismissRequest = { yearMenuOpen = false }) {
                                        yearChoices.forEach { y ->
                                            DropdownMenuItem(
                                                text = { Text(y.toString()) },
                                                onClick = { editYear = y; yearMenuOpen = false },
                                            )
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                album.uploaderOptions.forEach { opt ->
                                    val sel = editUploader == opt
                                    Surface(
                                        onClick = { editUploader = opt },
                                        shape = RoundedCornerShape(50),
                                        color = if (sel) RoseBrand else Ivory,
                                        border = BorderStroke(1.dp, if (sel) RoseBrand else PaperLine),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Text(
                                            text = opt,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (sel) Color.White else Ink,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { isEditing = false },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text("Batal") }
                                Button(
                                    onClick = {
                                        onUpdateMemory(
                                            currentMemory.id, editTitle, editCaption, editDay, editMonth, editYear, editUploader
                                        ) { ok -> if (ok) isEditing = false }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text("Simpan") }
                            }
                        }
                    }
                }
            }

            // In-dialog overlay comments sheet
            LightboxCommentsSheet(
                visible = showComments,
                comments = comments,
                currentUserId = currentUserId,
                defaultAuthorName = currentUserNickname,
                onDismiss = { showComments = false },
                onSendComment = { authorName, text, onDone ->
                    onAddComment(currentMemory.id, authorName, text, onDone)
                },
                onDeleteComment = { commentId ->
                    onDeleteComment(currentMemory.id, commentId)
                },
            )

            // In-dialog feedback pill (visible immediately above Dialog backdrop)
            androidx.compose.animation.AnimatedVisibility(
                visible = !inlineFeedback.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp, start = 20.dp, end = 20.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xE62E221F),
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        text = inlineFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }

    if (showEditDatePicker) {
        val safeDay = editDay.takeIf { it in 1..31 } ?: 1
        val initialUtcMillis = remember(editYear, editMonth, safeDay) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(editYear, editMonth - 1, safeDay)
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showEditDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            editYear = picked.get(Calendar.YEAR).coerceIn(1990, 2100)
                            editMonth = picked.get(Calendar.MONTH) + 1
                            editDay = picked.get(Calendar.DAY_OF_MONTH)
                        }
                        showEditDatePicker = false
                    }
                ) { Text("Pilih", color = RoseBrand, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDatePicker = false }) { Text("Batal") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Ivory,
            title = { Text("Hapus kenangan ini?") },
            text = { Text("Foto \"${currentMemory.title}\" akan dihapus permanen dari album berdua.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteMemory(currentMemory.id) { ok ->
                            if (ok && memories.size <= 1) onDismiss()
                        }
                    }
                ) {
                    Text("Hapus", color = DangerRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun ZoomableMemoryPhoto(
    memory: Memory,
    isCurrentPage: Boolean,
    onLoadOriginalPhoto: suspend (memoryId: String) -> OriginalPhotoData?,
    onZoomStateChanged: (Boolean) -> Unit,
) {
    val thumbBitmap = rememberThumbnailBitmap(memory.thumbDataUrl)
    var fullBitmap by remember(memory.id) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(memory.id) { mutableStateOf(true) }

    var scale by remember(memory.id) { mutableFloatStateOf(1f) }
    var offset by remember(memory.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(memory.id) {
        loading = true
        val original = onLoadOriginalPhoto(memory.id)
        if (original != null && original.bytes.isNotEmpty()) {
            val decoded = withContext(Dispatchers.Default) {
                ImageUtils.decodeOriginalBytesForDisplay(memory.id, original.bytes)
            }
            if (decoded != null) fullBitmap = decoded
        }
        loading = false
    }

    // Reset zoom when leaving this page
    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && (scale != 1f || offset != Offset.Zero)) {
            scale = 1f
            offset = Offset.Zero
        }
        if (isCurrentPage) {
            onZoomStateChanged(scale > 1.01f)
        }
    }

    LaunchedEffect(scale) {
        if (isCurrentPage) {
            onZoomStateChanged(scale > 1.01f)
        }
    }

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= 1f) return Offset.Zero
        val maxX = (containerSize.width * (targetScale - 1f)) / 2f
        val maxY = (containerSize.height * (targetScale - 1f)) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { containerSize = it }
            .pointerInput(memory.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    }
                )
            }
            .pointerInput(memory.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        val shouldHandle = pointerCount >= 2 || scale > 1.01f || zoomChange != 1f
                        if (shouldHandle) {
                            val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                            scale = nextScale
                            offset = clampOffset(offset + panChange, nextScale)
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val display = fullBitmap ?: thumbBitmap
        if (display != null) {
            Image(
                bitmap = display,
                contentDescription = memory.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        } else {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .background(CreamSoft, RoundedCornerShape(16.dp)),
            )
        }
        if (loading && fullBitmap == null) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.85f),
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .size(22.dp),
            )
        }
    }
}
