package com.digitaldoc.manager.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getById(id: String): FolderEntity?

    @Query("SELECT COUNT(*) FROM folders")
    fun observeCount(): Flow<Int>

    @Query("SELECT folderId AS folderId, COUNT(*) AS count FROM documents GROUP BY folderId")
    fun observeCounts(): Flow<List<FolderDocCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity)

    @Update
    suspend fun update(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CategoryDao {
    @Query(
        """
        SELECT c.*, (SELECT COUNT(*) FROM documents d WHERE d.categoryId = c.id) AS docCount
        FROM categories c
        ORDER BY c.name COLLATE NOCASE
        """
    )
    fun observeWithCounts(): Flow<List<CategoryWithCount>>

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DocumentDao {
    @Query(
        """
        SELECT d.*, f.name AS folderName, c.name AS categoryName,
               c.colorHex AS categoryColor, c.presetKey AS categoryPreset
        FROM documents d
        LEFT JOIN folders f ON f.id = d.folderId
        LEFT JOIN categories c ON c.id = d.categoryId
        WHERE (:query = ''
            OR d.name LIKE '%' || :query || '%'
            OR IFNULL(d.textContent, '') LIKE '%' || :query || '%'
            OR d.tags LIKE '%' || :query || '%'
            OR IFNULL(d.notes, '') LIKE '%' || :query || '%')
          AND (:categoryId IS NULL OR d.categoryId = :categoryId)
          AND (:folderId IS NULL OR d.folderId = :folderId)
          AND (:kind IS NULL OR d.kind = :kind)
          AND (:tag IS NULL OR d.tags LIKE '%' || :tag || '%')
        ORDER BY
          CASE WHEN :sort = 0 THEN d.createdAt END DESC,
          CASE WHEN :sort = 1 THEN d.createdAt END ASC,
          CASE WHEN :sort = 2 THEN LOWER(d.name) END ASC,
          CASE WHEN :sort = 3 THEN d.sizeBytes END DESC,
          CASE WHEN :sort = 4 AND d.expiryDate IS NULL THEN 1 ELSE 0 END ASC,
          CASE WHEN :sort = 4 THEN d.expiryDate END ASC,
          d.createdAt DESC
        """
    )
    fun observeSearch(
        query: String,
        categoryId: String?,
        folderId: String?,
        kind: String?,
        tag: String?,
        sort: Int
    ): Flow<List<DocumentWithMeta>>

    @Query(
        """
        SELECT d.*, f.name AS folderName, c.name AS categoryName,
               c.colorHex AS categoryColor, c.presetKey AS categoryPreset
        FROM documents d
        LEFT JOIN folders f ON f.id = d.folderId
        LEFT JOIN categories c ON c.id = d.categoryId
        WHERE d.id = :id
        """
    )
    fun observeById(id: String): Flow<DocumentWithMeta?>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    suspend fun getAll(): List<DocumentEntity>

    @Query("SELECT * FROM documents ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DocumentEntity>>

    @Query("SELECT COUNT(*) FROM documents")
    fun observeCount(): Flow<Int>

    @Query("SELECT IFNULL(SUM(sizeBytes), 0) FROM documents")
    fun observeTotalSize(): Flow<Long>

    @Query("SELECT kind AS kind, IFNULL(SUM(sizeBytes), 0) AS total, COUNT(*) AS count FROM documents GROUP BY kind")
    fun observeKindStats(): Flow<List<KindStat>>

    @Query("SELECT COUNT(*) FROM documents WHERE expiryDate IS NOT NULL AND expiryDate <= :until")
    fun observeExpiringCount(until: Long): Flow<Int>

    @Query(
        """
        SELECT * FROM documents
        WHERE expiryDate IS NOT NULL AND expiryDate <= :until
        ORDER BY expiryDate ASC
        LIMIT :limit
        """
    )
    fun observeExpiring(until: Long, limit: Int): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE expiryDate IS NOT NULL ORDER BY expiryDate ASC")
    fun observeWithExpiry(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE expiryDate IS NOT NULL AND expiryDate <= :until AND reminderNotifiedAt IS NULL ORDER BY expiryDate ASC")
    suspend fun getUnnotifiedExpiring(until: Long): List<DocumentEntity>

    @Query("UPDATE documents SET reminderNotifiedAt = :at WHERE id = :id")
    suspend fun markReminded(id: String, at: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: DocumentEntity)

    @Update
    suspend fun update(document: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM documents WHERE categoryId = :categoryId")
    suspend fun countInCategory(categoryId: String): Int

    @Query("SELECT COUNT(*) FROM documents WHERE folderId = :folderId")
    suspend fun countInFolder(folderId: String): Int
}
