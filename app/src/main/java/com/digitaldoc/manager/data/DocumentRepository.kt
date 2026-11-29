package com.digitaldoc.manager.data

import android.content.Context
import android.net.Uri
import com.digitaldoc.manager.util.CategorySuggester
import com.digitaldoc.manager.util.DocumentCrypto
import com.digitaldoc.manager.util.EmptyFileException
import com.digitaldoc.manager.util.FileStorage
import com.digitaldoc.manager.util.Formats
import com.digitaldoc.manager.util.OcrEngine
import com.digitaldoc.manager.util.PdfUtils
import com.digitaldoc.manager.util.SettingsStore
import com.digitaldoc.manager.util.TextExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.min

class DocumentRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val storage: FileStorage,
    private val settings: SettingsStore
) {
    private val documents = db.documentDao()
    private val categories = db.categoryDao()
    private val ocrEngine = OcrEngine(context)

    suspend fun importUri(uri: Uri, folderId: String?, encrypt: Boolean): DocumentEntity =
        withContext(Dispatchers.IO) {
            val info = storage.resolveInfo(uri)
            val id = UUID.randomUUID().toString()
            val destination = storage.newDocumentFile(info.extension)
            try {
                val size = storage.copyFromUri(uri, destination, FileStorage.MAX_IMPORT_BYTES)
                storage.validateSignature(destination, info.extension)
                val text = TextExtractor.extract(destination, info.kind, info.extension)
                val pageCount = pageCountFor(destination, info.kind)
                var thumbPath: String? = null
                if (!encrypt) {
                    thumbPath = generateThumbnail(id, destination, info.kind)
                }
                if (encrypt) {
                    DocumentCrypto.encryptInPlace(destination)
                }
                val categoryId = suggestedCategoryId(info.displayName, text)
                val document = DocumentEntity(
                    id = id,
                    name = storage.sanitizeFileName(info.displayName),
                    originalName = info.displayName,
                    mimeType = info.mimeType,
                    extension = info.extension,
                    kind = info.kind,
                    sizeBytes = size,
                    filePath = destination.name,
                    thumbPath = thumbPath,
                    folderId = folderId,
                    categoryId = categoryId,
                    textContent = text.takeIf { it.isNotBlank() },
                    pageCount = pageCount,
                    encrypted = encrypt
                )
                documents.insert(document)
                document
            } catch (error: Exception) {
                destination.delete()
                storage.thumbnailFile(id).delete()
                throw error
            }
        }

    suspend fun createScan(
        pages: List<File>,
        displayName: String,
        folderId: String?,
        runOcr: Boolean,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): DocumentEntity = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) throw EmptyFileException()
        val id = UUID.randomUUID().toString()
        val destination = storage.newDocumentFile("pdf")
        try {
            PdfUtils.createPdfFromImages(pages, destination)
            val pageCount = pages.size
            var text = ""
            var ocrStatus: String? = null
            if (runOcr) {
                text = recognizePdf(destination, pageCount) { done, total ->
                    onProgress(done, total)
                }
                ocrStatus = "done"
            }
            val thumbPath = generateThumbnail(id, destination, DocKind.PDF)
            var name = storage.sanitizeFileName(displayName).ifBlank { "Scan" }
            if (!name.endsWith(".pdf", ignoreCase = true)) name = "$name.pdf"
            val categoryId = suggestedCategoryId(name, text)
            val document = DocumentEntity(
                id = id,
                name = name,
                originalName = name,
                mimeType = "application/pdf",
                extension = "pdf",
                kind = DocKind.PDF,
                sizeBytes = destination.length(),
                filePath = destination.name,
                thumbPath = thumbPath,
                folderId = folderId,
                categoryId = categoryId,
                textContent = text.takeIf { it.isNotBlank() },
                ocrStatus = ocrStatus,
                pageCount = pageCount
            )
            documents.insert(document)
            document
        } catch (error: Exception) {
            destination.delete()
            storage.thumbnailFile(id).delete()
            throw error
        }
    }

    suspend fun updateDocument(
        id: String,
        name: String,
        categoryId: String?,
        folderId: String?,
        tags: List<String>,
        notes: String?,
        expiryDate: Long?,
        makeEncrypted: Boolean
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val document = documents.getById(id) ?: throw IllegalArgumentException("Document not found")
        val now = System.currentTimeMillis()
        var safeName = storage.sanitizeFileName(name).ifBlank { document.originalName }
        if (!safeName.contains('.')) safeName = "$safeName.${document.extension}"

        var thumbPath = document.thumbPath
        if (makeEncrypted != document.encrypted) {
            val file = storage.documentFile(document.filePath)
            if (makeEncrypted) {
                DocumentCrypto.encryptInPlace(file)
                storage.thumbnailFile(document.id).delete()
                thumbPath = null
            } else {
                DocumentCrypto.decryptInPlace(file)
                thumbPath = generateThumbnail(document.id, file, document.kind)
            }
        }

        val expiryChanged = expiryDate != document.expiryDate
        val updated = document.copy(
            name = safeName,
            categoryId = categoryId,
            folderId = folderId,
            tags = Tags.encode(tags),
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            expiryDate = expiryDate,
            encrypted = makeEncrypted,
            thumbPath = thumbPath,
            reminderNotifiedAt = if (expiryChanged) null else document.reminderNotifiedAt,
            updatedAt = now
        )
        documents.update(updated)
        updated
    }

    suspend fun runOcr(
        documentId: String,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val document = documents.getById(documentId)
            ?: throw IllegalArgumentException("Document not found")
        val original = storage.documentFile(document.filePath)
        if (!original.exists()) throw IOException("Document file is missing")
        val working = if (document.encrypted) {
            File(storage.tempDir, "ocr-${document.id}.${document.extension}").also {
                DocumentCrypto.decrypt(original, it)
            }
        } else {
            original
        }

        try {
            val text = when (document.kind) {
                DocKind.PDF -> {
                    val pageCount = document.pageCount ?: PdfUtils.pageCount(working) ?: 0
                    recognizePdf(working, pageCount, onProgress)
                }
                DocKind.IMAGE -> {
                    val bitmap = PdfUtils.decodeImageForOcr(working)
                        ?: throw IOException("Could not read image")
                    try {
                        onProgress(0, 1)
                        ocrEngine.openSession(settings.ocrLanguage.value).use { session ->
                            session.recognize(bitmap)
                        }.also { onProgress(1, 1) }
                    } finally {
                        bitmap.recycle()
                    }
                }
                else -> throw IllegalArgumentException("OCR is not supported for this file type")
            }
            val updated = document.copy(
                textContent = text.takeIf { it.isNotBlank() },
                ocrStatus = "done",
                updatedAt = System.currentTimeMillis()
            )
            documents.update(updated)
            updated
        } finally {
            if (working != original) working.delete()
        }
    }

    suspend fun deleteDocument(documentId: String) = withContext(Dispatchers.IO) {
        val document = documents.getById(documentId) ?: return@withContext
        documents.deleteById(documentId)
        storage.deleteDocumentFiles(document)
    }

    suspend fun materialize(document: DocumentEntity): File = withContext(Dispatchers.IO) {
        val source = storage.documentFile(document.filePath)
        if (!document.encrypted) return@withContext source
        val target = File(
            storage.tempDir,
            "${document.id}-${storage.sanitizeFileName(document.name)}"
        )
        if (!target.exists() || target.length() == 0L) {
            DocumentCrypto.decrypt(source, target)
        }
        target
    }

    suspend fun exportToUri(documentId: String, uri: Uri) = withContext(Dispatchers.IO) {
        val document = documents.getById(documentId)
            ?: throw IllegalArgumentException("Document not found")
        val source = storage.documentFile(document.filePath)
        val plain = if (document.encrypted) {
            File(storage.tempDir, "export-${document.id}.${document.extension}").also {
                DocumentCrypto.decrypt(source, it)
            }
        } else {
            source
        }
        try {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                plain.inputStream().use { input -> input.copyTo(output, 64 * 1024) }
            } ?: throw IOException("Could not open destination")
        } finally {
            if (plain != source) plain.delete()
        }
    }

    private fun recognizePdf(
        file: File,
        pageCount: Int,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): String {
        val pages = min(pageCount, MAX_OCR_PAGES)
        if (pages <= 0) return ""
        val builder = StringBuilder()
        ocrEngine.openSession(settings.ocrLanguage.value).use { session ->
            for (index in 0 until pages) {
                val bitmap = PdfUtils.renderPage(file, index, 1700) ?: continue
                try {
                    val pageText = session.recognize(bitmap)
                    if (pageText.isNotBlank()) {
                        builder.append(pageText).append("\n\n")
                    }
                } finally {
                    bitmap.recycle()
                }
                onProgress(index + 1, pages)
            }
        }
        return builder.toString().trim()
    }

    private fun pageCountFor(file: File, kind: String): Int? = when (kind) {
        DocKind.PDF -> PdfUtils.pageCount(file)
        DocKind.IMAGE -> 1
        else -> null
    }

    private fun generateThumbnail(documentId: String, file: File, kind: String): String? {
        val target = storage.thumbnailFile(documentId)
        val created = when (kind) {
            DocKind.IMAGE -> PdfUtils.createThumbnailFromImage(file, target)
            DocKind.PDF -> PdfUtils.createThumbnailFromPdf(file, target)
            else -> false
        }
        return if (created) target.name else {
            target.delete()
            null
        }
    }

    private suspend fun suggestedCategoryId(fileName: String, text: String?): String? {
        val preset = CategorySuggester.suggest(fileName, text) ?: return null
        return categories.getAll().firstOrNull { it.presetKey == preset }?.id
    }

    companion object {
        private const val MAX_OCR_PAGES = 20
    }
}
