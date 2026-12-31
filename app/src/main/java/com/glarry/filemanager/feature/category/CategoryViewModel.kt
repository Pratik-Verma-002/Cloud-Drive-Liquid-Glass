package com.glarry.filemanager.feature.category

import android.net.Uri
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.domain.model.CategoryFilterSpec
import com.glarry.filemanager.domain.model.CategorySpecs
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.usecase.ZipEntryInfo
import com.glarry.filemanager.domain.usecase.ZipInspectorUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class CategorySort(val label: String) { DATE("Newest first"), NAME("Name (A–Z)"), SIZE("Largest first") }

data class ArchivePreview(val item: StorageItem, val entries: List<ZipEntryInfo>, val extracting: Boolean = false)

data class CategoryUiState(
    val category: FileCategory = FileCategory.DOCUMENTS,
    val filters: List<CategoryFilterSpec> = emptyList(),
    val filterKey: String = "all",
    val all: List<StorageItem> = emptyList(),
    val visible: List<StorageItem> = emptyList(),
    val query: String = "",
    val sort: CategorySort = CategorySort.DATE,
    val isLoading: Boolean = true,
    val storageError: String? = null,
    val selectedIds: Set<String> = emptySet(),
    val archive: ArchivePreview? = null,
    val message: String? = null
) {
    val isSelectionMode get() = selectedIds.isNotEmpty()
    val totalSize get() = visible.sumOf { it.size }
}

