package com.digitaldoc.manager.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digitaldoc.manager.R
import com.digitaldoc.manager.data.DocKind
import com.digitaldoc.manager.data.DocumentEntity
import com.digitaldoc.manager.util.BackupPasswordRequiredException
import com.digitaldoc.manager.util.BackupWrongPasswordException
import com.digitaldoc.manager.util.DocumentActions
import com.digitaldoc.manager.util.Formats
import com.digitaldoc.manager.util.InvalidBackupException
import com.digitaldoc.manager.util.PdfUtils
import com.digitaldoc.manager.util.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class DocumentFilters(
    val query: String = "",
    val categoryId: String? = null,
    val kind: String? = null,
    val sort: Int = 0,
    val folderId: String? = null,
    val tag: String? = null
)

class DashboardViewModel : ViewModel() {
    private val documents = ServiceLocator.db.documentDao()
    private val folders = ServiceLocator.db.folderDao()
    private val repository = ServiceLocator.repository
    private val soonThreshold = Formats.todayStartUtc() + 30L * 86_400_000L

    val documentCount = documents.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val totalSize = documents.observeTotalSize()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)
    val folderCount = folders.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val expiringCount = documents.observeExpiringCount(soonThreshold)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val recent = documents.observeRecent(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val expiring = documents.observeExpiring(soonThreshold, 5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val kindStats = documents.observeKindStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val importing = MutableStateFlow(false)
    val messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty() || importing.value) return
        viewModelScope.launch {
            importing.value = true
            var success = 0
            var lastError: Exception? = null
            uris.forEach { uri ->
                try {
                    repository.importUri(uri, null, false)
                    success++
                } catch (error: Exception) {
                    lastError = error
                }
            }
            importing.value = false
            if (success > 0) {
                messages.tryEmit(UiMessage(R.string.files_imported_summary, listOf(success, uris.size)))
            } else {
                messages.tryEmit(UiMessage(importErrorMessageRes(lastError ?: Exception())))
            }
        }
    }
}

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DocumentsViewModel(initialFolderId: String? = null) : ViewModel() {
    private val repository = ServiceLocator.repository
    private val documents = ServiceLocator.db.documentDao()
    private val categoryDao = ServiceLocator.db.categoryDao()
    private val folderDao = ServiceLocator.db.folderDao()

    private val _filters = MutableStateFlow(DocumentFilters(folderId = initialFolderId))
    val filters: StateFlow<DocumentFilters> = _filters

    val items = _filters
        .debounce(180)
        .flatMapLatest { filter ->
            documents.observeSearch(
                query = filter.query.trim(),
                categoryId = filter.categoryId,
                folderId = filter.folderId,
                kind = filter.kind,
                tag = filter.tag,
                sort = filter.sort
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories = categoryDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val folders = folderDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val importing = MutableStateFlow(false)
    val messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 6)

    fun setQuery(value: String) = update { it.copy(query = value) }
    fun setCategory(value: String?) = update { it.copy(categoryId = value) }
    fun setKind(value: String?) = update { it.copy(kind = value) }
    fun setSort(value: Int) = update { it.copy(sort = value) }
    fun setFolder(value: String?) = update { it.copy(folderId = value) }
    fun setTag(value: String?) = update { it.copy(tag = value) }
    fun clearFilters(keepFolder: Boolean = true) = update {
        DocumentFilters(folderId = if (keepFolder) it.folderId else null, sort = it.sort)
    }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty() || importing.value) return
        val folderId = _filters.value.folderId
        viewModelScope.launch {
            importing.value = true
            var success = 0
            var lastError: Exception? = null
            uris.forEach { uri ->
                try {
                    repository.importUri(uri, folderId, false)
                    success++
                } catch (error: Exception) {
                    lastError = error
                }
            }
            importing.value = false
            if (success > 0) {
                messages.tryEmit(UiMessage(R.string.files_imported_summary, listOf(success, uris.size)))
            } else {
                messages.tryEmit(UiMessage(importErrorMessageRes(lastError ?: Exception())))
            }
        }
    }

    fun delete(documentId: String) {
        viewModelScope.launch {
            try {
                repository.deleteDocument(documentId)
                messages.tryEmit(UiMessage(R.string.doc_deleted))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }

    private fun update(transform: (DocumentFilters) -> DocumentFilters) {
        _filters.value = transform(_filters.value)
    }

    companion object {
        const val SORT_NEWEST = 0
        const val SORT_OLDEST = 1
        const val SORT_NAME = 2
        const val SORT_SIZE = 3
        const val SORT_EXPIRY = 4
    }
}

class DocumentDetailViewModel(private val documentId: String) : ViewModel() {
    private val repository = ServiceLocator.repository
    private val documents = ServiceLocator.db.documentDao()
    private val storage = ServiceLocator.storage

    val document = documents.observeById(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val categories = ServiceLocator.db.categoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val folders = ServiceLocator.db.folderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val busyMessage = MutableStateFlow<Int?>(null)
    val ocrProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 6)
    val deleted = MutableStateFlow(false)
    val previewImage = MutableStateFlow<File?>(null)
    val previewPages = MutableStateFlow<List<File>>(emptyList())
    val previewLoading = MutableStateFlow(false)

    private var previewKey: String? = null
    private var previewJob: Job? = null

    init {
        viewModelScope.launch {
            document.collect { item ->
                val doc = item?.doc ?: return@collect
                val key = "${doc.id}-${doc.encrypted}-${doc.filePath}-${doc.kind}"
                if (key != previewKey) {
                    previewKey = key
                    preparePreview(doc)
                }
            }
        }
    }

    private fun preparePreview(document: DocumentEntity) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            previewLoading.value = true
            try {
                when (document.kind) {
                    DocKind.IMAGE -> {
                        previewImage.value = withContext(Dispatchers.IO) {
                            repository.materialize(document)
                        }
                    }
                    DocKind.PDF -> {
                        val file = withContext(Dispatchers.IO) { repository.materialize(document) }
                        val pages = withContext(Dispatchers.IO) {
                            PdfUtils.renderPagesForPreview(file, document.id, storage.pdfCacheDir)
                        }
                        previewPages.value = pages
                    }
                }
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.preview_unavailable))
            } finally {
                previewLoading.value = false
            }
        }
    }

    fun save(
        name: String,
        categoryId: String?,
        folderId: String?,
        tagsText: String,
        notes: String,
        expiryDate: Long?,
        encrypted: Boolean
    ) {
        val current = document.value?.doc ?: return
        if (busyMessage.value != null) return
        viewModelScope.launch {
            busyMessage.value = R.string.saving
            try {
                val tags = tagsText
                    .split(',', '،')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val updated = repository.updateDocument(
                    id = documentId,
                    name = name,
                    categoryId = categoryId,
                    folderId = folderId,
                    tags = tags,
                    notes = notes,
                    expiryDate = expiryDate,
                    makeEncrypted = encrypted
                )
                val message = when {
                    updated.encrypted && !current.encrypted -> R.string.encryption_done
                    !updated.encrypted && current.encrypted -> R.string.decryption_done
                    else -> R.string.changes_saved
                }
                messages.tryEmit(UiMessage(message))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            } finally {
                busyMessage.value = null
            }
        }
    }

    fun runOcr() {
        val current = document.value?.doc ?: return
        if (current.kind != DocKind.PDF && current.kind != DocKind.IMAGE) return
        if (busyMessage.value != null) return
        viewModelScope.launch {
            busyMessage.value = R.string.ocr_running
            ocrProgress.value = null
            try {
                repository.runOcr(documentId) { done, total ->
                    ocrProgress.value = done to total
                }
                messages.tryEmit(UiMessage(R.string.ocr_done))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            } finally {
                busyMessage.value = null
                ocrProgress.value = null
            }
        }
    }

    fun delete() {
        viewModelScope.launch {
            try {
                repository.deleteDocument(documentId)
                deleted.value = true
                messages.tryEmit(UiMessage(R.string.doc_deleted))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }

    fun share(context: Context) {
        val doc = document.value?.doc ?: return
        viewModelScope.launch {
            val ok = runCatching {
                val file = withContext(Dispatchers.IO) { repository.materialize(doc) }
                val shareFile = withContext(Dispatchers.IO) {
                    storage.prepareShareFile(file, doc.name)
                }
                DocumentActions.share(context, shareFile, doc)
            }.getOrDefault(false)
            if (!ok) messages.tryEmit(UiMessage(R.string.share_failed))
        }
    }

    fun openWith(context: Context) {
        val doc = document.value?.doc ?: return
        viewModelScope.launch {
            val ok = runCatching {
                val file = withContext(Dispatchers.IO) { repository.materialize(doc) }
                val shareFile = withContext(Dispatchers.IO) {
                    storage.prepareShareFile(file, doc.name)
                }
                DocumentActions.openWith(context, shareFile, doc)
            }.getOrDefault(false)
            if (!ok) messages.tryEmit(UiMessage(R.string.no_app_found))
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            try {
                repository.exportToUri(documentId, uri)
                messages.tryEmit(UiMessage(R.string.export_done))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.export_failed))
            }
        }
    }
}

