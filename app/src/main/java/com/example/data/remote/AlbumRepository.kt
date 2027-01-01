package com.example.data.remote

import android.content.Context
import android.util.Base64
import com.example.R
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
import com.example.data.util.ImageUtils
import com.example.data.util.OriginalPhotoData
import com.example.data.util.OriginalPhotoPayload
import com.example.data.util.PhotoShareUtils
import com.example.data.util.applyUploadToStreak
import com.example.data.util.generateInviteCode
import com.example.data.util.isValidIsoDate
import com.example.data.util.sanitizeInviteCode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class AlbumRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(FirestoreProvider.getInstance(context))

    private val originalFetchLocks = ConcurrentHashMap<String, Mutex>()

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private fun requireDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }?.take(60)
            ?: auth.currentUser?.email?.substringBefore("@")?.take(60)
            ?: "Pengguna"

    // --- Real-time Observers ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                logIfActiveUser(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    fun observeSavedBooks(userId: String): Flow<List<SavedBook>> =
        db.collection("users").document(userId).collection("books")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedBook::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    .take(20)
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                logIfActiveUser(error, OperationType.LIST, "users/$userId/books", userId)
                throw error
            }

    fun observeAlbum(albumId: String, currentUserId: String): Flow<Album?> =
        db.collection("albums").document(albumId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(Album::class.java, ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                logIfActiveUser(error, OperationType.GET, "albums/$albumId", currentUserId)
                throw error
            }

    fun observeMemories(albumId: String, currentUserId: String): Flow<List<Memory>> =
        db.collection("albums").document(albumId).collection("memories")
            .snapshots()
            .map { snap ->
                snap.toObjects(Memory::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<Memory> { it.year }
                            .thenByDescending { it.month }
                            .thenByDescending { it.day }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    )
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                logIfActiveUser(error, OperationType.LIST, "albums/$albumId/memories", currentUserId)
                throw error
            }

    fun observeComments(
        albumId: String,
        memoryId: String,
        currentUserId: String,
    ): Flow<List<MemoryComment>> =
        db.collection("albums").document(albumId)
            .collection("memories").document(memoryId)
            .collection("comments")
            .snapshots()
            .map { snap ->
                snap.toObjects(MemoryComment::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                logIfActiveUser(
                    error,
                    OperationType.LIST,
                    "albums/$albumId/memories/$memoryId/comments",
                    currentUserId,
                )
                throw error
            }

    fun observeStreak(albumId: String, currentUserId: String): Flow<StreakState?> =
        db.collection("albums").document(albumId).collection("streak").document("current")
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(StreakState::class.java, ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                logIfActiveUser(error, OperationType.GET, "albums/$albumId/streak/current", currentUserId)
                throw error
            }

    fun observeSpecialDates(albumId: String, currentUserId: String): Flow<List<SpecialDate>> =
        db.collection("albums").document(albumId).collection("specialDates")
            .snapshots()
            .map { snap ->
                snap.toObjects(SpecialDate::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                logIfActiveUser(error, OperationType.LIST, "albums/$albumId/specialDates", currentUserId)
                throw error
            }

    fun observeQuizScores(albumId: String, currentUserId: String): Flow<List<QuizScore>> =
        db.collection("albums").document(albumId).collection("quizScores")
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizScore::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.bestScore }
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                logIfActiveUser(error, OperationType.LIST, "albums/$albumId/quizScores", currentUserId)
                throw error
            }

    fun observeBucketList(albumId: String, currentUserId: String): Flow<List<BucketItem>> =
        db.collection("albums").document(albumId).collection("bucketList")
            .snapshots()
            .map { snap ->
                snap.toObjects(BucketItem::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<BucketItem> { it.completed }
                            .thenByDescending { it.updatedAt?.toDate()?.time ?: Long.MAX_VALUE }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    )
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                logIfActiveUser(error, OperationType.LIST, "albums/$albumId/bucketList", currentUserId)
                throw error
            }

    fun observeWidgetNote(albumId: String, currentUserId: String): Flow<WidgetNote?> =
        db.collection("albums").document(albumId).collection("widgetNote").document("current")
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(WidgetNote::class.java, ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                logIfActiveUser(error, OperationType.GET, "albums/$albumId/widgetNote/current", currentUserId)
                throw error
            }

    fun observeDailyChallenges(albumId: String, currentUserId: String): Flow<List<DailyChallengeEntry>> =
        db.collection("albums").document(albumId).collection("dailyChallenges")
            .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snap ->
                snap.toObjects(DailyChallengeEntry::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                logIfActiveUser(error, OperationType.LIST, "albums/$albumId/dailyChallenges", currentUserId)
                throw error
            }

    fun observeTodayDailyChallenge(
        albumId: String,
        dateKey: String,
        currentUserId: String,
    ): Flow<DailyChallengeEntry?> =
        db.collection("albums").document(albumId)
            .collection("dailyChallenges").document(dateKey)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(DailyChallengeEntry::class.java, ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                logIfActiveUser(error, OperationType.GET, "albums/$albumId/dailyChallenges/$dateKey", currentUserId)
                throw error
            }

    suspend fun fetchWidgetNoteOnce(albumId: String): WidgetNote? {
        return try {
            requireUserId()
            val snap = db.collection("albums").document(albumId)
                .collection("widgetNote").document("current")
                .get().await()
            if (snap.exists()) snap.toObject(WidgetNote::class.java, ServerTimestampBehavior.ESTIMATE)
            else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchStreakOnce(albumId: String): StreakState? {
        return try {
            requireUserId()
            val snap = db.collection("albums").document(albumId)
                .collection("streak").document("current")
                .get().await()
            if (snap.exists()) snap.toObject(StreakState::class.java, ServerTimestampBehavior.ESTIMATE)
            else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun logIfActiveUser(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(ex, op, path)
        }
    }

    // --- Album Lifecycle ---

    suspend fun createAlbum(
        title: String,
        anniversaryDate: String,
        ownerNickname: String,
        partnerNickname: String,
    ): Result<String> {
        var logPath = "albums"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "Our Memories" }.take(80)
            val cleanDate = anniversaryDate.trim().takeIf { isValidIsoDate(it) } ?: "2025-02-14"
            val cleanOwnerNick = ownerNickname.trim().ifBlank { "Aku" }.take(30)
            val cleanPartnerNick = partnerNickname.trim().ifBlank { "Dia" }.take(30)

            val inviteCode = generateUniqueInviteCode()
            val albumRef = db.collection("albums").document()
            val albumId = albumRef.id
            logPath = albumRef.path

            val userRef = db.collection("users").document(uid)
            val userExists = userRef.get().await().exists()

            val batch = db.batch()
            batch.set(
                albumRef,
                mapOf(
                    "title" to cleanTitle,
                    "anniversaryDate" to cleanDate,
                    "ownerUid" to uid,
                    "partnerUid" to "",
                    "ownerNickname" to cleanOwnerNick,
                    "partnerNickname" to cleanPartnerNick,
                    "inviteCode" to inviteCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                db.collection("inviteCodes").document(inviteCode),
                mapOf(
                    "albumId" to albumId,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                albumRef.collection("members").document(uid),
                mapOf(
                    "displayName" to requireDisplayName(),
                    "role" to "owner",
                    "joinedWithCode" to inviteCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (userExists) {
                batch.update(
                    userRef,
                    mapOf(
                        "albumId" to albumId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    userRef,
                    mapOf(
                        "uid" to uid,
                        "albumId" to albumId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.set(
                userRef.collection("books").document(albumId),
                mapOf(
                    "title" to cleanTitle,
                    "anniversaryDate" to cleanDate,
                    "inviteCode" to inviteCode,
                    "role" to "owner",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(albumId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun joinAlbumByCode(rawCode: String): Result<String> {
        var logPath = "inviteCodes"
        return try {
            val uid = requireUserId()
            val code = sanitizeInviteCode(rawCode)
            if (code.length < 4) {
                return Result.failure(IllegalArgumentException("Kode undangan tidak valid."))
            }

            logPath = "inviteCodes/$code"
            val inviteSnap = db.collection("inviteCodes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Kode undangan tidak ditemukan."))
            }
            val albumId = inviteSnap.getString("albumId").orEmpty()
            if (albumId.isBlank()) {
                return Result.failure(IllegalArgumentException("Data kode undangan tidak lengkap."))
            }

            logPath = "albums/$albumId"
            val albumRef = db.collection("albums").document(albumId)
            val albumSnap = albumRef.get().await()
            if (!albumSnap.exists()) {
                return Result.failure(IllegalArgumentException("Album pasangan tidak ditemukan."))
            }
            val album = albumSnap.toObject(Album::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("Album tidak dapat dibaca."))

            val role: String
            val needClaimPartnerSlot: Boolean
            when {
                album.ownerUid == uid -> {
                    role = "owner"
                    needClaimPartnerSlot = false
                }
                album.partnerUid == uid -> {
                    role = "partner"
                    needClaimPartnerSlot = false
                }
                album.partnerUid.isBlank() -> {
                    role = "partner"
                    needClaimPartnerSlot = true
                }
                else -> {
                    return Result.failure(
                        IllegalStateException("Album ini sudah penuh (maksimal 2 akun Google).")
                    )
                }
            }

            val userRef = db.collection("users").document(uid)
            val userExists = userRef.get().await().exists()
            val bookRef = userRef.collection("books").document(albumId)
            val bookExists = bookRef.get().await().exists()
            val memberRef = albumRef.collection("members").document(uid)
            val memberExists = memberRef.get().await().exists()

            val batch = db.batch()
            if (needClaimPartnerSlot) {
                batch.update(
                    albumRef,
                    mapOf(
                        "partnerUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            if (!memberExists) {
                batch.set(
                    memberRef,
                    mapOf(
                        "displayName" to requireDisplayName(),
                        "role" to role,
                        "joinedWithCode" to code,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            if (userExists) {
                batch.update(
                    userRef,
                    mapOf("albumId" to albumId, "updatedAt" to FieldValue.serverTimestamp()),
                )
            } else {
                batch.set(
                    userRef,
                    mapOf(
                        "uid" to uid,
                        "albumId" to albumId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            if (bookExists) {
                batch.update(
                    bookRef,
                    mapOf(
                        "title" to album.title,
                        "anniversaryDate" to album.anniversaryDate,
                        "inviteCode" to album.inviteCode,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    bookRef,
                    mapOf(
                        "title" to album.title,
                        "anniversaryDate" to album.anniversaryDate,
                        "inviteCode" to album.inviteCode,
                        "role" to role,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(albumId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun selectAlbum(albumId: String): Result<Unit> {
        var logPath = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            logPath = userRef.path
            val exists = userRef.get().await().exists()
            if (exists) {
                userRef.update(
                    mapOf("albumId" to albumId, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "albumId" to albumId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun updateAlbumSettings(
        album: Album,
        title: String,
        anniversaryDate: String,
        ownerNickname: String,
        partnerNickname: String,
    ): Result<Unit> {
        var logPath = "albums/${album.id}"
        return try {
            val uid = requireUserId()
            if (album.ownerUid != uid) {
                return Result.failure(IllegalStateException("Hanya pembuat album yang bisa mengubah pengaturan."))
            }
            val cleanTitle = title.trim().ifBlank { "Our Memories" }.take(80)
            val cleanDate = anniversaryDate.trim()
            if (!isValidIsoDate(cleanDate)) {
                return Result.failure(IllegalArgumentException("Format tanggal harus YYYY-MM-DD."))
            }
            val cleanOwnerNick = ownerNickname.trim().ifBlank { "Aku" }.take(30)
            val cleanPartnerNick = partnerNickname.trim().ifBlank { "Dia" }.take(30)

            val albumRef = db.collection("albums").document(album.id)
            val bookRef = db.collection("users").document(uid).collection("books").document(album.id)
            val bookExists = bookRef.get().await().exists()

            val batch = db.batch()
            batch.update(
                albumRef,
                mapOf(
                    "title" to cleanTitle,
                    "anniversaryDate" to cleanDate,
                    "ownerNickname" to cleanOwnerNick,
                    "partnerNickname" to cleanPartnerNick,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (bookExists) {
                batch.update(
                    bookRef,
                    mapOf(
                        "title" to cleanTitle,
                        "anniversaryDate" to cleanDate,
                        "inviteCode" to album.inviteCode,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(album: Album): Result<String> {
        var logPath = "albums/${album.id}"
        return try {
            val uid = requireUserId()
            if (album.ownerUid != uid) {
                return Result.failure(IllegalStateException("Hanya pembuat album yang bisa mengganti kode undangan."))
            }
            val newCode = generateUniqueInviteCode()
            val albumRef = db.collection("albums").document(album.id)
            val bookRef = db.collection("users").document(uid).collection("books").document(album.id)
            val bookExists = bookRef.get().await().exists()

            val batch = db.batch()
            batch.update(
                albumRef,
                mapOf("inviteCode" to newCode, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.set(
                db.collection("inviteCodes").document(newCode),
                mapOf(
                    "albumId" to album.id,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (album.inviteCode.isNotBlank() && album.inviteCode != newCode) {
                batch.delete(db.collection("inviteCodes").document(album.inviteCode))
            }
            if (bookExists) {
                batch.update(
                    bookRef,
                    mapOf("inviteCode" to newCode, "updatedAt" to FieldValue.serverTimestamp()),
                )
            }
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    private suspend fun generateUniqueInviteCode(): String {
        repeat(8) {
            val candidate = generateInviteCode(6)
            val snap = try {
                db.collection("inviteCodes").document(candidate).get().await()
            } catch (_: Exception) {
                null
            }
            if (snap == null || !snap.exists()) return candidate
        }
        return generateInviteCode(8)
    }

    // --- Memories & Streak ---

    suspend fun uploadMemoryWithOriginal(
        context: Context,
        album: Album,
        title: String,
        caption: String,
        day: Int,
        month: Int,
        year: Int,
        uploadedBy: String,
        payload: OriginalPhotoPayload,
        onProgress: (status: String) -> Unit = {},
        isTimeCapsule: Boolean = false,
    ): Result<String> {
        var logPath = "albums/${album.id}/memories"
        val uploadedChunkRefs = Collections.synchronizedList(mutableListOf<com.google.firebase.firestore.DocumentReference>())
        return try {
            val uid = requireUserId()
            val memoryRef = db.collection("albums").document(album.id).collection("memories").document()
            val memoryId = memoryRef.id
            logPath = memoryRef.path
            val photoDataRef = db.collection("albums").document(album.id).collection("photoData").document(memoryId)
            val streakRef = db.collection("albums").document(album.id).collection("streak").document("current")

            val cleanTitle = title.trim().ifBlank { "Kenangan" }.take(80)
            val cleanCaption = caption.trim().take(1000)
            val cleanMonth = month.coerceIn(1, 12)
            val cleanYear = year.coerceIn(1990, 2100)
            val cleanDay = day.coerceIn(0, 31)
            val cleanUploader = uploadedBy.trim().ifBlank { album.ownerNickname }.take(40)
            val isOwner = album.ownerUid == uid
            val originalBytes = payload.originalBytes
            val mimeType = payload.mimeType

            val useSingleDoc = originalBytes.size <= ImageUtils.SINGLE_DOC_MAX_RAW_BYTES &&
                mimeType in setOf("image/jpeg", "image/png", "image/webp")

            val photoManifestMap: Map<String, Any> = if (useSingleDoc) {
                val base64 = withContext(Dispatchers.Default) {
                    Base64.encodeToString(originalBytes, Base64.NO_WRAP)
                }
                mapOf(
                    "authorUid" to uid,
                    "imageDataUrl" to "data:$mimeType;base64,$base64",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            } else {
                val chunkSize = ImageUtils.CHUNK_RAW_BYTES
                val chunkCount = (originalBytes.size + chunkSize - 1) / chunkSize
                if (chunkCount > 40) {
                    return Result.failure(IllegalArgumentException("Ukuran foto terlalu besar untuk disimpan."))
                }
                val chunksCol = photoDataRef.collection("chunks")
                val completedChunks = AtomicInteger(0)
                onProgress("Mengunggah kualitas asli (0/$chunkCount)...")
                // Bounded parallel batches of 3 cut multi-MB upload time while keeping RAM light.
                for (batchIndices in (0 until chunkCount).chunked(3)) {
                    coroutineScope {
                        batchIndices.map { index ->
                            async {
                                val start = index * chunkSize
                                val end = minOf(start + chunkSize, originalBytes.size)
                                val encodedChunk = withContext(Dispatchers.Default) {
                                    Base64.encodeToString(originalBytes, start, end - start, Base64.NO_WRAP)
                                }
                                val chunkRef = chunksCol.document(index.toString())
                                logPath = chunkRef.path
                                chunkRef.set(
                                    mapOf(
                                        "authorUid" to uid,
                                        "index" to index,
                                        "data" to encodedChunk,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                    )
                                ).await()
                                uploadedChunkRefs.add(chunkRef)
                                val done = completedChunks.incrementAndGet()
                                onProgress("Mengunggah kualitas asli ($done/$chunkCount)...")
                            }
                        }.awaitAll()
                    }
                }
                mapOf(
                    "authorUid" to uid,
                    "chunkCount" to chunkCount,
                    "mimeType" to mimeType,
                    "originalSize" to originalBytes.size,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            }

            onProgress("Menyimpan kenangan...")
            logPath = memoryRef.path
            val streakSnap = try {
                streakRef.get().await()
            } catch (_: Exception) {
                null
            }
            val streakExists = streakSnap != null && streakSnap.exists()
            val currentStreak = if (streakExists && streakSnap != null) {
                StreakState(
                    count = ((streakSnap.get("count") as? Number)?.toInt() ?: 0).coerceIn(0, 100_000),
                    longest = ((streakSnap.get("longest") as? Number)?.toInt() ?: 0).coerceIn(0, 100_000),
                    lastCompletedDate = streakSnap.getString("lastCompletedDate").orEmpty(),
                    ownerLastDate = streakSnap.getString("ownerLastDate").orEmpty(),
                    partnerLastDate = streakSnap.getString("partnerLastDate").orEmpty(),
                    recentDates = (streakSnap.get("recentDates") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?.filter { isValidIsoDate(it) }
                        ?.takeLast(7)
                        .orEmpty(),
                )
            } else null

            val nextStreakFields = applyUploadToStreak(
                current = currentStreak,
                isOwner = isOwner,
                isPartnerJoined = album.isPartnerJoined,
            ) + mapOf("updatedAt" to FieldValue.serverTimestamp())

            val batch = db.batch()
            batch.set(
                memoryRef,
                mapOf(
                    "title" to cleanTitle,
                    "caption" to cleanCaption,
                    "day" to cleanDay,
                    "month" to cleanMonth,
                    "year" to cleanYear,
                    "uploadedBy" to cleanUploader,
                    "favorite" to false,
                    "reactions" to emptyMap<String, String>(),
                    "authorUid" to uid,
                    "thumbDataUrl" to payload.thumbDataUrl,
                    "isTimeCapsule" to isTimeCapsule,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(photoDataRef, photoManifestMap)
            if (streakExists) {
                batch.update(streakRef, nextStreakFields)
            } else {
                batch.set(streakRef, nextStreakFields)
            }
            batch.commit().await()

            // Cache untouched original bytes locally in bounded 150MB disk cache
            withContext(Dispatchers.IO) {
                ImageUtils.putCachedOriginalToDisk(
                    context,
                    memoryId,
                    OriginalPhotoData(originalBytes, mimeType),
                )
            }
            Result.success(memoryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort cleanup of any uploaded chunks if final commit failed
            uploadedChunkRefs.forEach { ref ->
                try {
                    ref.delete().await()
                } catch (_: Exception) {
                }
            }
            handleFirestoreError(e, OperationType.CREATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        albumId: String,
        memoryId: String,
        title: String,
        caption: String,
        day: Int,
        month: Int,
        year: Int,
        uploadedBy: String,
    ): Result<Unit> {
        val logPath = "albums/$albumId/memories/$memoryId"
        return try {
            requireUserId()
            db.collection("albums").document(albumId).collection("memories").document(memoryId)
                .update(
                    mapOf(
                        "title" to title.trim().ifBlank { "Kenangan" }.take(80),
                        "caption" to caption.trim().take(1000),
                        "day" to day.coerceIn(0, 31),
                        "month" to month.coerceIn(1, 12),
                        "year" to year.coerceIn(1990, 2100),
                        "uploadedBy" to uploadedBy.trim().ifBlank { "Aku" }.take(40),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(albumId: String, memoryId: String, nextFavorite: Boolean): Result<Unit> {
        val logPath = "albums/$albumId/memories/$memoryId"
        return try {
            requireUserId()
            db.collection("albums").document(albumId).collection("memories").document(memoryId)
                .update(
                    mapOf(
                        "favorite" to nextFavorite,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun setReaction(
        albumId: String,
        memoryId: String,
        emoji: String?, // null removes current user's reaction
    ): Result<Unit> {
        val logPath = "albums/$albumId/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val value: Any = if (emoji.isNullOrBlank()) FieldValue.delete() else emoji
            db.collection("albums").document(albumId).collection("memories").document(memoryId)
                .update(
                    mapOf(
                        "reactions.$uid" to value,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        albumId: String,
        memoryId: String,
        authorName: String,
        text: String,
    ): Result<String> {
        val logPath = "albums/$albumId/memories/$memoryId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(500)
            if (cleanText.isEmpty()) {
                return Result.failure(IllegalArgumentException("Komentar tidak boleh kosong."))
            }
            val cleanName = authorName.trim().ifBlank { requireDisplayName() }.take(40)
            val ref = db.collection("albums").document(albumId)
                .collection("memories").document(memoryId)
                .collection("comments").document()
            ref.set(
                mapOf(
                    "authorUid" to uid,
                    "authorName" to cleanName,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(
        albumId: String,
        memoryId: String,
        commentId: String,
    ): Result<Unit> {
        val logPath = "albums/$albumId/memories/$memoryId/comments/$commentId"
        return try {
            requireUserId()
            db.collection("albums").document(albumId)
                .collection("memories").document(memoryId)
                .collection("comments").document(commentId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, logPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(context: Context, albumId: String, memoryId: String): Result<Unit> {
        val logPath = "albums/$albumId/memories/$memoryId"
        return try {
            requireUserId()
            val albumRef = db.collection("albums").document(albumId)
            val memRef = albumRef.collection("memories").document(memoryId)
            val photoDataRef = albumRef.collection("photoData").document(memoryId)
            val commentsSnap = try {
                memRef.collection("comments").limit(100).get().await()
            } catch (_: Exception) {
                null
            }
            val chunksSnap = try {
                photoDataRef.collection("chunks").limit(45).get().await()
            } catch (_: Exception) {
                null
            }
            val batch = db.batch()
            commentsSnap?.documents?.forEach { doc -> batch.delete(doc.reference) }
            chunksSnap?.documents?.forEach { doc -> batch.delete(doc.reference) }
            batch.delete(memRef)
            batch.delete(photoDataRef)
            batch.commit().await()
            withContext(Dispatchers.IO) {
                ImageUtils.removeCachedOriginalFromDisk(context, memoryId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, logPath)
            Result.failure(e)
        }
    }

    /**
     * Loads the untouched full-resolution photo lazily (disk cache -> legacy single doc -> chunked manifest).
     */
    suspend fun getOriginalPhoto(
        context: Context,
        albumId: String,
        memoryId: String,
    ): OriginalPhotoData? {
        withContext(Dispatchers.IO) {
            ImageUtils.getCachedOriginalFromDisk(context, memoryId)
        }?.let { return it }

        val lock = originalFetchLocks.getOrPut("$albumId/$memoryId") { Mutex() }
        return lock.withLock {
            // Re-check disk cache in case a parallel caller just finished downloading this photo.
            withContext(Dispatchers.IO) {
                ImageUtils.getCachedOriginalFromDisk(context, memoryId)
            }?.let { return@withLock it }

            val path = "albums/$albumId/photoData/$memoryId"
            try {
                requireUserId()
                val photoDocRef = db.collection("albums").document(albumId)
                    .collection("photoData").document(memoryId)
                val snap = photoDocRef.get().await()
                if (!snap.exists()) return@withLock null

                // Legacy single-document data URL format (100% backward compatible)
                val legacyUrl = snap.getString("imageDataUrl")
                if (!legacyUrl.isNullOrBlank()) {
                    val decoded = withContext(Dispatchers.Default) { PhotoShareUtils.decodeDataUrl(legacyUrl) }
                        ?: return@withLock null
                    val data = OriginalPhotoData(decoded.bytes, decoded.mimeType)
                    withContext(Dispatchers.IO) {
                        ImageUtils.putCachedOriginalToDisk(context, memoryId, data)
                    }
                    return@withLock data
                }

                // Chunked lossless format
                val chunkCount = (snap.get("chunkCount") as? Number)?.toInt() ?: 0
                val expectedSize = ((snap.get("originalSize") as? Number)?.toInt() ?: 0)
                    .coerceIn(16_384, ImageUtils.MAX_ORIGINAL_BYTES.toInt())
                val mimeType = snap.getString("mimeType").orEmpty().ifBlank { "image/jpeg" }
                if (chunkCount <= 0) return@withLock null

                fun parseChunks(querySnap: com.google.firebase.firestore.QuerySnapshot) =
                    querySnap.documents
                        .mapNotNull { doc ->
                            val idx = (doc.get("index") as? Number)?.toInt() ?: doc.id.toIntOrNull()
                                ?: return@mapNotNull null
                            val b64 = doc.getString("data") ?: return@mapNotNull null
                            idx to b64
                        }
                        .sortedBy { it.first }

                var sortedChunks = parseChunks(photoDocRef.collection("chunks").get().await())
                if (sortedChunks.size < chunkCount) {
                    // Retry once from server if the local cache held an incomplete chunk set.
                    val serverChunks = try {
                        parseChunks(photoDocRef.collection("chunks").get(Source.SERVER).await())
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (serverChunks.size >= sortedChunks.size) {
                        sortedChunks = serverChunks
                    }
                }
                if (sortedChunks.isEmpty()) return@withLock null

                val combinedBytes = withContext(Dispatchers.Default) {
                    val out = ByteArrayOutputStream(expectedSize)
                    sortedChunks.forEach { (_, b64) ->
                        out.write(Base64.decode(b64, Base64.DEFAULT))
                    }
                    out.toByteArray()
                }
                if (combinedBytes.isEmpty()) return@withLock null

                val data = OriginalPhotoData(combinedBytes, mimeType)
                withContext(Dispatchers.IO) {
                    ImageUtils.putCachedOriginalToDisk(context, memoryId, data)
                }
                data
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, path)
                null
            }
        }
    }

    // --- Account Theme Sync & Special Dates ---

    suspend fun updateUserBgTheme(bgThemeId: String): Result<Unit> {
        var logPath = "users"
        return try {
            val uid = requireUserId()
            val cleanTheme = bgThemeId.trim().take(40)
            if (cleanTheme.isBlank()) return Result.success(Unit)
            val userRef = db.collection("users").document(uid)
            logPath = userRef.path
            val exists = userRef.get().await().exists()
            if (exists) {
                userRef.update(
                    mapOf(
                        "bgThemeId" to cleanTheme,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "albumId" to "",
                        "bgThemeId" to cleanTheme,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun addSpecialDate(
        albumId: String,
        title: String,
        day: Int,
        month: Int,
        year: Int,
        emoji: String,
        repeatYearly: Boolean,
    ): Result<String> {
        var logPath = "albums/$albumId/specialDates"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(60)
            if (cleanTitle.isBlank()) {
                return Result.failure(IllegalArgumentException("Judul tanggal spesial wajib diisi."))
            }
            val cleanEmoji = emoji.trim().ifBlank { "🎉" }.take(16)
            val safeYear = if (year in 1900..2100) year else 0
            val ref = db.collection("albums").document(albumId).collection("specialDates").document()
            logPath = ref.path
            ref.set(
                mapOf(
                    "title" to cleanTitle,
                    "day" to day.coerceIn(1, 31),
                    "month" to month.coerceIn(1, 12),
                    "year" to safeYear,
                    "emoji" to cleanEmoji,
                    "repeatYearly" to repeatYearly,
                    "authorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSpecialDate(albumId: String, dateId: String): Result<Unit> {
        val path = "albums/$albumId/specialDates/$dateId"
        return try {
            requireUserId()
            db.collection("albums").document(albumId)
                .collection("specialDates").document(dateId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQuizResult(
        albumId: String,
        displayName: String,
        roundScore: Int,
        roundBestStreak: Int,
    ): Result<Boolean> {
        var logPath = "albums/$albumId/quizScores"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { requireDisplayName() }.take(40)
            val safeScore = roundScore.coerceIn(0, 100_000)
            val safeStreak = roundBestStreak.coerceIn(0, 1_000)
            val docRef = db.collection("albums").document(albumId).collection("quizScores").document(uid)
            logPath = docRef.path
            val isNewRecord = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val prevBest = snap.getLong("bestScore")?.toInt() ?: 0
                val prevStreak = snap.getLong("bestStreak")?.toInt() ?: 0
                val prevPlayed = snap.getLong("totalPlayed")?.toInt() ?: 0
                val beatBest = safeScore > prevBest
                val payload = mapOf(
                    "displayName" to cleanName,
                    "bestScore" to maxOf(prevBest, safeScore),
                    "bestStreak" to maxOf(prevStreak, safeStreak),
                    "totalPlayed" to (prevPlayed + 1).coerceAtMost(100_000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (snap.exists()) {
                    tx.update(docRef, payload)
                } else {
                    tx.set(docRef, payload)
                }
                beatBest
            }.await()
            Result.success(isNewRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    // --- Couple Bucket List ---

    suspend fun addBucketItem(
        albumId: String,
        title: String,
        note: String,
        category: BucketCategory,
        emoji: String,
    ): Result<String> {
        var logPath = "albums/$albumId/bucketList"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            if (cleanTitle.isBlank()) {
                return Result.failure(IllegalArgumentException("Judul impian wajib diisi."))
            }
            val cleanNote = note.trim().take(400)
            val cleanEmoji = emoji.trim().ifBlank { category.emoji }.take(16)
            val ref = db.collection("albums").document(albumId).collection("bucketList").document()
            logPath = ref.path
            ref.set(
                mapOf(
                    "title" to cleanTitle,
                    "note" to cleanNote,
                    "category" to category.id,
                    "emoji" to cleanEmoji,
                    "completed" to false,
                    "completedDate" to "",
                    "linkedMemoryId" to "",
                    "authorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun updateBucketItem(
        albumId: String,
        itemId: String,
        title: String,
        note: String,
        category: BucketCategory,
        emoji: String,
    ): Result<Unit> {
        val logPath = "albums/$albumId/bucketList/$itemId"
        return try {
            requireUserId()
            val cleanTitle = title.trim().take(80)
            if (cleanTitle.isBlank()) {
                return Result.failure(IllegalArgumentException("Judul impian wajib diisi."))
            }
            val cleanNote = note.trim().take(400)
            val cleanEmoji = emoji.trim().ifBlank { category.emoji }.take(16)
            db.collection("albums").document(albumId).collection("bucketList").document(itemId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "note" to cleanNote,
                        "category" to category.id,
                        "emoji" to cleanEmoji,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun setBucketItemCompleted(
        albumId: String,
        itemId: String,
        completed: Boolean,
        completedDate: String,
    ): Result<Unit> {
        val logPath = "albums/$albumId/bucketList/$itemId"
        return try {
            requireUserId()
            val cleanDate = if (completed && isValidIsoDate(completedDate)) completedDate else ""
            db.collection("albums").document(albumId).collection("bucketList").document(itemId)
                .update(
                    mapOf(
                        "completed" to completed,
                        "completedDate" to cleanDate,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun linkBucketItemMemory(
        albumId: String,
        itemId: String,
        memoryId: String,
        completedDate: String,
    ): Result<Unit> {
        val logPath = "albums/$albumId/bucketList/$itemId"
        return try {
            requireUserId()
            val cleanDate = completedDate.takeIf { isValidIsoDate(it) }.orEmpty()
            val cleanMemoryId = memoryId.trim().take(128)
            db.collection("albums").document(albumId).collection("bucketList").document(itemId)
                .update(
                    mapOf(
                        "completed" to true,
                        "completedDate" to cleanDate,
                        "linkedMemoryId" to cleanMemoryId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBucketItem(albumId: String, itemId: String): Result<Unit> {
        val logPath = "albums/$albumId/bucketList/$itemId"
        return try {
            requireUserId()
            db.collection("albums").document(albumId).collection("bucketList").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, logPath)
            Result.failure(e)
        }
    }

    // --- Shared Partner Home Screen Widget Note ---

    suspend fun saveWidgetNote(
        albumId: String,
        senderName: String,
        message: String,
        photoDataUrl: String,
        mode: String = "note",
    ): Result<Unit> {
        val logPath = "albums/$albumId/widgetNote/current"
        return try {
            val uid = requireUserId()
            val cleanMessage = message.trim().take(220)
            val cleanSender = senderName.trim().ifBlank { requireDisplayName() }.take(40)
            val cleanMode = if (mode == "memory") "memory" else "note"
            if (cleanMode == "note" && cleanMessage.isBlank() && photoDataUrl.isBlank()) {
                return Result.failure(IllegalArgumentException("Tulis pesan atau pilih foto terlebih dahulu."))
            }
            val ref = db.collection("albums").document(albumId)
                .collection("widgetNote").document("current")
            val exists = ref.get().await().exists()
            val payload = mapOf(
                "message" to cleanMessage,
                "senderUid" to uid,
                "senderName" to cleanSender,
                "photoDataUrl" to photoDataUrl,
                "mode" to cleanMode,
                "reactionEmoji" to "",
                "reactedByUid" to "",
                "reactedByName" to "",
                "reactedAtMs" to 0L,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (exists) {
                ref.update(payload).await()
            } else {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun reactToWidgetNote(
        albumId: String,
        reactorName: String,
        emoji: String = "❤️",
    ): Result<Long> {
        val logPath = "albums/$albumId/widgetNote/current"
        return try {
            val uid = requireUserId()
            val cleanEmoji = emoji.trim().ifBlank { "❤️" }.take(16)
            val cleanName = reactorName.trim().ifBlank { requireDisplayName() }.take(40)
            val nowMs = System.currentTimeMillis().coerceAtLeast(1L)
            val ref = db.collection("albums").document(albumId)
                .collection("widgetNote").document("current")
            ref.update(
                mapOf(
                    "reactionEmoji" to cleanEmoji,
                    "reactedByUid" to uid,
                    "reactedByName" to cleanName,
                    "reactedAtMs" to nowMs,
                )
            ).await()
            Result.success(nowMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    // --- Daily Couple Photo Challenges ---

    suspend fun submitDailyChallengePhoto(
        album: Album,
        dateKey: String,
        prompt: DailyChallengePrompt,
        photoDataUrl: String,
        caption: String,
    ): Result<Unit> {
        val logPath = "albums/${album.id}/dailyChallenges/$dateKey"
        return try {
            val uid = requireUserId()
            if (!isValidIsoDate(dateKey)) {
                return Result.failure(IllegalArgumentException("Tanggal misi tidak valid."))
            }
            if (photoDataUrl.isBlank()) {
                return Result.failure(IllegalArgumentException("Pilih foto terlebih dahulu."))
            }
            val isOwner = album.ownerUid == uid
            val isPartner = album.partnerUid == uid
            if (!isOwner && !isPartner) {
                return Result.failure(IllegalStateException("Kamu belum terdaftar sebagai anggota album ini."))
            }

            val cleanCaption = caption.trim().take(200)
            val nowMs = System.currentTimeMillis()
            val ref = db.collection("albums").document(album.id)
                .collection("dailyChallenges").document(dateKey)

            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    val updates = if (isOwner) {
                        mapOf(
                            "ownerPhotoDataUrl" to photoDataUrl,
                            "ownerCaption" to cleanCaption,
                            "ownerSubmittedAt" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    } else {
                        mapOf(
                            "partnerPhotoDataUrl" to photoDataUrl,
                            "partnerCaption" to cleanCaption,
                            "partnerSubmittedAt" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    }
                    tx.update(ref, updates)
                } else {
                    val payload = mapOf(
                        "promptId" to prompt.id,
                        "promptTitle" to prompt.title.take(120),
                        "promptEmoji" to prompt.emoji.take(16),
                        "ownerPhotoDataUrl" to if (isOwner) photoDataUrl else "",
                        "ownerCaption" to if (isOwner) cleanCaption else "",
                        "ownerSubmittedAt" to if (isOwner) nowMs else 0L,
                        "partnerPhotoDataUrl" to if (!isOwner) photoDataUrl else "",
                        "partnerCaption" to if (!isOwner) cleanCaption else "",
                        "partnerSubmittedAt" to if (!isOwner) nowMs else 0L,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.set(ref, payload)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }
}
