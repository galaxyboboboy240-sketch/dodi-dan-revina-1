package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import com.example.ui.icons.outlined.AutoAwesome
import com.example.ui.icons.outlined.PhotoCamera
import com.example.ui.icons.outlined.PhotoLibrary
import com.example.ui.icons.outlined.Quiz
import com.example.ui.icons.rounded.AutoAwesome
import com.example.ui.icons.rounded.PhotoCamera
import com.example.ui.icons.rounded.PhotoLibrary
import com.example.ui.icons.rounded.Quiz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.LocalPrefsState
import com.example.data.local.PartnerNoteNotifier
import com.example.data.local.PinPreferences
import com.example.data.local.StreakReminderManager
import com.example.data.model.BucketItem
import com.example.data.model.Memory
import com.example.data.remote.AlbumRepository
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.signOutGoogle
import com.example.data.util.NetworkMonitor
import com.example.data.util.formatMemoryDate
import com.example.data.util.todayKey
import com.example.ui.components.AmbientBackground
import com.example.ui.components.LoadingMemories
import com.example.ui.dialogs.ChangePinDialog
import com.example.ui.dialogs.LightboxDialog
import com.example.ui.dialogs.MemoryCalendarDialog
import com.example.ui.dialogs.ReminderSettingsDialog
import com.example.ui.dialogs.ShareAlbumDialog
import com.example.ui.dialogs.SlideshowDialog
import com.example.ui.dialogs.SpecialDatesDialog
import com.example.ui.dialogs.ThemePickerDialog
import com.example.ui.dialogs.UploadMemoryDialog
import com.example.ui.dialogs.WidgetComposerDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BucketListScreen
import com.example.ui.screens.DailyChallengeScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.QuizScreen
import com.example.widget.OurMemoriesWidgetProvider
import com.example.ui.theme.BgThemePreset
import com.example.ui.theme.InkMuted
import com.example.ui.theme.Ivory
import com.example.ui.theme.OurMemoriesTheme
import com.example.ui.theme.PaperLine
import com.example.ui.theme.RoseBorder
import com.example.ui.theme.RoseBrand
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.findBgTheme
import com.example.ui.viewmodel.MemoriesViewModel
import com.example.ui.viewmodel.MemorySortOrder
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab { GALLERY, DAILY_MISSION, BUCKET_LIST, QUIZ }

