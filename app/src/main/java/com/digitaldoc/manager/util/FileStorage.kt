package com.digitaldoc.manager.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.digitaldoc.manager.data.DocKind
import com.digitaldoc.manager.data.DocumentEntity
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID

class UnsupportedFileTypeException : IOException("unsupported file type")
class FileTooLargeException : IOException("file too large")
class EmptyFileException : IOException("empty file")
class InvalidFileException : IOException("invalid file signature")

data class ImportFileInfo(
    val displayName: String,
    val mimeType: String,
    val extension: String,
    val kind: String
)

class FileStorage(private val context: Context) {
    val documentsDir: File = File(context.filesDir, "documents").apply { mkdirs() }
    private val thumbnailsDir: File = File(context.filesDir, "thumbnails").apply { mkdirs() }
    val shareDir: File = File(context.cacheDir, "share").apply { mkdirs() }
    val tempDir: File = File(context.cacheDir, "work").apply { mkdirs() }
    val pdfCacheDir: File = File(context.cacheDir, "pdf-pages").apply { mkdirs() }

    fun newDocumentFile(extension: String): File =
        File(documentsDir, "${UUID.randomUUID()}.$extension")

    fun documentFile(path: String): File = File(documentsDir, path)

    fun thumbnailFile(documentId: String): File = File(thumbnailsDir, "$documentId.jpg")

    fun resolveInfo(uri: Uri): ImportFileInfo {
        val resolver = context.contentResolver
        val rawName = queryDisplayName(uri) ?: "document"
        var mime = resolver.getType(uri) ?: mimeForExtension(rawName.substringAfterLast('.', ""))
        ?: "application/octet-stream"

        var extension = rawName.substringAfterLast('.', "").lowercase()
        if (extension !in SUPPORTED_EXTENSIONS) {
            extension = extensionForMime(mime) ?: ""
        }
        if (extension !in SUPPORTED_EXTENSIONS) {
            throw UnsupportedFileTypeException()
        }
        if (mime == "application/octet-stream") {
            mime = mimeForExtension(extension) ?: mime
        }
        val kind = kindFor(mime, extension)
        if (kind == DocKind.OTHER) throw UnsupportedFileTypeException()
        return ImportFileInfo(
            displayName = sanitizeFileName(rawName).ifBlank { "document.$extension" },
            mimeType = mime,
            extension = extension,
            kind = kind
        )
    }

    fun copyFromUri(uri: Uri, destination: File, maxBytes: Long): Long {
        var total = 0L
        context.contentResolver.openInputStream(uri).use { input ->
            if (input == null) throw IOException("cannot open input stream")
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) throw FileTooLargeException()
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
        if (total <= 0L) throw EmptyFileException()
        return total
    }

    fun validateSignature(file: File, extension: String) {
        val header = ByteArray(12)
        val read = file.inputStream().use { it.read(header) }
        if (read < 4) throw InvalidFileException()
        fun startsWith(vararg bytes: Int): Boolean =
            read >= bytes.size && bytes.indices.all { header[it].toInt() and 0xFF == bytes[it] }

        val ok = when (extension) {
            "pdf" -> startsWith(0x25, 0x50, 0x44, 0x46)
            "jpg", "jpeg" -> startsWith(0xFF, 0xD8, 0xFF)
            "png" -> startsWith(0x89, 0x50, 0x4E, 0x47)
            "gif" -> startsWith(0x47, 0x49, 0x46, 0x38)
            "bmp" -> startsWith(0x42, 0x4D)
            "webp" -> read >= 12 &&
                String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                String(header, 8, 4, Charsets.US_ASCII) == "WEBP"
            "heic", "heif" -> read >= 12 && String(header, 4, 4, Charsets.US_ASCII) == "ftyp"
            "docx", "xlsx" -> startsWith(0x50, 0x4B)
            "doc", "xls" -> startsWith(0xD0, 0xCF, 0x11, 0xE0)
            else -> true
        }
        if (!ok) throw InvalidFileException()
    }

    fun prepareShareFile(source: File, displayName: String): File {
        val folder = File(shareDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val destination = File(folder, sanitizeFileName(displayName))
        source.inputStream().use { input ->
            FileOutputStream(destination).use { output -> input.copyTo(output, 64 * 1024) }
        }
        return destination
    }

    fun deleteDocumentFiles(document: DocumentEntity) {
        runCatching { documentFile(document.filePath).delete() }
        runCatching { thumbnailFile(document.id).delete() }
        runCatching { File(pdfCacheDir, document.id).deleteRecursively() }
    }

    fun usedBytes(): Long = documentsDir.walkTopDown()
        .filter { it.isFile }
        .sumOf { it.length() }

    fun clearTemporaryFiles() {
        listOf(shareDir, tempDir, pdfCacheDir).forEach { dir ->
            dir.listFiles()?.forEach { child -> runCatching { child.deleteRecursively() } }
        }
        shareDir.mkdirs()
        tempDir.mkdirs()
        pdfCacheDir.mkdirs()
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
            .take(120)
        return cleaned.ifBlank { "document" }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                }
        } catch (_: Exception) {
            null
        }
    }

    fun kindFor(mime: String, extension: String): String = when {
        extension == "pdf" || mime == "application/pdf" -> DocKind.PDF
        mime.startsWith("image/") || extension in IMAGE_EXTENSIONS -> DocKind.IMAGE
        extension == "doc" || extension == "docx" || mime.contains("word") -> DocKind.WORD
        extension == "xls" || extension == "xlsx" || extension == "csv" ||
            mime.contains("excel") || mime.contains("spreadsheet") || mime == "text/csv" -> DocKind.EXCEL
        extension == "txt" || extension == "md" || mime.startsWith("text/") -> DocKind.TEXT
        else -> DocKind.OTHER
    }

    companion object {
        const val MAX_IMPORT_BYTES = 100L * 1024L * 1024L

        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
        private val SUPPORTED_EXTENSIONS = IMAGE_EXTENSIONS + setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "csv", "txt", "md"
        )

        private val EXTENSION_TO_MIME = mapOf(
            "pdf" to "application/pdf",
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "webp" to "image/webp",
            "heic" to "image/heic",
            "heif" to "image/heif",
            "gif" to "image/gif",
            "bmp" to "image/bmp",
            "doc" to "application/msword",
            "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xls" to "application/vnd.ms-excel",
            "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "csv" to "text/csv",
            "txt" to "text/plain",
            "md" to "text/markdown"
        )

        fun mimeForExtension(extension: String): String? =
            EXTENSION_TO_MIME[extension.lowercase().trimStart('.')]

        fun extensionForMime(mime: String): String? =
            EXTENSION_TO_MIME.entries.firstOrNull { it.value == mime }?.key
    }
}
