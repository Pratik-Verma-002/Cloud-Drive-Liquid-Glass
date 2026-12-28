package com.glarry.filemanager.feature.gallery

import android.net.Uri
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.data.drive.DriveAuth
import com.glarry.filemanager.data.drive.DriveConsentRequired
import com.glarry.filemanager.data.drive.DriveReauthRequired
import com.glarry.filemanager.data.drive.DriveSyncStatus
import com.glarry.filemanager.data.drive.toStorageItem
import com.glarry.filemanager.data.local.db.AppDatabase
import com.glarry.filemanager.data.local.db.DriveSyncStateEntity
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

const val TAB_ALL = 0
const val TAB_PHOTOS = 1
const val TAB_VIDEOS = 2
const val TAB_DRIVE = 3

data class DriveTabState(
    val email: String? = null,
    val items: List<StorageItem> = emptyList(),
    val nextToken: String? = null,
    val isLoading: Boolean = false,
    val loaded: Boolean = false,
    val needsReconnect: Boolean = false,
    val error: String? = null,
    val isOnline: Boolean = true,
    val sync: DriveSyncStatus = DriveSyncStatus(),
    val lastSyncedAt: Long = 0L,
    val indexedCount: Int = 0
)

data class GalleryUiState(
    val selectedTab: Int = TAB_ALL,
    val items: List<StorageItem> = emptyList(),
    val isLoading: Boolean = true,
    val localError: String? = null,
    val selectedIds: Set<String> = emptySet(),
    val drive: DriveTabState = DriveTabState(),
    val message: String? = null
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val visibleItems: List<StorageItem> get() = if (selectedTab == TAB_DRIVE) drive.items else items
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as GlarryApp).container
    private val repository = container.repository
    private val trashManager = container.trashManager
    private val syncManager get() = container.driveSyncManager
    private val indexDao get() = AppDatabase.getInstance(getApplication()).driveIndexDao()

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private var allMedia: List<StorageItem> = emptyList()
    private var startedLoading = false
    private var driveJob: Job? = null
    private var indexJob: Job? = null

    init {
        // Cheap: just follows which Drive account is active. No heavy work at construction.
        viewModelScope.launch {
            repository.getActiveDriveAccount().collect { account ->
                val email = account?.email
                if (email != _uiState.value.drive.email) {
                    _uiState.update {
                        it.copy(
                            drive = DriveTabState(
                                email = email,
                                isOnline = _uiState.value.drive.isOnline
                            )
                        )
                    }
                    observeDriveMeta(email)
                    if (email != null && _uiState.value.selectedTab == TAB_DRIVE) loadDrive(reset = true)
                }
            }
        }
        viewModelScope.launch {
            container.networkMonitor.isOnline.collect { online ->
                _uiState.update { s -> s.copy(drive = s.drive.copy(isOnline = online)) }
            }
        }
        viewModelScope.launch {
            syncManager.status.collect { status ->
                _uiState.update { s -> s.copy(drive = s.drive.copy(sync = status)) }
            }
        }
    }

    private fun observeDriveMeta(email: String?) {
        indexJob?.cancel()
        if (email == null) {
            _uiState.update { it.copy(drive = it.drive.copy(lastSyncedAt = 0, indexedCount = 0)) }
            return
        }
        indexJob = viewModelScope.launch {
            combine(
                syncManager.observeState(email),
                syncManager.observeCount(email)
            ) { state: DriveSyncStateEntity?, count: Int -> state to count }
                .collect { (state, count) ->
                    _uiState.update {
                        it.copy(
                            drive = it.drive.copy(
                                lastSyncedAt = state?.lastSyncedAt ?: 0L,
                                indexedCount = count
                            )
                        )
                    }
                }
        }
    }

    /** Called by the screen the first time it is shown. */
    fun ensureLoaded() {
        if (startedLoading) return
        startedLoading = true
        loadLocal()
    }

    fun token(email: String): String? = repository.accountManager.cachedToken(email)

    private fun filterFor(tab: Int): List<StorageItem> = when (tab) {
        TAB_PHOTOS -> allMedia.filter { it.category == FileCategory.IMAGES }
        TAB_VIDEOS -> allMedia.filter { it.category == FileCategory.VIDEOS }
        else -> allMedia
    }

    /** Tab switches are instant: everything is filtered in memory, no re-query. */
    fun setTab(index: Int) {
        if (_uiState.value.selectedTab == index) return
        _uiState.update {
            it.copy(selectedTab = index, selectedIds = emptySet(), items = filterFor(index))
        }
        if (index == TAB_DRIVE && !_uiState.value.drive.loaded) loadDrive(reset = true)
    }

    fun loadLocal() {
        startedLoading = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = allMedia.isEmpty(), localError = null) }
            try {
                val (images, videos) = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val a = async { repository.getMediaByCategory(FileCategory.IMAGES) }
                        val b = async { repository.getMediaByCategory(FileCategory.VIDEOS) }
                        a.await() to b.await()
                    }
                }
                allMedia = (images + videos).sortedByDescending { it.modifiedAt }
                _uiState.update { it.copy(items = filterFor(it.selectedTab), isLoading = false, localError = null) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(isLoading = false, localError = error.message ?: "Could not read local media") }
            }
        }
    }

    fun loadDrive(reset: Boolean = false) {
        val current = _uiState.value.drive
        val email = current.email ?: return
        driveJob?.cancel()
        driveJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    drive = it.drive.copy(
                        isLoading = reset || it.drive.items.isEmpty(),
                        error = null,
                        needsReconnect = false
                    )
                )
            }
            if (current.indexedCount == 0) {
                syncManager.enqueue(email, full = true)
            } else {
                syncManager.syncIfStale(email)
            }

            // Show live media while the very first index is still being built.
            if (current.indexedCount == 0 && current.isOnline) {
                repository.driveProvider.listAllMedia(email).onSuccess { page ->
                    _uiState.update { s ->
                        if (s.drive.items.isEmpty()) {
                            s.copy(
                                drive = s.drive.copy(
                                    items = page.items,
                                    isLoading = false,
                                    loaded = true,
                                    nextToken = page.nextPageToken,
                                    error = null
                                )
                            )
                        } else s
                    }
                }
            }

            indexDao.observeMedia(email)
                .map { rows -> rows.map { it.toStorageItem() } }
                .flowOn(Dispatchers.Default)
                .catch { e ->
                    _uiState.update { s ->
                        s.copy(
                            drive = s.drive.copy(
                                isLoading = false,
                                loaded = true,
                                needsReconnect = e is DriveConsentRequired || e is DriveReauthRequired,
                                error = if (e is DriveConsentRequired) "Reconnect Google Drive to see your photos."
                                else DriveAuth.friendlyMessage(e)
                            )
                        )
                    }
                }.collect { mapped ->
                    _uiState.update { s ->
                        s.copy(
                            drive = s.drive.copy(
                                items = mapped,
                                nextToken = null,
                                isLoading = false,
                                loaded = true,
                                needsReconnect = false,
                                error = null
                            )
                        )
                    }
                }
        }
    }

    /** Manual sync from the Gallery Drive tab; queues offline and runs when online. */
    fun syncDriveNow() {
        val email = _uiState.value.drive.email ?: return
        val full = _uiState.value.drive.indexedCount == 0
        syncManager.enqueue(email, full = full)
        _uiState.update {
            it.copy(
                message = if (it.drive.isOnline) "Syncing Google Drive…"
                else "No internet. Sync will start automatically when you're back online."
            )
        }
    }

    // ---- Selection ------------------------------------------------------------------------

    fun toggleSelect(id: String) = _uiState.update {
        val next = if (id in it.selectedIds) it.selectedIds - id else it.selectedIds + id
        it.copy(selectedIds = next)
    }

    /** Additive selection used by drag-select; never removes an item. */
    fun select(id: String) = _uiState.update {
        if (id in it.selectedIds) it else it.copy(selectedIds = it.selectedIds + id)
    }

    fun selectAll() = _uiState.update { s -> s.copy(selectedIds = s.visibleItems.map { it.id }.toSet()) }

    fun clearSelection() = _uiState.update { it.copy(selectedIds = emptySet()) }

    fun selectedItems(): List<StorageItem> {
        val s = _uiState.value
        return s.items.filter { it.id in s.selectedIds }
    }

    fun deleteSelected() {
        val state = _uiState.value
        val chosen = state.visibleItems.filter { it.id in state.selectedIds }
        if (chosen.isEmpty()) return
        viewModelScope.launch {
            var permanentlyDeleted = 0
            val deletedIds = withContext(Dispatchers.IO) {
                chosen.filter { item ->
                    if (state.selectedTab == TAB_DRIVE) {
                        val email = item.accountId
                        val ok = email != null &&
                            repository.driveProvider.trash(email, item.id.removePrefix("drive_")).isSuccess
                        if (ok) {
                            indexDao.delete(email!!, item.id.removePrefix("drive_"))
                            syncManager.enqueue(email, full = false)
                        }
                        ok
                    } else {
                        if (item.file != null) {
                            trashManager.trash(item).isSuccess
                        } else {
                            val uri = Uri.parse(item.uriString)
                            val trashed = trashManager.trashMediaUri(uri, item.relativePath, item.name).isSuccess
                            if (trashed) true
                            else {
                                val deleted = repository.safProvider.delete(uri).getOrDefault(false)
                                if (deleted) permanentlyDeleted++
                                deleted
                            }
                        }
                    }
                }.map { it.id }.toSet()
            }
            removeItems(deletedIds)
            val failed = chosen.size - deletedIds.size
            val verb = when {
                state.selectedTab == TAB_DRIVE -> "Moved to Drive trash"
                permanentlyDeleted > 0 && permanentlyDeleted == deletedIds.size -> "Deleted permanently"
                else -> "Moved to Trash"
            }
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    message = if (failed == 0) "$verb ${deletedIds.size} item(s)" else "$verb ${deletedIds.size}, $failed failed (check storage permission)"
                )
            }
        }
    }

    /** Called after the viewer deletes something so the grid stays in sync. */
    fun removeItems(ids: Set<String>) {
        if (ids.isEmpty()) return
        allMedia = allMedia.filterNot { it.id in ids }
        _uiState.update { s ->
            s.copy(
                items = s.items.filterNot { it.id in ids },
                drive = s.drive.copy(items = s.drive.items.filterNot { it.id in ids })
            )
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
