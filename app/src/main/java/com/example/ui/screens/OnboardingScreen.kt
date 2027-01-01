package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.example.ui.icons.automirrored.rounded.Logout
import com.example.ui.icons.rounded.Book
import com.example.ui.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import com.example.ui.icons.rounded.GroupAdd
import com.example.ui.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.SavedBook
import com.example.data.util.formatIndonesianDate
import com.example.data.util.isValidIsoDate
import com.example.data.util.sanitizeInviteCode
import com.example.ui.components.AmbientBackground
import com.example.ui.components.WashiTape
import com.example.ui.theme.BgThemePreset
import com.example.ui.theme.CaveatFont
import com.example.ui.theme.CreamSoft
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Ink
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft

@Composable
fun OnboardingScreen(
    bgTheme: BgThemePreset,
    userEmail: String,
    savedBooks: List<SavedBook>,
    canGoBackToGallery: Boolean,
    isBusy: Boolean,
    onBackToGallery: () -> Unit,
    onSelectBook: (String) -> Unit,
    onCreateAlbum: (title: String, anniversaryDate: String, ownerNick: String, partnerNick: String) -> Unit,
    onJoinAlbum: (code: String) -> Unit,
    onSignOut: () -> Unit,
    onResetPinAndSignOut: () -> Unit,
) {
    if (canGoBackToGallery) {
        BackHandler(onBack = onBackToGallery)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("Our Memories") }
    var anniversaryDate by remember { mutableStateOf("2025-02-14") }
    var ownerNickname by remember { mutableStateOf("Aku") }
    var partnerNickname by remember { mutableStateOf("Dia") }
    var inviteCode by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    AmbientBackground(preset = bgTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (canGoBackToGallery) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBackToGallery,
                            modifier = Modifier.testTag("onboarding_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali ke galeri",
                                tint = Ink,
                            )
                        }
                        Text(
                            text = "Kembali ke galeri",
                            style = MaterialTheme.typography.labelLarge,
                            color = Ink,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Header Card
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = RoseBrand,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Our Memories",
                        style = MaterialTheme.typography.displayMedium,
                        color = Ink,
                    )
                    Text(
                        text = "Pilih buku kenangan, buat baru, atau gabung pasangan",
                        fontFamily = CaveatFont,
                        style = MaterialTheme.typography.headlineSmall,
                        color = RoseDeep,
                        textAlign = TextAlign.Center,
                    )
                }

                // Saved books list if any
                if (savedBooks.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Ivory.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, PaperLine),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Book,
                                    contentDescription = null,
                                    tint = RoseBrand,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Buku Tersimpan (${savedBooks.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Ink,
                                )
                            }

                            savedBooks.forEach { book ->
                                Surface(
                                    onClick = { onSelectBook(book.albumId) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = CreamSoft.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, PaperLine),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("saved_book_${book.albumId}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = book.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Ink,
                                            )
                                            Text(
                                                text = "Sejak ${formatIndonesianDate(book.anniversaryDate)} • Kode ${book.inviteCode}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkMuted,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "Buka album",
                                            tint = RoseBrand,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Create / Join tabbed card
                Box(contentAlignment = Alignment.TopCenter) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Ivory.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, PaperLine),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TabRow(
                                selectedTabIndex = selectedTab,
                                containerColor = RoseSoft.copy(alpha = 0.55f),
                                contentColor = RoseDeep,
                            ) {
                                Tab(
                                    selected = selectedTab == 0,
                                    onClick = {
                                        selectedTab = 0
                                        formError = null
                                    },
                                    text = { Text("Buat Album Baru") },
                                    modifier = Modifier.testTag("onboarding_tab_create"),
                                )
                                Tab(
                                    selected = selectedTab == 1,
                                    onClick = {
                                        selectedTab = 1
                                        formError = null
                                    },
                                    text = { Text("Gabung Pasangan") },
                                    modifier = Modifier.testTag("onboarding_tab_join"),
                                )
                            }

                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (selectedTab == 0) {
                                    OutlinedTextField(
                                        value = title,
                                        onValueChange = { title = it.take(80) },
                                        label = { Text("Judul Album") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("create_album_title_input"),
                                    )
                                    OutlinedTextField(
                                        value = anniversaryDate,
                                        onValueChange = {
                                            anniversaryDate = it.take(10)
                                            formError = null
                                        },
                                        label = { Text("Tanggal Anniversary (YYYY-MM-DD)") },
                                        placeholder = { Text("2025-02-14") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("create_album_date_input"),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = ownerNickname,
                                            onValueChange = { ownerNickname = it.take(30) },
                                            label = { Text("Panggilanku") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = partnerNickname,
                                            onValueChange = { partnerNickname = it.take(30) },
                                            label = { Text("Panggilannya") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    if (formError != null) {
                                        Text(
                                            text = formError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DangerRed,
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            if (!isValidIsoDate(anniversaryDate.trim())) {
                                                formError = "Gunakan format tanggal YYYY-MM-DD, contoh 2025-02-14."
                                            } else {
                                                onCreateAlbum(title, anniversaryDate.trim(), ownerNickname, partnerNickname)
                                            }
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("create_album_submit_button"),
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                        } else {
                                            Text("Buat Album & Kode Undangan")
                                        }
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GroupAdd,
                                            contentDescription = null,
                                            tint = RoseBrand,
                                        )
                                        Text(
                                            text = "Masukkan 6 karakter kode undangan dari pasanganmu.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkMuted,
                                        )
                                    }
                                    OutlinedTextField(
                                        value = inviteCode,
                                        onValueChange = {
                                            inviteCode = sanitizeInviteCode(it)
                                            formError = null
                                        },
                                        label = { Text("Kode Undangan") },
                                        placeholder = { Text("Contoh: AB23CD") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("join_album_code_input"),
                                    )
                                    if (formError != null) {
                                        Text(
                                            text = formError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DangerRed,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (inviteCode.length < 4) {
                                                formError = "Masukkan kode undangan yang valid."
                                            } else {
                                                onJoinAlbum(inviteCode)
                                            }
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("join_album_submit_button"),
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                        } else {
                                            Text("Gabung ke Album Pasangan")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    WashiTape(width = 72.dp, height = 16.dp, rotationDegrees = 2f)
                }

                // Account footer
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Ivory.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, PaperLine),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Terhubung sebagai $userEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                        HorizontalDivider(color = PaperLine.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("onboarding_signout_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Ganti Akun Google")
                            }
                            TextButton(
                                onClick = onResetPinAndSignOut,
                                modifier = Modifier.testTag("onboarding_reset_pin_button"),
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Reset PIN", color = DangerRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
