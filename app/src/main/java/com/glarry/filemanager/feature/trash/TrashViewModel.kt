package com.glarry.filemanager.feature.trash

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.data.drive.DriveAuth
import com.glarry.filemanager.data.drive.DriveSection
import com.glarry.filemanager.data.local.MediaStoreTrashItem
import com.glarry.filemanager.data.local.MediaTrashRequests
import com.glarry.filemanager.data.local.db.TrashEntity
import com.glarry.filemanager.domain.model.DriveAccount
import com.glarry.filemanager.domain.model.StorageItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrashUiState(
    val selectedTab: Int = 0, // 0: Device, 1: Google Drive
    val mediaTrash: List<MediaStoreTrashItem> = emptyList(),
    val isLoadingMediaTrash: Boolean = false,
    val driveAccounts: List<DriveAccount> = emptyList(),
    val activeDriveAccount: DriveAccount? = null,
    val driveItems: List<StorageItem> = emptyList(),
    val isLoadingDrive: Boolean = false,
    val driveError: String? = null,
    val driveToken: String? = null
)

class TrashViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as GlarryApp).container
    private val manager = container.trashManager
    private val repository = container.repository
    private val driveProvider = repository.driveProvider
    private val syncManager = container.driveSyncManager

    val items: StateFlow<List<TrashEntity>> = manager.items.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    private val _uiState = MutableStateFlow(TrashUiState())
    val uiState: StateFlow<TrashUiState> = _uiState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getDriveAccounts().collect { accounts ->
                _uiState.update { it.copy(driveAccounts = accounts) }
            }
        }
        viewModelScope.launch {
            repository.getActiveDriveAccount().collect { active ->
                val changed = active?.email != _uiState.value.activeDriveAccount?.email
                _uiState.update { it.copy(activeDriveAccount = active) }
                if (changed && _uiState.value.selectedTab == 1) {
                    refreshDriveTrash()
                }
            }
        }
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == 0) refreshMediaStoreTrash() else refreshDriveTrash()
    }

    fun refreshAll() {
        refreshMediaStoreTrash()
        if (_uiState.value.activeDriveAccount != null) {
            refreshDriveTrash()
        }
    }

    fun refreshMediaStoreTrash() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMediaTrash = true) }
            val list = manager.loadMediaStoreTrash()
            _uiState.update { it.copy(mediaTrash = list, isLoadingMediaTrash = false) }
        }
    }

    fun switchDriveAccount(email: String) {
        viewModelScope.launch {
            repository.accountManager.switchAccount(email)
            refreshDriveTrash()
        }
    }

    fun refreshDriveTrash() {
        val email = _uiState.value.activeDriveAccount?.email ?: run {
            _uiState.update { it.copy(driveItems = emptyList(), isLoadingDrive = false, driveError = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDrive = true, driveError = null) }
            val token = runCatching { driveProvider.accessToken(email) }.getOrNull()
            val result = driveProvider.listSection(email, DriveSection.TRASH)
            result.onSuccess { page ->
                _uiState.update {
                    it.copy(
                        driveItems = page.items,
                        driveToken = token ?: repository.accountManager.cachedToken(email),
                        isLoadingDrive = false,
                        driveError = null
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isLoadingDrive = false,
                        driveError = DriveAuth.friendlyMessage(e)
                    )
                }
            }
        }
    }

    fun restore(item: TrashEntity) {
        viewModelScope.launch {
            manager.restore(item)
                .onSuccess { _message.value = "Restored ${item.name}" }
                .onFailure { _message.value = it.message ?: "Could not restore ${item.name}" }
        }
    }

    fun deleteForever(item: TrashEntity) {
        viewModelScope.launch {
            manager.deleteForever(item)
                .onSuccess { _message.value = "Deleted ${item.name} forever" }
                .onFailure { _message.value = it.message ?: "Could not delete ${item.name}" }
        }
    }

    fun restoreMediaItem(item: MediaStoreTrashItem) {
        viewModelScope.launch {
            val ok = MediaTrashRequests.request(getApplication(), item.uri, trashed = false)
            if (ok) {
                _uiState.update { s -> s.copy(mediaTrash = s.mediaTrash.filterNot { it.uri == item.uri }) }
                _message.value = "Restored ${item.name}"
            } else {
                _message.value = "Could not restore ${item.name}"
            }
        }
    }

    fun deleteMediaForever(item: MediaStoreTrashItem) {
        viewModelScope.launch {
            val ok = MediaTrashRequests.request(getApplication(), item.uri, trashed = null, delete = true)
            if (ok) {
                _uiState.update { s -> s.copy(mediaTrash = s.mediaTrash.filterNot { it.uri == item.uri }) }
                _message.value = "Deleted ${item.name} forever"
            } else {
                _message.value = "Could not delete ${item.name}"
            }
        }
    }

    fun restoreDriveItem(item: StorageItem) {
        val email = item.accountId ?: _uiState.value.activeDriveAccount?.email ?: return
        viewModelScope.launch {
            driveProvider.restore(email, item.id.removePrefix("drive_"))
                .onSuccess {
                    syncManager.enqueue(email)
                    _uiState.update { s -> s.copy(driveItems = s.driveItems.filterNot { it.id == item.id }) }
                    _message.value = "Restored ${item.name}"
                }
                .onFailure { e ->
                    _message.value = DriveAuth.friendlyMessage(e)
                }
        }
    }

    fun deleteDriveForever(item: StorageItem) {
        val email = item.accountId ?: _uiState.value.activeDriveAccount?.email ?: return
        viewModelScope.launch {
            driveProvider.deleteForever(email, item.id.removePrefix("drive_"))
                .onSuccess {
                    _uiState.update { s -> s.copy(driveItems = s.driveItems.filterNot { it.id == item.id }) }
                    _message.value = "Deleted ${item.name} forever"
                }
                .onFailure { e ->
                    _message.value = DriveAuth.friendlyMessage(e)
                }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            if (_uiState.value.selectedTab == 0) {
                val count = manager.empty()
                val mediaUris = _uiState.value.mediaTrash.map { it.uri }
                var mediaDeleted = 0
                if (mediaUris.isNotEmpty() && MediaTrashRequests.requestBatch(getApplication(), mediaUris, null, delete = true)) {
                    mediaDeleted = mediaUris.size
                    _uiState.update { it.copy(mediaTrash = emptyList()) }
                }
                _message.value = "Removed ${count + mediaDeleted} items from Device Trash"
            } else {
                val email = _uiState.value.activeDriveAccount?.email ?: return@launch
                val targets = _uiState.value.driveItems
                var deleted = 0
                val removedIds = mutableSetOf<String>()
                for (item in targets) {
                    if (driveProvider.deleteForever(email, item.id.removePrefix("drive_")).isSuccess) {
                        deleted++
                        removedIds.add(item.id)
                    }
                }
                _uiState.update { s -> s.copy(driveItems = s.driveItems.filterNot { it.id in removedIds }) }
                _message.value = if (deleted == targets.size) "Emptied Drive trash ($deleted items)" else "Deleted $deleted of ${targets.size} items"
            }
        }
    }

    fun consumeMessage() { _message.value = null }
}
