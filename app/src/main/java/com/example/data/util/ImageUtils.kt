package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedPhotoPair(
    val thumbDataUrl: String,
    val fullDataUrl: String,
)

data class OriginalPhotoPayload(
    val thumbDataUrl: String,
    val originalBytes: ByteArray,
    val mimeType: String,
)

data class OriginalPhotoData(
    val bytes: ByteArray,
    val mimeType: String,
)

data class DiskCacheStats(
    val fileCount: Int,
    val totalBytes: Long,
)

object ImageUtils {
    private const val THUMB_MAX_DIM = 640
    private const val THUMB_MAX_BYTES = 120_000 // ~160KB base64 for smooth gallery scrolling
    private const val FULL_DISPLAY_MAX_DIM = 2048 // Keeps RAM/GPU light while zooming in Lightbox
    const val SINGLE_DOC_MAX_RAW_BYTES = 650_000 // <= 650KB stored directly in 1 Firestore doc
    const val CHUNK_RAW_BYTES = 520_000 // ~693KB base64 per chunk doc (safe under 1MB limit)
    const val MAX_ORIGINAL_BYTES = 15_000_000L // 15MB safety cap (covers phone camera photos losslessly)
    private const val DISK_CACHE_DIR = "full_photos"
    private const val DISK_CACHE_MAX_BYTES = 150L * 1024L * 1024L // 150MB bounded app cache

    // Bounded 2-thread decoder so fast flings never saturate all CPU cores or starve UI/RenderThread
    @OptIn(ExperimentalCoroutinesApi::class)
    val thumbDecodeDispatcher = Dispatchers.Default.limitedParallelism(2)

