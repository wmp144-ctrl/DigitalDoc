package com.digitaldoc.manager.util

import android.content.Context
import android.net.Uri
import com.digitaldoc.manager.data.AppDatabase
import com.digitaldoc.manager.data.CategoryEntity
import com.digitaldoc.manager.data.DocKind
import com.digitaldoc.manager.data.DocumentEntity
import com.digitaldoc.manager.data.FolderEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class InvalidBackupException : IOException("invalid backup")
class BackupWrongPasswordException : IOException("wrong backup password")
class BackupPasswordRequiredException : IOException("backup password required")

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val storage: FileStorage
) {
    private val documents = db.documentDao()
    private val folders = db.folderDao()
    private val categories = db.categoryDao()

    suspend fun createBackup(uri: Uri, password: String?): Int = withContext(Dispatchers.IO) {
        val folderList = folders.getAll()
        val categoryList = categories.getAll()
        val documentList = documents.getAll()
        val tempZip = File(storage.tempDir, "backup-${UUID.randomUUID()}.zip")

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZip))).use { zip ->
                zip.setLevel(Deflater.BEST_SPEED)
                val manifest = buildManifest(folderList, categoryList, documentList)
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                documentList.forEach { document ->
                    val source = storage.documentFile(document.filePath)
                    if (!source.exists()) return@forEach
                    val plain = if (document.encrypted) {
                        File(storage.tempDir, "backup-${document.id}.${document.extension}").also {
                            DocumentCrypto.decrypt(source, it)
                        }
                    } else {
                        source
                    }
                    try {
                        zip.putNextEntry(ZipEntry("files/${document.id}"))
                        plain.inputStream().use { input -> input.copyTo(zip, 64 * 1024) }
                        zip.closeEntry()
                    } finally {
                        if (plain != source) plain.delete()
                    }
                }
            }

            context.contentResolver.openOutputStream(uri, "w")?.use { raw ->
                val output = BufferedOutputStream(raw)
                output.write(MAGIC)
                if (password.isNullOrBlank()) {
                    output.write(0)
                    tempZip.inputStream().use { it.copyTo(output, 64 * 1024) }
                } else {
                    output.write(1)
                    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt))
                    output.write(salt)
                    output.write(cipher.iv)
                    CipherOutputStream(output, cipher).use { encrypted ->
                        tempZip.inputStream().use { it.copyTo(encrypted, 64 * 1024) }
                        encrypted.flush()
                    }
                }
            } ?: throw IOException("Could not open backup destination")
            documentList.size
        } finally {
            tempZip.delete()
        }
    }

    suspend fun restore(uri: Uri, password: String?): Int = withContext(Dispatchers.IO) {
        val tempZip = File(storage.tempDir, "restore-${UUID.randomUUID()}.zip")
        try {
            context.contentResolver.openInputStream(uri)?.use { raw ->
                val input = BufferedInputStream(raw)
                val magic = ByteArray(MAGIC.size)
                readFully(input, magic)
                if (!magic.contentEquals(MAGIC)) throw InvalidBackupException()
                val encryptedFlag = input.read()
                if (encryptedFlag !in 0..1) throw InvalidBackupException()
                if (encryptedFlag == 1) {
                    if (password.isNullOrEmpty()) throw BackupPasswordRequiredException()
                    val salt = ByteArray(16)
                    readFully(input, salt)
                    val iv = ByteArray(12)
                    readFully(input, iv)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
                    try {
                        CipherInputStream(input, cipher).use { decrypted ->
                            FileOutputStream(tempZip).use { output -> decrypted.copyTo(output, 64 * 1024) }
                        }
                    } catch (_: Exception) {
                        throw BackupWrongPasswordException()
                    }
                } else {
                    FileOutputStream(tempZip).use { output -> input.copyTo(output, 64 * 1024) }
                }
            } ?: throw InvalidBackupException()

            ZipFile(tempZip).use { zip ->
                val manifestEntry = zip.getEntry("manifest.json") ?: throw InvalidBackupException()
                val manifest = JSONObject(
                    zip.getInputStream(manifestEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                )
                if (manifest.optString("format") != "digital-docs-backup") {
                    throw InvalidBackupException()
                }

                val folderMap = mutableMapOf<String, String>()
                val folderObjects = mutableListOf<Pair<String, JSONObject>>()
                val folderArray = manifest.optJSONArray("folders") ?: JSONArray()
                for (index in 0 until folderArray.length()) {
                    val obj = folderArray.getJSONObject(index)
                    val oldId = obj.optString("id")
                    if (oldId.isBlank()) continue
                    val newId = UUID.randomUUID().toString()
                    folderMap[oldId] = newId
                    folderObjects.add(newId to obj)
                    folders.insert(
                        FolderEntity(
                            id = newId,
                            name = obj.optString("name").ifBlank { "Folder" },
                            parentId = null,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
                folderObjects.forEach { (newId, obj) ->
                    val parent = obj.nullableString("parentId")?.let { folderMap[it] }
                    if (parent != null) {
                        val current = folders.getById(newId) ?: return@forEach
                        folders.update(current.copy(parentId = parent))
                    }
                }

                val categoryMap = mutableMapOf<String, String>()
                val categoryArray = manifest.optJSONArray("categories") ?: JSONArray()
                val existingCategories = categories.getAll()
                for (index in 0 until categoryArray.length()) {
                    val obj = categoryArray.getJSONObject(index)
                    val oldId = obj.optString("id")
                    if (oldId.isBlank()) continue
                    val newId = UUID.randomUUID().toString()
                    categoryMap[oldId] = newId
                    val presetKey = obj.nullableString("presetKey")
                    if (presetKey != null && existingCategories.any { it.presetKey == presetKey }) {
                        categoryMap[oldId] = existingCategories.first { it.presetKey == presetKey }.id
                        continue
                    }
                    categories.insert(
                        CategoryEntity(
                            id = newId,
                            name = obj.optString("name").ifBlank { "Category" },
                            colorHex = obj.optString("colorHex", "#6366F1"),
                            presetKey = presetKey,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }

                val documentArray = manifest.optJSONArray("documents") ?: JSONArray()
                var restored = 0
                for (index in 0 until documentArray.length()) {
                    val obj = documentArray.getJSONObject(index)
                    val oldId = obj.optString("id")
                    if (oldId.isBlank()) continue
                    val entry = zip.getEntry("files/$oldId") ?: continue
                    val extension = obj.optString("extension", "bin").ifBlank { "bin" }
                    val kind = obj.optString("kind", DocKind.OTHER)
                    val newId = UUID.randomUUID().toString()
                    val destination = storage.newDocumentFile(extension)
                    try {
                        zip.getInputStream(entry).use { input ->
                            FileOutputStream(destination).use { output ->
                                input.copyTo(output, 64 * 1024)
                            }
                        }
                        if (destination.length() <= 0L) throw InvalidBackupException()
                        val encrypt = obj.optBoolean("encrypted", false)
                        if (encrypt) DocumentCrypto.encryptInPlace(destination)
                        val thumbPath = if (encrypt) null else generateThumbnail(newId, destination, kind)
                        val document = DocumentEntity(
                            id = newId,
                            name = storage.sanitizeFileName(obj.optString("name", "document.$extension")),
                            originalName = obj.optString("originalName", obj.optString("name", "document.$extension")),
                            mimeType = obj.optString("mimeType", "application/octet-stream"),
                            extension = extension,
                            kind = kind,
                            sizeBytes = obj.optLong("sizeBytes", destination.length()),
                            filePath = destination.name,
                            thumbPath = thumbPath,
                            folderId = obj.nullableString("folderId")?.let { folderMap[it] },
                            categoryId = obj.nullableString("categoryId")?.let { categoryMap[it] },
                            tags = obj.optString("tags", ""),
                            notes = obj.nullableString("notes"),
                            textContent = obj.nullableString("textContent"),
                            ocrStatus = obj.nullableString("ocrStatus"),
                            encrypted = encrypt,
                            expiryDate = if (obj.isNull("expiryDate")) null else obj.optLong("expiryDate"),
                            reminderNotifiedAt = null,
                            pageCount = if (obj.isNull("pageCount")) null else obj.optInt("pageCount"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = System.currentTimeMillis()
                        )
                        documents.insert(document)
                        restored++
                    } catch (error: Exception) {
                        destination.delete()
                        storage.thumbnailFile(newId).delete()
                        throw error
                    }
                }
                restored
            }
        } finally {
            tempZip.delete()
        }
    }

    private fun buildManifest(
        folderList: List<FolderEntity>,
        categoryList: List<CategoryEntity>,
        documentList: List<DocumentEntity>
    ): JSONObject {
        val root = JSONObject()
        root.put("format", "digital-docs-backup")
        root.put("version", 1)
        root.put("createdAt", System.currentTimeMillis())

        val folderArray = JSONArray()
        folderList.forEach { folder ->
            folderArray.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                    put("parentId", folder.parentId ?: JSONObject.NULL)
                    put("createdAt", folder.createdAt)
                }
            )
        }
        root.put("folders", folderArray)

        val categoryArray = JSONArray()
        categoryList.forEach { category ->
            categoryArray.put(
                JSONObject().apply {
                    put("id", category.id)
                    put("name", category.name)
                    put("colorHex", category.colorHex)
                    put("presetKey", category.presetKey ?: JSONObject.NULL)
                    put("createdAt", category.createdAt)
                }
            )
        }
        root.put("categories", categoryArray)

        val documentArray = JSONArray()
        documentList.forEach { document ->
            documentArray.put(
                JSONObject().apply {
                    put("id", document.id)
                    put("name", document.name)
                    put("originalName", document.originalName)
                    put("mimeType", document.mimeType)
                    put("extension", document.extension)
                    put("kind", document.kind)
                    put("sizeBytes", document.sizeBytes)
                    put("folderId", document.folderId ?: JSONObject.NULL)
                    put("categoryId", document.categoryId ?: JSONObject.NULL)
                    put("tags", document.tags)
                    put("notes", document.notes ?: JSONObject.NULL)
                    put("textContent", document.textContent ?: JSONObject.NULL)
                    put("ocrStatus", document.ocrStatus ?: JSONObject.NULL)
                    put("encrypted", document.encrypted)
                    put("expiryDate", document.expiryDate ?: JSONObject.NULL)
                    put("pageCount", document.pageCount ?: JSONObject.NULL)
                    put("createdAt", document.createdAt)
                    put("updatedAt", document.updatedAt)
                }
            )
        }
        root.put("documents", documentArray)
        return root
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

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 150_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        return SecretKeySpec(key, "AES")
    }

    private fun readFully(input: InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) throw InvalidBackupException()
            offset += read
        }
    }

    private fun JSONObject.nullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotEmpty() }
    }

    companion object {
        private val MAGIC = "DDMB1".toByteArray(Charsets.US_ASCII)
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
