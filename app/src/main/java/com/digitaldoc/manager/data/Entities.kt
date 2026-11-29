package com.digitaldoc.manager.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object DocKind {
    const val PDF = "pdf"
    const val IMAGE = "image"
    const val WORD = "word"
    const val EXCEL = "excel"
    const val TEXT = "text"
    const val OTHER = "other"
}

@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("parentId")]
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val presetKey: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("folderId"), Index("categoryId"), Index("expiryDate"), Index("createdAt")]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val originalName: String,
    val mimeType: String,
    val extension: String,
    val kind: String,
    val sizeBytes: Long,
    val filePath: String,
    val thumbPath: String? = null,
    val folderId: String? = null,
    val categoryId: String? = null,
    val tags: String = "",
    val notes: String? = null,
    val textContent: String? = null,
    val ocrStatus: String? = null,
    val encrypted: Boolean = false,
    val expiryDate: Long? = null,
    val reminderNotifiedAt: Long? = null,
    val pageCount: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class DocumentWithMeta(
    @Embedded val doc: DocumentEntity,
    val folderName: String?,
    val categoryName: String?,
    val categoryColor: String?,
    val categoryPreset: String?
)

data class FolderDocCount(
    val folderId: String?,
    val count: Int
)

data class CategoryWithCount(
    @Embedded val category: CategoryEntity,
    val docCount: Int
)

data class KindStat(
    val kind: String,
    val total: Long,
    val count: Int
)

object Tags {
    private const val SEPARATOR = "\u001F"

    fun encode(tags: List<String>): String = tags
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .joinToString(SEPARATOR)

    fun decode(raw: String?): List<String> = raw
        ?.split(SEPARATOR)
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?: emptyList()
}
