package com.example.data.util

import com.example.data.model.INDONESIAN_DAYS
import com.example.data.model.INDONESIAN_DAYS_SHORT
import com.example.data.model.StreakState
import com.example.data.model.monthLabel
import java.util.Calendar
import java.util.Locale

data class AnniversaryStats(
    val totalDays: Int,
    val years: Int,
    val months: Int,
    val days: Int,
    val durationText: String,
    val formattedStartDate: String,
    val nextAnniversaryNumber: Int,
    val daysUntilNext: Int,
    val isTodayAnniversary: Boolean,
)

fun parseIsoDate(isoDate: String): Triple<Int, Int, Int> {
    val parts = isoDate.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 2025
    val month = (parts.getOrNull(1)?.toIntOrNull() ?: 2).coerceIn(1, 12)
    val day = (parts.getOrNull(2)?.toIntOrNull() ?: 14).coerceIn(1, 31)
    return Triple(year, month, day)
}

fun isValidIsoDate(isoDate: String): Boolean =
    Regex("""^\d{4}-\d{2}-\d{2}$""").matches(isoDate)

fun formatIndonesianDate(isoDate: String): String {
    val (year, month, day) = parseIsoDate(isoDate)
    return "$day ${monthLabel(month)} $year"
}

fun daysInMonth(year: Int, month: Int): Int {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year.coerceIn(1990, 2100))
        set(Calendar.MONTH, (month.coerceIn(1, 12)) - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun formatMemoryDate(day: Int, month: Int, year: Int, shortMonth: Boolean = false): String {
    val mLabel = if (shortMonth) monthLabel(month).take(3) else monthLabel(month)
    return if (day in 1..31) "$day $mLabel $year" else "$mLabel $year"
}

fun formatCommentTime(millis: Long?): String {
    if (millis == null || millis <= 0L) return "Baru saja"
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = monthLabel(cal.get(Calendar.MONTH) + 1).take(3)
    val hh = cal.get(Calendar.HOUR_OF_DAY)
    val mm = cal.get(Calendar.MINUTE)
    return String.format(Locale.US, "%d %s • %02d:%02d", day, month, hh, mm)
}

private val cachedCalendar = ThreadLocal.withInitial { Calendar.getInstance() }

private fun borrowCalendar(millis: Long): Calendar =
    cachedCalendar.get()!!.apply { timeInMillis = millis }

fun formatLiveClock(millis: Long): String {
    val cal = borrowCalendar(millis)
    val dayName = INDONESIAN_DAYS.getOrElse(cal.get(Calendar.DAY_OF_WEEK) - 1) { "" }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = monthLabel(cal.get(Calendar.MONTH) + 1)
    val year = cal.get(Calendar.YEAR)
    val hh = cal.get(Calendar.HOUR_OF_DAY)
    val mm = cal.get(Calendar.MINUTE)
    val ss = cal.get(Calendar.SECOND)
    return String.format(Locale.US, "%s, %d %s %d • %02d:%02d:%02d", dayName, day, month, year, hh, mm, ss)
}

fun computeAnniversaryStats(isoDate: String, nowMillis: Long = System.currentTimeMillis()): AnniversaryStats {
    val (sy, sm, sd) = parseIsoDate(isoDate)
    val startCal = Calendar.getInstance().apply {
        set(sy, sm - 1, sd, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val diffMs = (todayCal.timeInMillis - startCal.timeInMillis).coerceAtLeast(0L)
    val totalDays = (diffMs / 86_400_000L).toInt()

    var years = todayCal.get(Calendar.YEAR) - startCal.get(Calendar.YEAR)
    var months = todayCal.get(Calendar.MONTH) - startCal.get(Calendar.MONTH)
    var days = todayCal.get(Calendar.DAY_OF_MONTH) - startCal.get(Calendar.DAY_OF_MONTH)

    if (days < 0) {
        months -= 1
        val prevMonth = (todayCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    if (months < 0) {
        years -= 1
        months += 12
    }
    if (years < 0) {
        years = 0; months = 0; days = 0
    }

    val durationParts = buildList {
        if (years > 0) add("$years tahun")
        if (months > 0) add("$months bulan")
        if (days > 0 || isEmpty()) add("$days hari")
    }

    // Next anniversary calculation
    val nextCal = Calendar.getInstance().apply {
        set(todayCal.get(Calendar.YEAR), sm - 1, sd, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val isTodayAnniversary =
        todayCal.get(Calendar.MONTH) == sm - 1 && todayCal.get(Calendar.DAY_OF_MONTH) == sd && totalDays > 0

    if (nextCal.timeInMillis < todayCal.timeInMillis) {
        nextCal.add(Calendar.YEAR, 1)
    }
    val daysUntilNext = if (isTodayAnniversary) 0 else ((nextCal.timeInMillis - todayCal.timeInMillis) / 86_400_000L).toInt().coerceAtLeast(0)
    val nextNumber = (nextCal.get(Calendar.YEAR) - sy).coerceAtLeast(1)

    return AnniversaryStats(
        totalDays = totalDays,
        years = years,
        months = months,
        days = days,
        durationText = "${durationParts.joinToString(" ")} bersama",
        formattedStartDate = formatIndonesianDate(isoDate),
        nextAnniversaryNumber = nextNumber,
        daysUntilNext = daysUntilNext,
        isTodayAnniversary = isTodayAnniversary,
    )
}

fun dateKeyOf(cal: Calendar): String = String.format(
    Locale.US,
    "%04d-%02d-%02d",
    cal.get(Calendar.YEAR),
    cal.get(Calendar.MONTH) + 1,
    cal.get(Calendar.DAY_OF_MONTH),
)

fun todayKey(nowMillis: Long = System.currentTimeMillis()): String =
    dateKeyOf(borrowCalendar(nowMillis))

fun yesterdayKey(nowMillis: Long = System.currentTimeMillis()): String =
    dateKeyOf(borrowCalendar(nowMillis).apply { add(Calendar.DAY_OF_YEAR, -1) })

fun countdownToMidnight(nowMillis: Long = System.currentTimeMillis()): String {
    val midnight = borrowCalendar(nowMillis).apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val remainSec = ((midnight.timeInMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val h = remainSec / 3600L
    val m = (remainSec % 3600L) / 60L
    val s = remainSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

data class StreakDayPill(
    val dateKey: String,
    val dayLabel: String,
    val completed: Boolean,
    val isToday: Boolean,
)

enum class StreakMood {
    WAITING_JOIN,
    COMPLETED,
    AT_RISK,
    HALF_LIT,
    BROKEN,
}

data class EvaluatedStreak(
    val activeCount: Int,
    val longest: Int,
    val mood: StreakMood,
    val ownerDoneToday: Boolean,
    val partnerDoneToday: Boolean,
    val last7Days: List<StreakDayPill>,
)

fun evaluateStreak(
    state: StreakState?,
    isPartnerJoined: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
): EvaluatedStreak {
    val today = todayKey(nowMillis)
    val yesterday = yesterdayKey(nowMillis)

    val recentSet = state?.recentDates?.toSet().orEmpty()
    val ownerDone = state?.ownerLastDate == today
    val partnerDone = state?.partnerLastDate == today
    val lastCompleted = state?.lastCompletedDate.orEmpty()
    val rawCount = state?.count ?: 0
    val longest = state?.longest ?: 0

    val isStreakAlive = rawCount > 0 && (lastCompleted == today || lastCompleted == yesterday)
    val activeCount = if (isStreakAlive) rawCount else 0

    val mood = when {
        !isPartnerJoined -> StreakMood.WAITING_JOIN
        lastCompleted == today && activeCount > 0 -> StreakMood.COMPLETED
        lastCompleted == yesterday && activeCount > 0 -> StreakMood.AT_RISK
        ownerDone || partnerDone -> StreakMood.HALF_LIT
        else -> StreakMood.BROKEN
    }

    val days = (6 downTo 0).map { offset ->
        val c = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -offset)
        }
        val key = dateKeyOf(c)
        val label = INDONESIAN_DAYS_SHORT.getOrElse(c.get(Calendar.DAY_OF_WEEK) - 1) { "" }
        StreakDayPill(
            dateKey = key,
            dayLabel = label,
            completed = recentSet.contains(key),
            isToday = offset == 0,
        )
    }

    return EvaluatedStreak(
        activeCount = activeCount,
        longest = longest,
        mood = mood,
        ownerDoneToday = ownerDone,
        partnerDoneToday = partnerDone,
        last7Days = days,
    )
}

fun applyUploadToStreak(
    current: StreakState?,
    isOwner: Boolean,
    isPartnerJoined: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
): Map<String, Any> {
    val today = todayKey(nowMillis)
    val yesterday = yesterdayKey(nowMillis)

    val prevCount = current?.count ?: 0
    val prevLongest = current?.longest ?: 0
    val prevLastCompleted = current?.lastCompletedDate.orEmpty()
    var ownerLast = current?.ownerLastDate.orEmpty()
    var partnerLast = current?.partnerLastDate.orEmpty()
    val recent = current?.recentDates?.toMutableList() ?: mutableListOf()

    if (isOwner) ownerLast = today else partnerLast = today

    var nextCount = prevCount
    var nextLongest = prevLongest
    var nextLastCompleted = prevLastCompleted

    if (isPartnerJoined && ownerLast == today && partnerLast == today && prevLastCompleted != today) {
        nextCount = if (prevLastCompleted == yesterday) prevCount + 1 else 1
        if (nextCount > nextLongest) nextLongest = nextCount
        nextLastCompleted = today
        if (!recent.contains(today)) {
            recent.add(today)
        }
        while (recent.size > 7) {
            recent.removeAt(0)
        }
    }

    return mapOf(
        "count" to nextCount,
        "longest" to nextLongest,
        "lastCompletedDate" to nextLastCompleted,
        "ownerLastDate" to ownerLast,
        "partnerLastDate" to partnerLast,
        "recentDates" to recent.takeLast(7),
    )
}

private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

fun generateInviteCode(length: Int = 6): String = buildString {
    repeat(length) {
        append(INVITE_ALPHABET[(Math.random() * INVITE_ALPHABET.length).toInt()])
    }
}

fun sanitizeInviteCode(raw: String): String =
    raw.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(12)

data class SpecialDateCountdown(
    val daysUntil: Int,
    val isToday: Boolean,
    val isPastOneTime: Boolean,
    val badgeText: String,
    val formattedDate: String,
)

fun computeSpecialDateCountdown(
    day: Int,
    month: Int,
    year: Int,
    repeatYearly: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
): SpecialDateCountdown {
    val todayCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    fun targetCalForYear(targetYear: Int): Calendar {
        val safeMonth = month.coerceIn(1, 12)
        val maxDay = daysInMonth(targetYear, safeMonth)
        return Calendar.getInstance().apply {
            set(targetYear, safeMonth - 1, day.coerceIn(1, maxDay), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    val safeYear = if (year in 1900..2100) year else todayCal.get(Calendar.YEAR)
    var target = if (repeatYearly) targetCalForYear(todayCal.get(Calendar.YEAR)) else targetCalForYear(safeYear)
    var isPastOneTime = false

    if (repeatYearly && target.timeInMillis < todayCal.timeInMillis) {
        target = targetCalForYear(todayCal.get(Calendar.YEAR) + 1)
    } else if (!repeatYearly && target.timeInMillis < todayCal.timeInMillis) {
        isPastOneTime = true
    }

    val diffDays = ((target.timeInMillis - todayCal.timeInMillis) / 86_400_000L).toInt()
    val isToday = diffDays == 0
    val badgeText = when {
        isToday -> "Hari ini!"
        isPastOneTime -> "${-diffDays} hari lalu"
        diffDays == 1 -> "Besok!"
        else -> "$diffDays hari lagi"
    }

    val dateLabel = if (year in 1900..2100) {
        "$day ${monthLabel(month).take(3)} $year"
    } else {
        "$day ${monthLabel(month).take(3)}"
    }

    return SpecialDateCountdown(
        daysUntil = diffDays,
        isToday = isToday,
        isPastOneTime = isPastOneTime,
        badgeText = badgeText,
        formattedDate = dateLabel,
    )
}