class FoldersViewModel : ViewModel() {
    private val folderDao = ServiceLocator.db.folderDao()
    private val categoryDao = ServiceLocator.db.categoryDao()
    private val documents = ServiceLocator.db.documentDao()

    val folders = folderDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val folderCounts = folderDao.observeCounts()
        .map { counts ->
            counts.mapNotNull { item ->
                item.folderId?.let { it to item.count }
            }.toMap()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    val categories = categoryDao.observeWithCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 6)

    fun createFolder(name: String, parentId: String?) {
        viewModelScope.launch {
            try {
                folderDao.insert(
                    com.digitaldoc.manager.data.FolderEntity(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        parentId = parentId
                    )
                )
                messages.tryEmit(UiMessage(R.string.folder_created))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }

    fun renameFolder(folderId: String, name: String) {
        viewModelScope.launch {
            try {
                val folder = folderDao.getById(folderId) ?: return@launch
                folderDao.update(folder.copy(name = name))
                messages.tryEmit(UiMessage(R.string.folder_created))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            try {
                folderDao.deleteById(folderId)
                messages.tryEmit(UiMessage(R.string.folder_deleted))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }

    fun createCategory(name: String, colorHex: String) {
        viewModelScope.launch {
            try {
                categoryDao.insert(
                    com.digitaldoc.manager.data.CategoryEntity(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        colorHex = colorHex
                    )
                )
                messages.tryEmit(UiMessage(R.string.category_created))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }

    fun updateCategory(categoryId: String, name: String, colorHex: String) {
        viewModelScope.launch {
            try {
                val category = categoryDao.getById(categoryId) ?: return@launch
                categoryDao.update(category.copy(name = name, colorHex = colorHex))
                messages.tryEmit(UiMessage(R.string.category_updated))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            try {
                categoryDao.deleteById(categoryId)
                messages.tryEmit(UiMessage(R.string.category_deleted))
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.error_generic))
            }
        }
    }
}

class RemindersViewModel : ViewModel() {
    private val settings = ServiceLocator.settings
    val documents = ServiceLocator.db.documentDao().observeWithExpiry()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val notificationsEnabled = settings.notificationsEnabled
    val reminderDays = settings.reminderDays

    fun setNotificationsEnabled(enabled: Boolean) = settings.setNotificationsEnabled(enabled)
    fun setReminderDays(days: Int) = settings.setReminderDays(days)
}

class ScannerViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val storage = ServiceLocator.storage
    private val pagesDirectory = File(storage.tempDir, "scan-pages").apply { mkdirs() }
    private val mutex = Mutex()

    private val _pages = MutableStateFlow<List<File>>(emptyList())
    val pages: StateFlow<List<File>> = _pages
    val saving = MutableStateFlow(false)
    val progress = MutableStateFlow<Pair<Int, Int>?>(null)
    val savedDocumentId = MutableStateFlow<String?>(null)
    val messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)

    fun addPage(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                val file = File(
                    pagesDirectory,
                    "page-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}.jpg"
                )
                try {
                    FileOutputStream(file).use { output ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
                    }
                    _pages.update { it + file }
                } catch (_: Exception) {
                    file.delete()
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    fun removePage(file: File) {
        _pages.update { it - file }
        file.delete()
    }

    fun save(name: String, folderId: String?, runOcr: Boolean) {
        val current = _pages.value
        if (current.isEmpty() || saving.value) return
        viewModelScope.launch {
            saving.value = true
            progress.value = null
            try {
                repository.createScan(current, name, folderId, runOcr) { done, total ->
                    progress.value = done to total
                }.also { document ->
                    current.forEach { it.delete() }
                    _pages.value = emptyList()
                    savedDocumentId.value = document.id
                }
            } catch (_: Exception) {
                messages.tryEmit(UiMessage(R.string.scan_failed))
            } finally {
                saving.value = false
                progress.value = null
            }
        }
    }

    fun consumeSaved() {
        savedDocumentId.value = null
    }

    fun clear() {
        _pages.value.forEach { it.delete() }
        _pages.value = emptyList()
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { pagesDirectory.deleteRecursively() }
    }
}

class SettingsViewModel : ViewModel() {
    private val settings = ServiceLocator.settings
    private val security = ServiceLocator.security
    private val backupManager = ServiceLocator.backupManager
    private val storage = ServiceLocator.storage
    private val documents = ServiceLocator.db.documentDao()

    val theme = settings.theme
    val ocrLanguage = settings.ocrLanguage
    val notificationsEnabled = settings.notificationsEnabled
    val reminderDays = settings.reminderDays
    val storageBytes = documents.observeTotalSize()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)
    val documentCount = documents.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val busyMessage = MutableStateFlow<Int?>(null)
    val messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)

    fun setTheme(value: String) = settings.setTheme(value)
    fun setLanguage(tag: String) = settings.setLanguage(tag)
    fun setOcrLanguage(value: String) = settings.setOcrLanguage(value)
    fun setNotifications(enabled: Boolean) = settings.setNotificationsEnabled(enabled)
    fun setReminderDays(days: Int) = settings.setReminderDays(days)

    fun isLockEnabled(): Boolean = security.isLockEnabled
    fun isBiometricEnabled(): Boolean = security.biometricEnabled
    fun canUseBiometrics(context: Context): Boolean = security.canUseBiometrics(context)

    fun setPin(pin: String) {
        security.setPin(pin)
        messages.tryEmit(UiMessage(R.string.pin_set))
    }

    fun disableLock(pin: String) {
        if (security.verifyPin(pin)) {
            security.disableLock()
            messages.tryEmit(UiMessage(R.string.pin_removed))
        } else {
            messages.tryEmit(UiMessage(R.string.pin_wrong))
        }
    }

    fun verifyPin(pin: String): Boolean = security.verifyPin(pin)
    fun setBiometric(enabled: Boolean) {
        security.biometricEnabled = enabled
    }

    fun clearCache() {
        storage.clearTemporaryFiles()
        messages.tryEmit(UiMessage(R.string.cache_cleared))
    }

    fun createBackup(uri: Uri, password: String?) {
        if (busyMessage.value != null) return
        viewModelScope.launch {
            busyMessage.value = R.string.backup_started
            val result = runCatching { backupManager.createBackup(uri, password) }
            busyMessage.value = null
            result
                .onSuccess { messages.tryEmit(UiMessage(R.string.backup_done)) }
                .onFailure { messages.tryEmit(UiMessage(R.string.backup_failed)) }
        }
    }

    fun restore(uri: Uri, password: String?) {
        if (busyMessage.value != null) return
        viewModelScope.launch {
            busyMessage.value = R.string.restore_started
            val result = runCatching { backupManager.restore(uri, password) }
            busyMessage.value = null
            result
                .onSuccess { count ->
                    messages.tryEmit(UiMessage(R.string.restore_done, listOf(count)))
                }
                .onFailure { error ->
                    val message = when (error) {
                        is BackupPasswordRequiredException -> R.string.backup_password_required
                        is BackupWrongPasswordException -> R.string.wrong_password
                        is InvalidBackupException -> R.string.invalid_backup
                        else -> R.string.restore_failed
                    }
                    messages.tryEmit(UiMessage(message))
                }
        }
    }
}
