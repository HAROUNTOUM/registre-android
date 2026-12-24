package dz.estin.registre.core.files

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val MAX_DOCUMENT_BYTES = 5 * 1024 * 1024
private const val MAX_PHOTO_SIDE = 2000
private const val PHOTO_QUALITY = 85

class PreparedDocument(val name: String, val mimeType: String, val bytes: ByteArray)

sealed interface Preparation {
    data class Ready(val document: PreparedDocument) : Preparation
    data object TooLarge : Preparation
    data object Unreadable : Preparation
}

enum class DocumentKind(val mimeType: String, val extension: String) {
    PDF("application/pdf", "pdf"), JPEG("image/jpeg", "jpg"), PNG("image/png", "png");

    companion object {
        /** From the content, as the server does: names and declared types are not reliable. */
        fun of(bytes: ByteArray): DocumentKind? = when {
            bytes.startsWith(0x25, 0x50, 0x44, 0x46, 0x2D) -> PDF
            bytes.startsWith(0xFF, 0xD8, 0xFF) -> JPEG
            bytes.startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> PNG
            else -> null
        }

        private fun ByteArray.startsWith(vararg signature: Int) =
            size >= signature.size && signature.indices.all { this[it] == signature[it].toByte() }
    }
}

/** Largest power of two that keeps the photo at least [target] wide: decodes without filling the memory. */
fun sampleSize(width: Int, height: Int, target: Int): Int {
    var sample = 1
    while (max(width, height) / (sample * 2) >= target) sample *= 2
    return sample
}

class Documents(private val context: Context) {
    private val folder get() = File(context.cacheDir, "documents").apply { mkdirs() }

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** Destination handed to the camera app. */
    fun newPhotoUri(): Uri = uriFor(File(folder, "photo-${UUID.randomUUID()}.jpg"))

    /** A PDF is sent as is; a picture is resized and re-encoded, which also drops its GPS position. */
    suspend fun prepare(uri: Uri): Preparation = withContext(Dispatchers.IO) {
        try {
            val head = open(uri).use { it.readUpTo(16) }
            when (DocumentKind.of(head)) {
                DocumentKind.PDF -> {
                    val bytes = open(uri).use { it.readUpTo(MAX_DOCUMENT_BYTES + 1) }
                    if (bytes.size > MAX_DOCUMENT_BYTES) Preparation.TooLarge else ready(DocumentKind.PDF, bytes)
                }
                else -> resizedJpeg(uri)?.let { ready(DocumentKind.JPEG, it) } ?: Preparation.Unreadable
            }
        } catch (_: IOException) {
            Preparation.Unreadable
        } catch (_: SecurityException) {
            Preparation.Unreadable
        }
    }

    private fun ready(kind: DocumentKind, bytes: ByteArray) =
        Preparation.Ready(PreparedDocument("justificatif.${kind.extension}", kind.mimeType, bytes))

    private fun resizedJpeg(uri: Uri): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_PHOTO_SIDE) }
        val decoded = open(uri).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val rotation = open(uri).use { ExifInterface(it).rotationDegrees }
        val scale = (MAX_PHOTO_SIDE.toFloat() / max(decoded.width, decoded.height)).coerceAtMost(1f)
        val matrix = Matrix().apply { postScale(scale, scale); postRotate(rotation.toFloat()) }
        val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        return ByteArrayOutputStream().also { upright.compress(Bitmap.CompressFormat.JPEG, PHOTO_QUALITY, it) }.toByteArray()
    }

    private fun open(uri: Uri): InputStream = context.contentResolver.openInputStream(uri) ?: throw IOException("No content")

    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (out.size() < limit) {
            val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /** Stores a downloaded document so that a viewer app can open it. */
    suspend fun store(id: Long, content: InputStream): Uri? = withContext(Dispatchers.IO) {
        val bytes = content.use { it.readUpTo(MAX_DOCUMENT_BYTES + 1) }
        val kind = DocumentKind.of(bytes) ?: return@withContext null
        uriFor(File(folder, "justificatif-$id.${kind.extension}").apply { writeBytes(bytes) })
    }

    /** False when no installed app can show it. */
    fun view(uri: Uri): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, context.contentResolver.getType(uri))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    /** Medical documents must not stay on a phone after signing out. */
    suspend fun clear() = withContext(Dispatchers.IO) { folder.deleteRecursively() }
}
