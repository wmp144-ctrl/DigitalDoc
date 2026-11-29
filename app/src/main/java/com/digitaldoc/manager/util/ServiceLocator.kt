package com.digitaldoc.manager.util

import android.content.Context
import com.digitaldoc.manager.data.AppDatabase
import com.digitaldoc.manager.data.DocumentRepository

object ServiceLocator {
    @Volatile
    private var initialized = false

    lateinit var settings: SettingsStore
        private set
    lateinit var security: SecurityManager
        private set
    lateinit var storage: FileStorage
        private set
    lateinit var db: AppDatabase
        private set
    lateinit var repository: DocumentRepository
        private set
    lateinit var backupManager: BackupManager
        private set

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            settings = SettingsStore(appContext)
            security = SecurityManager(appContext)
            storage = FileStorage(appContext)
            db = AppDatabase.build(appContext)
            repository = DocumentRepository(appContext, db, storage, settings)
            backupManager = BackupManager(appContext, db, storage)
            initialized = true
        }
    }
}
