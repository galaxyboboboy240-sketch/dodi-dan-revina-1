package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.outlined.AddPhotoAlternate
import com.example.ui.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import com.example.ui.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import com.example.ui.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Album
import com.example.data.model.BucketCategory
import com.example.data.model.BucketItem
import com.example.data.model.Memory
import com.example.data.model.monthLabel
import com.example.data.util.parseIsoDate
import com.example.ui.components.AmbientBackground
import com.example.ui.components.WashiTape
import com.example.ui.components.rememberThumbnailBitmap
import com.example.ui.dialogs.BucketItemDialog
import com.example.ui.theme.BgThemePreset
import com.example.ui.theme.CaveatFont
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
import com.example.ui.theme.WashiButter
import com.example.ui.theme.WashiMint
import com.example.ui.theme.WashiRose

private enum class BucketStatusFilter(val label: String) {
    ALL("Semua"),
    PENDING("Belum"),
    COMPLETED("Tercapai"),
}

private data class BucketIdea(
    val title: String,
    val category: BucketCategory,
)

private val QUICK_BUCKET_IDEAS = listOf(
    BucketIdea("Road trip berdua", BucketCategory.TRAVEL),
    BucketIdea("Piknik sore di taman", BucketCategory.DATE),
    BucketIdea("Coba kafe & dessert baru", BucketCategory.FOOD),
    BucketIdea("Masak menu spesial bareng", BucketCategory.HOME),
    BucketIdea("Nonton sunset di pantai", BucketCategory.TRAVEL),
    BucketIdea("Foto studio couple", BucketCategory.FUN),
)

