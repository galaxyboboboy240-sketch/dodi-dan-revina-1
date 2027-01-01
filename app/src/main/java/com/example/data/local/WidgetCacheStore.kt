package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.data.model.Album
import com.example.data.model.Memory
import com.example.data.model.StreakState
import com.example.data.model.WidgetNote
import com.example.data.model.monthLabel
import com.example.data.util.StreakMood
import com.example.data.util.computeAnniversaryStats
import com.example.data.util.evaluateStreak
import com.example.data.util.formatMemoryDate
import com.example.data.util.todayKey
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar
import java.util.Locale

data class WidgetSnapshot(
    val albumId: String = "",
    val albumTitle: String = "Our Memories",
    val anniversaryDate: String = "2025-02-14",
    val ownerNickname: String = "Aku",
    val partnerNickname: String = "Dia",
    val streakCount: Int = 0,
    val streakMood: String = StreakMood.BROKEN.name,
    val noteMessage: String = "",
    val noteSenderName: String = "",
    val noteSenderUid: String = "",
    val noteMode: String = "memory", // "note" | "memory"
    val noteHasPhoto: Boolean = false,
    val noteUpdatedAtMs: Long = 0L,
    val noteReactionEmoji: String = "",
    val noteReactedByUid: String = "",
    val noteReactedByName: String = "",
    val noteReactedAtMs: Long = 0L,
    val activePoolIndex: Int = 0,
    val poolCount: Int = 0,
    val lastSyncedDateKey: String = "",
    val currentUserId: String = "",
    val currentUserNickname: String = "",
) {
    /** True only when the active widget note was sent by the partner (not the current device user). */
    val isNoteFromPartner: Boolean
        get() = noteSenderUid.isNotBlank() && currentUserId.isNotBlank() && noteSenderUid != currentUserId

    /** True when the current device user has already sent a reaction back on the partner's active note. */
    val isNoteReactedByMe: Boolean
        get() = isNoteFromPartner &&
            noteReactionEmoji.isNotBlank() &&
            noteReactedByUid.isNotBlank() &&
            noteReactedByUid == currentUserId

    /** True when the partner reacted to a note sent by the current device user. */
    val hasPartnerReactionOnMyNote: Boolean
        get() = noteSenderUid.isNotBlank() &&
            currentUserId.isNotBlank() &&
            noteSenderUid == currentUserId &&
            noteReactionEmoji.isNotBlank() &&
            noteReactedByUid.isNotBlank() &&
            noteReactedByUid != currentUserId
}

data class WidgetNoteHistoryEntry(
    val key: String,
    val message: String,
    val senderName: String,
    val senderUid: String,
    val hasPhoto: Boolean,
    val sentAtMs: Long,
    val reactionEmoji: String = "",
    val reactedByName: String = "",
    val reactedAtMs: Long = 0L,
)

data class WidgetMemoryItem(
    val index: Int,
    val memoryId: String,
    val title: String,
    val dateLabel: String,
    val dateKey: String,
)

data class WidgetSyncResult(
    val poolChanged: Boolean,
    val uiChanged: Boolean,
)

/**
 * Ultra-lightweight cache backing the native Home Screen widgets.
 * Uses SharedPreferences for tiny text metadata and a bounded folder of compact JPEG files
 * (max 240px for carousel slides, ~10-18KB each) so the launcher never loads full-size photos
 * or wakes Compose.
 *
 * Strict date-schedule rule for the personal widget:
 * - Only memories with an exact day, month, and year matching the real current date (YYYY-MM-DD)
 *   are eligible to be displayed and scrolled.
 * - Past dates (including previous days, months, or years) and undated legacy items (day == 0)
 *   are never cached and are pruned immediately when the calendar passes midnight.
 * - Upcoming future-dated memories (dateKey > today) are kept dormant on disk (0 bytes RAM,
 *   never shown or scrolled early) and automatically activate once the real date and year arrive.
 */