class MainActivity : FragmentActivity() {
    private val openUploadFromNotification = mutableStateOf(false)
    private val openWidgetFromShortcut = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        consumeLaunchIntents(intent)
        setContent {
            OurMemoriesTheme {
                OurMemoriesRoot(
                    pendingOpenUpload = openUploadFromNotification.value,
                    onConsumePendingUpload = { openUploadFromNotification.value = false },
                    pendingOpenWidget = openWidgetFromShortcut.value,
                    onConsumePendingWidget = { openWidgetFromShortcut.value = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeLaunchIntents(intent)
    }

    private fun consumeLaunchIntents(intent: Intent?) {
        if (intent?.getBooleanExtra(StreakReminderManager.EXTRA_OPEN_UPLOAD, false) == true) {
            openUploadFromNotification.value = true
            intent.removeExtra(StreakReminderManager.EXTRA_OPEN_UPLOAD)
        }
        if (intent?.getBooleanExtra(OurMemoriesWidgetProvider.EXTRA_OPEN_WIDGET_COMPOSER, false) == true) {
            openWidgetFromShortcut.value = true
            intent.removeExtra(OurMemoriesWidgetProvider.EXTRA_OPEN_WIDGET_COMPOSER)
        }
    }
}

@Composable
private fun OurMemoriesRoot(
    pendingOpenUpload: Boolean,
    onConsumePendingUpload: () -> Unit,
    pendingOpenWidget: Boolean,
    onConsumePendingWidget: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val pinPrefs = remember(context) { PinPreferences(context) }
    val prefsState by pinPrefs.stateFlow.collectAsStateWithLifecycle(initialValue = LocalPrefsState())
    val bgTheme = remember(prefsState.bgThemeId) { findBgTheme(prefsState.bgThemeId) }

    // Self-heal daily reminder alarm schedule after updates or OS cleanup
    LaunchedEffect(
        prefsState.reminderEnabled,
        prefsState.reminderHour,
        prefsState.reminderMinute,
        prefsState.reminderSecondEnabled,
    ) {
        if (prefsState.reminderEnabled) {
            StreakReminderManager.syncSchedule(context, prefsState)
        }
    }

    val isOnline by NetworkMonitor.observeIsOnline(context).collectAsStateWithLifecycle(initialValue = true)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isPinUnlocked by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    var hasAttemptedAutoSignIn by rememberSaveable { mutableStateOf(false) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }

    // Defer silent Credential Manager check until after first frame finishes syncing
    LaunchedEffect(Unit) {
        if (!hasAttemptedAutoSignIn && Firebase.auth.currentUser == null) {
            hasAttemptedAutoSignIn = true
            withFrameNanos { }
            delay(350L)
            if (Firebase.auth.currentUser == null) {
                autoSignInJob = attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        autoSignInJob = null
                        currentUser = Firebase.auth.currentUser
                    },
                    onUnauthenticated = {
                        autoSignInJob = null
                    },
                    scope = scope,
                )
            }
        }
    }

    val user = currentUser
    when {
        user == null -> {
            AuthScreen(
                bgTheme = bgTheme,
                onBeforeSignIn = {
                    autoSignInJob?.cancel()
                    autoSignInJob = null
                },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        }
        !isPinUnlocked -> {
            PinLockScreen(
                prefsState = prefsState,
                pinPrefs = pinPrefs,
                bgTheme = bgTheme,
                onUnlocked = { isPinUnlocked = true },
            )
        }
        else -> {
            val uid = user.uid
            key(uid) {
                AuthenticatedApp(
                    currentUserId = uid,
                    userEmail = user.email.orEmpty(),
                    prefsState = prefsState,
                    pinPrefs = pinPrefs,
                    bgTheme = bgTheme,
                    isOnline = isOnline,
                    pendingOpenUpload = pendingOpenUpload,
                    onConsumePendingUpload = onConsumePendingUpload,
                    pendingOpenWidget = pendingOpenWidget,
                    onConsumePendingWidget = onConsumePendingWidget,
                    onLockGallery = { isPinUnlocked = false },
                    onSignOut = {
                        signOutGoogle(credentialManager, scope) {
                            currentUser = null
                        }
                    },
                    onResetPinAndSignOut = {
                        scope.launch {
                            pinPrefs.resetPinAndRecovery()
                            isPinUnlocked = false
                            signOutGoogle(credentialManager, scope) {
                                currentUser = null
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedApp(
    currentUserId: String,
    userEmail: String,
    prefsState: LocalPrefsState,
    pinPrefs: PinPreferences,
    bgTheme: BgThemePreset,
    isOnline: Boolean,
    pendingOpenUpload: Boolean,
    onConsumePendingUpload: () -> Unit,
    pendingOpenWidget: Boolean,
    onConsumePendingWidget: () -> Unit,
    onLockGallery: () -> Unit,
    onSignOut: () -> Unit,
    onResetPinAndSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MemoriesViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val db = FirestoreProvider.getInstance(app)
                MemoriesViewModel(AlbumRepository(db), currentUserId)
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val albumState by viewModel.albumState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val specialDatesState by viewModel.specialDatesState.collectAsStateWithLifecycle()
    val widgetNoteState by viewModel.widgetNoteState.collectAsStateWithLifecycle()
    val todayChallengeState by viewModel.todayChallengeState.collectAsStateWithLifecycle()
    val streakState by viewModel.streakState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val showOnboardingOverride by viewModel.showOnboardingOverride.collectAsStateWithLifecycle()
    val isBusy by viewModel.busy.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    var activeTab by rememberSaveable { mutableStateOf(AppTab.GALLERY) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showSpecialDatesDialog by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showWidgetComposerDialog by remember { mutableStateOf(false) }
    var activeLightboxMemoryId by remember { mutableStateOf<String?>(null) }
    var showSlideshow by remember { mutableStateOf(false) }
    var slideshowStartMemoryId by remember { mutableStateOf<String?>(null) }
    var pendingBucketItemForUpload by remember { mutableStateOf<BucketItem?>(null) }
    var pendingUploadDate by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val album = (albumState as? UiState.Success)?.data
    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()
    val specialDates = (specialDatesState as? UiState.Success)?.data.orEmpty()
    val widgetNote = (widgetNoteState as? UiState.Success)?.data
    val todayChallenge = (todayChallengeState as? UiState.Success)?.data
    val streak = (streakState as? UiState.Success)?.data

    // Restore cloud-synced background theme once per authenticated session
    var syncedThemeForUid by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentUserId, profile?.bgThemeId) {
        val cloudThemeId = profile?.bgThemeId.orEmpty()
        if (profile != null && syncedThemeForUid != currentUserId) {
            syncedThemeForUid = currentUserId
            if (cloudThemeId.isNotBlank() && cloudThemeId != prefsState.bgThemeId) {
                pinPrefs.saveBgTheme(cloudThemeId)
            }
        }
    }

    // Keep lightweight offline streak context synced for personalized & smart daily reminders
    LaunchedEffect(album?.id, album?.partnerNickname, album?.ownerNickname, streak?.count, streak?.ownerLastDate, streak?.partnerLastDate) {
        val activeAlbum = album ?: return@LaunchedEffect
        val isOwner = activeAlbum.ownerUid == currentUserId
        val myLastUpload = if (isOwner) streak?.ownerLastDate.orEmpty() else streak?.partnerLastDate.orEmpty()
        val otherNickname = if (isOwner) activeAlbum.partnerNickname else activeAlbum.ownerNickname
        val streakCount = streak?.count ?: 0
        if (
            myLastUpload != prefsState.cachedLastUploadDate ||
            streakCount != prefsState.cachedStreakCount ||
            otherNickname != prefsState.cachedPartnerName
        ) {
            pinPrefs.syncStreakContext(
                lastUploadDate = myLastUpload,
                streakCount = streakCount,
                partnerName = otherNickname,
            )
        }
    }

    // Jump straight into Upload dialog when opened from reminder notification's "Unggah Sekarang" action
    LaunchedEffect(pendingOpenUpload, album?.id, showOnboardingOverride) {
        if (pendingOpenUpload && album != null && !showOnboardingOverride) {
            activeTab = AppTab.GALLERY
            showUploadDialog = true
            onConsumePendingUpload()
        }
    }

    // Jump straight into Widget Composer when tapped from the Home Screen widget
    LaunchedEffect(pendingOpenWidget, album?.id, showOnboardingOverride) {
        if (pendingOpenWidget && album != null && !showOnboardingOverride) {
            showWidgetComposerDialog = true
            onConsumePendingWidget()
        }
    }

    // Sync lightweight Home Screen widget cache only when album, streak, note, or today/upcoming memories change
    val widgetDateKey = todayKey()
    val widgetMemoriesSignature = remember(memories, widgetDateKey) {
        val sb = StringBuilder()
        var matched = 0
        for (mem in memories) {
            val key = com.example.data.local.WidgetCacheStore.exactDateKeyOf(mem.day, mem.month, mem.year)
                ?: continue
            if (key < widgetDateKey) continue
            sb.append(mem.id).append('|').append(key).append('|').append(mem.title).append('|').append(mem.thumbDataUrl.length).append(';')
            matched++
        }
        if (matched == 0) "" else sb.toString()
    }
    LaunchedEffect(
        album?.id,
        album?.title,
        album?.anniversaryDate,
        album?.ownerNickname,
        album?.partnerNickname,
        widgetDateKey,
        widgetMemoriesSignature,
        streak?.count,
        streak?.lastCompletedDate,
        widgetNote?.updatedAt,
        widgetNote?.mode,
        widgetNote?.message,
        widgetNote?.senderUid,
        widgetNote?.reactionEmoji,
        widgetNote?.reactedByUid,
        widgetNote?.reactedByName,
        widgetNote?.reactedAtMs,
    ) {
        val activeAlbum = album ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            OurMemoriesWidgetProvider.syncAndUpdateFromApp(
                context = context,
                album = activeAlbum,
                memories = memories,
                streak = streak,
                widgetNote = widgetNote,
                currentUserId = currentUserId,
            )
            PartnerNoteNotifier.maybeNotifyFromSnapshot(
                context = context,
                suppressNotification = showWidgetComposerDialog,
            )
        }
    }

    val isLoadingInitial = profileState is UiState.Loading ||
        (!profile?.albumId.isNullOrBlank() && albumState is UiState.Loading)

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isLoadingInitial -> {
                AmbientBackground(preset = bgTheme) {
                    LoadingMemories(message = "Memuat album kenangan...")
                }
            }
            album == null || showOnboardingOverride -> {
                val savedBooksState by viewModel.savedBooksState.collectAsStateWithLifecycle()
                val savedBooks = (savedBooksState as? UiState.Success)?.data.orEmpty()
                OnboardingScreen(
                    bgTheme = bgTheme,
                    userEmail = userEmail,
                    savedBooks = savedBooks,
                    canGoBackToGallery = album != null,
                    isBusy = isBusy,
                    onBackToGallery = { viewModel.openOnboardingSwitcher(false) },
                    onSelectBook = { albumId -> viewModel.selectAlbum(albumId) },
                    onCreateAlbum = { title, date, ownerNick, partnerNick ->
                        viewModel.createAlbum(title, date, ownerNick, partnerNick)
                    },
                    onJoinAlbum = { code -> viewModel.joinAlbumByCode(code) },
                    onSignOut = onSignOut,
                    onResetPinAndSignOut = onResetPinAndSignOut,
                )
            }
            else -> {
                val isOwner = album.ownerUid == currentUserId
                val currentUserNickname = if (isOwner) album.ownerNickname else album.partnerNickname
                val availableYears = remember(album.anniversaryDate, memories) {
                    viewModel.computeAvailableYears(album, memories)
                }
                val unlockedMemories = remember(memories, widgetDateKey) {
                    memories.filterNot { it.isLockedCapsule(widgetDateKey) }
                }
                val hasActiveFilter = filterState.searchQuery.isNotBlank() ||
                    filterState.selectedYear != null ||
                    filterState.selectedMonth != null ||
                    filterState.onlyFavorites ||
                    filterState.sortOrder != MemorySortOrder.NEWEST
                val filteredMemories = if (!hasActiveFilter || memories.size <= 120) {
                    remember(memories, filterState) {
                        viewModel.filterMemories(memories, filterState)
                    }
                } else {
                    var asyncFiltered by remember { mutableStateOf(memories) }
                    LaunchedEffect(memories, filterState) {
                        asyncFiltered = withContext(Dispatchers.Default) {
                            viewModel.filterMemories(memories, filterState)
                        }
                    }
                    asyncFiltered
                }
                val hasAnyOverlayOpen = activeLightboxMemoryId != null ||
                    showSlideshow ||
                    showUploadDialog ||
                    showThemeDialog ||
                    showShareDialog ||
                    showChangePinDialog ||
                    showSpecialDatesDialog ||
                    showCalendarDialog ||
                    showReminderDialog ||
                    showWidgetComposerDialog
                val onThisDayMemories = remember(memories) {
                    viewModel.computeOnThisDayMemories(memories)
                }
                val hasSubmittedTodayMission = remember(todayChallenge, isOwner) {
                    if (isOwner) todayChallenge?.hasOwnerPhoto == true else todayChallenge?.hasPartnerPhoto == true
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 700.dp
                    val navItemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = RoseBrand,
                        selectedTextColor = RoseDeep,
                        indicatorColor = RoseSoft,
                        unselectedIconColor = InkMuted,
                        unselectedTextColor = InkMuted,
                    )
                    val railItemColors = NavigationRailItemDefaults.colors(
                        selectedIconColor = RoseBrand,
                        selectedTextColor = RoseDeep,
                        indicatorColor = RoseSoft,
                        unselectedIconColor = InkMuted,
                        unselectedTextColor = InkMuted,
                    )

                    val tabContent: @Composable (Modifier, Boolean) -> Unit = { contentMod, applyBottomInset ->
                        Box(modifier = contentMod) {
                            AnimatedContent(
                                targetState = activeTab,
                                transitionSpec = {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    val offsetDir = if (forward) 1 else -1
                                    (fadeIn(animationSpec = tween(220)) +
                                        slideInHorizontally(animationSpec = tween(220)) { width ->
                                            (width / 18) * offsetDir
                                        }).togetherWith(
                                        fadeOut(animationSpec = tween(150)) +
                                            slideOutHorizontally(animationSpec = tween(150)) { width ->
                                                -(width / 24) * offsetDir
                                            }
                                    )
                                },
                                label = "tab_content_transition",
                            ) { currentTab ->
                                when (currentTab) {
                                    AppTab.GALLERY -> GalleryScreen(
                                        album = album,
                                        memories = memories,
                                        filteredMemories = filteredMemories,
                                        onThisDayMemories = onThisDayMemories,
                                        specialDates = specialDates,
                                        streakState = streak,
                                        filterState = filterState,
                                        availableYears = availableYears,
                                        bgTheme = bgTheme,
                                        isOnline = isOnline,
                                        onSearchQueryChange = viewModel::setSearchQuery,
                                        onYearChange = viewModel::setYearFilter,
                                        onMonthChange = viewModel::setMonthFilter,
                                        onToggleOnlyFavorites = viewModel::toggleOnlyFavorites,
                                        onSortOrderChange = viewModel::setSortOrder,
                                        onResetFilters = viewModel::resetFilters,
                                        onLoadMore = viewModel::loadMoreMemories,
                                        onMemoryClick = { mem: Memory ->
                                            if (mem.isLockedCapsule(widgetDateKey)) {
                                                viewModel.showToast("Kapsul waktu terkunci sampai ${formatMemoryDate(mem.day, mem.month, mem.year)}.")
                                            } else {
                                                activeLightboxMemoryId = mem.id
                                            }
                                        },
                                        onToggleFavorite = { mem: Memory -> viewModel.toggleFavorite(album.id, mem) },
                                    onOpenUpload = { showUploadDialog = true },
                                    onOpenThemePicker = { showThemeDialog = true },
                                    onOpenShareAlbum = { showShareDialog = true },
                                    onOpenChangePin = { showChangePinDialog = true },
                                    onOpenSpecialDates = { showSpecialDatesDialog = true },
                                    onOpenCalendar = { showCalendarDialog = true },
                                    onOpenReminderSettings = { showReminderDialog = true },
                                    onOpenWidgetComposer = { showWidgetComposerDialog = true },
                                    onLockGallery = onLockGallery,
                                    onStartSlideshow = {
                                        slideshowStartMemoryId = null
                                        showSlideshow = true
                                    },
                                    animationsEnabled = activeTab == AppTab.GALLERY && !hasAnyOverlayOpen,
                                    reminderEnabled = prefsState.reminderEnabled,
                                    reminderTimeText = prefsState.formattedReminderTime,
                                    applyBottomInset = applyBottomInset,
                                )

                                AppTab.DAILY_MISSION -> {
                                    val dailyChallengesState by viewModel.dailyChallengesState.collectAsStateWithLifecycle()
                                    val dailyChallenges = (dailyChallengesState as? UiState.Success)?.data.orEmpty()
                                    DailyChallengeScreen(
                                        album = album,
                                        entries = dailyChallenges,
                                        currentUserId = currentUserId,
                                        bgTheme = bgTheme,
                                        animationsEnabled = activeTab == AppTab.DAILY_MISSION && !hasAnyOverlayOpen,
                                        applyBottomInset = applyBottomInset,
                                        onSubmitPhoto = { dateKey, prompt, photoDataUrl, caption, onDone ->
                                            viewModel.submitDailyChallengePhoto(
                                                album = album,
                                                dateKey = dateKey,
                                                prompt = prompt,
                                                photoDataUrl = photoDataUrl,
                                                caption = caption,
                                                onComplete = onDone,
                                            )
                                        },
                                    )
                                }

                                AppTab.BUCKET_LIST -> {
                                    val bucketListState by viewModel.bucketListState.collectAsStateWithLifecycle()
                                    val bucketItems = (bucketListState as? UiState.Success)?.data.orEmpty()
                                    BucketListScreen(
                                        album = album,
                                        items = bucketItems,
                                        memories = memories,
                                        bgTheme = bgTheme,
                                        animationsEnabled = activeTab == AppTab.BUCKET_LIST && !hasAnyOverlayOpen,
                                        applyBottomInset = applyBottomInset,
                                        onAddItem = { title, note, category, emoji, onComplete ->
                                            viewModel.addBucketItem(album.id, title, note, category, emoji, onComplete)
                                        },
                                        onUpdateItem = { itemId, title, note, category, emoji, onComplete ->
                                            viewModel.updateBucketItem(album.id, itemId, title, note, category, emoji, onComplete)
                                        },
                                        onToggleCompleted = { item ->
                                            viewModel.toggleBucketItemCompleted(album.id, item)
                                        },
                                        onDeleteItem = { itemId ->
                                            viewModel.deleteBucketItem(album.id, itemId)
                                        },
                                        onTurnIntoMemory = { item ->
                                            pendingBucketItemForUpload = item
                                            showUploadDialog = true
                                        },
                                    onOpenLinkedMemory = { mem ->
                                        if (mem.isLockedCapsule(widgetDateKey)) {
                                            viewModel.showToast("Kapsul waktu terkunci sampai ${formatMemoryDate(mem.day, mem.month, mem.year)}.")
                                        } else {
                                            activeLightboxMemoryId = mem.id
                                        }
                                    },
                                )
                            }

                            AppTab.QUIZ -> {
                                val quizScoresState by viewModel.quizScoresState.collectAsStateWithLifecycle()
                                val quizScores = (quizScoresState as? UiState.Success)?.data.orEmpty()
                                QuizScreen(
                                    album = album,
                                    memories = unlockedMemories,
                                    quizScores = quizScores,
                                    currentUserId = currentUserId,
                                    currentUserNickname = currentUserNickname,
                                    bgTheme = bgTheme,
                                    applyBottomInset = applyBottomInset,
                                    onSaveResult = { roundScore, roundBestStreak, onComplete ->
                                        viewModel.saveQuizResult(
                                            albumId = album.id,
                                            displayName = currentUserNickname,
                                            roundScore = roundScore,
                                            roundBestStreak = roundBestStreak,
                                            onComplete = onComplete,
                                        )
                                    },
                                    onGoToGallery = { activeTab = AppTab.GALLERY },
                                )
                            }
                                }
                            }
                        }
                    }

                    if (useRail) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Surface(
                                color = Ivory,
                                shadowElevation = 0.dp,
                            ) {
                                NavigationRail(
                                    containerColor = Ivory,
                                    modifier = Modifier
                                        .statusBarsPadding()
                                        .navigationBarsPadding(),
                                ) {
                                    NavigationRailItem(
                                        selected = activeTab == AppTab.GALLERY,
                                        onClick = { activeTab = AppTab.GALLERY },
                                        icon = {
                                            Icon(
                                                imageVector = if (activeTab == AppTab.GALLERY) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary,
                                                contentDescription = "Galeri",
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Galeri",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (activeTab == AppTab.GALLERY) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        colors = railItemColors,
                                        modifier = Modifier.testTag("tab_gallery"),
                                    )
                                    NavigationRailItem(
                                        selected = activeTab == AppTab.DAILY_MISSION,
                                        onClick = { activeTab = AppTab.DAILY_MISSION },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (!hasSubmittedTodayMission) {
                                                        Badge(containerColor = RoseBrand)
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (activeTab == AppTab.DAILY_MISSION) Icons.Rounded.PhotoCamera else Icons.Outlined.PhotoCamera,
                                                    contentDescription = "Misi Foto Harian",
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = "Misi",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (activeTab == AppTab.DAILY_MISSION) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        colors = railItemColors,
                                        modifier = Modifier.testTag("tab_daily_mission"),
                                    )
                                    NavigationRailItem(
                                        selected = activeTab == AppTab.BUCKET_LIST,
                                        onClick = { activeTab = AppTab.BUCKET_LIST },
                                        icon = {
                                            Icon(
                                                imageVector = if (activeTab == AppTab.BUCKET_LIST) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                                contentDescription = "Daftar Impian Berdua",
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Impian",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (activeTab == AppTab.BUCKET_LIST) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        colors = railItemColors,
                                        modifier = Modifier.testTag("tab_bucket_list"),
                                    )
                                    NavigationRailItem(
                                        selected = activeTab == AppTab.QUIZ,
                                        onClick = { activeTab = AppTab.QUIZ },
                                        icon = {
                                            Icon(
                                                imageVector = if (activeTab == AppTab.QUIZ) Icons.Rounded.Quiz else Icons.Outlined.Quiz,
                                                contentDescription = "Tebak Foto Kenangan",
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Tebak",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (activeTab == AppTab.QUIZ) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        colors = railItemColors,
                                        modifier = Modifier.testTag("tab_quiz"),
                                    )
                                }
                            }
                            VerticalDivider(color = RoseBorder.copy(alpha = 0.6f))
                            tabContent(Modifier.weight(1f).fillMaxSize(), true)
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            tabContent(Modifier.weight(1f).fillMaxSize(), false)
                            Surface(
                                color = Ivory,
                                shadowElevation = 0.dp,
                            ) {
                                Column {
                                    HorizontalDivider(color = RoseBorder.copy(alpha = 0.65f))
                                    NavigationBar(
                                        containerColor = Ivory,
                                        tonalElevation = 0.dp,
                                    ) {
                                        NavigationBarItem(
                                            selected = activeTab == AppTab.GALLERY,
                                            onClick = { activeTab = AppTab.GALLERY },
                                            alwaysShowLabel = true,
                                            icon = {
                                                Icon(
                                                    imageVector = if (activeTab == AppTab.GALLERY) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary,
                                                    contentDescription = "Galeri",
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = "Galeri",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (activeTab == AppTab.GALLERY) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = navItemColors,
                                            modifier = Modifier.testTag("tab_gallery"),
                                        )
                                        NavigationBarItem(
                                            selected = activeTab == AppTab.DAILY_MISSION,
                                            onClick = { activeTab = AppTab.DAILY_MISSION },
                                            alwaysShowLabel = true,
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (!hasSubmittedTodayMission) {
                                                            Badge(containerColor = RoseBrand)
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (activeTab == AppTab.DAILY_MISSION) Icons.Rounded.PhotoCamera else Icons.Outlined.PhotoCamera,
                                                        contentDescription = "Misi Foto Harian",
                                                    )
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = "Misi",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (activeTab == AppTab.DAILY_MISSION) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = navItemColors,
                                            modifier = Modifier.testTag("tab_daily_mission"),
                                        )
                                        NavigationBarItem(
                                            selected = activeTab == AppTab.BUCKET_LIST,
                                            onClick = { activeTab = AppTab.BUCKET_LIST },
                                            alwaysShowLabel = true,
                                            icon = {
                                                Icon(
                                                    imageVector = if (activeTab == AppTab.BUCKET_LIST) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                                    contentDescription = "Daftar Impian Berdua",
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = "Impian",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (activeTab == AppTab.BUCKET_LIST) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = navItemColors,
                                            modifier = Modifier.testTag("tab_bucket_list"),
                                        )
                                        NavigationBarItem(
                                            selected = activeTab == AppTab.QUIZ,
                                            onClick = { activeTab = AppTab.QUIZ },
                                            alwaysShowLabel = true,
                                            icon = {
                                                Icon(
                                                    imageVector = if (activeTab == AppTab.QUIZ) Icons.Rounded.Quiz else Icons.Outlined.Quiz,
                                                    contentDescription = "Tebak Foto Kenangan",
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = "Tebak",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (activeTab == AppTab.QUIZ) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = navItemColors,
                                            modifier = Modifier.testTag("tab_quiz"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showUploadDialog) {
                    val bucketSource = pendingBucketItemForUpload
                    UploadMemoryDialog(
                        album = album,
                        availableYears = availableYears,
                        isOwner = isOwner,
                        prefillTitle = bucketSource?.title.orEmpty(),
                        prefillCaption = bucketSource?.note.orEmpty(),
                        sourceBucketLabel = bucketSource?.title.orEmpty(),
                        prefillDay = pendingUploadDate?.first,
                        prefillMonth = pendingUploadDate?.second,
                        prefillYear = pendingUploadDate?.third,
                        onDismiss = {
                            showUploadDialog = false
                            pendingBucketItemForUpload = null
                            pendingUploadDate = null
                        },
                        onSaveOne = { title, caption, day, month, year, uploader, payload, isTimeCapsule, onProgress ->
                            viewModel.uploadMemoryDirect(
                                context, album, title, caption, day, month, year, uploader, payload, onProgress, isTimeCapsule
                            )
                        },
                        onFirstMemorySaved = { savedMemoryId ->
                            if (bucketSource != null) {
                                viewModel.markBucketItemFulfilled(
                                    albumId = album.id,
                                    itemId = bucketSource.id,
                                    memoryId = savedMemoryId,
                                    completedDate = todayKey(),
                                )
                            }
                        },
                        onBatchComplete = { okCount, failCount ->
                            val wasFromBucket = bucketSource != null
                            showUploadDialog = false
                            pendingBucketItemForUpload = null
                            pendingUploadDate = null
                            if (okCount > 0) {
                                scope.launch {
                                    pinPrefs.syncStreakContext(
                                        lastUploadDate = todayKey(),
                                        streakCount = streak?.count ?: prefsState.cachedStreakCount,
                                        partnerName = if (isOwner) album.partnerNickname else album.ownerNickname,
                                    )
                                }
                            }
                            val msg = when {
                                wasFromBucket && failCount == 0 -> "Impian tercapai & tersimpan sebagai kenangan! ✨"
                                failCount == 0 -> "$okCount kenangan berhasil disimpan!"
                                okCount > 0 -> "$okCount tersimpan, $failCount gagal."
                                else -> "Gagal mengunggah foto."
                            }
                            viewModel.showToast(msg)
                        },
                    )
                }

                val lightboxId = activeLightboxMemoryId
                if (lightboxId != null) {
                    val lightboxList = remember(filteredMemories, unlockedMemories, lightboxId, widgetDateKey) {
                        val unlockedFiltered = filteredMemories.filterNot { it.isLockedCapsule(widgetDateKey) }
                        if (unlockedFiltered.any { it.id == lightboxId }) unlockedFiltered else unlockedMemories
                    }
                    LightboxDialog(
                        album = album,
                        memories = lightboxList,
                        initialMemoryId = lightboxId,
                        currentUserId = currentUserId,
                        currentUserNickname = currentUserNickname,
                        availableYears = availableYears,
                        onDismiss = { activeLightboxMemoryId = null },
                        onLoadOriginalPhoto = { memId -> viewModel.getOriginalPhoto(context, album.id, memId) },
                        onObserveComments = { memId -> viewModel.observeComments(album.id, memId) },
                        onToggleFavorite = { mem -> viewModel.toggleFavorite(album.id, mem) },
                        onToggleReaction = { mem, emoji -> viewModel.toggleReaction(album.id, mem, emoji) },
                        onAddComment = { memId, authorName, text, onDone ->
                            viewModel.addComment(album.id, memId, authorName, text, onDone)
                        },
                        onDeleteComment = { memId, commentId ->
                            viewModel.deleteComment(album.id, memId, commentId)
                        },
                        onUpdateMemory = { memId, title, caption, day, month, year, uploader, onDone ->
                            viewModel.updateMemory(album.id, memId, title, caption, day, month, year, uploader, onDone)
                        },
                        onDeleteMemory = { memId, onDone ->
                            viewModel.deleteMemory(context, album.id, memId, onDone)
                        },
                        onStartSlideshow = { startMemId ->
                            activeLightboxMemoryId = null
                            slideshowStartMemoryId = startMemId
                            showSlideshow = true
                        },
                        onFeedback = { msg -> viewModel.showToast(msg) },
                    )
                }

                if (showSlideshow) {
                    val slideshowList = remember(filteredMemories, unlockedMemories, slideshowStartMemoryId, widgetDateKey) {
                        val unlockedFiltered = filteredMemories.filterNot { it.isLockedCapsule(widgetDateKey) }
                        val startId = slideshowStartMemoryId
                        when {
                            startId != null && unlockedFiltered.any { it.id == startId } -> unlockedFiltered
                            unlockedFiltered.isNotEmpty() -> unlockedFiltered
                            else -> unlockedMemories
                        }
                    }
                    SlideshowDialog(
                        memories = slideshowList,
                        initialMemoryId = slideshowStartMemoryId,
                        onDismiss = { showSlideshow = false },
                        onLoadOriginalPhoto = { memId -> viewModel.getOriginalPhoto(context, album.id, memId) },
                    )
                }

                if (showShareDialog) {
                    val savedBooksState by viewModel.savedBooksState.collectAsStateWithLifecycle()
                    val savedBooks = (savedBooksState as? UiState.Success)?.data.orEmpty()
                    ShareAlbumDialog(
                        album = album,
                        savedBooks = savedBooks,
                        isOwner = isOwner,
                        userEmail = userEmail,
                        isBusy = isBusy,
                        onDismiss = { showShareDialog = false },
                        onRegenerateCode = { viewModel.regenerateInviteCode(album) },
                        onSelectBook = { viewModel.selectAlbum(it) },
                        onOpenCreateOrJoin = { viewModel.openOnboardingSwitcher(true) },
                        onSaveSettings = { title, date, ownerNick, partnerNick ->
                            viewModel.updateAlbumSettings(album, title, date, ownerNick, partnerNick) { ok ->
                                if (ok) showShareDialog = false
                            }
                        },
                        onCopyFeedback = { viewModel.showToast(it) },
                        onSignOut = {
                            showShareDialog = false
                            onSignOut()
                        },
                        onResetPinAndSignOut = {
                            showShareDialog = false
                            onResetPinAndSignOut()
                        },
                    )
                }

                if (showThemeDialog) {
                    ThemePickerDialog(
                        selectedThemeId = prefsState.bgThemeId,
                        onSelect = { themeId ->
                            scope.launch { pinPrefs.saveBgTheme(themeId) }
                            viewModel.saveUserBgTheme(themeId)
                        },
                        onDismiss = { showThemeDialog = false },
                    )
                }

                if (showChangePinDialog) {
                    ChangePinDialog(
                        prefsState = prefsState,
                        pinPrefs = pinPrefs,
                        onDismiss = { showChangePinDialog = false },
                        onSuccess = { msg -> viewModel.showToast(msg) },
                    )
                }

                if (showSpecialDatesDialog) {
                    SpecialDatesDialog(
                        specialDates = specialDates,
                        onDismiss = { showSpecialDatesDialog = false },
                        onAddDate = { title, day, month, year, emoji, repeatYearly, onDone ->
                            viewModel.addSpecialDate(album.id, title, day, month, year, emoji, repeatYearly, onDone)
                        },
                        onDeleteDate = { dateId ->
                            viewModel.deleteSpecialDate(album.id, dateId)
                        },
                    )
                }

                if (showCalendarDialog) {
                    MemoryCalendarDialog(
                        album = album,
                        memories = memories,
                        specialDates = specialDates,
                        onDismiss = { showCalendarDialog = false },
                        onMemoryClick = { mem ->
                            if (mem.isLockedCapsule(widgetDateKey)) {
                                viewModel.showToast("Kapsul waktu terkunci sampai ${formatMemoryDate(mem.day, mem.month, mem.year)}.")
                            } else {
                                showCalendarDialog = false
                                activeLightboxMemoryId = mem.id
                            }
                        },
                        onAddMemoryForDate = { day, month, year ->
                            showCalendarDialog = false
                            pendingBucketItemForUpload = null
                            pendingUploadDate = Triple(day, month, year)
                            showUploadDialog = true
                        },
                    )
                }

                if (showReminderDialog) {
                    ReminderSettingsDialog(
                        prefsState = prefsState,
                        pinPrefs = pinPrefs,
                        onDismiss = { showReminderDialog = false },
                        onFeedback = { msg -> viewModel.showToast(msg) },
                    )
                }

                if (showWidgetComposerDialog) {
                    WidgetComposerDialog(
                        album = album,
                        memories = memories,
                        streakState = streak,
                        currentNote = widgetNote,
                        currentUserId = currentUserId,
                        currentUserNickname = currentUserNickname,
                        onDismiss = { showWidgetComposerDialog = false },
                        onSendNote = { message, photoDataUrl, mode, onComplete ->
                            viewModel.saveWidgetNote(
                                albumId = album.id,
                                senderName = currentUserNickname,
                                message = message,
                                photoDataUrl = photoDataUrl,
                                mode = mode,
                                onComplete = onComplete,
                            )
                        },
                        onReactToNote = { emoji, onComplete ->
                            viewModel.reactToWidgetNote(
                                albumId = album.id,
                                reactorName = currentUserNickname,
                                emoji = emoji,
                                onComplete = onComplete,
                            )
                        },
                        onFeedback = { msg -> viewModel.showToast(msg) },
                    )
                }
            }
        }

        val showBottomTabs = !isLoadingInitial && album != null && !showOnboardingOverride
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = if (showBottomTabs) 86.dp else 16.dp),
        )
    }
}
