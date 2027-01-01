package com.example.ui.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.outlined.AddPhotoAlternate
import com.example.ui.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import com.example.ui.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.WidgetCacheStore
import com.example.data.model.Album
import com.example.data.model.Memory
import com.example.data.model.StreakState
import com.example.data.model.WidgetNote
import com.example.data.util.ImageUtils
import com.example.data.util.evaluateStreak
import com.example.ui.components.rememberThumbnailBitmap
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarm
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
import com.example.ui.theme.SageAccent
import com.example.ui.theme.SageSoft
import com.example.widget.OurMemoriesWidgetProvider
import kotlinx.coroutines.launch

private val QUICK_WIDGET_MESSAGES = listOf(
    "Sayang, aku minta maaf ya 🥺",
    "Kangen banget sama kamu ❤️",
    "Jangan lupa makan ya 🍜",
    "Semangat hari ini! ✨",
    "Aku sayang kamu banget 💕",
)

@Composable
fun WidgetComposerDialog(
    album: Album,
    memories: List<Memory>,
    streakState: StreakState?,
    currentNote: WidgetNote?,
    currentUserId: String,
    currentUserNickname: String,
    onDismiss: () -> Unit,
    onSendNote: (message: String, photoDataUrl: String, mode: String, onComplete: (Boolean) -> Unit) -> Unit,
    onReactToNote: (emoji: String, onComplete: (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isCurrentNoteFromMe = currentNote != null &&
        currentNote.mode == "note" &&
        currentNote.senderUid.isNotBlank() &&
        currentNote.senderUid == currentUserId &&
        (currentNote.message.isNotBlank() || currentNote.photoDataUrl.isNotBlank())
    val isCurrentNoteFromPartner = currentNote != null &&
        currentNote.mode == "note" &&
        currentNote.senderUid.isNotBlank() &&
        currentNote.senderUid != currentUserId &&
        (currentNote.message.isNotBlank() || currentNote.photoDataUrl.isNotBlank())
    val targetPartnerName = remember(album, currentUserId) {
        if (album.ownerUid == currentUserId) album.partnerNickname.ifBlank { "Pasangan" }
        else album.ownerNickname.ifBlank { "Pasangan" }
    }

    var message by remember(currentNote?.message, currentNote?.senderUid) {
        mutableStateOf(
            if (isCurrentNoteFromMe) currentNote?.message.orEmpty() else ""
        )
    }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pickedPhotoPreview by remember { mutableStateOf<ImageBitmap?>(null) }
    var keepExistingPhoto by remember(currentNote?.photoDataUrl, currentNote?.senderUid) {
        mutableStateOf(isCurrentNoteFromMe && !currentNote?.photoDataUrl.isNullOrBlank())
    }
    var isSending by remember { mutableStateOf(false) }
    var isReacting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    var showManualPinHint by remember { mutableStateOf(false) }
    val noteHistory = remember(
        currentNote?.updatedAt,
        currentNote?.reactionEmoji,
        currentNote?.reactedByUid,
        currentNote?.reactedAtMs,
    ) {
        WidgetCacheStore.readNoteHistory(context)
    }

    val annivBadge = remember(album.anniversaryDate) {
        "💞 ${WidgetCacheStore.anniversaryBadgeText(album.anniversaryDate)}"
    }
    val evaluatedStreak = remember(streakState, album.isPartnerJoined) {
        evaluateStreak(streakState, album.isPartnerJoined)
    }
    val fallbackMemory = remember(memories) { memories.firstOrNull() }
    val existingNoteBitmap = rememberThumbnailBitmap(
        if (keepExistingPhoto) currentNote?.photoDataUrl.orEmpty() else ""
    )
    val fallbackMemoryBitmap = rememberThumbnailBitmap(fallbackMemory?.thumbDataUrl.orEmpty())

    LaunchedEffect(pickedPhotoUri) {
        pickedPhotoPreview = pickedPhotoUri?.let { uri ->
            ImageUtils.decodePreviewThumbnail(context, uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            keepExistingPhoto = false
            errorText = ""
        }
    }

    val previewBitmap = pickedPhotoPreview ?: existingNoteBitmap ?: fallbackMemoryBitmap
    val previewTitle = when {
        message.isNotBlank() -> message
        pickedPhotoUri != null || keepExistingPhoto -> "Foto spesial untuk kamu ❤️"
        fallbackMemory != null -> fallbackMemory.title
        else -> "Kirim pesan atau foto ke widget pasangan ❤️"
    }
    val previewBadge = when {
        message.isNotBlank() || pickedPhotoUri != null || keepExistingPhoto -> "💌 Dari $currentUserNickname"
        fallbackMemory != null -> "📸 ${album.title}"
        else -> "💌 Our Memories"
    }

    Dialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 700.dp),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Widget Layar Utama",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink,
                        )
                        Text(
                            text = "Kirim pesan & foto langsung ke widget layar utama pasangan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                    IconButton(
                        onClick = { if (!isSending) onDismiss() },
                        enabled = !isSending,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = InkMuted)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Live Widget Preview
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (message.isNotBlank() || pickedPhotoUri != null || keepExistingPhoto) {
                                "Pratinjau di layar utama $targetPartnerName (tidak tampil di HP-mu)"
                            } else {
                                "Pratinjau widget di layar utama"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Ivory,
                            border = BorderStroke(1.dp, PaperLine),
                            shadowElevation = 3.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Ivory, Color(0xFFFBF0F3))
                                        )
                                    )
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 108.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CreamSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (previewBitmap != null) {
                                        Image(
                                            bitmap = previewBitmap,
                                            contentDescription = "Pratinjau foto widget",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = null,
                                            tint = RoseBrand,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = previewBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = RoseDeep,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = InkMuted,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }

                                    Text(
                                        text = previewTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Ink,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = RoseSoft,
                                            border = BorderStroke(1.dp, RoseBorder),
                                        ) {
                                            Text(
                                                text = annivBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = RoseDeep,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = AmberSoft,
                                            border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.25f)),
                                        ) {
                                            Text(
                                                text = "🔥 ${evaluatedStreak.activeCount}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = AmberWarm,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active note banner: clearly distinguish partner's received note vs your sent note + heart reaction receipt
                    if (isCurrentNoteFromPartner || isCurrentNoteFromMe) {
                        val activeNote = currentNote
                        val bannerTitle = if (isCurrentNoteFromPartner) {
                            "Diterima dari ${activeNote.senderName.ifBlank { targetPartnerName }}"
                        } else {
                            "Terkirim ke widget $targetPartnerName"
                        }
                        val bannerBody = activeNote.message.ifBlank { "Foto spesial terkirim ❤️" }
                        val bannerActionLabel = if (isCurrentNoteFromPartner) "Mode Acak" else "Tarik"
                        val hasReacted = activeNote.hasReaction
                        val reactedByPartner = isCurrentNoteFromMe && hasReacted && activeNote.reactedByUid != currentUserId
                        val reactedByMe = isCurrentNoteFromPartner && hasReacted && activeNote.reactedByUid == currentUserId
                        val reactionTimeText = WidgetCacheStore.formatWidgetTime(activeNote.reactedAtMs)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = RoseSoft.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, RoseBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bannerTitle,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = RoseDeep,
                                        )
                                        Text(
                                            text = "\"$bannerBody\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Ink,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            isSending = true
                                            onSendNote("", "", "memory") { ok ->
                                                isSending = false
                                                if (ok) {
                                                    message = ""
                                                    pickedPhotoUri = null
                                                    keepExistingPhoto = false
                                                }
                                            }
                                        },
                                        enabled = !isSending && !isReacting,
                                    ) {
                                        Text(bannerActionLabel, color = RoseBrand, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Receipt status or quick reaction button
                                if (isCurrentNoteFromMe) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (reactedByPartner) SageSoft else Ivory.copy(alpha = 0.85f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (reactedByPartner) SageAccent.copy(alpha = 0.45f) else PaperLine,
                                        ),
                                    ) {
                                        Text(
                                            text = if (reactedByPartner) {
                                                val who = activeNote.reactedByName.ifBlank { targetPartnerName }
                                                val whenPart = if (reactionTimeText.isNotBlank()) " · $reactionTimeText" else ""
                                                "${activeNote.reactionEmoji} Dibaca & disukai $who$whenPart"
                                            } else {
                                                "Menunggu reaksi ❤️ dari $targetPartnerName"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = if (reactedByPartner) SageAccent else InkMuted,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (reactedByMe) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = SageSoft,
                                                border = BorderStroke(1.dp, SageAccent.copy(alpha = 0.45f)),
                                                modifier = Modifier.testTag("widget_dialog_reacted_badge"),
                                            ) {
                                                val whenPart = if (reactionTimeText.isNotBlank()) " · $reactionTimeText" else ""
                                                Text(
                                                    text = "${activeNote.reactionEmoji} Terkirim ke ${activeNote.senderName.ifBlank { targetPartnerName }}$whenPart",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = SageAccent,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            ) {
                                                com.example.data.model.PARTNER_NOTE_REACTIONS.forEach { emoji ->
                                                    Surface(
                                                        onClick = {
                                                            if (!isReacting && !isSending) {
                                                                isReacting = true
                                                                onReactToNote(emoji) { _ ->
                                                                    isReacting = false
                                                                }
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(50),
                                                        color = if (emoji == "❤️") RoseBrand else Ivory,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (emoji == "❤️") RoseBrand else RoseBorder,
                                                        ),
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag(if (emoji == "❤️") "widget_dialog_react_button" else "widget_dialog_react_$emoji"),
                                                    ) {
                                                        Text(
                                                            text = if (isReacting && emoji == "❤️") "..." else emoji,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "Balas cepat",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = InkMuted,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick message chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Pesan cepat",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QUICK_WIDGET_MESSAGES.forEach { preset ->
                                Surface(
                                    onClick = {
                                        if (!isSending) {
                                            message = preset
                                            errorText = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (message == preset) RoseSoft else Ivory,
                                    border = BorderStroke(
                                        1.dp,
                                        if (message == preset) RoseBrand else PaperLine,
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (message == preset) RoseDeep else Ink,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Custom message input
                    OutlinedTextField(
                        value = message,
                        onValueChange = {
                            message = it.take(200)
                            errorText = ""
                        },
                        enabled = !isSending,
                        label = { Text("Tulis pesan untuk pasangan") },
                        placeholder = { Text("Misal: Sayang aku minta maaf ya 🥺") },
                        supportingText = {
                            Text("${message.length}/200 karakter")
                        },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("widget_message_input"),
                    )

                    // Optional photo attachment
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isSending,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RoseBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("widget_pick_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = RoseBrand,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    pickedPhotoUri != null -> "Ganti Foto Dipilih"
                                    keepExistingPhoto -> "Ganti Foto Widget"
                                    else -> "Sertakan Foto (Opsional)"
                                },
                                color = RoseDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (pickedPhotoUri != null || keepExistingPhoto) {
                            IconButton(
                                onClick = {
                                    pickedPhotoUri = null
                                    keepExistingPhoto = false
                                },
                                enabled = !isSending,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = CreamSoft,
                                    border = BorderStroke(1.dp, PaperLine),
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus foto",
                                            tint = InkMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (errorText.isNotBlank()) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed,
                        )
                    }

                    // Pin widgets card: separate personal Memories widget vs Partner Note widget
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Ivory,
                        border = BorderStroke(1.dp, PaperLine),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = null,
                                    tint = RoseBrand,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Pasang Widget di Layar Utama",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Ink,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val pinned = OurMemoriesWidgetProvider.requestPinWidget(context)
                                        if (pinned) {
                                            onFeedback("Konfirmasi penambahan Widget Kenangan di layar utama.")
                                            showManualPinHint = false
                                        } else {
                                            showManualPinHint = true
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, RoseBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("widget_pin_button"),
                                ) {
                                    Text(
                                        text = "Kenangan & Streak",
                                        color = RoseDeep,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val pinned = OurMemoriesWidgetProvider.requestPinPartnerWidget(context)
                                        if (pinned) {
                                            onFeedback("Konfirmasi penambahan Widget Pesan Pasangan di layar utama.")
                                            showManualPinHint = false
                                        } else {
                                            showManualPinHint = true
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PaperLine),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("widget_pin_partner_button"),
                                ) {
                                    Text(
                                        text = "Pesan Pasangan",
                                        color = Ink,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = if (showManualPinHint) {
                                    "Tekan lama area kosong di layar utama HP → pilih Widget → cari \"Our Memories\" lalu seret widget yang diinginkan."
                                } else {
                                    "Kenangan & Streak hanya menggulir foto yang tanggal dan tahunnya sesuai hari ini (ringan & hemat RAM, diam jika kurang dari 2 foto). Pesan Pasangan dilengkapi tombol cepat Kirim ❤️ agar langsung tahu pesan sudah dibaca."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }

                    // Lightweight local history of recent widget notes (text-only)
                    if (noteHistory.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Ivory,
                            border = BorderStroke(1.dp, PaperLine),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("widget_history_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Riwayat Pesan Widget",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Ink,
                                )
                                noteHistory.take(5).forEach { entry ->
                                    val isFromMe = entry.senderUid == currentUserId
                                    val timeLabel = WidgetCacheStore.formatWidgetTime(entry.sentAtMs)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isFromMe) CreamSoft.copy(alpha = 0.7f) else RoseSoft.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, if (isFromMe) PaperLine else RoseBorder.copy(alpha = 0.7f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = if (isFromMe) "Kamu" else entry.senderName.ifBlank { targetPartnerName },
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isFromMe) InkMuted else RoseDeep,
                                                    )
                                                    if (timeLabel.isNotBlank()) {
                                                        Text(
                                                            text = timeLabel,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = InkMuted,
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = buildString {
                                                        if (entry.hasPhoto) append("📷 ")
                                                        append(entry.message.ifBlank { "Foto spesial" })
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Ink,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (entry.reactionEmoji.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = SageSoft,
                                                    border = BorderStroke(1.dp, SageAccent.copy(alpha = 0.4f)),
                                                ) {
                                                    Text(
                                                        text = entry.reactionEmoji,
                                                        fontSize = 12.sp,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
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

                // Footer buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSending,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("Tutup")
                    }
                    Button(
                        onClick = {
                            val cleanMsg = message.trim()
                            if (cleanMsg.isBlank() && pickedPhotoUri == null && !keepExistingPhoto) {
                                errorText = "Tulis pesan atau pilih foto dulu ya."
                                return@Button
                            }
                            scope.launch {
                                isSending = true
                                errorText = ""
                                val finalPhotoDataUrl = when {
                                    pickedPhotoUri != null -> {
                                        val prepared = WidgetCacheStore.prepareCompactNotePhotoDataUrl(
                                            context, pickedPhotoUri!!
                                        )
                                        if (prepared == null) {
                                            isSending = false
                                            errorText = "Foto tidak dapat diproses. Coba foto lain."
                                            return@launch
                                        }
                                        prepared
                                    }
                                    keepExistingPhoto -> currentNote?.photoDataUrl.orEmpty()
                                    else -> ""
                                }
                                onSendNote(cleanMsg, finalPhotoDataUrl, "note") { ok ->
                                    isSending = false
                                    if (ok) onDismiss()
                                }
                            }
                        },
                        enabled = !isSending,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp)
                            .testTag("widget_send_button"),
                    ) {
                        Icon(
                            imageVector = if (isSending) Icons.Rounded.AutoAwesome else Icons.Rounded.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSending) "Mengirim..." else "Kirim ke Pasangan",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
