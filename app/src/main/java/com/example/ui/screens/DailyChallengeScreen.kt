package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import com.example.ui.icons.rounded.PhotoCamera
import com.example.ui.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.model.Album
import com.example.data.model.DailyChallengeEntry
import com.example.data.model.DailyChallengePrompt
import com.example.data.model.computeDailyChallengeStats
import com.example.data.model.dailyPromptForDate
import com.example.data.model.monthLabel
import com.example.data.util.parseIsoDate
import com.example.data.util.todayKey
import com.example.ui.components.AmbientBackground
import com.example.ui.components.WashiTape
import com.example.ui.components.rememberThumbnailBitmap
import com.example.ui.dialogs.DailyChallengeSubmitDialog
import com.example.ui.theme.BgThemePreset
import com.example.ui.theme.CaveatFont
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
import com.example.ui.theme.WashiMint
import com.example.ui.theme.WashiRose
import kotlinx.coroutines.delay
import java.util.Calendar

private data class PreviewMissionPhoto(
    val title: String,
    val author: String,
    val caption: String,
    val dataUrl: String,
    val cacheKey: String,
)

@Composable
fun DailyChallengeScreen(
    album: Album,
    entries: List<DailyChallengeEntry>,
    currentUserId: String,
    bgTheme: BgThemePreset,
    animationsEnabled: Boolean = true,
    applyBottomInset: Boolean = false,
    onSubmitPhoto: (
        dateKey: String,
        prompt: DailyChallengePrompt,
        photoDataUrl: String,
        caption: String,
        onDone: (Boolean) -> Unit,
    ) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    // Tick once per minute so countdown & midnight rollover stay accurate with near-zero battery usage
    var nowMinuteBucket by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000L) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                nowMinuteBucket = now / 60_000L
                val nextDelay = (60_000L - (now % 60_000L)).coerceIn(5_000L, 60_000L)
                delay(nextDelay)
            }
        }
    }

    val currentDateKey = remember(nowMinuteBucket) { todayKey(nowMinuteBucket * 60_000L) }
    val todayPrompt = remember(currentDateKey) { dailyPromptForDate(currentDateKey) }
    val isOwner = album.ownerUid == currentUserId
    val myName = if (isOwner) album.ownerNickname else album.partnerNickname
    val partnerName = if (isOwner) album.partnerNickname else album.ownerNickname

    val todayEntry = remember(entries, currentDateKey) {
        entries.firstOrNull { it.dateKey == currentDateKey }
    }
    val historyEntries = remember(entries, currentDateKey) {
        entries.filter { it.dateKey != currentDateKey && (it.hasOwnerPhoto || it.hasPartnerPhoto) }
    }
    val stats = remember(entries, currentDateKey) {
        computeDailyChallengeStats(entries, currentDateKey)
    }

    val myPhotoUrl = if (isOwner) todayEntry?.ownerPhotoDataUrl.orEmpty() else todayEntry?.partnerPhotoDataUrl.orEmpty()
    val myCaption = if (isOwner) todayEntry?.ownerCaption.orEmpty() else todayEntry?.partnerCaption.orEmpty()
    val partnerPhotoUrl = if (isOwner) todayEntry?.partnerPhotoDataUrl.orEmpty() else todayEntry?.ownerPhotoDataUrl.orEmpty()
    val partnerCaption = if (isOwner) todayEntry?.partnerCaption.orEmpty() else todayEntry?.ownerCaption.orEmpty()

    val hasMyPhoto = myPhotoUrl.isNotBlank()
    val hasPartnerPhoto = partnerPhotoUrl.isNotBlank()
    val bothDone = hasMyPhoto && hasPartnerPhoto

    val timeRemainingText = remember(nowMinuteBucket) {
        formatHoursMinutesToMidnight(nowMinuteBucket * 60_000L)
    }

    var showSubmitDialog by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<PreviewMissionPhoto?>(null) }

    val listState = rememberLazyListState()
    val isScrollingProvider = remember(listState) { { listState.isScrollInProgress } }

    AmbientBackground(
        preset = bgTheme,
        animateParticles = animationsEnabled,
        isScrollingProvider = isScrollingProvider,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (applyBottomInset) {
                        Modifier.safeDrawingPadding()
                    } else {
                        Modifier
                            .statusBarsPadding()
                            .displayCutoutPadding()
                    }
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 36.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Editorial Header (consistent with Impian & Galeri)
                item(key = "mission_header", contentType = "header") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${album.ownerNickname} & ${album.partnerNickname}",
                            fontFamily = CaveatFont,
                            fontSize = 20.sp,
                            color = RoseDeep,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Misi Foto Harian",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Ivory.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, PaperLine),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = RoseDeep,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = timeRemainingText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = InkMuted,
                                    )
                                }
                            }
                        }
                    }
                }

                // Today's Mission Hero Card
                item(key = "mission_today_card", contentType = "today_card") {
                    val cardBrush = remember(bothDone) {
                        Brush.verticalGradient(
                            if (bothDone) listOf(SageSoft.copy(alpha = 0.88f), Ivory)
                            else listOf(Ivory, RoseSoft.copy(alpha = 0.55f))
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Ivory,
                            border = BorderStroke(
                                1.dp,
                                if (bothDone) SageAccent.copy(alpha = 0.4f) else RoseBorder.copy(alpha = 0.9f),
                            ),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(cardBrush)
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Category + date + completion status
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (bothDone) SageSoft else RoseSoft,
                                            border = BorderStroke(
                                                1.dp,
                                                if (bothDone) SageAccent.copy(alpha = 0.35f) else RoseBorder,
                                            ),
                                        ) {
                                            Text(
                                                text = todayPrompt.category,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (bothDone) SageAccent else RoseDeep,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            )
                                        }
                                        Text(
                                            text = formatShortMissionDate(currentDateKey),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkMuted,
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (bothDone) SageAccent else Ivory.copy(alpha = 0.9f),
                                        border = if (bothDone) null else BorderStroke(1.dp, PaperLine),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (bothDone) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                            Text(
                                                text = when {
                                                    bothDone -> "Lengkap!"
                                                    hasMyPhoto -> "Menunggu $partnerName"
                                                    hasPartnerPhoto -> "Giliranmu!"
                                                    else -> "0/2 terkirim"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (bothDone) Color.White else RoseDeep,
                                            )
                                        }
                                    }
                                }

                                // Prompt Title & Hint
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Ivory.copy(alpha = 0.92f),
                                        border = BorderStroke(1.dp, PaperLine),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = todayPrompt.emoji, fontSize = 24.sp)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = todayPrompt.title,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Ink,
                                        )
                                        Text(
                                            text = todayPrompt.hint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkMuted,
                                        )
                                    }
                                }

                                // Side-by-side Polaroid slots (Me vs Partner)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MissionPolaroidSlot(
                                        label = myName,
                                        subLabel = "Kamu",
                                        photoDataUrl = myPhotoUrl,
                                        caption = myCaption,
                                        cacheKey = "${currentDateKey}_${if (isOwner) "owner" else "partner"}",
                                        isMine = true,
                                        onClick = {
                                            if (hasMyPhoto) {
                                                previewPhoto = PreviewMissionPhoto(
                                                    title = todayPrompt.title,
                                                    author = myName,
                                                    caption = myCaption,
                                                    dataUrl = myPhotoUrl,
                                                    cacheKey = "${currentDateKey}_${if (isOwner) "owner" else "partner"}",
                                                )
                                            } else {
                                                showSubmitDialog = true
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    MissionPolaroidSlot(
                                        label = partnerName,
                                        subLabel = "Pasangan",
                                        photoDataUrl = partnerPhotoUrl,
                                        caption = partnerCaption,
                                        cacheKey = "${currentDateKey}_${if (isOwner) "partner" else "owner"}",
                                        isMine = false,
                                        onClick = {
                                            if (hasPartnerPhoto) {
                                                previewPhoto = PreviewMissionPhoto(
                                                    title = todayPrompt.title,
                                                    author = partnerName,
                                                    caption = partnerCaption,
                                                    dataUrl = partnerPhotoUrl,
                                                    cacheKey = "${currentDateKey}_${if (isOwner) "partner" else "owner"}",
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                // Primary Action Button
                                Button(
                                    onClick = { showSubmitDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (hasMyPhoto) Ink else RoseBrand,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("mission_upload_cta"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (hasMyPhoto) "Ganti Foto Misiku" else "Kirim Foto Misi Hari Ini",
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                Text(
                                    text = "Tersimpan khusus di tab Misi agar Galeri utama tetap rapi.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        WashiTape(
                            color = if (bothDone) WashiMint else WashiRose,
                            width = 74.dp,
                            height = 16.dp,
                            rotationDegrees = -1.8f,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }

                // Compact Stats Row
                item(key = "mission_stats", contentType = "stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MissionStatBox(
                            label = "Selesai Berdua",
                            value = stats.bothCompletedCount.toString(),
                            accent = SageAccent,
                            modifier = Modifier.weight(1f),
                        )
                        MissionStatBox(
                            label = "Streak Misi",
                            value = "${stats.currentMissionStreak} hr",
                            accent = RoseBrand,
                            modifier = Modifier.weight(1f),
                        )
                        MissionStatBox(
                            label = "Hari Aktif",
                            value = stats.totalParticipatedCount.toString(),
                            accent = Ink,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // History Section Title
                item(key = "history_title", contentType = "section_title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, start = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Riwayat Misi",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Ink,
                        )
                        if (historyEntries.isNotEmpty()) {
                            Text(
                                text = "${historyEntries.size} hari terakhir",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                }

                if (historyEntries.isEmpty()) {
                    item(key = "history_empty", contentType = "empty") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Ivory.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, PaperLine),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(text = "📷", fontSize = 28.sp)
                                Text(
                                    text = "Belum ada riwayat misi",
                                    fontFamily = CaveatFont,
                                    fontSize = 24.sp,
                                    color = Ink,
                                )
                                Text(
                                    text = "Setiap hari tema foto otomatis berganti. Yuk mulai kirim foto misi pertama kalian hari ini!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = historyEntries,
                        key = { it.dateKey },
                        contentType = { "mission_history" },
                    ) { entry ->
                        MissionHistoryCard(
                            entry = entry,
                            ownerName = album.ownerNickname,
                            partnerName = album.partnerNickname,
                            onPreview = { previewPhoto = it },
                        )
                    }
                }
            }
        }
    }

    if (showSubmitDialog) {
        DailyChallengeSubmitDialog(
            prompt = todayPrompt,
            existingPhotoDataUrl = myPhotoUrl,
            existingCaption = myCaption,
            cacheKey = "${currentDateKey}_${if (isOwner) "owner" else "partner"}",
            onDismiss = { showSubmitDialog = false },
            onSubmit = { dataUrl, cap, onDone ->
                onSubmitPhoto(currentDateKey, todayPrompt, dataUrl, cap, onDone)
            },
        )
    }

    previewPhoto?.let { preview ->
        MissionPhotoPreviewDialog(
            preview = preview,
            onDismiss = { previewPhoto = null },
        )
    }
}

@Composable
private fun MissionPolaroidSlot(
    label: String,
    subLabel: String,
    photoDataUrl: String,
    caption: String,
    cacheKey: String,
    isMine: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberThumbnailBitmap(photoDataUrl, cacheKey = cacheKey)
    val hasPhoto = photoDataUrl.isNotBlank()

    Box(
        modifier = modifier
            .drawBehind {
                drawRoundRect(
                    color = PaperLine.copy(alpha = 0.5f),
                    topLeft = Offset(2.dp.toPx(), 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                )
            }
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Ivory,
            border = BorderStroke(
                1.dp,
                when {
                    hasPhoto -> RoseBorder
                    isMine -> RoseBrand.copy(alpha = 0.45f)
                    else -> PaperLine
                },
            ),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = isMine || hasPhoto, onClick = onClick)
                .testTag(if (isMine) "mission_slot_me" else "mission_slot_partner"),
        ) {
            Column(
                modifier = Modifier.padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.95f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CreamSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasPhoto && bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Foto misi $label",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (hasPhoto) {
                        Text(text = "Memuat...", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(8.dp),
                        ) {
                            Icon(
                                imageVector = if (isMine) Icons.Rounded.PhotoCamera else Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = if (isMine) RoseBrand.copy(alpha = 0.7f) else RoseBorder,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(
                                text = if (isMine) "Tap kirim" else "Menunggu",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = InkMuted,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                Column(modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            fontFamily = CaveatFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Ivory.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, PaperLine),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MissionHistoryCard(
    entry: DailyChallengeEntry,
    ownerName: String,
    partnerName: String,
    onPreview: (PreviewMissionPhoto) -> Unit,
) {
    val ownerBitmap = rememberThumbnailBitmap(entry.ownerPhotoDataUrl, cacheKey = "${entry.dateKey}_owner")
    val partnerBitmap = rememberThumbnailBitmap(entry.partnerPhotoDataUrl, cacheKey = "${entry.dateKey}_partner")
    val formattedDate = remember(entry.dateKey) { formatShortMissionDate(entry.dateKey) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Ivory.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, if (entry.isBothCompleted) SageAccent.copy(alpha = 0.35f) else PaperLine),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = entry.promptEmoji, fontSize = 18.sp)
                    Column {
                        Text(
                            text = entry.promptTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                }
                if (entry.isBothCompleted) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SageSoft,
                    ) {
                        Text(
                            text = "Lengkap",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SageAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryThumbSlot(
                    name = ownerName,
                    hasPhoto = entry.hasOwnerPhoto,
                    bitmap = ownerBitmap,
                    onClick = {
                        if (entry.hasOwnerPhoto) {
                            onPreview(
                                PreviewMissionPhoto(
                                    title = entry.promptTitle,
                                    author = ownerName,
                                    caption = entry.ownerCaption,
                                    dataUrl = entry.ownerPhotoDataUrl,
                                    cacheKey = "${entry.dateKey}_owner",
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                HistoryThumbSlot(
                    name = partnerName,
                    hasPhoto = entry.hasPartnerPhoto,
                    bitmap = partnerBitmap,
                    onClick = {
                        if (entry.hasPartnerPhoto) {
                            onPreview(
                                PreviewMissionPhoto(
                                    title = entry.promptTitle,
                                    author = partnerName,
                                    caption = entry.partnerCaption,
                                    dataUrl = entry.partnerPhotoDataUrl,
                                    cacheKey = "${entry.dateKey}_partner",
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HistoryThumbSlot(
    name: String,
    hasPhoto: Boolean,
    bitmap: androidx.compose.ui.graphics.ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.1f)
                .clip(RoundedCornerShape(10.dp))
                .background(CreamSoft)
                .clickable(enabled = hasPhoto, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (hasPhoto && bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Foto misi $name",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = if (hasPhoto) "Memuat..." else "—",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MissionPhotoPreviewDialog(
    preview: PreviewMissionPhoto,
    onDismiss: () -> Unit,
) {
    val bitmap = rememberThumbnailBitmap(preview.dataUrl, cacheKey = preview.cacheKey)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = Ivory,
            border = BorderStroke(1.dp, PaperLine),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preview.author,
                            fontFamily = CaveatFont,
                            fontSize = 24.sp,
                            color = Ink,
                        )
                        Text(
                            text = preview.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = InkMuted)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CreamSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = preview.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                if (preview.caption.isNotBlank()) {
                    Text(
                        text = preview.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink,
                    )
                }
            }
        }
    }
}

private fun formatShortMissionDate(dateKey: String): String {
    val (y, m, d) = parseIsoDate(dateKey)
    return "$d ${monthLabel(m).take(3)} $y"
}

private fun formatHoursMinutesToMidnight(nowMillis: Long): String {
    val midnight = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val remainMinutes = ((midnight.timeInMillis - nowMillis) / 60_000L).coerceAtLeast(1L)
    val h = remainMinutes / 60L
    val m = remainMinutes % 60L
    return if (h > 0) "${h}j ${m}m" else "${m}m"
}
