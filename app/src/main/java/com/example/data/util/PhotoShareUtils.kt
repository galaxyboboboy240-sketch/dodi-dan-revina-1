package com.example.data.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class DecodedDataUrlImage(
    val bytes: ByteArray,
    val mimeType: String,
    val extension: String,
)

object PhotoShareUtils {

    fun fromOriginalBytes(bytes: ByteArray, mimeType: String): DecodedDataUrlImage? {
        if (bytes.isEmpty()) return null
        val safeMime = mimeType.lowercase(Locale.US).ifBlank { "image/jpeg" }
        val ext = ImageUtils.extensionFromMimeType(safeMime)
        return DecodedDataUrlImage(bytes = bytes, mimeType = safeMime, extension = ext)
    }

    fun decodeDataUrl(dataUrl: String): DecodedDataUrlImage? {
        if (dataUrl.isBlank()) return null
        val commaIndex = dataUrl.indexOf("base64,")
        if (commaIndex < 0) return null
        val header = dataUrl.substring(0, commaIndex).lowercase(Locale.US)
        val mimeType = when {
            header.contains("image/png") -> "image/png"
            header.contains("image/webp") -> "image/webp"
            else -> "image/jpeg"
        }
        val extension = when (mimeType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        return try {
            val base64Part = dataUrl.substring(commaIndex + 7)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            if (bytes.isEmpty()) null else DecodedDataUrlImage(bytes, mimeType, extension)
        } catch (_: Exception) {
            null
        }
    }

    fun sanitizeFileName(rawTitle: String, fallback: String = "kenangan"): String {
        val cleaned = rawTitle
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
        return cleaned.ifBlank { fallback }
    }

    /**
     * Zero-permission save to Pictures/OurMemories on Android 10+ (API 29+).
     * Returns true on success.
     */
    suspend fun saveToMediaStore(
        context: Context,
        image: DecodedDataUrlImage,
        title: String,
    ): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
        val resolver = context.contentResolver
        val fileName = "${sanitizeFileName(title)}_${System.currentTimeMillis()}.${image.extension}"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, image.mimeType)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/OurMemories",
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        var insertedUri: Uri? = null
        try {
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            insertedUri = uri
            resolver.openOutputStream(uri)?.use { out ->
                out.write(image.bytes)
                out.flush()
            } ?: run {
                resolver.delete(uri, null, null)
                return@withContext false
            }
            val completeValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, completeValues, null, null)
            true
        } catch (_: Exception) {
            insertedUri?.let {
                try {
                    resolver.delete(it, null, null)
                } catch (_: Exception) {
                }
            }
            false
        }
    }

    suspend fun writeImageToUri(
        context: Context,
        targetUri: Uri,
        image: DecodedDataUrlImage,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(image.bytes)
                out.flush()
            } != null
        } catch (_: Exception) {
            false
        }
    }

    suspend fun sharePhoto(
        context: Context,
        image: DecodedDataUrlImage,
        title: String,
        captionText: String,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "shared_memories")
            if (!dir.exists()) dir.mkdirs()
            // Keep cache tidy by removing older temporary share files
            dir.listFiles()?.forEach { old ->
                if (System.currentTimeMillis() - old.lastModified() > 3_600_000L) {
                    old.delete()
                }
            }
            val fileName = "${sanitizeFileName(title)}_${System.currentTimeMillis()}.${image.extension}"
            val file = File(dir, fileName)
            file.outputStream().use { out ->
                out.write(image.bytes)
                out.flush()
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = image.mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                if (captionText.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, captionText)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(
                    Intent.createChooser(sendIntent, "Bagikan kenangan")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
