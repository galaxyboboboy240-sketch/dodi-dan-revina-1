package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.example.ui.icons.rounded.AutoAwesome
import com.example.ui.icons.rounded.BlurOn
import com.example.ui.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import com.example.ui.icons.rounded.Cancel
import com.example.ui.icons.rounded.EmojiEvents
import com.example.ui.icons.rounded.HelpOutline
import com.example.ui.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import com.example.ui.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import com.example.ui.icons.rounded.Visibility
import com.example.ui.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Album
import com.example.data.model.Memory
import com.example.data.model.QuizScore
import com.example.data.util.formatMemoryDate
import com.example.ui.components.AmbientBackground
import com.example.ui.components.WashiTape
import com.example.ui.components.rememberThumbnailBitmap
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
import java.util.Calendar
import kotlin.math.max
import kotlin.random.Random

private enum class QuizPhase { LOBBY, PLAYING, RESULT }
private enum class QuizMode(val label: String) {
    MIXED("Campuran"),
    YEAR("Tahun Berapa?"),
    UPLOADER("Siapa Unggah?"),
}

private enum class QuestionKind { YEAR, UPLOADER }

private data class QuizQuestion(
    val memory: Memory,
    val kind: QuestionKind,
    val options: List<String>,
    val correctAnswer: String,
)

private val CorrectBg = Color(0xFFDCFCE7)
private val CorrectBorder = Color(0xFF4ADE80)
private val CorrectText = Color(0xFF15803D)
private val WrongBg = Color(0xFFFEE2E2)
private val WrongBorder = Color(0xFFF87171)
private val WrongText = Color(0xFFB91C1C)
private val GoldBg = Color(0xFFFFF8E1)
private val GoldBorder = Color(0xFFF5C15C)
private val GoldText = Color(0xFFB45309)