    // Dynamic byte-bounded LRU cache (~1/6 heap, up to 48MB) so large galleries don't evict & re-decode on scroll
    private val thumbCacheMaxBytes: Int = run {
        val maxMem = Runtime.getRuntime().maxMemory().coerceAtLeast(32L * 1024L * 1024L)
        (maxMem / 6L).coerceIn(20L * 1024L * 1024L, 48L * 1024L * 1024L).toInt()
    }
    private val thumbBitmapCache = object : LruCache<String, ImageBitmap>(thumbCacheMaxBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 2).coerceAtLeast(1024)
        }
    }

    // Small in-memory LRU cache for decoded lightbox display bitmaps (max 2 to keep RAM light)
    private val fullBitmapCache = object : LruCache<String, ImageBitmap>(2) {}

    // Legacy LRU cache kept for compatibility with older single-doc data URLs
    private val fullDataUrlCache = object : LruCache<String, String>(4) {}

    fun getCachedFullDataUrl(memoryId: String): String? = fullDataUrlCache.get(memoryId)

    fun putCachedFullDataUrl(memoryId: String, dataUrl: String) {
        if (memoryId.isNotBlank() && dataUrl.isNotBlank()) {
            fullDataUrlCache.put(memoryId, dataUrl)
        }
    }

    fun removeCachedFullDataUrl(memoryId: String) {
        fullDataUrlCache.remove(memoryId)
        fullBitmapCache.remove(memoryId)
    }

    fun getCachedFullBitmap(memoryId: String): ImageBitmap? = fullBitmapCache.get(memoryId)

    fun putCachedFullBitmap(memoryId: String, bitmap: ImageBitmap) {
        if (memoryId.isNotBlank()) {
            fullBitmapCache.put(memoryId, bitmap)
        }
    }

    // --- Bounded Disk Cache for Untouched Original Bytes ---

    fun getCachedOriginalFromDisk(context: Context, memoryId: String): OriginalPhotoData? {
        if (memoryId.isBlank()) return null
        val dir = File(context.cacheDir, DISK_CACHE_DIR)
        if (!dir.exists()) return null
        val file = dir.listFiles()?.firstOrNull { it.name.startsWith("${memoryId}.") } ?: return null
        if (!file.isFile || file.length() <= 0L) return null
        val mime = mimeTypeFromExtension(file.extension)
        return try {
            file.setLastModified(System.currentTimeMillis())
            OriginalPhotoData(bytes = file.readBytes(), mimeType = mime)
        } catch (_: Exception) {
            null
        }
    }

    fun putCachedOriginalToDisk(context: Context, memoryId: String, data: OriginalPhotoData) {
        if (memoryId.isBlank() || data.bytes.isEmpty()) return
        try {
            val dir = File(context.cacheDir, DISK_CACHE_DIR)
            if (!dir.exists()) dir.mkdirs()
            // Remove older versions for same memoryId if extension changed
            dir.listFiles()?.filter { it.name.startsWith("${memoryId}.") }?.forEach { it.delete() }
            val ext = extensionFromMimeType(data.mimeType)
            val target = File(dir, "$memoryId.$ext")
            target.writeBytes(data.bytes)
            evictDiskCacheIfNeeded(dir)
        } catch (e: Exception) {
            Log.w("ImageUtils", "Failed to write disk cache: ${e.message}")
        }
    }

    fun removeCachedOriginalFromDisk(context: Context, memoryId: String) {
        fullDataUrlCache.remove(memoryId)
        fullBitmapCache.remove(memoryId)
        try {
            val dir = File(context.cacheDir, DISK_CACHE_DIR)
            if (dir.exists()) {
                dir.listFiles()?.filter { it.name.startsWith("${memoryId}.") }?.forEach { it.delete() }
            }
        } catch (_: Exception) {
        }
    }

    private fun evictDiskCacheIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (file in files) {
            if (total <= DISK_CACHE_MAX_BYTES) break
            val len = file.length()
            if (file.delete()) total -= len
        }
    }

    fun getDiskCacheStats(context: Context): DiskCacheStats {
        return try {
            val dir = File(context.applicationContext.cacheDir, DISK_CACHE_DIR)
            if (!dir.exists()) return DiskCacheStats(0, 0L)
            val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
            DiskCacheStats(
                fileCount = files.size,
                totalBytes = files.sumOf { it.length().coerceAtLeast(0L) },
            )
        } catch (_: Exception) {
            DiskCacheStats(0, 0L)
        }
    }

    /** Clears only the local full-resolution photo cache; cloud photos and thumbnails remain intact. */
    fun clearDiskCache(context: Context): Long {
        fullBitmapCache.evictAll()
        fullDataUrlCache.evictAll()
        return try {
            val dir = File(context.applicationContext.cacheDir, DISK_CACHE_DIR)
            if (!dir.exists()) return 0L
            var freed = 0L
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    val len = file.length().coerceAtLeast(0L)
                    if (file.delete()) freed += len
                }
            }
            freed
        } catch (_: Exception) {
            0L
        }
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb < 0.1) {
            String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    fun mimeTypeFromExtension(ext: String): String = when (ext.lowercase(Locale.US)) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "heic" -> "image/heic"
        "heif" -> "image/heif"
        else -> "image/jpeg"
    }

    fun extensionFromMimeType(mime: String): String = when (mime.lowercase(Locale.US)) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        "image/heif" -> "heif"
        else -> "jpg"
    }

    private fun normalizeImageMime(rawMime: String?): String {
        val m = rawMime?.lowercase(Locale.US).orEmpty()
        return when {
            m.contains("png") -> "image/png"
            m.contains("webp") -> "image/webp"
            m.contains("heic") -> "image/heic"
            m.contains("heif") -> "image/heif"
            else -> "image/jpeg"
        }
    }

    // --- Decoding Helpers ---

    private fun fastCacheKey(dataUrl: String, explicitKey: String?, maxDisplayDim: Int): String {
        val bucket = if (maxDisplayDim <= 200) "sm" else "md"
        if (!explicitKey.isNullOrBlank()) return "${bucket}_m_${explicitKey}_${dataUrl.length}"
        val len = dataUrl.length
        if (len <= 160) return "${bucket}_s_${len}_${dataUrl.hashCode()}"
        val mid = len / 2
        val h1 = dataUrl.substring(0, 48).hashCode()
        val h2 = dataUrl.substring(mid, mid + 32).hashCode()
        val h3 = dataUrl.substring(len - 48).hashCode()
        return "${bucket}_d_${len}_${h1}_${h2}_${h3}"
    }

    fun getCachedThumbBitmap(
        dataUrl: String,
        explicitKey: String? = null,
        maxDisplayDim: Int = 448,
    ): ImageBitmap? {
        if (dataUrl.isBlank()) return null
        return thumbBitmapCache.get(fastCacheKey(dataUrl, explicitKey, maxDisplayDim))
    }

    fun decodeDataUrlToImageBitmap(
        dataUrl: String,
        explicitKey: String? = null,
        maxDisplayDim: Int = 448,
    ): ImageBitmap? {
        if (dataUrl.isBlank()) return null
        val cacheKey = fastCacheKey(dataUrl, explicitKey, maxDisplayDim)
        thumbBitmapCache.get(cacheKey)?.let { return it }
        return try {
            val base64Part = dataUrl.substringAfter("base64,", "")
            if (base64Part.isBlank()) return null
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            val isJpeg = dataUrl.startsWith("data:image/jpeg", ignoreCase = true) ||
                dataUrl.startsWith("data:image/jpg", ignoreCase = true)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val largest = max(bounds.outWidth, bounds.outHeight)
            if (largest <= 0) return null

            var sampleSize = 1
            while (largest / sampleSize > maxDisplayDim * 2) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                if (isJpeg) inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val finalBitmap = if (max(decoded.width, decoded.height) > maxDisplayDim) {
                val scaled = scaleDownIfNeeded(decoded, maxDisplayDim)
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
            finalBitmap.prepareToDraw()
            val imgBitmap = finalBitmap.asImageBitmap()
            thumbBitmapCache.put(cacheKey, imgBitmap)
            imgBitmap
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Decodes untouched original bytes into a screen-friendly ImageBitmap (max 2048px)
     * with EXIF rotation applied so Lightbox stays razor-sharp yet light on RAM/GPU.
     */
    suspend fun decodeOriginalBytesForDisplay(
        memoryId: String,
        bytes: ByteArray,
        maxDim: Int = FULL_DISPLAY_MAX_DIM,
    ): ImageBitmap? = withContext(Dispatchers.Default) {
        fullBitmapCache.get(memoryId)?.let { return@withContext it }
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return@withContext null

            var inSampleSize = 1
            while ((srcW / inSampleSize) > maxDim * 2 || (srcH / inSampleSize) > maxDim * 2) {
                inSampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
            val rotation = readExifRotationFromBytes(bytes)
            val oriented = if (rotation != 0f) {
                try {
                    val matrix = Matrix().apply { postRotate(rotation) }
                    val r = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    if (r !== decoded) decoded.recycle()
                    r
                } catch (_: Exception) {
                    decoded
                }
            } else {
                decoded
            }
            val scaled = scaleDownIfNeeded(oriented, maxDim)
            val imgBitmap = scaled.asImageBitmap()
            if (scaled !== oriented) oriented.recycle()
            fullBitmapCache.put(memoryId, imgBitmap)
            imgBitmap
        } catch (e: Exception) {
            Log.w("ImageUtils", "Display decode failed: ${e.message}")
            null
        }
    }

    /**
     * Lightweight, EXIF-aware decoder for slideshow playback (capped at 1280px).
     * Does not evict or pollute the Lightbox zoom cache, keeping RAM usage minimal.
     */
    suspend fun decodeBytesForSlideshow(
        bytes: ByteArray,
        maxDim: Int = 1280,
    ): ImageBitmap? = withContext(Dispatchers.Default) {
        if (bytes.isEmpty()) return@withContext null
        try {
            val decoded = decodeSampledFromBytes(bytes, maxDim) ?: return@withContext null
            val scaled = scaleDownIfNeeded(decoded, maxDim)
            val imgBitmap = scaled.asImageBitmap()
            if (scaled !== decoded) decoded.recycle()
            imgBitmap
        } catch (e: Exception) {
            Log.w("ImageUtils", "Slideshow decode failed: ${e.message}")
            null
        }
    }

    /**
     * Reads the EXACT untouched original file bytes (zero resize, zero re-compression)
     * plus builds a lightweight 640px thumbnail for smooth gallery scrolling.
     */
    suspend fun prepareLosslessOriginalUpload(
        context: Context,
        uri: Uri,
    ): OriginalPhotoPayload = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = normalizeImageMime(resolver.getType(uri))
        val originalBytes = readRawBytesWithLimit(context, uri, MAX_ORIGINAL_BYTES)
            ?: error("File foto tidak dapat dibaca.")

        if (originalBytes.isEmpty()) error("File foto kosong.")

        val thumbBitmap = decodeSampledFromBytes(originalBytes, THUMB_MAX_DIM)
            ?: decodeSampledAndRotated(context, uri, THUMB_MAX_DIM)
            ?: error("File bukan gambar yang valid.")

        val thumbUrl = try {
            val scaled = scaleDownIfNeeded(thumbBitmap, THUMB_MAX_DIM)
            val url = compressBitmapToDataUrl(scaled, THUMB_MAX_BYTES, startQuality = 78, minQuality = 35)
            if (scaled !== thumbBitmap) scaled.recycle()
            url
        } finally {
            if (!thumbBitmap.isRecycled) thumbBitmap.recycle()
        }

        OriginalPhotoPayload(
            thumbDataUrl = thumbUrl,
            originalBytes = originalBytes,
            mimeType = mimeType,
        )
    }

    /**
     * Memory-friendly helper for Daily Mission & compact photos: decodes directly at <=640px
     * and compresses to a lightweight JPEG data URL (<=120KB raw) without buffering raw multi-MB originals.
     */
    suspend fun prepareCompactDataUrl(
        context: Context,
        uri: Uri,
        maxDim: Int = THUMB_MAX_DIM,
        maxRawBytes: Int = THUMB_MAX_BYTES,
    ): String = withContext(Dispatchers.IO) {
        val decoded = decodeSampledAndRotated(context, uri, maxDim)
            ?: error("File bukan gambar yang valid.")
        try {
            val scaled = scaleDownIfNeeded(decoded, maxDim)
            val url = compressBitmapToDataUrl(scaled, maxRawBytes, startQuality = 78, minQuality = 35)
            if (scaled !== decoded) scaled.recycle()
            url
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    private fun readRawBytesWithLimit(context: Context, uri: Uri, maxBytes: Long): ByteArray? {
        val resolver = context.contentResolver
        fun readStream(input: java.io.InputStream): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException(
                        "Ukuran foto melebihi batas 15 MB. Pilih foto dengan ukuran di bawah 15 MB."
                    )
                }
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }

        return try {
            resolver.openInputStream(uri)?.use { stream -> readStream(stream) }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            Log.w("ImageUtils", "Raw read via stream failed: ${e.message}")
            null
        } ?: try {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                java.io.FileInputStream(pfd.fileDescriptor).use { fis -> readStream(fis) }
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            Log.w("ImageUtils", "Raw read via fd failed: ${e.message}")
            null
        }
    }

    private fun decodeSampledFromBytes(bytes: ByteArray, targetMax: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var inSampleSize = 1
            while ((srcW / inSampleSize) > targetMax * 2 || (srcH / inSampleSize) > targetMax * 2) {
                inSampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val rotation = readExifRotationFromBytes(bytes)
            if (rotation == 0f) return decoded
            val matrix = Matrix().apply { postRotate(rotation) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodePreviewThumbnail(context: Context, uri: Uri, maxDim: Int = 240): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val bmp = decodeSampledAndRotated(context, uri, maxDim) ?: return@withContext null
            val scaled = scaleDownIfNeeded(bmp, maxDim)
            val result = scaled.asImageBitmap()
            if (scaled !== bmp) bmp.recycle()
            result
        }

    private fun decodeSampledAndRotated(context: Context, uri: Uri, targetMax: Int): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
        } catch (e: Exception) {
            Log.w("ImageUtils", "Bounds decode failed via stream: ${e.message}")
        }

        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            try {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, boundsOpts)
                }
            } catch (e: Exception) {
                Log.w("ImageUtils", "Bounds decode failed via fd: ${e.message}")
            }
        }

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var inSampleSize = 1
        while ((srcW / inSampleSize) > targetMax * 2 || (srcH / inSampleSize) > targetMax * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var decoded: Bitmap? = null
        try {
            decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (e: Exception) {
            Log.w("ImageUtils", "Bitmap decode failed via stream: ${e.message}")
        }
        if (decoded == null) {
            decoded = try {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, decodeOpts)
                }
            } catch (e: Exception) {
                Log.w("ImageUtils", "Bitmap decode failed via fd: ${e.message}")
                null
            }
        }
        decoded ?: return null

        val rotation = readExifRotationDegrees(context, uri)
        if (rotation == 0f) return decoded

        return try {
            val matrix = Matrix().apply { postRotate(rotation) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        } catch (e: Exception) {
            Log.w("ImageUtils", "Rotate failed, using unrotated bitmap: ${e.message}")
            decoded
        }
    }

    private fun readExifRotationFromBytes(bytes: ByteArray): Float = try {
        val exif = ExifInterface(ByteArrayInputStream(bytes))
        exifOrientationToDegrees(
            exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        )
    } catch (_: Exception) {
        0f
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            exifOrientationToDegrees(
                exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            )
        } ?: 0f
    } catch (_: Exception) {
        0f
    }

    private fun exifOrientationToDegrees(orientation: Int): Float = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun compressBitmapToDataUrl(
        source: Bitmap,
        maxRawBytes: Int,
        startQuality: Int,
        minQuality: Int,
    ): String {
        val baos = ByteArrayOutputStream()
        var currentBitmap = source
        var quality = startQuality

        while (true) {
            baos.reset()
            currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            if (baos.size() <= maxRawBytes) break
            if (quality > minQuality) {
                quality = (quality - 10).coerceAtLeast(minQuality)
            } else {
                val nextDim = (max(currentBitmap.width, currentBitmap.height) * 0.8f).roundToInt()
                if (nextDim < 280) break
                val resized = scaleDownIfNeeded(currentBitmap, nextDim)
                if (currentBitmap !== source) currentBitmap.recycle()
                currentBitmap = resized
                quality = startQuality - 12
            }
        }

        if (currentBitmap !== source) currentBitmap.recycle()
        val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$encoded"
    }
}
