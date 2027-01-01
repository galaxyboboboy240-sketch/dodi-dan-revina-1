package com.example.ui.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.outlined.AddPhotoAlternate
import com.example.ui.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DailyChallengePrompt
import com.example.data.util.ImageUtils
import com.example.ui.components.rememberThumbnailBitmap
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

@Composable
fun DailyChallengeSubmitDialog(
    prompt: DailyChallengePrompt,
    existingPhotoDataUrl: String,
    existingCaption: String,
    cacheKey: String,
    onDismiss: () -> Unit,
    onSubmit: (photoDataUrl: String, caption: String, onDone: (Boolean) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedPreview by remember { mutableStateOf<ImageBitmap?>(null) }
    var caption by remember(existingCaption) { mutableStateOf(existingCaption) }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }

    val existingBitmap = rememberThumbnailBitmap(existingPhotoDataUrl, cacheKey = cacheKey)

    LaunchedEffect(pickedUri) {
        pickedPreview = pickedUri?.let { uri ->
            ImageUtils.decodePreviewThumbnail(context, uri, maxDim = 420)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            errorText = ""
        }
    }

    val displayBitmap = pickedPreview ?: existingBitmap
    val canSubmit = (pickedUri != null || existingPhotoDataUrl.isNotBlank()) && !isSaving

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = Ivory,
            border = BorderStroke(1.dp, PaperLine),
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = prompt.emoji, fontSize = 22.sp)
                        Column {
                            Text(
                                text = "Kirim Foto Misi",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Ink,
                            )
                            Text(
                                text = prompt.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                                maxLines = 1,
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("mission_dialog_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = InkMuted)
                    }
                }

                // Zero-permission Photo Picker frame
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CreamSoft,
                    border = BorderStroke(1.dp, if (displayBitmap != null) RoseBorder else PaperLine),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = !isSaving) {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("mission_pick_photo_area"),
                ) {
                    if (displayBitmap != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                bitmap = displayBitmap,
                                contentDescription = "Pratinjau foto misi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Ivory.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, PaperLine),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = null,
                                        tint = RoseDeep,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Ganti foto",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = RoseDeep,
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = RoseSoft,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = RoseBrand,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Ketuk untuk pilih foto misi",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Ink,
                            )
                            Text(
                                text = "Disimpan terpisah di tab Misi & otomatis dikompres ringan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(200) },
                    label = { Text("Catatan singkat (opsional)") },
                    placeholder = { Text("Ceritain dikit tentang fotomu...") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RoseBrand,
                        unfocusedBorderColor = PaperLine,
                        focusedContainerColor = CreamSoft.copy(alpha = 0.45f),
                        unfocusedContainerColor = CreamSoft.copy(alpha = 0.35f),
                        cursorColor = RoseBrand,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mission_caption_input"),
                )

                if (errorText.isNotBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PaperLine),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Batal", color = InkMuted)
                    }
                    Button(
                        onClick = {
                            if (!canSubmit) return@Button
                            isSaving = true
                            errorText = ""
                            scope.launch {
                                try {
                                    val dataUrl = if (pickedUri != null) {
                                        ImageUtils.prepareCompactDataUrl(context, pickedUri!!)
                                    } else {
                                        existingPhotoDataUrl
                                    }
                                    onSubmit(dataUrl, caption) { ok ->
                                        isSaving = false
                                        if (ok) onDismiss()
                                        else errorText = "Gagal mengirim foto. Coba lagi."
                                    }
                                } catch (e: Exception) {
                                    isSaving = false
                                    errorText = e.message ?: "Foto tidak dapat diproses."
                                }
                            }
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("mission_submit_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mengirim...")
                        } else {
                            Text(if (existingPhotoDataUrl.isNotBlank()) "Perbarui" else "Kirim Foto")
                        }
                    }
                }
            }
        }
    }
}