@Composable
fun QuizScreen(
    album: Album,
    memories: List<Memory>,
    quizScores: List<QuizScore>,
    currentUserId: String,
    currentUserNickname: String,
    bgTheme: BgThemePreset,
    applyBottomInset: Boolean = false,
    onSaveResult: (roundScore: Int, roundBestStreak: Int, onComplete: (Boolean) -> Unit) -> Unit,
    onGoToGallery: () -> Unit,
) {
    var phase by remember { mutableStateOf(QuizPhase.LOBBY) }
    var selectedMode by remember { mutableStateOf(QuizMode.MIXED) }
    var blurEnabled by remember { mutableStateOf(true) }
    var selectedCount by remember { mutableIntStateOf(5) }

    var questions by remember { mutableStateOf<List<QuizQuestion>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember { mutableStateOf<String?>(null) }
    var peeked by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var lastEarnedPoints by remember { mutableIntStateOf(0) }
    var currentStreak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var isNewRecord by remember { mutableStateOf(false) }
    var hasSavedCurrentRound by remember { mutableStateOf(false) }

    val canAskUploader = remember(album.ownerNickname, album.partnerNickname) {
        album.ownerNickname.trim().lowercase() != album.partnerNickname.trim().lowercase() &&
            album.ownerNickname.isNotBlank() && album.partnerNickname.isNotBlank()
    }

    fun startQuiz() {
        if (memories.isEmpty()) return
        val desiredCount = selectedCount.coerceAtMost(memories.size)
        val built = buildQuizQuestions(
            memories = memories,
            album = album,
            mode = if (!canAskUploader && selectedMode == QuizMode.UPLOADER) QuizMode.YEAR else selectedMode,
            canAskUploader = canAskUploader,
            count = desiredCount,
        )
        questions = built
        currentIndex = 0
        selectedAnswer = null
        peeked = false
        score = 0
        lastEarnedPoints = 0
        currentStreak = 0
        bestStreak = 0
        correctCount = 0
        isNewRecord = false
        hasSavedCurrentRound = false
        phase = QuizPhase.PLAYING
    }

    fun finishRound() {
        phase = QuizPhase.RESULT
        if (!hasSavedCurrentRound) {
            hasSavedCurrentRound = true
            onSaveResult(score, bestStreak) { newRecord ->
                isNewRecord = newRecord
            }
        }
    }

    BackHandler {
        when (phase) {
            QuizPhase.LOBBY -> onGoToGallery()
            QuizPhase.PLAYING, QuizPhase.RESULT -> phase = QuizPhase.LOBBY
        }
    }

    // Keep particles paused on quiz screen for smooth, cool battery performance
    AmbientBackground(preset = bgTheme, animateParticles = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding()
                .then(if (applyBottomInset) Modifier.navigationBarsPadding() else Modifier),
            contentAlignment = Alignment.TopCenter,
        ) {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (phase) {
                    QuizPhase.LOBBY -> QuizLobbyContent(
                        album = album,
                        memoriesCount = memories.size,
                        quizScores = quizScores,
                        currentUserId = currentUserId,
                        selectedMode = selectedMode,
                        canAskUploader = canAskUploader,
                        blurEnabled = blurEnabled,
                        selectedCount = selectedCount,
                        onSelectMode = { selectedMode = it },
                        onToggleBlur = { blurEnabled = it },
                        onSelectCount = { selectedCount = it },
                        onStart = ::startQuiz,
                        onGoToGallery = onGoToGallery,
                    )

                    QuizPhase.PLAYING -> {
                        val question = questions.getOrNull(currentIndex)
                        if (question != null) {
                            QuizPlayingContent(
                                question = question,
                                questionIndex = currentIndex,
                                totalQuestions = questions.size,
                                score = score,
                                currentStreak = currentStreak,
                                lastEarnedPoints = lastEarnedPoints,
                                blurEnabled = blurEnabled,
                                peeked = peeked,
                                selectedAnswer = selectedAnswer,
                                onBackToLobby = { phase = QuizPhase.LOBBY },
                                onPeek = { peeked = true },
                                onAnswer = { chosen ->
                                    if (selectedAnswer == null) {
                                        selectedAnswer = chosen
                                        if (chosen == question.correctAnswer) {
                                            correctCount += 1
                                            currentStreak += 1
                                            bestStreak = max(bestStreak, currentStreak)
                                            val rawPoints = 10 + ((currentStreak - 1) * 5).coerceAtMost(15)
                                            val earned = if (blurEnabled && peeked) (rawPoints + 1) / 2 else rawPoints
                                            lastEarnedPoints = earned
                                            score += earned
                                        } else {
                                            currentStreak = 0
                                            lastEarnedPoints = 0
                                        }
                                    }
                                },
                                onNext = {
                                    if (currentIndex + 1 < questions.size) {
                                        currentIndex += 1
                                        selectedAnswer = null
                                        peeked = false
                                        lastEarnedPoints = 0
                                    } else {
                                        finishRound()
                                    }
                                },
                            )
                        } else {
                            phase = QuizPhase.LOBBY
                        }
                    }

                    QuizPhase.RESULT -> QuizResultContent(
                        album = album,
                        currentUserId = currentUserId,
                        currentUserNickname = currentUserNickname,
                        quizScores = quizScores,
                        score = score,
                        correctCount = correctCount,
                        totalQuestions = questions.size,
                        bestStreak = bestStreak,
                        isNewRecord = isNewRecord,
                        onPlayAgain = ::startQuiz,
                        onBackToLobby = { phase = QuizPhase.LOBBY },
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizLobbyContent(
    album: Album,
    memoriesCount: Int,
    quizScores: List<QuizScore>,
    currentUserId: String,
    selectedMode: QuizMode,
    canAskUploader: Boolean,
    blurEnabled: Boolean,
    selectedCount: Int,
    onSelectMode: (QuizMode) -> Unit,
    onToggleBlur: (Boolean) -> Unit,
    onSelectCount: (Int) -> Unit,
    onStart: () -> Unit,
    onGoToGallery: () -> Unit,
) {
    // Scrapbook Header
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Ivory.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, PaperLine),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = RoseSoft,
                border = BorderStroke(1.dp, RoseBorder),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = RoseBrand,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Text(
                text = "Tebak Kenangan",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Ink,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Adu ingatan manis kalian berdua",
                fontFamily = CaveatFont,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = RoseDeep,
                textAlign = TextAlign.Center,
            )
        }
    }

    // Couple Leaderboard Card
    CoupleLeaderboardCard(
        album = album,
        quizScores = quizScores,
        currentUserId = currentUserId,
    )

    if (memoriesCount == 0) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Ivory.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, PaperLine),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = RoseBrand.copy(alpha = 0.7f),
                    modifier = Modifier.size(38.dp),
                )
                Text(
                    text = "Belum ada foto untuk ditebak",
                    fontFamily = CaveatFont,
                    fontSize = 25.sp,
                    color = Ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Unggah minimal 1 foto kenangan di tab Galeri untuk mulai adu skor berdua.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onGoToGallery,
                    colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("quiz_go_gallery_button"),
                ) {
                    Text("Ke Galeri Sekarang")
                }
            }
        }
        return
    }

    // Game Options Card
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Ivory.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, PaperLine),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Mode selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mode Permainan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Ink,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuizMode.entries.forEach { mode ->
                        val enabled = mode != QuizMode.UPLOADER || canAskUploader
                        val active = selectedMode == mode && enabled
                        QuizChoiceChip(
                            label = mode.label,
                            selected = active,
                            enabled = enabled,
                            icon = when (mode) {
                                QuizMode.MIXED -> Icons.Rounded.AutoAwesome
                                QuizMode.YEAR -> Icons.Rounded.CalendarMonth
                                QuizMode.UPLOADER -> Icons.Rounded.Person
                            },
                            onClick = { if (enabled) onSelectMode(mode) },
                            testTag = "quiz_mode_${mode.name.lowercase()}",
                        )
                    }
                }
            }

            // Mystery photo effect toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tampilan Foto",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Ink,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuizChoiceChip(
                        label = "Buram",
                        selected = blurEnabled,
                        icon = Icons.Rounded.BlurOn,
                        onClick = { onToggleBlur(true) },
                        testTag = "quiz_blur_on",
                    )
                    QuizChoiceChip(
                        label = "Jelas (Info Tersembunyi)",
                        selected = !blurEnabled,
                        icon = Icons.Rounded.Visibility,
                        onClick = { onToggleBlur(false) },
                        testTag = "quiz_blur_off",
                    )
                }
            }

            // Question count selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val effectiveCount = selectedCount.coerceAtMost(memoriesCount)
                Text(
                    text = "Jumlah Soal ($effectiveCount dari $memoriesCount foto)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 8, 10).forEach { count ->
                        val active = selectedCount == count
                        QuizChoiceChip(
                            label = "$count soal",
                            selected = active,
                            onClick = { onSelectCount(count) },
                            testTag = "quiz_count_$count",
                        )
                    }
                }
            }

            Text(
                text = "Jawaban benar +10 poin (bonus beruntun s.d. +25). Intip foto buram = ½ poin.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )

            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("quiz_start_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Mulai Main",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun CoupleLeaderboardCard(
    album: Album,
    quizScores: List<QuizScore>,
    currentUserId: String,
) {
    val ownerScore = remember(quizScores, album.ownerUid) {
        quizScores.firstOrNull { it.uid == album.ownerUid }
    }
    val partnerScore = remember(quizScores, album.partnerUid) {
        if (album.partnerUid.isNotBlank()) quizScores.firstOrNull { it.uid == album.partnerUid } else null
    }
    val maxBest = max(ownerScore?.bestScore ?: 0, partnerScore?.bestScore ?: 0)
    val ownerLeads = maxBest > 0 && (ownerScore?.bestScore ?: 0) >= (partnerScore?.bestScore ?: 0) &&
        (ownerScore?.bestScore ?: 0) > (partnerScore?.bestScore ?: 0)
    val partnerLeads = maxBest > 0 && (partnerScore?.bestScore ?: 0) > (ownerScore?.bestScore ?: 0)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Ivory.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, PaperLine),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = GoldText,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Rekor Skor Tertinggi",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Ink,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PartnerScoreTile(
                    name = album.ownerNickname.ifBlank { "Aku" },
                    isMe = album.ownerUid == currentUserId,
                    score = ownerScore,
                    isLeader = ownerLeads,
                    modifier = Modifier.weight(1f),
                )
                PartnerScoreTile(
                    name = album.partnerNickname.ifBlank { "Dia" },
                    isMe = album.partnerUid.isNotBlank() && album.partnerUid == currentUserId,
                    score = partnerScore,
                    isLeader = partnerLeads,
                    isWaiting = !album.isPartnerJoined && partnerScore == null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PartnerScoreTile(
    name: String,
    isMe: Boolean,
    score: QuizScore?,
    isLeader: Boolean,
    isWaiting: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (isLeader) GoldBg else CreamSoft.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (isLeader) GoldBorder else PaperLine),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isLeader) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Pemimpin skor",
                        tint = GoldText,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = if (isMe) "$name (Kamu)" else name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isLeader) GoldText else Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (score != null && score.totalPlayed > 0) "${score.bestScore}" else "—",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isLeader) GoldText else RoseDeep,
            )
            Text(
                text = when {
                    score != null && score.totalPlayed > 0 -> "Rekor · ${score.totalPlayed}x main"
                    isWaiting -> "Menunggu pasangan"
                    else -> "Belum pernah main"
                },
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (score != null && score.bestStreak > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = RoseBrand,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "Beruntun ${score.bestStreak}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoseDeep,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuizPlayingContent(
    question: QuizQuestion,
    questionIndex: Int,
    totalQuestions: Int,
    score: Int,
    currentStreak: Int,
    lastEarnedPoints: Int,
    blurEnabled: Boolean,
    peeked: Boolean,
    selectedAnswer: String?,
    onBackToLobby: () -> Unit,
    onPeek: () -> Unit,
    onAnswer: (String) -> Unit,
    onNext: () -> Unit,
) {
    val isAnswered = selectedAnswer != null
    val isCorrect = isAnswered && selectedAnswer == question.correctAnswer
    val shouldBlur = blurEnabled && !peeked && !isAnswered
    val veilAlpha by animateFloatAsState(
        targetValue = if (shouldBlur) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "mysteryVeilAlpha",
    )

    // Top bar
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Ivory.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, PaperLine),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackToLobby,
                    modifier = Modifier.testTag("quiz_back_lobby_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke menu kuis",
                        tint = InkMuted,
                    )
                }
                Text(
                    text = "Soal ${questionIndex + 1} / $totalQuestions",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Ink,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(end = 8.dp),
            ) {
                if (currentStreak >= 2) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = RoseSoft,
                        border = BorderStroke(1.dp, RoseBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = RoseBrand,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "x$currentStreak",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RoseDeep,
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GoldBg,
                    border = BorderStroke(1.dp, GoldBorder),
                ) {
                    Text(
                        text = "$score poin",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }

    // Progress bar
    LinearProgressIndicator(
        progress = { (questionIndex + 1).toFloat() / totalQuestions.coerceAtLeast(1) },
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50)),
        color = RoseBrand,
        trackColor = RoseSoft,
        strokeCap = StrokeCap.Round,
    )

    // Mystery Polaroid Card
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Ivory,
            border = BorderStroke(1.dp, PaperLine),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CreamSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    val bitmap = rememberThumbnailBitmap(question.memory.thumbDataUrl, cacheKey = question.memory.id)
                    val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = if (isAnswered) question.memory.title else "Foto kenangan tersembunyi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (shouldBlur && supportsHardwareBlur) Modifier.blur(20.dp)
                                    else Modifier,
                                ),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = InkMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(48.dp),
                        )
                    }

                    // Soft mystery veil overlay (light frosted fallback on older APIs, subtle tint on API 31+)
                    if (veilAlpha > 0.01f) {
                        val veilColor = if (supportsHardwareBlur) {
                            Ivory.copy(alpha = 0.24f * veilAlpha)
                        } else {
                            Ivory.copy(alpha = 0.78f * veilAlpha)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(veilColor, RoseSoft.copy(alpha = veilColor.alpha)),
                                    ),
                                )
                                .alpha(veilAlpha),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Ivory.copy(alpha = 0.90f),
                                border = BorderStroke(1.dp, RoseBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = RoseDeep,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Foto Disamarkan",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = RoseDeep,
                                    )
                                }
                            }
                        }
                    }

                    // Peek button when photo is currently blurred
                    if (shouldBlur) {
                        Surface(
                            onClick = onPeek,
                            shape = RoundedCornerShape(50),
                            color = Ivory.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, RoseBorder),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("quiz_peek_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = RoseBrand,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Intip (½ poin)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = RoseDeep,
                                )
                            }
                        }
                    }
                }

                // Caption area: masked until answered
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (isAnswered) {
                        Text(
                            text = question.memory.title.ifBlank { "Kenangan Manis" },
                            fontFamily = CaveatFont,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "${formatMemoryDate(question.memory.day, question.memory.month, question.memory.year)} · oleh ${question.memory.uploadedBy}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = RoseDeep,
                            textAlign = TextAlign.Center,
                        )
                        if (question.memory.caption.isNotBlank()) {
                            Text(
                                text = question.memory.caption,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        Text(
                            text = "Judul & tanggal disembunyikan",
                            fontFamily = CaveatFont,
                            fontSize = 22.sp,
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (peeked) "Foto sudah diintip · poin menjadi ½" else "???",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (peeked) GoldText else InkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        WashiTape(width = 76.dp, height = 16.dp, rotationDegrees = if (questionIndex % 2 == 0) -2.4f else 2.2f)
    }

    // Question prompt
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = RoseSoft.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, RoseBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (question.kind == QuestionKind.YEAR) Icons.Rounded.CalendarMonth else Icons.Rounded.HelpOutline,
                contentDescription = null,
                tint = RoseDeep,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (question.kind == QuestionKind.YEAR) {
                    "Foto ini dari tahun berapa?"
                } else {
                    "Siapa yang mengunggah foto ini?"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = RoseDeep,
                textAlign = TextAlign.Center,
            )
        }
    }

    // Answer Options (2x2 for Year, 1x2 for Uploader)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val rows = question.options.chunked(2)
        rows.forEachIndexed { rowIdx, rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowOptions.forEachIndexed { colIdx, option ->
                    val optIndex = rowIdx * 2 + colIdx
                    val isOptionCorrect = option == question.correctAnswer
                    val isOptionSelected = option == selectedAnswer

                    val targetBg = when {
                        !isAnswered -> Ivory
                        isOptionCorrect -> CorrectBg
                        isOptionSelected -> WrongBg
                        else -> Ivory.copy(alpha = 0.6f)
                    }
                    val targetBorder = when {
                        !isAnswered -> PaperLine
                        isOptionCorrect -> CorrectBorder
                        isOptionSelected -> WrongBorder
                        else -> PaperLine.copy(alpha = 0.6f)
                    }
                    val targetText = when {
                        !isAnswered -> Ink
                        isOptionCorrect -> CorrectText
                        isOptionSelected -> WrongText
                        else -> InkMuted
                    }

                    val bgColor by animateColorAsState(targetBg, label = "optBg")
                    val borderColor by animateColorAsState(targetBorder, label = "optBorder")
                    val textColor by animateColorAsState(targetText, label = "optText")

                    Surface(
                        onClick = { onAnswer(option) },
                        enabled = !isAnswered,
                        shape = RoundedCornerShape(16.dp),
                        color = bgColor,
                        border = BorderStroke(if (isAnswered && (isOptionCorrect || isOptionSelected)) 2.dp else 1.dp, borderColor),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("quiz_answer_$optIndex"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (isAnswered && isOptionCorrect) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Benar",
                                    tint = CorrectText,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else if (isAnswered && isOptionSelected && !isOptionCorrect) {
                                Icon(
                                    imageVector = Icons.Rounded.Cancel,
                                    contentDescription = "Salah",
                                    tint = WrongText,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = option,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    // Feedback + Next Button
    AnimatedVisibility(
        visible = isAnswered,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(150)),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isCorrect) CorrectBg else WrongBg,
                border = BorderStroke(1.dp, if (isCorrect) CorrectBorder else WrongBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isCorrect) {
                            "Benar! +$lastEarnedPoints poin"
                        } else {
                            "Kurang tepat · Jawabannya ${question.correctAnswer}"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isCorrect) CorrectText else WrongText,
                        modifier = Modifier.weight(1f),
                    )
                    if (isCorrect && currentStreak >= 2) {
                        Text(
                            text = "Streak x$currentStreak!",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = CorrectText,
                        )
                    }
                }
            }

            Button(
                onClick = onNext,
                colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("quiz_next_button"),
            ) {
                Text(
                    text = if (questionIndex + 1 < totalQuestions) "Lanjut" else "Lihat Hasil",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun QuizResultContent(
    album: Album,
    currentUserId: String,
    currentUserNickname: String,
    quizScores: List<QuizScore>,
    score: Int,
    correctCount: Int,
    totalQuestions: Int,
    bestStreak: Int,
    isNewRecord: Boolean,
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit,
) {
    val accuracy = if (totalQuestions > 0) (correctCount * 100) / totalQuestions else 0
    val message = when {
        accuracy >= 90 -> "Ingatan kalian luar biasa kompak!"
        accuracy >= 70 -> "Keren! Hampir semua momen masih teringat."
        accuracy >= 40 -> "Lumayan seru! Yuk nostalgia lagi di galeri."
        else -> "Waktunya buka ulang foto-foto lama bareng!"
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Ivory.copy(alpha = 0.96f),
        border = BorderStroke(1.5.dp, if (isNewRecord) GoldBorder else PaperLine),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isNewRecord) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GoldBg,
                    border = BorderStroke(1.dp, GoldBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = GoldText,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "REKOR BARU!",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldText,
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isNewRecord) GoldBg else RoseSoft,
                border = BorderStroke(1.dp, if (isNewRecord) GoldBorder else RoseBorder),
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = if (isNewRecord) GoldText else RoseBrand,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Text(
                text = "Skor Akhir $currentUserNickname",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkMuted,
            )
            Text(
                text = "$score",
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isNewRecord) GoldText else RoseDeep,
            )
            Text(
                text = message,
                fontFamily = CaveatFont,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                textAlign = TextAlign.Center,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ResultStatBox(
                    label = "Benar",
                    value = "$correctCount/$totalQuestions",
                    modifier = Modifier.weight(1f),
                )
                ResultStatBox(
                    label = "Akurasi",
                    value = "$accuracy%",
                    modifier = Modifier.weight(1f),
                )
                ResultStatBox(
                    label = "Beruntun",
                    value = "x$bestStreak",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // Updated couple leaderboard comparison
    CoupleLeaderboardCard(
        album = album,
        quizScores = quizScores,
        currentUserId = currentUserId,
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onPlayAgain,
            colors = ButtonDefaults.buttonColors(containerColor = RoseBrand),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("quiz_play_again_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Main Lagi",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
        OutlinedButton(
            onClick = onBackToLobby,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, RoseBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("quiz_back_menu_button"),
        ) {
            Text(
                text = "Kembali ke Menu",
                color = RoseDeep,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@Composable
private fun ResultStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = CreamSoft.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, PaperLine),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Ink,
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
private fun QuizChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = when {
            selected -> RoseSoft
            !enabled -> CreamSoft.copy(alpha = 0.5f)
            else -> CreamSoft.copy(alpha = 0.85f)
        },
        border = BorderStroke(1.dp, if (selected) RoseBrand else PaperLine),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        selected -> RoseBrand
                        !enabled -> InkMuted.copy(alpha = 0.45f)
                        else -> InkMuted
                    },
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = when {
                    selected -> RoseDeep
                    !enabled -> InkMuted.copy(alpha = 0.45f)
                    else -> Ink
                },
            )
        }
    }
}

private fun buildQuizQuestions(
    memories: List<Memory>,
    album: Album,
    mode: QuizMode,
    canAskUploader: Boolean,
    count: Int,
): List<QuizQuestion> {
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val allYears = memories.map { it.year }.distinct().sorted()
    val uploaderPair = listOf(album.ownerNickname, album.partnerNickname)
        .filter { it.isNotBlank() }
        .distinct()

    val selected = memories.shuffled().take(count)
    return selected.map { memory ->
        val canUseUploaderForMemory = canAskUploader && uploaderPair.contains(memory.uploadedBy)
        val kind = when (mode) {
            QuizMode.YEAR -> QuestionKind.YEAR
            QuizMode.UPLOADER -> if (canUseUploaderForMemory) QuestionKind.UPLOADER else QuestionKind.YEAR
            QuizMode.MIXED -> {
                if (canUseUploaderForMemory && Random.nextBoolean()) QuestionKind.UPLOADER
                else QuestionKind.YEAR
            }
        }

        if (kind == QuestionKind.UPLOADER) {
            QuizQuestion(
                memory = memory,
                kind = QuestionKind.UPLOADER,
                options = uploaderPair.shuffled(),
                correctAnswer = memory.uploadedBy,
            )
        } else {
            val yearOptions = buildYearOptions(
                targetYear = memory.year,
                albumYears = allYears,
                currentYear = currentYear,
            )
            QuizQuestion(
                memory = memory,
                kind = QuestionKind.YEAR,
                options = yearOptions.map { it.toString() },
                correctAnswer = memory.year.toString(),
            )
        }
    }
}

private fun buildYearOptions(
    targetYear: Int,
    albumYears: List<Int>,
    currentYear: Int,
): List<Int> {
    val chosen = linkedSetOf(targetYear)
    // Prefer real years from the album first so distractors feel authentic
    albumYears.filter { it != targetYear }.shuffled().forEach { y ->
        if (chosen.size < 4) chosen.add(y)
    }
    // Fill remaining slots with nearby plausible years never exceeding currentYear
    val candidates = listOf(
        targetYear - 1,
        targetYear + 1,
        targetYear - 2,
        targetYear + 2,
        targetYear - 3,
        targetYear - 4,
    ).filter { it in 1990..max(currentYear, targetYear) }

    for (y in candidates) {
        if (chosen.size >= 4) break
        chosen.add(y)
    }
    var fallback = targetYear - 1
    while (chosen.size < 4 && fallback >= 1990) {
        chosen.add(fallback)
        fallback -= 1
    }
    return chosen.toList().shuffled()
}
