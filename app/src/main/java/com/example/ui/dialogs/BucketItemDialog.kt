package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BUCKET_LIST_EMOJIS
import com.example.data.model.BucketCategory
import com.example.data.model.BucketItem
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BucketItemDialog(
    editingItem: BucketItem? = null,
    prefillTitle: String = "",
    prefillCategory: BucketCategory = BucketCategory.DATE,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        note: String,
        category: BucketCategory,
        emoji: String,
        onComplete: (Boolean) -> Unit,
    ) -> Unit,
) {
    val isEditing = editingItem != null
    var title by remember(editingItem, prefillTitle) {
        mutableStateOf(editingItem?.title ?: prefillTitle)
    }
    var note by remember(editingItem) {
        mutableStateOf(editingItem?.note.orEmpty())
    }
    var selectedCategory by remember(editingItem, prefillCategory) {
        mutableStateOf(
            if (editingItem != null) BucketCategory.fromId(editingItem.category) else prefillCategory
        )
    }
    var selectedEmoji by remember(editingItem, prefillCategory) {
        mutableStateOf(editingItem?.emoji ?: prefillCategory.emoji)
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 640.dp),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Edit Impian" else "Impian Baru",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink,
                        )
                        Text(
                            text = "Simpan rencana kencan, liburan, atau mimpi kalian berdua.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        enabled = !isSaving,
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
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it.take(80)
                            errorText = ""
                        },
                        enabled = !isSaving,
                        label = { Text("Apa impian atau rencananya?") },
                        placeholder = { Text("Misal: Road trip ke Jogja berdua") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bucket_title_input"),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Kategori",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BucketCategory.entries.forEach { cat ->
                                val selected = selectedCategory == cat
                                Surface(
                                    onClick = {
                                        if (!isSaving) {
                                            selectedCategory = cat
                                            selectedEmoji = cat.emoji
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) RoseSoft else Ivory,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) RoseBrand else PaperLine,
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("bucket_cat_${cat.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(text = cat.emoji, fontSize = 14.sp)
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) RoseDeep else Ink,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Ikon emoji",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BUCKET_LIST_EMOJIS.forEach { emoji ->
                                val selected = selectedEmoji == emoji
                                Surface(
                                    onClick = { if (!isSaving) selectedEmoji = emoji },
                                    shape = CircleShape,
                                    color = if (selected) RoseSoft else Ivory,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) RoseBorder else PaperLine,
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 20.sp)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(400) },
                        enabled = !isSaving,
                        label = { Text("Catatan atau lokasi (opsional)") },
                        placeholder = { Text("Misal: Berangkat pagi, cari spot sunset terbaik") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bucket_note_input"),
                    )

                    if (errorText.isNotBlank()) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            val cleanTitle = title.trim()
                            if (cleanTitle.isEmpty()) {
                                errorText = "Tuliskan judul impian terlebih dahulu."
                                return@Button
                            }
                            isSaving = true
                            errorText = ""
                            onSave(cleanTitle, note.trim(), selectedCategory, selectedEmoji) { ok ->
                                isSaving = false
                                if (ok) onDismiss()
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("bucket_save_button"),
                    ) {
                        Text(
                            text = when {
                                isSaving -> "Menyimpan..."
                                isEditing -> "Simpan Perubahan"
                                else -> "Tambah ke Daftar"
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
