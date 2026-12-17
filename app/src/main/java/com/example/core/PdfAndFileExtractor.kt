package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class ExtractedFilePayload(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sourceType: String,
    val extractedText: String,
    val previewBitmaps: List<Bitmap>,
    val contentHash: String
)

object PdfAndFileExtractor {
    const val MAX_FILE_BYTES = 15L * 1024L * 1024L
    private val ALLOWED_MIME_PREFIXES = listOf("image/", "text/", "application/pdf")

    fun createCameraCaptureUri(context: Context): Uri {
        cleanupOldCaptures(context)
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun cleanupOldCaptures(context: Context, maxAgeMillis: Long = 3_600_000L) {
        val dir = File(context.cacheDir, "captures")
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    fun cleanupTempFiles(context: Context) {
        runCatching {
            File(context.cacheDir, "captures").deleteRecursively()
            File(context.filesDir, "exports").deleteRecursively()
        }
    }

    fun readBytesBounded(input: InputStream, maxBytes: Long = MAX_FILE_BYTES): ByteArray? {
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                return null
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun readUriMetadataAndExtract(context: Context, uri: Uri, forceSourceType: String? = null): Result<ExtractedFilePayload> {
        return try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: guessMimeFromUri(uri)
            if (ALLOWED_MIME_PREFIXES.none { mime.startsWith(it) }) {
                return Result.failure(
                    IllegalArgumentException("Unsupported file format ($mime). Please choose a PDF, image, or text file.")
                )
            }

            var displayName = "Captured Item"
            var sizeBytes = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }

            if (sizeBytes > MAX_FILE_BYTES) {
                return Result.failure(
                    IllegalArgumentException("File exceeds the 15 MB upload limit (${DateTimeUtils.formatBytes(sizeBytes)}).")
                )
            }

            val bytes = resolver.openInputStream(uri)?.use { stream ->
                readBytesBounded(stream, MAX_FILE_BYTES)
            } ?: run {
                return Result.failure(
                    IllegalArgumentException("File exceeds the 15 MB upload limit or could not be opened.")
                )
            }

            if (bytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("The selected file is empty."))
            }
            val actualSize = if (sizeBytes > 0L) sizeBytes else bytes.size.toLong()
            val contentHash = sha256(bytes)

            when {
                mime == "application/pdf" -> {
                    val bitmaps = renderPdfPages(context, uri, maxPages = 3)
                    if (bitmaps.isEmpty()) {
                        return Result.failure(
                            IllegalArgumentException("Could not render pages from this PDF. It may be corrupted or password-protected.")
                        )
                    }
                    Result.success(
                        ExtractedFilePayload(
                            displayName = displayName.removeSuffix(".pdf"),
                            mimeType = mime,
                            sizeBytes = actualSize,
                            sourceType = forceSourceType ?: "pdf",
                            extractedText = "",
                            previewBitmaps = bitmaps,
                            contentHash = contentHash
                        )
                    )
                }

                mime.startsWith("image/") -> {
                    val bitmap = decodeScaledBitmap(bytes, maxDimension = 1440)
                        ?: return Result.failure(IllegalArgumentException("Could not decode the selected image."))
                    Result.success(
                        ExtractedFilePayload(
                            displayName = displayName,
                            mimeType = mime,
                            sizeBytes = actualSize,
                            sourceType = forceSourceType ?: "image",
                            extractedText = "",
                            previewBitmaps = listOf(bitmap),
                            contentHash = contentHash
                        )
                    )
                }

                else -> {
                    val text = bytes.toString(Charsets.UTF_8).take(45000)
                    if (text.isBlank()) {
                        return Result.failure(IllegalArgumentException("The selected text file contains no readable text."))
                    }
                    Result.success(
                        ExtractedFilePayload(
                            displayName = displayName,
                            mimeType = mime,
                            sizeBytes = actualSize,
                            sourceType = forceSourceType ?: "text",
                            extractedText = text,
                            previewBitmaps = emptyList(),
                            contentHash = contentHash
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun renderPdfPages(context: Context, uri: Uri, maxPages: Int): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return emptyList()
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val scale = minOf(1200f / maxOf(page.width, 1), 1600f / maxOf(page.height, 1), 2f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result.add(bitmap)
                    }
                }
            }
        }
        return result
    }

    private fun decodeScaledBitmap(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sampleSize = 1
        while (opts.outWidth / sampleSize > maxDimension || opts.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    fun guessMimeFromUri(uri: Uri): String {
        val str = uri.toString().lowercase()
        return when {
            str.endsWith(".pdf") -> "application/pdf"
            str.endsWith(".png") -> "image/png"
            str.endsWith(".jpg") || str.endsWith(".jpeg") -> "image/jpeg"
            str.endsWith(".txt") || str.endsWith(".md") -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