object WidgetCacheStore {
    private const val PREFS_NAME = "our_memories_widget_cache"
    private const val DIR_NAME = "widget_photos"
    private const val NOTE_PHOTO_FILE = "note_photo.jpg"
    private const val POOL_PREFIX = "pool_"
    private const val POOL_META_PREFIX = "pool_meta_"
    private const val MAX_POOL_SIZE = 20
    private const val POOL_PHOTO_MAX_DIM = 240
    private const val POOL_JPEG_QUALITY = 76
    private const val WIDGET_MAX_DIM = 400
    private const val NOTE_JPEG_QUALITY = 78
    private const val UPLOAD_NOTE_MAX_DIM = 560
    private const val UPLOAD_NOTE_MAX_BYTES = 135_000 // ~180KB base64, well below 260KB rule cap
    private const val NOTE_HISTORY_KEY = "noteHistoryJson"
    private const val MAX_NOTE_HISTORY = 10

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun photoDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun exactDateKeyOf(day: Int, month: Int, year: Int): String? {
        if (day !in 1..31 || month !in 1..12 || year !in 1990..2100) return null
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun formatTodayLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = monthLabel(cal.get(Calendar.MONTH) + 1).take(3)
        val year = cal.get(Calendar.YEAR)
        return "$day $month $year"
    }

    fun readSnapshot(context: Context): WidgetSnapshot {
        val p = prefs(context)
        return WidgetSnapshot(
            albumId = p.getString("albumId", "").orEmpty(),
            albumTitle = p.getString("albumTitle", "Our Memories").orEmpty(),
            anniversaryDate = p.getString("anniversaryDate", "2025-02-14").orEmpty(),
            ownerNickname = p.getString("ownerNickname", "Aku").orEmpty(),
            partnerNickname = p.getString("partnerNickname", "Dia").orEmpty(),
            streakCount = p.getInt("streakCount", 0),
            streakMood = p.getString("streakMood", StreakMood.BROKEN.name).orEmpty(),
            noteMessage = p.getString("noteMessage", "").orEmpty(),
            noteSenderName = p.getString("noteSenderName", "").orEmpty(),
            noteSenderUid = p.getString("noteSenderUid", "").orEmpty(),
            noteMode = p.getString("noteMode", "memory").orEmpty(),
            noteHasPhoto = p.getBoolean("noteHasPhoto", false),
            noteUpdatedAtMs = p.getLong("noteUpdatedAtMs", 0L),
            noteReactionEmoji = p.getString("noteReactionEmoji", "").orEmpty(),
            noteReactedByUid = p.getString("noteReactedByUid", "").orEmpty(),
            noteReactedByName = p.getString("noteReactedByName", "").orEmpty(),
            noteReactedAtMs = p.getLong("noteReactedAtMs", 0L),
            activePoolIndex = p.getInt("activePoolIndex", 0),
            poolCount = p.getInt("poolCount", 0),
            lastSyncedDateKey = p.getString("lastSyncedDateKey", "").orEmpty(),
            currentUserId = p.getString("currentUserId", "").orEmpty(),
            currentUserNickname = p.getString("currentUserNickname", "").orEmpty(),
        )
    }

