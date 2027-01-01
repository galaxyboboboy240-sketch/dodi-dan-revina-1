package com.example.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import com.example.ui.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.MemoryComment
import com.example.data.util.formatCommentTime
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

@Composable
fun LightboxCommentsSheet(
    visible: Boolean,
    comments: List<MemoryComment>,
    currentUserId: String,
    defaultAuthorName: String,
    onDismiss: () -> Unit,
    onSendComment: (authorName: String, text: String, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteComment: (commentId: String) -> Unit,
) {
    var draftText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(comments.size, visible) {
        if (visible && comments.isNotEmpty()) {
            listState.animateScrollToItem(comments.lastIndex)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = Cream,
                    border = BorderStroke(1.dp, PaperLine),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 280.dp, max = 500.dp)
                        .imePadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = RoseBrand,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Komentar (${comments.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Ink,
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("comments_close_button"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Tutup komentar", tint = InkMuted)
                            }
                        }

                        HorizontalDivider(color = PaperLine)

                        // Comment list
                        if (comments.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Belum ada komentar",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Ink,
                                )
                                Text(
                                    text = "Tulis pesan manis untuk kenangan ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                            ) {
                                items(comments, key = { it.id }) { comment ->
                                    val isMine = comment.authorUid == currentUserId
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isMine) RoseSoft.copy(alpha = 0.72f) else Ivory,
                                        border = BorderStroke(1.dp, if (isMine) RoseBorder else PaperLine),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = comment.authorName.ifBlank { "Pasangan" },
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isMine) RoseDeep else Ink,
                                                    )
                                                    Text(
                                                        text = formatCommentTime(comment.createdAt?.toDate()?.time),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = InkMuted,
                                                    )
                                                }
                                                Text(
                                                    text = comment.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Ink,
                                                )
                                            }
                                            IconButton(
                                                onClick = { pendingDeleteId = comment.id },
                                                modifier = Modifier.testTag("delete_comment_${comment.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Hapus komentar",
                                                    tint = InkMuted.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = PaperLine)

                        // Composer row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { draftText = it.take(500) },
                                placeholder = { Text("Tulis komentar...") },
                                maxLines = 3,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("comment_input_field"),
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (draftText.isNotBlank() && !isSending) RoseBrand else RoseBorder.copy(alpha = 0.5f),
                            ) {
                                IconButton(
                                    onClick = {
                                        val clean = draftText.trim()
                                        if (clean.isNotEmpty() && !isSending) {
                                            isSending = true
                                            onSendComment(defaultAuthorName, clean) { ok ->
                                                isSending = false
                                                if (ok) draftText = ""
                                            }
                                        }
                                    },
                                    enabled = draftText.isNotBlank() && !isSending,
                                    modifier = Modifier.testTag("comment_send_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Kirim komentar",
                                        tint = Color.White,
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

    val deleteTarget = pendingDeleteId
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = Ivory,
            title = { Text("Hapus komentar?") },
            text = { Text("Komentar ini akan dihapus dari kenangan.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteId = null
                        onDeleteComment(deleteTarget)
                    }
                ) {
                    Text("Hapus", color = DangerRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text("Batal")
                }
            },
        )
    }
}
