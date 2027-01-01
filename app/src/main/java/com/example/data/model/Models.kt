package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val albumId: String = "",
    val bgThemeId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedBook(
    @DocumentId val albumId: String = "",
    val title: String = "",
    val anniversaryDate: String = "2025-02-14",
    val inviteCode: String = "",
    val role: String = "owner",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Album(
    @DocumentId val id: String = "",
    val title: String = "Our Memories",
    val anniversaryDate: String = "2025-02-14",
    val ownerUid: String = "",
    val partnerUid: String = "",
    val ownerNickname: String = "Aku",
    val partnerNickname: String = "Dia",
    val inviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isPartnerJoined: Boolean get() = partnerUid.isNotBlank()
    val uploaderOptions: List<String> get() = listOf(ownerNickname, partnerNickname).distinct()
}

@Keep
@IgnoreExtraProperties
data class AlbumMember(
    @DocumentId val uid: String = "",
    val displayName: String = "",
    val role: String = "owner",
    val joinedWithCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
@androidx.compose.runtime.Immutable
data class Memory(
    @DocumentId val id: String = "",
    val title: String = "",
    val caption: String = "",
    val day: Int = 0, // 0 = legacy memory with month/year only; 1..31 = full date
    val month: Int = 1,
    val year: Int = 2025,
    val uploadedBy: String = "Aku",
    val favorite: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val authorUid: String = "",
    val thumbDataUrl: String = "",
    val isTimeCapsule: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    /** Exact YYYY-MM-DD key when day, month, and year are all set, or null for legacy month-only entries. */
    val exactDateKey: String?
        get() = if (day in 1..31 && month in 1..12 && year in 1990..2100) {
            String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day)
        } else {
            null
        }

    fun isLockedCapsule(todayKeyStr: String = com.example.data.util.todayKey()): Boolean {
        val key = exactDateKey ?: return false
        return isTimeCapsule && key > todayKeyStr
    }

    fun capsuleDaysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        if (!isTimeCapsule || day !in 1..31) return 0
        val target = java.util.Calendar.getInstance().apply {
            set(year.coerceIn(1990, 2100), (month.coerceIn(1, 12)) - 1, day.coerceIn(1, 31), 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val today = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return ((target.timeInMillis - today.timeInMillis) / 86_400_000L).toInt().coerceAtLeast(0)
    }
}

@Keep
@IgnoreExtraProperties
data class MemoryComment(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

val MEMORY_REACTION_EMOJIS: List<String> = listOf("❤️", "🥰", "😂", "🥺", "✨", "🔥")
val PARTNER_NOTE_REACTIONS: List<String> = listOf("❤️", "🥰", "😂", "🥺")

@Keep
@IgnoreExtraProperties
data class PhotoData(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val imageDataUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StreakState(
    @DocumentId val id: String = "",
    val count: Int = 0,
    val longest: Int = 0,
    val lastCompletedDate: String = "",
    val ownerLastDate: String = "",
    val partnerLastDate: String = "",
    val recentDates: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SpecialDate(
    @DocumentId val id: String = "",
    val title: String = "",
    val day: Int = 1,
    val month: Int = 1,
    val year: Int = 0,
    val emoji: String = "🎉",
    val repeatYearly: Boolean = true,
    val authorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

val SPECIAL_DATE_EMOJIS: List<String> = listOf("🎂", "💍", "❤️", "✈️", "🎉", "🌹", "🎓", "🏠")

@Keep
@IgnoreExtraProperties
data class QuizScore(
    @DocumentId val uid: String = "",
    val displayName: String = "",
    val bestScore: Int = 0,
    val bestStreak: Int = 0,
    val totalPlayed: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class BucketCategory(val id: String, val label: String, val emoji: String) {
    TRAVEL("travel", "Liburan", "✈️"),
    FOOD("food", "Kuliner", "🍜"),
    DATE("date", "Kencan", "🌹"),
    MILESTONE("milestone", "Mimpi", "💍"),
    HOME("home", "Rumah", "🏠"),
    FUN("fun", "Seru", "🎉");

    companion object {
        fun fromId(id: String): BucketCategory =
            entries.firstOrNull { it.id == id } ?: DATE
    }
}

val BUCKET_LIST_EMOJIS: List<String> = listOf(
    "✈️", "🍜", "🌹", "💍", "🏠", "🎉", "🌅", "🏖️", "☕", "🎬", "📸", "🎡"
)

@Keep
@IgnoreExtraProperties
data class BucketItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val note: String = "",
    val category: String = BucketCategory.DATE.id,
    val emoji: String = BucketCategory.DATE.emoji,
    val completed: Boolean = false,
    val completedDate: String = "",
    val linkedMemoryId: String = "",
    val authorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WidgetNote(
    @DocumentId val id: String = "",
    val message: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val photoDataUrl: String = "",
    val mode: String = "note", // "note" | "memory"
    val reactionEmoji: String = "",
    val reactedByUid: String = "",
    val reactedByName: String = "",
    val reactedAtMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val hasReaction: Boolean get() = reactionEmoji.isNotBlank() && reactedByUid.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class DailyChallengeEntry(
    @DocumentId val dateKey: String = "",
    val promptId: Int = 0,
    val promptTitle: String = "",
    val promptEmoji: String = "📸",
    val ownerPhotoDataUrl: String = "",
    val ownerCaption: String = "",
    val ownerSubmittedAt: Long = 0L,
    val partnerPhotoDataUrl: String = "",
    val partnerCaption: String = "",
    val partnerSubmittedAt: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val hasOwnerPhoto: Boolean get() = ownerPhotoDataUrl.isNotBlank()
    val hasPartnerPhoto: Boolean get() = partnerPhotoDataUrl.isNotBlank()
    val isBothCompleted: Boolean get() = hasOwnerPhoto && hasPartnerPhoto
}

data class MonthOption(val value: Int, val label: String, val shortLabel: String)

val INDONESIAN_MONTHS = listOf(
    MonthOption(1, "Januari", "Jan"),
    MonthOption(2, "Februari", "Feb"),
    MonthOption(3, "Maret", "Mar"),
    MonthOption(4, "April", "Apr"),
    MonthOption(5, "Mei", "Mei"),
    MonthOption(6, "Juni", "Jun"),
    MonthOption(7, "Juli", "Jul"),
    MonthOption(8, "Agustus", "Agu"),
    MonthOption(9, "September", "Sep"),
    MonthOption(10, "Oktober", "Okt"),
    MonthOption(11, "November", "Nov"),
    MonthOption(12, "Desember", "Des"),
)

val INDONESIAN_DAYS = listOf("Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
val INDONESIAN_DAYS_SHORT = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")

val RECOVERY_QUESTIONS = listOf(
    "Makanan favorit kita berdua?",
    "Tempat kencan pertama kita?",
    "Panggilan sayang paling sering dipakai?",
    "Lagu favorit kita berdua?",
    "Bulan pertama kali kita ketemu?",
)

fun monthLabel(month: Int): String = INDONESIAN_MONTHS.firstOrNull { it.value == month }?.label ?: ""

data class FlameTier(
    val id: String,
    val minDays: Int,
    val name: String,
    val label: String,
    val levelNumber: Int,
    val accentColor: Color,
    val cardBorder: Color,
    val cardStart: Color,
    val cardEnd: Color,
    val badgeBorder: Color,
    val badgeStart: Color,
    val badgeEnd: Color,
    val chipBg: Color,
    val chipBorder: Color,
    val chipText: Color,
    val glowColor: Color,
    val sparkColors: List<Color>,
    val outerStops: List<Color>,
    val midStops: List<Color>,
    val coreStops: List<Color>,
    val hasCuteFace: Boolean,
    val hasBlush: Boolean,
    val hasCrown: Boolean,
    val hasOrbit: Boolean,
    val hasRainbowHalo: Boolean,
)

val FLAME_TIERS: List<FlameTier> = listOf(
    FlameTier(
        id = "base", minDays = 0, name = "Api Hangat", label = "1+", levelNumber = 1,
        accentColor = Color(0xFFC2542B),
        cardBorder = Color(0xFFF1C7A6), cardStart = Color(0xFFFFF9F2), cardEnd = Color(0xFFFEF1E8),
        badgeBorder = Color(0xFFF2B880), badgeStart = Color(0xFFFFF3DC), badgeEnd = Color(0xFFFFD2BE),
        chipBg = Color(0xFFFFF5EB), chipBorder = Color(0xFFE6C9AD), chipText = Color(0xFF9E4726),
        glowColor = Color(0xB8FFB048),
        sparkColors = listOf(Color(0xFFFFD66B), Color(0xFFFF9F43), Color(0xFFFFF3BF)),
        outerStops = listOf(Color(0xFFFFCA45), Color(0xFFFF7A2F), Color(0xFFE2433B)),
        midStops = listOf(Color(0xFFFFF0A6), Color(0xFFFFAE34), Color(0xFFFF6F2C)),
        coreStops = listOf(Color(0xFFFFFDF2), Color(0xFFFFE27A)),
        hasCuteFace = false, hasBlush = false, hasCrown = false, hasOrbit = false, hasRainbowHalo = false,
    ),
    FlameTier(
        id = "tier7", minDays = 7, name = "Api Persik", label = "7", levelNumber = 2,
        accentColor = Color(0xFFC9416D),
        cardBorder = Color(0xFFF5B9CC), cardStart = Color(0xFFFFF5F8), cardEnd = Color(0xFFFFE9F1),
        badgeBorder = Color(0xFFF5A7C0), badgeStart = Color(0xFFFFF0F5), badgeEnd = Color(0xFFFFC2D1),
        chipBg = Color(0xFFFFF0F5), chipBorder = Color(0xFFF2BFD0), chipText = Color(0xFFA6345B),
        glowColor = Color(0xBFFF8FAB),
        sparkColors = listOf(Color(0xFFFFB3C6), Color(0xFFFF6B93), Color(0xFFFFF0F5)),
        outerStops = listOf(Color(0xFFFFD1DC), Color(0xFFFF7FA3), Color(0xFFF24B78)),
        midStops = listOf(Color(0xFFFFF0F5), Color(0xFFFFADC4), Color(0xFFFF6B93)),
        coreStops = listOf(Color(0xFFFFFDFD), Color(0xFFFFD6E4)),
        hasCuteFace = true, hasBlush = true, hasCrown = false, hasOrbit = false, hasRainbowHalo = false,
    ),
    FlameTier(
        id = "tier14", minDays = 14, name = "Api Langit", label = "14", levelNumber = 3,
        accentColor = Color(0xFF1D6BB8),
        cardBorder = Color(0xFFB8DBF8), cardStart = Color(0xFFF2F9FF), cardEnd = Color(0xFFE5F4FF),
        badgeBorder = Color(0xFF9AD0F8), badgeStart = Color(0xFFEAF8FF), badgeEnd = Color(0xFFB5E0FF),
        chipBg = Color(0xFFEEF7FF), chipBorder = Color(0xFFB6D8F5), chipText = Color(0xFF1E5C9C),
        glowColor = Color(0xBD56CCF2),
        sparkColors = listOf(Color(0xFF9AE6FF), Color(0xFF48B5FF), Color(0xFFF0FAFF)),
        outerStops = listOf(Color(0xFFAEF1FF), Color(0xFF4AB8FF), Color(0xFF2563EB)),
        midStops = listOf(Color(0xFFE9FBFF), Color(0xFF7CE2FF), Color(0xFF3898FF)),
        coreStops = listOf(Color(0xFFFFFFFF), Color(0xFFC7F2FF)),
        hasCuteFace = true, hasBlush = true, hasCrown = false, hasOrbit = false, hasRainbowHalo = false,
    ),
    FlameTier(
        id = "tier30", minDays = 30, name = "Api Lavender", label = "30", levelNumber = 4,
        accentColor = Color(0xFF7337AD),
        cardBorder = Color(0xFFD6BDF2), cardStart = Color(0xFFF9F4FF), cardEnd = Color(0xFFF0E5FF),
        badgeBorder = Color(0xFFC8A3F0), badgeStart = Color(0xFFF8F0FF), badgeEnd = Color(0xFFD9BEFF),
        chipBg = Color(0xFFF6EEFF), chipBorder = Color(0xFFD4BCF0), chipText = Color(0xFF662C9E),
        glowColor = Color(0xC2C084FC),
        sparkColors = listOf(Color(0xFFE9D5FF), Color(0xFFF472B6), Color(0xFFC084FC)),
        outerStops = listOf(Color(0xFFF5D0FE), Color(0xFFB86BFF), Color(0xFF7C22CE)),
        midStops = listOf(Color(0xFFFDF4FF), Color(0xFFD8A8FF), Color(0xFFA855F7)),
        coreStops = listOf(Color(0xFFFFFFFF), Color(0xFFF3D4FF)),
        hasCuteFace = true, hasBlush = true, hasCrown = false, hasOrbit = false, hasRainbowHalo = false,
    ),
    FlameTier(
        id = "tier90", minDays = 90, name = "Api Zamrud", label = "90", levelNumber = 5,
        accentColor = Color(0xFF0B7A58),
        cardBorder = Color(0xFFA7E0C9), cardStart = Color(0xFFF0FDF7), cardEnd = Color(0xFFDFF9EE),
        badgeBorder = Color(0xFF86D9B8), badgeStart = Color(0xFFE9FFF5), badgeEnd = Color(0xFFA7EBD2),
        chipBg = Color(0xFFECFBF4), chipBorder = Color(0xFFA8DFC8), chipText = Color(0xFF096B4D),
        glowColor = Color(0xBD34D399),
        sparkColors = listOf(Color(0xFFA7F3D0), Color(0xFFFDE68A), Color(0xFF34D399)),
        outerStops = listOf(Color(0xFFD1FAE5), Color(0xFF2FD497), Color(0xFF047857)),
        midStops = listOf(Color(0xFFECFDF5), Color(0xFF6EE7B7), Color(0xFF10B981)),
        coreStops = listOf(Color(0xFFFFFEF2), Color(0xFFBBF7D0)),
        hasCuteFace = true, hasBlush = true, hasCrown = false, hasOrbit = false, hasRainbowHalo = false,
    ),
    FlameTier(
        id = "tier150", minDays = 150, name = "Api Galaksi", label = "150", levelNumber = 6,
        accentColor = Color(0xFF5B3FB3),
        cardBorder = Color(0xFFCBC2F5), cardStart = Color(0xFFFFF7FB), cardEnd = Color(0xFFE7EDFF),
        badgeBorder = Color(0xFFB9ADF0), badgeStart = Color(0xFFFFF4E6), badgeEnd = Color(0xFFD2DCFF),
        chipBg = Color(0xFFF4EFFF), chipBorder = Color(0xFFC8BCF0), chipText = Color(0xFF4C349E),
        glowColor = Color(0xB8FF6EC7),
        sparkColors = listOf(Color(0xFFFDE68A), Color(0xFFFF79C6), Color(0xFF93C5FD)),
        outerStops = listOf(Color(0xFFFFE28A), Color(0xFFFF5FC0), Color(0xFF4F46E5)),
        midStops = listOf(Color(0xFFFFF6D6), Color(0xFFFF99D8), Color(0xFF818CF8)),
        coreStops = listOf(Color(0xFFFFFFFF), Color(0xFFFFE6A3)),
        hasCuteFace = true, hasBlush = true, hasCrown = false, hasOrbit = true, hasRainbowHalo = false,
    ),
    FlameTier(
        id = "tier500", minDays = 500, name = "Api Pelangi", label = "500", levelNumber = 7,
        accentColor = Color(0xFFB5377A),
        cardBorder = Color(0xFFF0C7D9), cardStart = Color(0xFFFFF9E8), cardEnd = Color(0xFFE9F5FF),
        badgeBorder = Color(0xFFF0C97A), badgeStart = Color(0xFFFFF5CC), badgeEnd = Color(0xFFCBEEFF),
        chipBg = Color(0xFFFFF0F6), chipBorder = Color(0xFFE8C6DA), chipText = Color(0xFF8F2E66),
        glowColor = Color(0xBAFF6B9D),
        sparkColors = listOf(Color(0xFFFFE66D), Color(0xFFFF6B9D), Color(0xFF38BDF8)),
        outerStops = listOf(Color(0xFFFFE066), Color(0xFFFF6B9D), Color(0xFF6366F1)),
        midStops = listOf(Color(0xFFFFF7B8), Color(0xFFFF9EC2), Color(0xFF5EEAD4)),
        coreStops = listOf(Color(0xFFFFFFFF), Color(0xFFFFF2B2)),
        hasCuteFace = true, hasBlush = true, hasCrown = true, hasOrbit = true, hasRainbowHalo = true,
    ),
)

fun flameTierForCount(count: Int): FlameTier =
    FLAME_TIERS.lastOrNull { count >= it.minDays } ?: FLAME_TIERS.first()

fun nextFlameTierForCount(count: Int): FlameTier? =
    FLAME_TIERS.firstOrNull { count < it.minDays }