    /**
     * Syncs app state into the bounded disk cache. Returns true if the active today pool
     * or widget note/streak changed in a way that warrants updating the widgets.
     */
    fun syncFromAppState(
        context: Context,
        album: Album,
        memories: List<Memory>,
        streak: StreakState?,
        widgetNote: WidgetNote?,
        currentUserId: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = syncFromAppStateWithStatus(
        context = context,
        album = album,
        memories = memories,
        streak = streak,
        widgetNote = widgetNote,
        currentUserId = currentUserId,
        nowMillis = nowMillis,
    ).poolChanged

    fun syncFromAppStateWithStatus(
        context: Context,
        album: Album,
        memories: List<Memory>,
        streak: StreakState?,
        widgetNote: WidgetNote?,
        currentUserId: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): WidgetSyncResult {
        val evaluatedStreak = evaluateStreak(streak, album.isPartnerJoined, nowMillis)
        val dir = photoDir(context)
        val existingPrefs = prefs(context)
        val today = todayKey(nowMillis)

        // Update compact note photo file ONLY if the note photo signature changed
        val notePhotoFile = File(dir, NOTE_PHOTO_FILE)
        val noteDataUrl = widgetNote?.photoDataUrl.orEmpty()
        val noteUpdatedAtMs = widgetNote?.updatedAt?.toDate()?.time ?: 0L
        val notePhotoSignature = if (noteDataUrl.isNotBlank()) {
            "${widgetNote?.senderUid.orEmpty()}:$noteUpdatedAtMs:${noteDataUrl.length}:${noteDataUrl.hashCode()}"
        } else {
            ""
        }
        val prevNotePhotoSig = existingPrefs.getString("notePhotoSignature", "").orEmpty()
        val noteHasPhoto = when {
            noteDataUrl.isBlank() -> {
                if (notePhotoFile.exists()) notePhotoFile.delete()
                false
            }
            notePhotoSignature == prevNotePhotoSig && notePhotoFile.exists() && notePhotoFile.length() > 0L -> {
                true
            }
            else -> {
                writeDataUrlAsCompactJpeg(noteDataUrl, notePhotoFile, WIDGET_MAX_DIM, NOTE_JPEG_QUALITY)
            }
        }

        // Strict schedule filter:
        // - EXCLUDE all past dates (dateKey < today) and legacy undated items (day == 0).
        // - Prioritize exact today matches (dateKey == today) first.
        // - Keep nearest upcoming future dates (dateKey > today) dormant on disk so they
        //   automatically start showing/scrolling once the real clock hits that exact date & year.
        val todayAndUpcoming = memories.mapNotNull { mem ->
            if (mem.thumbDataUrl.isBlank()) return@mapNotNull null
            val key = exactDateKeyOf(mem.day, mem.month, mem.year) ?: return@mapNotNull null
            if (key < today) return@mapNotNull null
            mem to key
        }
        val todayMatches = todayAndUpcoming.filter { it.second == today }
        val futureMatches = todayAndUpcoming
            .filter { it.second > today }
            .sortedWith(compareBy({ it.second }, { it.first.id }))

        val orderedCache = (todayMatches + futureMatches).take(MAX_POOL_SIZE)

        val editor = existingPrefs.edit()
        var poolChanged = existingPrefs.getInt("poolCount", 0) != orderedCache.size ||
            existingPrefs.getString("lastSyncedDateKey", "") != today

        orderedCache.forEachIndexed { idx, (mem, dateKey) ->
            val target = File(dir, "$POOL_PREFIX$idx.jpg")
            val cachedId = existingPrefs.getString("${POOL_META_PREFIX}${idx}_id", "")
            val cachedDateKey = existingPrefs.getString("${POOL_META_PREFIX}${idx}_dateKey", "")
            val cachedTitle = existingPrefs.getString("${POOL_META_PREFIX}${idx}_title", "")
            val cleanTitle = mem.title.take(40)
            val dateLabel = formatMemoryDate(mem.day, mem.month, mem.year, shortMonth = true)

            if (cachedId != mem.id || !target.exists() || target.length() <= 0L) {
                writeDataUrlAsCompactJpeg(mem.thumbDataUrl, target, POOL_PHOTO_MAX_DIM, POOL_JPEG_QUALITY)
                poolChanged = true
            }
            if (cachedDateKey != dateKey || cachedTitle != cleanTitle) {
                poolChanged = true
            }
            editor.putString("${POOL_META_PREFIX}${idx}_id", mem.id)
            editor.putString("${POOL_META_PREFIX}${idx}_title", cleanTitle)
            editor.putString("${POOL_META_PREFIX}${idx}_date", dateLabel)
            editor.putString("${POOL_META_PREFIX}${idx}_dateKey", dateKey)
        }

        // Delete any unused or stale slot files immediately
        for (idx in orderedCache.size until MAX_POOL_SIZE) {
            val stale = File(dir, "$POOL_PREFIX$idx.jpg")
            if (stale.exists()) {
                stale.delete()
                poolChanged = true
            }
            if (existingPrefs.contains("${POOL_META_PREFIX}${idx}_id")) {
                poolChanged = true
            }
            removeSlotMetadata(editor, idx)
        }

        val todayCount = orderedCache.count { it.second == today }
        val currentIdx = existingPrefs.getInt("activePoolIndex", 0)
            .let { if (todayCount <= 1) 0 else it % todayCount }

        val myNickname = if (album.ownerUid == currentUserId) {
            album.ownerNickname.take(24)
        } else {
            album.partnerNickname.take(24)
        }
        val cleanReactionEmoji = widgetNote?.reactionEmoji.orEmpty().take(16)
        val cleanReactedByUid = widgetNote?.reactedByUid.orEmpty()
        val cleanReactedByName = widgetNote?.reactedByName.orEmpty().take(40)
        val cleanReactedAtMs = widgetNote?.reactedAtMs ?: 0L

        val cleanAlbumTitle = album.title.take(40)
        val cleanOwnerNick = album.ownerNickname.take(24)
        val cleanPartnerNick = album.partnerNickname.take(24)
        val cleanNoteMsg = widgetNote?.message.orEmpty().take(220)
        val cleanNoteSenderName = widgetNote?.senderName.orEmpty().take(40)
        val cleanNoteSenderUid = widgetNote?.senderUid.orEmpty()
        val cleanNoteMode = widgetNote?.mode.orEmpty().ifBlank { "memory" }
        val renderSignature = listOf(
            today,
            album.id,
            cleanAlbumTitle,
            album.anniversaryDate,
            cleanOwnerNick,
            cleanPartnerNick,
            evaluatedStreak.activeCount.toString(),
            evaluatedStreak.mood.name,
            cleanNoteMode,
            cleanNoteMsg,
            cleanNoteSenderName,
            cleanNoteSenderUid,
            noteHasPhoto.toString(),
            notePhotoSignature,
            cleanReactionEmoji,
            cleanReactedByUid,
            cleanReactedByName,
            cleanReactedAtMs.toString(),
            todayCount.toString(),
            currentUserId,
            myNickname,
        ).joinToString("|")
        val prevRenderSignature = existingPrefs.getString("lastWidgetRenderSignature", "").orEmpty()
        val uiChanged = poolChanged || renderSignature != prevRenderSignature

        editor
            .putString("albumId", album.id)
            .putString("albumTitle", cleanAlbumTitle)
            .putString("anniversaryDate", album.anniversaryDate)
            .putString("ownerNickname", cleanOwnerNick)
            .putString("partnerNickname", cleanPartnerNick)
            .putInt("streakCount", evaluatedStreak.activeCount)
            .putString("streakMood", evaluatedStreak.mood.name)
            .putString("noteMessage", cleanNoteMsg)
            .putString("noteSenderName", cleanNoteSenderName)
            .putString("noteSenderUid", cleanNoteSenderUid)
            .putString("noteMode", cleanNoteMode)
            .putBoolean("noteHasPhoto", noteHasPhoto)
            .putString("notePhotoSignature", notePhotoSignature)
            .putLong("noteUpdatedAtMs", noteUpdatedAtMs)
            .putString("noteReactionEmoji", cleanReactionEmoji)
            .putString("noteReactedByUid", cleanReactedByUid)
            .putString("noteReactedByName", cleanReactedByName)
            .putLong("noteReactedAtMs", cleanReactedAtMs)
            .putInt("activePoolIndex", currentIdx)
            .putInt("poolCount", orderedCache.size)
            .putString("lastSyncedDateKey", today)
            .putString("currentUserId", currentUserId)
            .putString("currentUserNickname", myNickname)
            .putString("lastWidgetRenderSignature", renderSignature)
            .apply()

        if (widgetNote != null && widgetNote.mode == "note" && (widgetNote.message.isNotBlank() || noteHasPhoto)) {
            recordNoteHistory(
                context = context,
                message = widgetNote.message,
                senderName = widgetNote.senderName,
                senderUid = widgetNote.senderUid,
                hasPhoto = noteHasPhoto,
                sentAtMs = noteUpdatedAtMs,
                reactionEmoji = cleanReactionEmoji,
                reactedByName = cleanReactedByName,
                reactedAtMs = cleanReactedAtMs,
            )
        }

        return WidgetSyncResult(poolChanged = poolChanged, uiChanged = uiChanged)
    }

    /**
     * Deletes all cached slot files strictly earlier than today's real date (YYYY-MM-DD)
     * and returns true if any slot was pruned or the active calendar date rolled over.
     */
    fun prunePastDateCache(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val today = todayKey(nowMillis)
        val p = prefs(context)
        val dir = photoDir(context)
        val editor = p.edit()
        var changed = p.getString("lastSyncedDateKey", "") != today

        for (idx in 0 until MAX_POOL_SIZE) {
            val file = File(dir, "$POOL_PREFIX$idx.jpg")
            val storedId = p.getString("${POOL_META_PREFIX}${idx}_id", "").orEmpty()
            val storedDateKey = p.getString("${POOL_META_PREFIX}${idx}_dateKey", "").orEmpty()
            val isStaleOrPast = storedId.isBlank() || storedDateKey.isBlank() || storedDateKey < today
            if (isStaleOrPast && (file.exists() || p.contains("${POOL_META_PREFIX}${idx}_id"))) {
                if (file.exists()) file.delete()
                removeSlotMetadata(editor, idx)
                changed = true
            }
        }

        if (changed) {
            editor.putString("lastSyncedDateKey", today).apply()
        }
        return changed
    }

    fun updateNoteOnlyFromSync(
        context: Context,
        note: WidgetNote,
        streakCount: Int? = null,
        streakMood: String? = null,
        currentUserId: String? = null,
    ): Boolean {
        val existingPrefs = prefs(context)
        val dir = photoDir(context)
        val notePhotoFile = File(dir, NOTE_PHOTO_FILE)
        val noteDataUrl = note.photoDataUrl
        val noteUpdatedAtMs = note.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        val notePhotoSignature = if (noteDataUrl.isNotBlank()) {
            "${note.senderUid}:$noteUpdatedAtMs:${noteDataUrl.length}:${noteDataUrl.hashCode()}"
        } else {
            ""
        }
        val prevSig = existingPrefs.getString("notePhotoSignature", "").orEmpty()
        val hasPhoto = when {
            noteDataUrl.isBlank() -> {
                if (notePhotoFile.exists()) notePhotoFile.delete()
                false
            }
            notePhotoSignature == prevSig && notePhotoFile.exists() && notePhotoFile.length() > 0L -> true
            else -> writeDataUrlAsCompactJpeg(noteDataUrl, notePhotoFile, WIDGET_MAX_DIM, NOTE_JPEG_QUALITY)
        }

        val cleanMsg = note.message.take(220)
        val cleanSenderName = note.senderName.take(40)
        val cleanMode = note.mode.ifBlank { "memory" }
        val cleanReactionEmoji = note.reactionEmoji.take(16)
        val cleanReactedByName = note.reactedByName.take(40)

        val changed =
            existingPrefs.getString("noteMessage", "") != cleanMsg ||
            existingPrefs.getString("noteSenderName", "") != cleanSenderName ||
            existingPrefs.getString("noteSenderUid", "") != note.senderUid ||
            existingPrefs.getString("noteMode", "memory") != cleanMode ||
            existingPrefs.getBoolean("noteHasPhoto", false) != hasPhoto ||
            prevSig != notePhotoSignature ||
            existingPrefs.getString("noteReactionEmoji", "") != cleanReactionEmoji ||
            existingPrefs.getString("noteReactedByUid", "") != note.reactedByUid ||
            existingPrefs.getString("noteReactedByName", "") != cleanReactedByName ||
            existingPrefs.getLong("noteReactedAtMs", 0L) != note.reactedAtMs ||
            (streakCount != null && existingPrefs.getInt("streakCount", 0) != streakCount) ||
            (!streakMood.isNullOrBlank() && existingPrefs.getString("streakMood", StreakMood.BROKEN.name) != streakMood) ||
            (!currentUserId.isNullOrBlank() && existingPrefs.getString("currentUserId", "") != currentUserId)

        val editor = existingPrefs.edit()
            .putString("noteMessage", cleanMsg)
            .putString("noteSenderName", cleanSenderName)
            .putString("noteSenderUid", note.senderUid)
            .putString("noteMode", cleanMode)
            .putBoolean("noteHasPhoto", hasPhoto)
            .putString("notePhotoSignature", notePhotoSignature)
            .putLong("noteUpdatedAtMs", noteUpdatedAtMs)
            .putString("noteReactionEmoji", cleanReactionEmoji)
            .putString("noteReactedByUid", note.reactedByUid)
            .putString("noteReactedByName", cleanReactedByName)
            .putLong("noteReactedAtMs", note.reactedAtMs)
        if (streakCount != null) {
            editor.putInt("streakCount", streakCount)
        }
        if (!streakMood.isNullOrBlank()) {
            editor.putString("streakMood", streakMood)
        }
        if (!currentUserId.isNullOrBlank()) {
            editor.putString("currentUserId", currentUserId)
        }
        if (changed) {
            editor.remove("lastWidgetRenderSignature")
        }
        editor.apply()

        if (changed && cleanMode == "note" && (cleanMsg.isNotBlank() || hasPhoto)) {
            recordNoteHistory(
                context = context,
                message = note.message,
                senderName = note.senderName,
                senderUid = note.senderUid,
                hasPhoto = hasPhoto,
                sentAtMs = noteUpdatedAtMs,
                reactionEmoji = note.reactionEmoji,
                reactedByName = note.reactedByName,
                reactedAtMs = note.reactedAtMs,
            )
        }
        return changed
    }

    fun applyCurrentNoteReaction(
        context: Context,
        emoji: String,
        reactedByUid: String,
        reactedByName: String,
        reactedAtMs: Long,
    ) {
        val p = prefs(context)
        p.edit()
            .putString("noteReactionEmoji", emoji.take(16))
            .putString("noteReactedByUid", reactedByUid)
            .putString("noteReactedByName", reactedByName.take(40))
            .putLong("noteReactedAtMs", reactedAtMs)
            .remove("lastWidgetRenderSignature")
            .apply()

        val snap = readSnapshot(context)
        if (snap.noteMode == "note" && (snap.noteMessage.isNotBlank() || snap.noteHasPhoto)) {
            recordNoteHistory(
                context = context,
                message = snap.noteMessage,
                senderName = snap.noteSenderName,
                senderUid = snap.noteSenderUid,
                hasPhoto = snap.noteHasPhoto,
                sentAtMs = snap.noteUpdatedAtMs,
                reactionEmoji = emoji,
                reactedByName = reactedByName,
                reactedAtMs = reactedAtMs,
            )
        }
    }

    fun readNoteHistory(context: Context): List<WidgetNoteHistoryEntry> {
        val raw = prefs(context).getString(NOTE_HISTORY_KEY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("key")
                    if (key.isBlank()) continue
                    add(
                        WidgetNoteHistoryEntry(
                            key = key,
                            message = obj.optString("message"),
                            senderName = obj.optString("senderName"),
                            senderUid = obj.optString("senderUid"),
                            hasPhoto = obj.optBoolean("hasPhoto", false),
                            sentAtMs = obj.optLong("sentAtMs", 0L),
                            reactionEmoji = obj.optString("reactionEmoji"),
                            reactedByName = obj.optString("reactedByName"),
                            reactedAtMs = obj.optLong("reactedAtMs", 0L),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun recordNoteHistory(
        context: Context,
        message: String,
        senderName: String,
        senderUid: String,
        hasPhoto: Boolean,
        sentAtMs: Long,
        reactionEmoji: String,
        reactedByName: String,
        reactedAtMs: Long,
    ) {
        if (senderUid.isBlank() || (message.isBlank() && !hasPhoto)) return
        val cleanMsg = message.trim().take(220)
        // Stable key per sent note so updating reaction updates the same row instead of duplicating
        val bucketKey = "${senderUid}_${cleanMsg.hashCode()}_${if (hasPhoto) 1 else 0}"
        val existing = readNoteHistory(context).toMutableList()
        val matchIdx = existing.indexOfFirst { entry ->
            entry.key == bucketKey &&
                (sentAtMs == 0L || entry.sentAtMs == 0L || kotlin.math.abs(entry.sentAtMs - sentAtMs) < 120_000L)
        }
        val entry = WidgetNoteHistoryEntry(
            key = bucketKey,
            message = cleanMsg,
            senderName = senderName.take(40),
            senderUid = senderUid,
            hasPhoto = hasPhoto,
            sentAtMs = if (sentAtMs > 0L) sentAtMs else System.currentTimeMillis(),
            reactionEmoji = reactionEmoji.take(16),
            reactedByName = reactedByName.take(40),
            reactedAtMs = reactedAtMs,
        )
        if (matchIdx >= 0) {
            val prev = existing.removeAt(matchIdx)
            existing.add(
                0,
                entry.copy(
                    sentAtMs = if (prev.sentAtMs > 0L && sentAtMs == 0L) prev.sentAtMs else entry.sentAtMs,
                )
            )
        } else {
            existing.add(0, entry)
        }
        val bounded = existing.take(MAX_NOTE_HISTORY)
        val arr = JSONArray()
        bounded.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("key", item.key)
                    put("message", item.message)
                    put("senderName", item.senderName)
                    put("senderUid", item.senderUid)
                    put("hasPhoto", item.hasPhoto)
                    put("sentAtMs", item.sentAtMs)
                    put("reactionEmoji", item.reactionEmoji)
                    put("reactedByName", item.reactedByName)
                    put("reactedAtMs", item.reactedAtMs)
                }
            )
        }
        prefs(context).edit().putString(NOTE_HISTORY_KEY, arr.toString()).apply()
    }

    fun formatWidgetTime(epochMs: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (epochMs <= 0L) return ""
        val target = Calendar.getInstance().apply { timeInMillis = epochMs }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val sameYear = target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
        val dayDiff = if (sameYear) {
            now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
        } else {
            99
        }
        val clock = String.format(
            Locale.US,
            "%02d:%02d",
            target.get(Calendar.HOUR_OF_DAY),
            target.get(Calendar.MINUTE),
        )
        return when (dayDiff) {
            0 -> clock
            1 -> "Kemarin $clock"
            else -> {
                val d = target.get(Calendar.DAY_OF_MONTH)
                val m = monthLabel(target.get(Calendar.MONTH) + 1).take(3)
                "$d $m"
            }
        }
    }

    /**
     * Rotates the starting offset ONLY within memories matching today's exact real date & year.
     */
    fun rotateToNextTodayMemory(
        context: Context,
        random: Boolean = true,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val todayCount = readTodayMemoryPool(context, nowMillis).size
        val p = prefs(context)
        if (todayCount <= 1) {
            if (p.getInt("activePoolIndex", 0) != 0) {
                p.edit().putInt("activePoolIndex", 0).apply()
            }
            return
        }
        val current = p.getInt("activePoolIndex", 0).coerceIn(0, todayCount - 1)
        val next = if (random) {
            var candidate = Random.nextInt(todayCount)
            if (candidate == current) candidate = (current + 1) % todayCount
            candidate
        } else {
            (current + 1) % todayCount
        }
        p.edit().putInt("activePoolIndex", next).apply()
    }

    fun streakPillText(streakCount: Int, streakMood: String): String {
        return when (streakMood) {
            StreakMood.COMPLETED.name -> "🔥 $streakCount · Menyala"
            StreakMood.HALF_LIT.name -> "🔥 $streakCount · 1/2"
            StreakMood.AT_RISK.name -> "⚠️ $streakCount · Segera!"
            StreakMood.WAITING_JOIN.name -> "🔥 $streakCount · Menunggu"
            else -> "🔥 $streakCount hr"
        }
    }

    /**
     * Returns ONLY cached memories whose exact day, month, AND year match today's real date.
     * Past dates and future dates are strictly excluded.
     */
    fun readTodayMemoryPool(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<WidgetMemoryItem> {
        val today = todayKey(nowMillis)
        val p = prefs(context)
        val dir = photoDir(context)
        val matches = buildList {
            for (idx in 0 until MAX_POOL_SIZE) {
                val dateKey = p.getString("${POOL_META_PREFIX}${idx}_dateKey", "").orEmpty()
                if (dateKey != today) continue
                val id = p.getString("${POOL_META_PREFIX}${idx}_id", "").orEmpty()
                if (id.isBlank()) continue
                val file = File(dir, "$POOL_PREFIX$idx.jpg")
                if (!file.exists() || file.length() <= 0L) continue
                add(
                    WidgetMemoryItem(
                        index = idx,
                        memoryId = id,
                        title = p.getString("${POOL_META_PREFIX}${idx}_title", "").orEmpty()
                            .ifBlank { "Kenangan Hari Ini" },
                        dateLabel = p.getString("${POOL_META_PREFIX}${idx}_date", "").orEmpty()
                            .ifBlank { formatTodayLabel(nowMillis) },
                        dateKey = dateKey,
                    ),
                )
            }
        }
        if (matches.size <= 1) return matches
        val offset = p.getInt("activePoolIndex", 0).coerceIn(0, matches.size - 1)
        if (offset == 0) return matches
        return buildList(matches.size) {
            for (step in matches.indices) {
                add(matches[(offset + step) % matches.size])
            }
        }
    }

    /**
     * Loads a single compact thumbnail bitmap in RGB_565 (~half the RAM of ARGB_8888)
     * with inSampleSize bounded to [maxTargetPx] to keep peak RAM minimal.
     */
    fun loadPoolBitmap(context: Context, index: Int, maxTargetPx: Int = POOL_PHOTO_MAX_DIM): Bitmap? {
        val file = File(photoDir(context), "$POOL_PREFIX$index.jpg")
        if (!file.exists() || file.length() <= 0L) return null
        return decodeCompactBitmap(file, maxTargetPx)
    }

    /**
     * Loads the active partner note bitmap in RGB_565 bounded to [WIDGET_MAX_DIM].
     */
    fun loadActiveBitmap(context: Context, preferNote: Boolean): Bitmap? {
        if (preferNote) {
            val file = File(photoDir(context), NOTE_PHOTO_FILE)
            if (!file.exists() || file.length() <= 0L) return null
            return decodeCompactBitmap(file, WIDGET_MAX_DIM)
        }
        val firstToday = readTodayMemoryPool(context).firstOrNull() ?: return null
        return loadPoolBitmap(context, firstToday.index)
    }

    private fun decodeCompactBitmap(file: File, maxTargetPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sample = 1
            while (max(srcW / (sample * 2), srcH / (sample * 2)) >= maxTargetPx) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun anniversaryBadgeText(anniversaryDate: String): String {
        val stats = computeAnniversaryStats(anniversaryDate)
        return when {
            stats.isTodayAnniversary -> "Anniversary!"
            stats.daysUntilNext == 1 -> "Besok Anniv"
            else -> "${stats.daysUntilNext} hr lagi"
        }
    }

    /**
     * Compresses a picked Uri into a tiny JPEG data URL suitable for a single Firestore document
     * (max 560px, ~60-130KB) off the Main thread so partner widgets stay blazing fast.
     */
    suspend fun prepareCompactNotePhotoDataUrl(context: Context, uri: Uri): String? =
        withContext(Dispatchers.Default) {
            try {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                val srcW = bounds.outWidth
                val srcH = bounds.outHeight
                if (srcW <= 0 || srcH <= 0) return@withContext null

                var sample = 1
                while (max(srcW / sample, srcH / sample) > UPLOAD_NOTE_MAX_DIM * 2) {
                    sample *= 2
                }
                val decoded = BitmapFactory.decodeByteArray(
                    rawBytes,
                    0,
                    rawBytes.size,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    },
                ) ?: return@withContext null

                val rotation = readExifRotation(rawBytes)
                val rotated = rotateIfNeeded(decoded, rotation)
                val scaled = scaleDownToMax(rotated, UPLOAD_NOTE_MAX_DIM)

                var quality = 78
                val out = ByteArrayOutputStream()
                while (quality >= 42) {
                    out.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    if (out.size() <= UPLOAD_NOTE_MAX_BYTES) break
                    quality -= 10
                }
                val finalBytes = out.toByteArray()
                if (scaled !== rotated) scaled.recycle()
                if (rotated !== decoded) rotated.recycle()
                decoded.recycle()

                val b64 = Base64.encodeToString(finalBytes, Base64.NO_WRAP)
                "data:image/jpeg;base64,$b64"
            } catch (e: Exception) {
                Log.w("WidgetCache", "Failed to prepare note photo: ${e.message}")
                null
            }
        }

    private fun removeSlotMetadata(editor: android.content.SharedPreferences.Editor, idx: Int) {
        editor.remove("${POOL_META_PREFIX}${idx}_id")
        editor.remove("${POOL_META_PREFIX}${idx}_title")
        editor.remove("${POOL_META_PREFIX}${idx}_date")
        editor.remove("${POOL_META_PREFIX}${idx}_dateKey")
        // Clean legacy keys from older cache format
        editor.remove("${POOL_META_PREFIX}${idx}_otd")
        editor.remove("${POOL_META_PREFIX}${idx}_yearsAgo")
    }

    private fun writeDataUrlAsCompactJpeg(
        dataUrl: String,
        target: File,
        maxDim: Int,
        quality: Int,
    ): Boolean {
        return try {
            val base64 = dataUrl.substringAfter("base64,", "")
            if (base64.isBlank()) return false
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return false

            var sample = 1
            while (max(srcW / sample, srcH / sample) > maxDim * 2) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                },
            ) ?: return false

            val scaled = scaleDownToMax(decoded, maxDim)
            target.outputStream().use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun scaleDownToMax(src: Bitmap, maxDim: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (src.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun readExifRotation(bytes: ByteArray): Int {
        return try {
            val exif = ExifInterface(ByteArrayInputStream(bytes))
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun rotateIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
