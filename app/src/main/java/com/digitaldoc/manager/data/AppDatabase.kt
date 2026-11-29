package com.digitaldoc.manager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

@Database(
    entities = [FolderEntity::class, CategoryEntity::class, DocumentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun folderDao(): FolderDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        private val PRESET_CATEGORIES = listOf(
            Triple("contracts", "#6366F1", "Contracts"),
            Triple("invoices", "#F59E0B", "Invoices"),
            Triple("ids", "#10B981", "Identity documents"),
            Triple("reports", "#0EA5E9", "Reports"),
            Triple("medical", "#EF4444", "Medical"),
            Triple("other", "#94A3B8", "Other")
        )

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "digital-docs.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        val now = System.currentTimeMillis()
                        PRESET_CATEGORIES.forEach { (key, color, fallbackName) ->
                            db.execSQL(
                                "INSERT INTO categories (id, name, colorHex, presetKey, createdAt) VALUES (?, ?, ?, ?, ?)",
                                arrayOf(UUID.randomUUID().toString(), fallbackName, color, key, now)
                            )
                        }
                    }
                })
                .build()
    }
}
