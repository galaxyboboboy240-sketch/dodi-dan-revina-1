package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Album
import com.example.data.model.BucketCategory
import com.example.data.model.BucketItem
import com.example.data.model.DailyChallengeEntry
import com.example.data.model.DailyChallengePrompt
import com.example.data.model.Memory
import com.example.data.model.MemoryComment
import com.example.data.model.QuizScore
import com.example.data.model.SavedBook
import com.example.data.model.SpecialDate
import com.example.data.model.StreakState
import com.example.data.model.UserProfile
import com.example.data.model.WidgetNote
import com.example.data.remote.AlbumRepository
import com.example.data.remote.friendlyFirestoreErrorMessage
import com.example.data.util.OriginalPhotoData
import com.example.data.util.OriginalPhotoPayload
import com.example.data.util.parseIsoDate
import com.example.data.util.todayKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MemorySortOrder(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    FAVORITES_FIRST("Favorit Dulu"),
    TITLE_AZ("A–Z"),
}

data class FilterState(
    val selectedYear: Int? = null, // null = Semua
    val selectedMonth: Int? = null, // null = Semua
    val onlyFavorites: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: MemorySortOrder = MemorySortOrder.NEWEST,
    val visibleCount: Int = 24,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MemoriesViewModel(
    private val repository: AlbumRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _showOnboardingOverride = MutableStateFlow(false)
    val showOnboardingOverride: StateFlow<Boolean> = _showOnboardingOverride.asStateFlow()

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Profile stream (determines active albumId)
    val profileState: StateFlow<UiState<UserProfile?>> = repository
        .observeUserProfile(currentUserId)
        .asUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Saved books stream
    val savedBooksState: StateFlow<UiState<List<SavedBook>>> = repository
        .observeSavedBooks(currentUserId)
        .asUiState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val activeAlbumIdFlow: Flow<String?> = profileState
        .map { state ->
            (state as? UiState.Success)?.data?.albumId?.takeIf { it.isNotBlank() }
        }
        .distinctUntilChanged()

    // Active Album stream
    val albumState: StateFlow<UiState<Album?>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(null))
            else repository.observeAlbum(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Memories stream for active album
    val memoriesState: StateFlow<UiState<List<Memory>>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeMemories(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Streak stream for active album
    val streakState: StateFlow<UiState<StreakState?>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(null))
            else repository.observeStreak(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Special dates countdown stream for active album
    val specialDatesState: StateFlow<UiState<List<SpecialDate>>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeSpecialDates(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Tebak Kenangan couple quiz high scores stream
    val quizScoresState: StateFlow<UiState<List<QuizScore>>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeQuizScores(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Couple bucket list stream
    val bucketListState: StateFlow<UiState<List<BucketItem>>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeBucketList(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Shared partner Home Screen widget note stream
    val widgetNoteState: StateFlow<UiState<WidgetNote?>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(null))
            else repository.observeWidgetNote(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Daily couple photo challenge stream (recent 30 days - collected only while Misi tab is open)
    val dailyChallengesState: StateFlow<UiState<List<DailyChallengeEntry>>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeDailyChallenges(albumId, currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Lightweight single-doc observer for today's mission badge dot on the bottom bar
    val todayChallengeState: StateFlow<UiState<DailyChallengeEntry?>> = activeAlbumIdFlow
        .flatMapLatest { albumId ->
            if (albumId == null) flowOf(UiState.Success(null))
            else repository.observeTodayDailyChallenge(albumId, todayKey(), currentUserId).asUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // --- UI Filter Actions ---

    fun setYearFilter(year: Int?) {
        _filterState.update { it.copy(selectedYear = year, visibleCount = 24) }
    }

    fun setMonthFilter(month: Int?) {
        _filterState.update { it.copy(selectedMonth = month, visibleCount = 24) }
    }

    fun toggleOnlyFavorites() {
        _filterState.update { it.copy(onlyFavorites = !it.onlyFavorites, visibleCount = 24) }
    }

    fun setSearchQuery(query: String) {
        _filterState.update { it.copy(searchQuery = query.take(80), visibleCount = 24) }
    }

    fun setSortOrder(order: MemorySortOrder) {
        _filterState.update { it.copy(sortOrder = order, visibleCount = 24) }
    }

    fun resetFilters() {
        _filterState.value = FilterState()
    }

    fun loadMoreMemories() {
        _filterState.update { it.copy(visibleCount = it.visibleCount + 24) }
    }

    fun openOnboardingSwitcher(show: Boolean) {
        _showOnboardingOverride.value = show
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun computeAvailableYears(album: Album?, memories: List<Memory>): List<Int> {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val startYear = album?.anniversaryDate?.let { parseIsoDate(it).first } ?: currentYear
        val years = mutableSetOf<Int>()
        val safeStart = minOf(startYear, currentYear).coerceAtLeast(1990)
        for (y in safeStart..currentYear) {
            years.add(y)
        }
        memories.forEach { years.add(it.year) }
        return years.sortedDescending()
    }

    // --- Mutations ---

    fun createAlbum(
        title: String,
        anniversaryDate: String,
        ownerNickname: String,
        partnerNickname: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.createAlbum(title, anniversaryDate, ownerNickname, partnerNickname)
            _busy.value = false
            result.onSuccess {
                _showOnboardingOverride.value = false
                resetFilters()
                _toastMessage.value = "Album kenangan berhasil dibuat!"
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun joinAlbumByCode(code: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.joinAlbumByCode(code)
            _busy.value = false
            result.onSuccess {
                _showOnboardingOverride.value = false
                resetFilters()
                _toastMessage.value = "Berhasil terhubung ke album pasangan!"
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun selectAlbum(albumId: String) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.selectAlbum(albumId)
            _busy.value = false
            result.onSuccess {
                _showOnboardingOverride.value = false
                resetFilters()
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    fun updateAlbumSettings(
        album: Album,
        title: String,
        anniversaryDate: String,
        ownerNickname: String,
        partnerNickname: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateAlbumSettings(
                album, title, anniversaryDate, ownerNickname, partnerNickname
            )
            _busy.value = false
            result.onSuccess {
                _toastMessage.value = "Pengaturan album diperbarui."
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun regenerateInviteCode(album: Album) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.regenerateInviteCode(album)
            _busy.value = false
            result.onSuccess { newCode ->
                _toastMessage.value = "Kode undangan baru: $newCode"
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    fun filterMemories(memories: List<Memory>, filter: FilterState): List<Memory> {
        val q = filter.searchQuery.trim()
        val hasFilter = q.isNotEmpty() || filter.selectedYear != null || filter.selectedMonth != null || filter.onlyFavorites
        val filtered = if (!hasFilter) {
            memories
        } else {
            memories.filter { mem ->
                val matchYear = filter.selectedYear == null || mem.year == filter.selectedYear
                val matchMonth = filter.selectedMonth == null || mem.month == filter.selectedMonth
                val matchFav = !filter.onlyFavorites || mem.favorite
                val matchSearch = q.isEmpty() ||
                    mem.title.contains(q, ignoreCase = true) ||
                    mem.caption.contains(q, ignoreCase = true) ||
                    mem.uploadedBy.contains(q, ignoreCase = true)
                matchYear && matchMonth && matchFav && matchSearch
            }
        }
        return when (filter.sortOrder) {
            MemorySortOrder.NEWEST -> filtered
            MemorySortOrder.OLDEST -> filtered.sortedWith(
                compareBy<Memory> { it.year }
                    .thenBy { it.month }
                    .thenBy { it.day }
                    .thenBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            )
            MemorySortOrder.FAVORITES_FIRST -> filtered.sortedWith(
                compareByDescending<Memory> { it.favorite }
                    .thenByDescending { it.year }
                    .thenByDescending { it.month }
                    .thenByDescending { it.day }
            )
            MemorySortOrder.TITLE_AZ -> filtered.sortedBy { it.title.lowercase() }
        }
    }

    fun computeOnThisDayMemories(memories: List<Memory>): List<Memory> {
        val now = Calendar.getInstance()
        val todayDay = now.get(Calendar.DAY_OF_MONTH)
        val todayMonth = now.get(Calendar.MONTH) + 1
        val currentYear = now.get(Calendar.YEAR)
        val todayStr = todayKey(now.timeInMillis)
        return memories
            .filter { it.day == todayDay && it.month == todayMonth && it.year < currentYear && !it.isLockedCapsule(todayStr) }
            .sortedByDescending { it.year }
    }

    fun saveUserBgTheme(bgThemeId: String) {
        viewModelScope.launch {
            repository.updateUserBgTheme(bgThemeId)
        }
    }

    fun addSpecialDate(
        albumId: String,
        title: String,
        day: Int,
        month: Int,
        year: Int,
        emoji: String,
        repeatYearly: Boolean,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.addSpecialDate(albumId, title, day, month, year, emoji, repeatYearly)
            result.onSuccess {
                _toastMessage.value = "Tanggal spesial disimpan!"
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun deleteSpecialDate(albumId: String, dateId: String) {
        viewModelScope.launch {
            val result = repository.deleteSpecialDate(albumId, dateId)
            result.onSuccess {
                _toastMessage.value = "Tanggal spesial dihapus."
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    fun saveQuizResult(
        albumId: String,
        displayName: String,
        roundScore: Int,
        roundBestStreak: Int,
        onComplete: (isNewRecord: Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.saveQuizResult(albumId, displayName, roundScore, roundBestStreak)
            result.onSuccess { isNewRecord ->
                onComplete(isNewRecord)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    // --- Bucket List Mutations ---

    fun addBucketItem(
        albumId: String,
        title: String,
        note: String,
        category: BucketCategory,
        emoji: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.addBucketItem(albumId, title, note, category, emoji)
            result.onSuccess {
                _toastMessage.value = "Impian baru ditambahkan! ✨"
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun updateBucketItem(
        albumId: String,
        itemId: String,
        title: String,
        note: String,
        category: BucketCategory,
        emoji: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.updateBucketItem(albumId, itemId, title, note, category, emoji)
            result.onSuccess {
                _toastMessage.value = "Impian diperbarui."
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun toggleBucketItemCompleted(albumId: String, item: BucketItem) {
        val nextCompleted = !item.completed
        val nextDate = if (nextCompleted) todayKey() else ""
        viewModelScope.launch {
            val result = repository.setBucketItemCompleted(albumId, item.id, nextCompleted, nextDate)
            result.onSuccess {
                _toastMessage.value = if (nextCompleted) {
                    "Yeay! \"${item.title}\" tercapai 🎉"
                } else {
                    "Status dikembalikan ke belum tercapai."
                }
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    fun markBucketItemFulfilled(
        albumId: String,
        itemId: String,
        memoryId: String,
        completedDate: String = todayKey(),
    ) {
        viewModelScope.launch {
            repository.linkBucketItemMemory(albumId, itemId, memoryId, completedDate)
                .onFailure { err ->
                    _toastMessage.value = friendlyFirestoreErrorMessage(err)
                }
        }
    }

    fun deleteBucketItem(albumId: String, itemId: String) {
        viewModelScope.launch {
            val result = repository.deleteBucketItem(albumId, itemId)
            result.onSuccess {
                _toastMessage.value = "Impian dihapus dari daftar."
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    // --- Partner Widget Note Mutations ---

    fun saveWidgetNote(
        albumId: String,
        senderName: String,
        message: String,
        photoDataUrl: String,
        mode: String = "note",
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.saveWidgetNote(albumId, senderName, message, photoDataUrl, mode)
            result.onSuccess {
                _toastMessage.value = if (mode == "note") {
                    "Pesan terkirim ke widget pasangan! 💌"
                } else {
                    "Widget kembali menampilkan foto acak & On This Day."
                }
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun reactToWidgetNote(
        albumId: String,
        reactorName: String,
        emoji: String = "❤️",
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.reactToWidgetNote(albumId, reactorName, emoji)
            result.onSuccess {
                _toastMessage.value = "Reaksi $emoji terkirim ke pasangan!"
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    // --- Daily Couple Photo Challenges ---

    fun submitDailyChallengePhoto(
        album: Album,
        dateKey: String,
        prompt: DailyChallengePrompt,
        photoDataUrl: String,
        caption: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.submitDailyChallengePhoto(album, dateKey, prompt, photoDataUrl, caption)
            result.onSuccess {
                _toastMessage.value = "Foto misi hari ini terkirim! 📸"
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    suspend fun uploadMemoryDirect(
        context: android.content.Context,
        album: Album,
        title: String,
        caption: String,
        day: Int,
        month: Int,
        year: Int,
        uploadedBy: String,
        payload: OriginalPhotoPayload,
        onProgress: (String) -> Unit = {},
        isTimeCapsule: Boolean = false,
    ): Result<String> =
        repository.uploadMemoryWithOriginal(
            context, album, title, caption, day, month, year, uploadedBy, payload, onProgress, isTimeCapsule
        )

    fun toggleFavorite(albumId: String, memory: Memory) {
        viewModelScope.launch {
            val result = repository.toggleFavorite(albumId, memory.id, !memory.favorite)
            result.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    fun toggleReaction(albumId: String, memory: Memory, emoji: String) {
        val currentMine = memory.reactions[currentUserId]
        val nextEmoji = if (currentMine == emoji) null else emoji
        viewModelScope.launch {
            val result = repository.setReaction(albumId, memory.id, nextEmoji)
            result.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    fun observeComments(albumId: String, memoryId: String): Flow<List<MemoryComment>> =
        repository.observeComments(albumId, memoryId, currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(emptyList())
            }

    fun addComment(
        albumId: String,
        memoryId: String,
        authorName: String,
        text: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = repository.addComment(albumId, memoryId, authorName, text)
            result.onSuccess {
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun deleteComment(albumId: String, memoryId: String, commentId: String) {
        viewModelScope.launch {
            val result = repository.deleteComment(albumId, memoryId, commentId)
            result.onSuccess {
                _toastMessage.value = "Komentar dihapus."
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
            }
        }
    }

    fun updateMemory(
        albumId: String,
        memoryId: String,
        title: String,
        caption: String,
        day: Int,
        month: Int,
        year: Int,
        uploadedBy: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateMemory(albumId, memoryId, title, caption, day, month, year, uploadedBy)
            _busy.value = false
            result.onSuccess {
                _toastMessage.value = "Kenangan diperbarui."
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    fun deleteMemory(
        context: android.content.Context,
        albumId: String,
        memoryId: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteMemory(context, albumId, memoryId)
            _busy.value = false
            result.onSuccess {
                _toastMessage.value = "Kenangan dihapus."
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = friendlyFirestoreErrorMessage(err)
                onComplete(false)
            }
        }
    }

    suspend fun getOriginalPhoto(
        context: android.content.Context,
        albumId: String,
        memoryId: String,
    ): OriginalPhotoData? = repository.getOriginalPhoto(context, albumId, memoryId)

    // Two-tier Flow error handling preserving coroutine cancellation
    private fun <T> Flow<T>.asUiState(): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(friendlyFirestoreErrorMessage(root)))
            }

    private companion object {
        const val STOP_TIMEOUT_MS = 30_000L
    }
}