@Composable
fun BucketListScreen(
    album: Album,
    items: List<BucketItem>,
    memories: List<Memory>,
    bgTheme: BgThemePreset,
    animationsEnabled: Boolean = true,
    applyBottomInset: Boolean = false,
    onAddItem: (title: String, note: String, category: BucketCategory, emoji: String, onComplete: (Boolean) -> Unit) -> Unit,
    onUpdateItem: (itemId: String, title: String, note: String, category: BucketCategory, emoji: String, onComplete: (Boolean) -> Unit) -> Unit,
    onToggleCompleted: (BucketItem) -> Unit,
    onDeleteItem: (itemId: String) -> Unit,
    onTurnIntoMemory: (BucketItem) -> Unit,
    onOpenLinkedMemory: (Memory) -> Unit,
) {
    var statusFilter by rememberSaveable { mutableStateOf(BucketStatusFilter.ALL) }
    var categoryFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showSearchBar by rememberSaveable { mutableStateOf(false) }

    var showAddDialog by remember { mutableStateOf(false) }
    var addPrefillTitle by remember { mutableStateOf("") }
    var addPrefillCategory by remember { mutableStateOf(BucketCategory.DATE) }
    var editingItem by remember { mutableStateOf<BucketItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<BucketItem?>(null) }

    val memoryById = remember(memories) { memories.associateBy { it.id } }

    val totalCount = items.size
    val completedCount = remember(items) { items.count { it.completed } }
    val pendingCount = totalCount - completedCount
    val linkedPhotoCount = remember(items, memoryById) {
        items.count { it.linkedMemoryId.isNotBlank() && memoryById.containsKey(it.linkedMemoryId) }
    }
    val progressFraction = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f

    val filteredItems = remember(items, statusFilter, categoryFilterId, searchQuery) {
        val q = searchQuery.trim()
        items.filter { item ->
            val matchStatus = when (statusFilter) {
                BucketStatusFilter.ALL -> true
                BucketStatusFilter.PENDING -> !item.completed
                BucketStatusFilter.COMPLETED -> item.completed
            }
            val matchCat = categoryFilterId == null || item.category == categoryFilterId
            val matchSearch = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.note.contains(q, ignoreCase = true)
            matchStatus && matchCat && matchSearch
        }
    }

    val hasActiveFilter = statusFilter != BucketStatusFilter.ALL ||
        categoryFilterId != null ||
        searchQuery.isNotBlank()

    val listState = rememberLazyListState()
    val isScrollingProvider = remember(listState) { { listState.isScrollInProgress } }

    AmbientBackground(
        preset = bgTheme,
        animateParticles = animationsEnabled,
        isScrollingProvider = isScrollingProvider,
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = if (applyBottomInset) {
                Modifier.safeDrawingPadding()
            } else {
                Modifier
                    .statusBarsPadding()
                    .displayCutoutPadding()
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        addPrefillTitle = ""
                        addPrefillCategory = BucketCategory.DATE
                        showAddDialog = true
                    },
                    containerColor = RoseBrand,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.testTag("fab_add_bucket_item"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah impian baru",
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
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
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Editorial Header
                    item(key = "header", contentType = "header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${album.ownerNickname} & ${album.partnerNickname}",
                                    fontFamily = CaveatFont,
                                    fontSize = 20.sp,
                                    color = RoseDeep,
                                )
                                Text(
                                    text = "Daftar Impian Berdua",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (totalCount > 0) {
                                IconButton(
                                    onClick = {
                                        showSearchBar = !showSearchBar
                                        if (!showSearchBar) searchQuery = ""
                                    },
                                    modifier = Modifier.testTag("bucket_toggle_search_button"),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (showSearchBar || searchQuery.isNotBlank()) RoseSoft else Ivory.copy(alpha = 0.9f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (showSearchBar || searchQuery.isNotBlank()) RoseBorder else PaperLine
                                        ),
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                                                contentDescription = if (showSearchBar) "Tutup pencarian" else "Cari impian",
                                                tint = if (showSearchBar || searchQuery.isNotBlank()) RoseDeep else InkMuted,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Progress Hero Card
                    item(key = "progress_card", contentType = "progress") {
                        BucketProgressHeroCard(
                            totalCount = totalCount,
                            completedCount = completedCount,
                            pendingCount = pendingCount,
                            linkedPhotoCount = linkedPhotoCount,
                            progressFraction = progressFraction,
                        )
                    }

                    // Collapsible Search Bar
                    item(key = "search_bar", contentType = "search") {
                        AnimatedVisibility(
                            visible = showSearchBar,
                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(150)),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it.take(60) },
                                placeholder = { Text("Cari impian atau catatan...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = InkMuted,
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotBlank()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Hapus pencarian",
                                                tint = InkMuted,
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Ivory,
                                    unfocusedContainerColor = Ivory.copy(alpha = 0.92f),
                                    focusedBorderColor = RoseBrand,
                                    unfocusedBorderColor = PaperLine,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bucket_search_input"),
                            )
                        }
                    }

                    // Filter Controls
                    if (totalCount > 0) {
                        item(key = "filters", contentType = "filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Status segmented chips
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    BucketStatusFilter.entries.forEach { filter ->
                                        val selected = statusFilter == filter
                                        val count = when (filter) {
                                            BucketStatusFilter.ALL -> totalCount
                                            BucketStatusFilter.PENDING -> pendingCount
                                            BucketStatusFilter.COMPLETED -> completedCount
                                        }
                                        val bgColor by animateColorAsState(
                                            targetValue = when {
                                                selected && filter == BucketStatusFilter.COMPLETED -> SageSoft
                                                selected -> RoseSoft
                                                else -> Ivory.copy(alpha = 0.88f)
                                            },
                                            animationSpec = tween(180),
                                            label = "status_bg",
                                        )
                                        val borderColor by animateColorAsState(
                                            targetValue = when {
                                                selected && filter == BucketStatusFilter.COMPLETED -> SageAccent
                                                selected -> RoseBrand
                                                else -> PaperLine
                                            },
                                            animationSpec = tween(180),
                                            label = "status_border",
                                        )
                                        val textColor = when {
                                            selected && filter == BucketStatusFilter.COMPLETED -> SageAccent
                                            selected -> RoseDeep
                                            else -> InkMuted
                                        }

                                        Surface(
                                            onClick = { statusFilter = filter },
                                            shape = RoundedCornerShape(50),
                                            color = bgColor,
                                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("bucket_status_${filter.name.lowercase()}"),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "${filter.label} ($count)",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = textColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Category filter row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CategoryFilterChip(
                                        label = "Semua",
                                        emoji = "✨",
                                        selected = categoryFilterId == null,
                                        onClick = { categoryFilterId = null },
                                        testTag = "bucket_filter_cat_all",
                                    )
                                    BucketCategory.entries.forEach { cat ->
                                        CategoryFilterChip(
                                            label = cat.label,
                                            emoji = cat.emoji,
                                            selected = categoryFilterId == cat.id,
                                            onClick = {
                                                categoryFilterId = if (categoryFilterId == cat.id) null else cat.id
                                            },
                                            testTag = "bucket_filter_cat_${cat.id}",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Empty / Filtered Empty / Items
                    if (totalCount == 0) {
                        item(key = "empty_state", contentType = "empty") {
                            BucketEmptyStateCard(
                                onPickIdea = { idea ->
                                    addPrefillTitle = idea.title
                                    addPrefillCategory = idea.category
                                    showAddDialog = true
                                },
                                onCreateCustom = {
                                    addPrefillTitle = ""
                                    addPrefillCategory = BucketCategory.DATE
                                    showAddDialog = true
                                },
                            )
                        }
                    } else if (filteredItems.isEmpty()) {
                        item(key = "filtered_empty", contentType = "empty") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Ivory.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, PaperLine),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(text = "🔍", fontSize = 28.sp)
                                    Text(
                                        text = "Tidak ada impian yang cocok",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Ink,
                                    )
                                    Text(
                                        text = "Coba ubah filter atau kata kunci pencarianmu.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (hasActiveFilter) {
                                        TextButton(
                                            onClick = {
                                                statusFilter = BucketStatusFilter.ALL
                                                categoryFilterId = null
                                                searchQuery = ""
                                            },
                                        ) {
                                            Text("Reset Filter", color = RoseBrand, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            items = filteredItems,
                            key = { it.id },
                            contentType = { "bucket_item" },
                        ) { item ->
                            val linkedMemory = item.linkedMemoryId
                                .takeIf { it.isNotBlank() }
                                ?.let { memoryById[it] }
                            BucketItemCard(
                                item = item,
                                linkedMemory = linkedMemory,
                                onToggleCompleted = { onToggleCompleted(item) },
                                onEdit = { editingItem = item },
                                onDelete = { pendingDeleteItem = item },
                                onTurnIntoMemory = { onTurnIntoMemory(item) },
                                onOpenLinkedMemory = {
                                    if (linkedMemory != null) onOpenLinkedMemory(linkedMemory)
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        BucketItemDialog(
            prefillTitle = addPrefillTitle,
            prefillCategory = addPrefillCategory,
            onDismiss = { showAddDialog = false },
            onSave = { title, note, category, emoji, onComplete ->
                onAddItem(title, note, category, emoji, onComplete)
            },
        )
    }

    editingItem?.let { current ->
        BucketItemDialog(
            editingItem = current,
            onDismiss = { editingItem = null },
            onSave = { title, note, category, emoji, onComplete ->
                onUpdateItem(current.id, title, note, category, emoji) { ok ->
                    onComplete(ok)
                    if (ok) editingItem = null
                }
            },
        )
    }

    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = Ivory,
            title = {
                Text("Hapus impian ini?", style = MaterialTheme.typography.headlineSmall, color = Ink)
            },
            text = {
                Text(
                    "\"${target.title}\" akan dihapus dari daftar impian kalian. Foto kenangan yang sudah tersimpan tidak ikut terhapus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(target.id)
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Hapus", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Batal", color = InkMuted)
                }
            },
        )
    }
}

@Composable
private fun BucketProgressHeroCard(
    totalCount: Int,
    completedCount: Int,
    pendingCount: Int,
    linkedPhotoCount: Int,
    progressFraction: Float,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "bucket_progress",
    )
    val percent = (progressFraction * 100f).toInt()
    val allDone = totalCount > 0 && completedCount == totalCount

    val accentColor by animateColorAsState(
        targetValue = if (allDone) SageAccent else RoseBrand,
        animationSpec = tween(260),
        label = "bucket_accent",
    )
    val cardTintTop = if (allDone) SageSoft.copy(alpha = 0.9f) else Ivory.copy(alpha = 0.96f)
    val cardTintBottom = if (allDone) Ivory.copy(alpha = 0.96f) else RoseSoft.copy(alpha = 0.55f)

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Ivory,
            border = BorderStroke(1.dp, if (allDone) SageAccent.copy(alpha = 0.35f) else RoseBorder.copy(alpha = 0.85f)),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(cardTintTop, cardTintBottom)))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Pencapaian Impian",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "$completedCount / $totalCount",
                                style = MaterialTheme.typography.displayMedium,
                                color = Ink,
                            )
                            Text(
                                text = "tercapai",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (allDone) SageSoft else RoseSoft,
                        border = BorderStroke(
                            1.dp,
                            if (allDone) SageAccent.copy(alpha = 0.4f) else RoseBorder,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "$percent%",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (allDone) SageAccent else RoseDeep,
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accentColor,
                    trackColor = PaperLine.copy(alpha = 0.8f),
                    strokeCap = StrokeCap.Round,
                )

                Text(
                    text = when {
                        totalCount == 0 -> "Mulai catat daftar tempat & momen yang ingin kalian wujudkan bareng."
                        allDone -> "Semua impian terwujud! Saatnya tambah rencana seru berikutnya 🎉"
                        completedCount == 0 -> "Centang impian yang sudah tercapai atau langsung abadikan jadi foto kenangan!"
                        else -> "Keren! Tinggal $pendingCount impian lagi menunggu giliran jadi kenangan ✨"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniStatPill(
                        label = "Belum",
                        value = pendingCount.toString(),
                        accent = RoseDeep,
                        bg = Ivory.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f),
                    )
                    MiniStatPill(
                        label = "Tercapai",
                        value = completedCount.toString(),
                        accent = SageAccent,
                        bg = SageSoft.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f),
                    )
                    MiniStatPill(
                        label = "Jadi Foto",
                        value = linkedPhotoCount.toString(),
                        accent = Ink,
                        bg = CreamSoft.copy(alpha = 0.9f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        WashiTape(
            color = if (allDone) WashiMint else WashiRose,
            width = 72.dp,
            height = 16.dp,
            rotationDegrees = -2f,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun MiniStatPill(
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, PaperLine.copy(alpha = 0.85f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
            )
        }
    }
}

@Composable
private fun CategoryFilterChip(
    label: String,
    emoji: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) RoseBrand else Ivory.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, if (selected) RoseBrand else PaperLine),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(text = emoji, fontSize = 13.sp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) Color.White else Ink,
            )
        }
    }
}

@Composable
private fun BucketItemCard(
    item: BucketItem,
    linkedMemory: Memory?,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTurnIntoMemory: () -> Unit,
    onOpenLinkedMemory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val category = remember(item.category) { BucketCategory.fromId(item.category) }
    val completedDateText = remember(item.completedDate) { formatShortIsoDate(item.completedDate) }

    val cardColor by animateColorAsState(
        targetValue = if (item.completed) SageSoft.copy(alpha = 0.42f) else Ivory.copy(alpha = 0.96f),
        animationSpec = tween(220),
        label = "bucket_card_bg",
    )
    val cardBorder by animateColorAsState(
        targetValue = if (item.completed) SageAccent.copy(alpha = 0.35f) else PaperLine,
        animationSpec = tween(220),
        label = "bucket_card_border",
    )
    val checkBg by animateColorAsState(
        targetValue = if (item.completed) SageAccent else Color.Transparent,
        animationSpec = tween(180),
        label = "bucket_check_bg",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (item.completed) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "bucket_check_scale",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                // 48.dp interactive checkmark toggle
                IconButton(
                    onClick = onToggleCompleted,
                    modifier = Modifier.testTag("bucket_toggle_${item.id}"),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = checkBg,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (item.completed) SageAccent else RoseBorder,
                        ),
                        modifier = Modifier
                            .size(26.dp)
                            .scale(checkScale),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (item.completed) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Sudah tercapai",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp, end = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (item.completed) Ivory.copy(alpha = 0.85f) else CreamSoft,
                        ) {
                            Text(
                                text = item.emoji.ifBlank { category.emoji },
                                fontSize = 15.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (item.completed) SageSoft else RoseSoft.copy(alpha = 0.8f),
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (item.completed) SageAccent else RoseDeep,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        if (item.completed && completedDateText.isNotBlank()) {
                            Text(
                                text = completedDateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = SageAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (item.completed) InkMuted else Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (item.note.isNotBlank()) {
                        Text(
                            text = item.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.testTag("bucket_menu_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Menu impian",
                            tint = InkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus", color = DangerRed) },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = DangerRed)
                            },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            // Action footer: Convert to Memory OR View Linked Memory
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (linkedMemory != null) {
                    val thumb = rememberThumbnailBitmap(
                        dataUrl = linkedMemory.thumbDataUrl,
                        cacheKey = linkedMemory.id,
                        maxDisplayDim = 160,
                    )
                    Surface(
                        onClick = onOpenLinkedMemory,
                        shape = RoundedCornerShape(14.dp),
                        color = Ivory,
                        border = BorderStroke(1.dp, SageAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("bucket_view_memory_${item.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CreamSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = linkedMemory.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = SageAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tersimpan jadi kenangan",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SageAccent,
                                )
                                Text(
                                    text = linkedMemory.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Lihat",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SageAccent,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onTurnIntoMemory,
                        shape = RoundedCornerShape(50),
                        color = if (item.completed) Ivory else RoseSoft,
                        border = BorderStroke(
                            1.dp,
                            if (item.completed) SageAccent.copy(alpha = 0.45f) else RoseBorder,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bucket_to_memory_${item.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = if (item.completed) SageAccent else RoseDeep,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = if (item.completed) "Tambah Foto Kenangan" else "Jadikan Kenangan",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (item.completed) SageAccent else RoseDeep,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BucketEmptyStateCard(
    onPickIdea: (BucketIdea) -> Unit,
    onCreateCustom: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Ivory.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, PaperLine),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = RoseSoft,
                    border = BorderStroke(1.dp, RoseBorder),
                    modifier = Modifier.size(58.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = "🌟", fontSize = 26.sp)
                    }
                }
                Text(
                    text = "Belum ada impian di daftar kalian",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Pilih ide cepat di bawah atau tulis impian pertama kalian berdua!",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    textAlign = TextAlign.Center,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    QUICK_BUCKET_IDEAS.forEach { idea ->
                        Surface(
                            onClick = { onPickIdea(idea) },
                            shape = RoundedCornerShape(50),
                            color = CreamSoft,
                            border = BorderStroke(1.dp, PaperLine),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(text = idea.category.emoji, fontSize = 13.sp)
                                Text(
                                    text = idea.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Ink,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onCreateCustom,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, RoseBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("bucket_empty_add_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = RoseBrand, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tulis Impian Sendiri", color = RoseDeep, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        WashiTape(
            color = WashiButter,
            width = 68.dp,
            height = 16.dp,
            rotationDegrees = 2.5f,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

private fun formatShortIsoDate(isoDate: String): String {
    if (isoDate.length != 10) return ""
    val (y, m, d) = parseIsoDate(isoDate)
    val mShort = monthLabel(m).take(3)
    return if (mShort.isNotBlank()) "$d $mShort $y" else ""
}