/** One screen for Audio / Docs / Archives – each with its own filters. */
class CategoryViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as GlarryApp).container
    private val repository = container.repository
    private val trashManager = container.trashManager
    private val zip = ZipInspectorUseCase()
    private val cache = HashMap<FileCategory, List<StorageItem>>()
    private var refreshJob: Job? = null

    private val _uiState = MutableStateFlow(CategoryUiState())
    val uiState: StateFlow<CategoryUiState> = _uiState.asStateFlow()

    fun open(category: FileCategory) {
        val filters = CategorySpecs.filters(category)
        val cached = cache[category]
        _uiState.update {
            CategoryUiState(
                category = category, filters = filters, filterKey = "all",
                all = cached ?: emptyList(), isLoading = cached == null
            )
        }
        if (cached != null) recompute()
        refresh()
    }

    fun refresh() {
        val category = _uiState.value.category
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.all.isEmpty(), storageError = null) }
            try {
                val exts = CategorySpecs.allExtensions(category)
                val items = withContext(Dispatchers.IO) { repository.getFilesByExtensions(exts) }
                cache[category] = items
                if (_uiState.value.category == category) {
                    _uiState.update { it.copy(all = items, isLoading = false, storageError = null) }
                    recompute()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (_uiState.value.category == category) {
                    _uiState.update { it.copy(isLoading = false, storageError = error.message ?: "Storage query failed") }
                }
            }
        }
    }

    fun setFilter(key: String) { _uiState.update { it.copy(filterKey = key, selectedIds = emptySet()) }; recompute() }
    fun setQuery(q: String) { _uiState.update { it.copy(query = q) }; recompute() }
    fun setSort(s: CategorySort) { _uiState.update { it.copy(sort = s) }; recompute() }

    private fun recompute() = _uiState.update { s ->
        val spec = s.filters.firstOrNull { it.key == s.filterKey } ?: s.filters.firstOrNull()
        var list = s.all.filter { spec?.matches(it) ?: true }
        if (s.query.isNotBlank()) list = list.filter { it.name.contains(s.query, ignoreCase = true) }
        list = when (s.sort) {
            CategorySort.DATE -> list.sortedByDescending { it.modifiedAt }
            CategorySort.NAME -> list.sortedBy { it.name.lowercase() }
            CategorySort.SIZE -> list.sortedByDescending { it.size }
        }
        s.copy(visible = list)
    }

    fun countFor(spec: CategoryFilterSpec): Int = _uiState.value.all.count { spec.matches(it) }

    // ---- selection / delete ----
    fun toggle(id: String) = _uiState.update {
        it.copy(selectedIds = if (id in it.selectedIds) it.selectedIds - id else it.selectedIds + id)
    }
    /** Additive selection used by drag-select; never removes an item. */
    fun select(id: String) = _uiState.update {
        if (id in it.selectedIds) it else it.copy(selectedIds = it.selectedIds + id)
    }
    fun selectAll() = _uiState.update { s -> s.copy(selectedIds = s.visible.map { it.id }.toSet()) }
    fun clearSelection() = _uiState.update { it.copy(selectedIds = emptySet()) }
    fun selectedItems(): List<StorageItem> = _uiState.value.let { s -> s.visible.filter { it.id in s.selectedIds } }

    fun delete(items: List<StorageItem>) {
        viewModelScope.launch {
            var permanent = 0
            val ok = withContext(Dispatchers.IO) {
                items.filter { item ->
                    if (item.file != null) {
                        trashManager.trash(item).isSuccess
                    } else {
                        val uri = Uri.parse(item.uriString)
                        val trashed = trashManager.trashMediaUri(uri, item.relativePath, item.name).isSuccess
                        if (trashed) true
                        else {
                            val deleted = repository.safProvider.delete(uri).getOrDefault(false)
                            if (deleted) permanent++
                            deleted
                        }
                    }
                }.map { it.id }.toSet()
            }
            val cat = _uiState.value.category
            cache[cat] = cache[cat].orEmpty().filterNot { it.id in ok }
            _uiState.update { s ->
                s.copy(
                    all = s.all.filterNot { it.id in ok },
                    selectedIds = emptySet(),
                    message = when {
                        ok.size != items.size -> "Handled ${ok.size}, ${items.size - ok.size} failed"
                        permanent > 0 -> "Deleted $permanent permanently; moved ${ok.size - permanent} to Trash"
                        else -> "Moved ${ok.size} file(s) to Trash"
                    }
                )
            }
            recompute()
        }
    }

    fun deleteSelected() = delete(_uiState.value.let { s -> s.visible.filter { it.id in s.selectedIds } })

    // ---- archives ----
    fun inspect(item: StorageItem) {
        if (!item.extension.equals("zip", true)) { FileActions.openItem(getApplication(), item); return }
        viewModelScope.launch {
            try {
                val file = item.file ?: trashManager.resolveBackingFile(Uri.parse(item.uriString), item.relativePath, item.name)
                val entries = if (file != null) {
                    zip.inspectZip(file)
                } else {
                    val stream = getApplication<Application>().contentResolver.openInputStream(Uri.parse(item.uriString))
                        ?: throw IllegalStateException("Could not open archive stream")
                    zip.inspectZipStream(stream)
                }
                _uiState.update { it.copy(archive = ArchivePreview(item, entries)) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(message = "Could not inspect archive: ${error.message ?: "invalid archive"}") }
            }
        }
    }

    fun closeArchive() = _uiState.update { it.copy(archive = null) }

    fun extract(item: StorageItem) {
        viewModelScope.launch {
            _uiState.update { s -> s.copy(archive = s.archive?.copy(extracting = true)) }
            val app = getApplication<Application>()
            var tempCopy: File? = null
            try {
                val src = item.file
                    ?: trashManager.resolveBackingFile(Uri.parse(item.uriString), item.relativePath, item.name)
                    ?: withContext(Dispatchers.IO) {
                        val tmp = File(app.cacheDir, "zip_extract_${System.currentTimeMillis()}.zip")
                        val input = app.contentResolver.openInputStream(Uri.parse(item.uriString))
                            ?: error("Could not read archive")
                        input.use { srcIn -> tmp.outputStream().use { srcIn.copyTo(it) } }
                        tempCopy = tmp
                        tmp
                    }
                val baseParent = if (tempCopy == null) src.parentFile else File(FileActions.downloadsDir(), "Cloud Drive")
                val folderName = item.name.substringBeforeLast('.').ifBlank { "Extracted" }
                var dest = File(baseParent, folderName)
                var suffix = 1
                while (dest.exists()) {
                    dest = File(baseParent, "$folderName ($suffix)")
                    suffix++
                }
                val res = zip.extractZip(src, dest)
                if (res.isSuccess) FileActions.scan(app, listOf(dest.absolutePath))
                _uiState.update {
                    it.copy(
                        archive = null,
                        message = res.fold(
                            { n -> "Extracted $n files to ${dest.name}/" },
                            { e -> "Extract failed: ${e.message}" }
                        )
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update { it.copy(archive = null, message = "Extract failed: ${e.message}") }
            } finally {
                tempCopy?.delete()
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
