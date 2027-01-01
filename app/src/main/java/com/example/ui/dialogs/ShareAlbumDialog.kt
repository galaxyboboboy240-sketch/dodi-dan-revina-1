package com.example.ui.dialogs

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import com.example.ui.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.rounded.ContentCopy
import com.example.ui.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import com.example.ui.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Album
import com.example.data.model.SavedBook
import com.example.data.util.DiskCacheStats
import com.example.data.util.ImageUtils
import com.example.data.util.formatIndonesianDate
import com.example.data.util.isValidIsoDate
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

@Composable
fun ShareAlbumDialog(
    album: Album,
    savedBooks: List<SavedBook>,
    isOwner: Boolean,
    userEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onRegenerateCode: () -> Unit,
    onSelectBook: (String) -> Unit,
    onOpenCreateOrJoin: () -> Unit,
    onSaveSettings: (title: String, anniversaryDate: String, ownerNick: String, partnerNick: String) -> Unit,
    onCopyFeedback: (String) -> Unit,
    onSignOut: () -> Unit,
    onResetPinAndSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var editTitle by remember(album) { mutableStateOf(album.title) }
    var editDate by remember(album) { mutableStateOf(album.anniversaryDate) }
    var editOwnerNick by remember(album) { mutableStateOf(album.ownerNickname) }
    var editPartnerNick by remember(album) { mutableStateOf(album.partnerNickname) }
    var settingsError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var cacheStats by remember { mutableStateOf(DiskCacheStats(0, 0L)) }
    var isClearingCache by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheStats = withContext(Dispatchers.IO) { ImageUtils.getDiskCacheStats(context) }
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Album & Pasangan", style = MaterialTheme.typography.headlineMedium, color = Ink)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = InkMuted)
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = RoseSoft.copy(alpha = 0.45f),
                    contentColor = RoseDeep,
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Undangan") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Buku") })
                    if (isOwner) {
                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Atur") })
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (selectedTab) {
                        0 -> {
                            // Connection status pill
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (album.isPartnerJoined) SageSoft else RoseSoft,
                                border = BorderStroke(1.dp, if (album.isPartnerJoined) SageAccent.copy(alpha = 0.4f) else RoseBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (album.isPartnerJoined) SageAccent else RoseBrand,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (album.isPartnerJoined) "2/2 akun Google terhubung" else "1/2 akun terhubung • Menunggu pasangan",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (album.isPartnerJoined) SageAccent else RoseDeep,
                                    )
                                }
                            }

                            // Invite code box
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Ivory,
                                border = BorderStroke(1.dp, PaperLine),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("KODE UNDANGAN PASANGAN", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                                    Text(
                                        text = album.inviteCode,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 6.sp,
                                        color = RoseDeep,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = "Kirim kode ini ke pasanganmu agar bisa bergabung di tab Gabung Pasangan.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(album.inviteCode))
                                        onCopyFeedback("Kode undangan disalin!")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("copy_invite_code_button"),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Salin")
                                }
                                Button(
                                    onClick = {
                                        val shareText = "Gabung ke album \"${album.title}\" di Our Memories dengan kode undangan: ${album.inviteCode}"
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Bagikan kode undangan"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("share_invite_code_button"),
                                ) {
                                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Bagikan")
                                }
                            }

                            if (isOwner) {
                                TextButton(
                                    onClick = onRegenerateCode,
                                    enabled = !isBusy,
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Ganti kode undangan baru")
                                }
                            }
                        }

                        1 -> {
                            savedBooks.forEach { book ->
                                val isCurrent = book.albumId == album.id
                                Surface(
                                    onClick = {
                                        if (!isCurrent) {
                                            onSelectBook(book.albumId)
                                            onDismiss()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isCurrent) RoseSoft else Ivory,
                                    border = BorderStroke(1.dp, if (isCurrent) RoseBrand else PaperLine),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(book.title, style = MaterialTheme.typography.titleSmall, color = Ink)
                                            Text(
                                                "Sejak ${formatIndonesianDate(book.anniversaryDate)} • ${book.inviteCode}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkMuted,
                                            )
                                        }
                                        if (isCurrent) {
                                            Text("Aktif", style = MaterialTheme.typography.labelSmall, color = RoseBrand, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenCreateOrJoin()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Buat atau gabung album lain")
                            }
                        }

                        2 -> {
                            OutlinedTextField(
                                value = editTitle,
                                onValueChange = { editTitle = it.take(80) },
                                label = { Text("Judul Album") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = editDate,
                                onValueChange = {
                                    editDate = it.take(10)
                                    settingsError = null
                                },
                                label = { Text("Tanggal Anniversary (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = editOwnerNick,
                                    onValueChange = { editOwnerNick = it.take(30) },
                                    label = { Text("Panggilanku") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = editPartnerNick,
                                    onValueChange = { editPartnerNick = it.take(30) },
                                    label = { Text("Panggilannya") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (settingsError != null) {
                                Text(settingsError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = DangerRed)
                            }
                            Button(
                                onClick = {
                                    if (!isValidIsoDate(editDate.trim())) {
                                        settingsError = "Format tanggal harus YYYY-MM-DD."
                                    } else {
                                        onSaveSettings(editTitle, editDate.trim(), editOwnerNick, editPartnerNick)
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text("Simpan Perubahan")
                            }
                        }
                    }
                }

                // Local cache indicator + safe clear button (available to both owner & partner)
                HorizontalDivider(color = PaperLine)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cache foto asli di HP",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Ink,
                        )
                        Text(
                            text = if (cacheStats.fileCount > 0) {
                                "${cacheStats.fileCount} foto · ${ImageUtils.formatByteSize(cacheStats.totalBytes)} (aman dibersihkan)"
                            } else {
                                "0 MB · Penyimpanan lokal bersih"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                    TextButton(
                        onClick = {
                            if (!isClearingCache && cacheStats.fileCount > 0) {
                                isClearingCache = true
                                scope.launch {
                                    val freed = withContext(Dispatchers.IO) {
                                        ImageUtils.clearDiskCache(context)
                                    }
                                    cacheStats = withContext(Dispatchers.IO) {
                                        ImageUtils.getDiskCacheStats(context)
                                    }
                                    isClearingCache = false
                                    onCopyFeedback("Cache dibersihkan (${ImageUtils.formatByteSize(freed)}). Foto di cloud tetap aman.")
                                }
                            }
                        },
                        enabled = !isClearingCache && cacheStats.fileCount > 0,
                        modifier = Modifier.testTag("clear_local_cache_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(if (isClearingCache) "..." else "Bersihkan")
                    }
                }

                // Account footer
                HorizontalDivider(color = PaperLine)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = onSignOut) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Keluar")
                        }
                        TextButton(onClick = onResetPinAndSignOut) {
                            Icon(Icons.Rounded.RestartAlt, null, tint = DangerRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Reset PIN & Keluar", color = DangerRed)
                        }
                    }
                }
            }
        }
    }
}
