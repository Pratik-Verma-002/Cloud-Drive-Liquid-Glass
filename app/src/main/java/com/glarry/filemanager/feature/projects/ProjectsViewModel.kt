package com.glarry.filemanager.feature.projects

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.usecase.DetectProjectsUseCase
import com.glarry.filemanager.domain.usecase.DuplicateGroup
import com.glarry.filemanager.domain.usecase.DuplicateScanPhase
import com.glarry.filemanager.domain.usecase.DuplicateScanProgress
import com.glarry.filemanager.domain.usecase.ProjectInfo
import com.glarry.filemanager.domain.usecase.ScanDuplicatesUseCase
import com.glarry.filemanager.domain.usecase.ZipInspectorUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ProjectsUiState(
    val selectedTab: Int = 0, // 0: Projects, 1: Duplicates
    val projects: List<ProjectInfo> = emptyList(),
    val duplicates: List<DuplicateGroup> = emptyList(),
    val hasScannedDuplicates: Boolean = false,
    val selectedDuplicatePaths: Set<String> = emptySet(),
    val activeCodeFile: File? = null,
    val isLoadingProjects: Boolean = false,
    val isScanningDuplicates: Boolean = false,
    val scanProgress: DuplicateScanProgress? = null,
    val statusMessage: String? = null
) {
    val reclaimableBytes: Long
        get() = duplicates.sumOf { g -> g.size * (g.items.size - 1).coerceAtLeast(0) }
    val selectedBytes: Long
        get() = duplicates.flatMap { it.items }.filter { it.path in selectedDuplicatePaths }.sumOf { it.size }
}

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as GlarryApp).container
    private val repository = container.repository
    private val trashManager = container.trashManager
    private val detectProjectsUseCase = DetectProjectsUseCase()
    private val scanDuplicatesUseCase = ScanDuplicatesUseCase()
    val zipInspectorUseCase = ZipInspectorUseCase()

    private val _uiState = MutableStateFlow(ProjectsUiState())
    val uiState: StateFlow<ProjectsUiState> = _uiState.asStateFlow()

    private var hasLoadedProjects = false
    private var scanJob: Job? = null
    private var projectsJob: Job? = null

    fun loadProjectsIfNeeded() {
        if (!hasLoadedProjects) {
            hasLoadedProjects = true
            loadProjects()
        }
    }

    fun setTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
        if (index == 0 && !hasLoadedProjects) {
            hasLoadedProjects = true
            loadProjects()
        }
    }

    fun loadProjects() {
        projectsJob?.cancel()
        projectsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingProjects = true) }
            try {
                val root = repository.getRootDirectory()
                val candidateRoots = buildList {
                    add(File(root, "AndroidIDEProjects"))
                    add(File(root, "Download"))
                    add(File(root, "Documents"))
                    add(File(root, "Projects"))
                    add(File(root, "Code"))
                    add(root)
                }.filter { it.exists() && it.isDirectory }
                    .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

                val list = detectProjectsUseCase.findProjects(candidateRoots)
                _uiState.update { it.copy(projects = list, isLoadingProjects = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingProjects = false,
                        statusMessage = "Could not scan projects: ${e.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun scanDuplicates() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanningDuplicates = true,
                    selectedDuplicatePaths = emptySet(),
                    scanProgress = DuplicateScanProgress(DuplicateScanPhase.COLLECTING, 0, 0)
                )
            }
            try {
                val roots = buildList {
                    add(repository.getRootDirectory())
                    addAll(repository.getStorageRoots().map { it.second })
                }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
                val dups = scanDuplicatesUseCase.execute(roots) { progress ->
                    _uiState.update { it.copy(scanProgress = progress) }
                }
                _uiState.update {
                    it.copy(
                        duplicates = dups,
                        hasScannedDuplicates = true,
                        isScanningDuplicates = false,
                        scanProgress = null,
                        statusMessage = if (dups.isEmpty()) "No duplicates found" else "Found ${dups.size} duplicate group(s)"
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isScanningDuplicates = false,
                        scanProgress = null,
                        statusMessage = "Scan cancelled"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isScanningDuplicates = false,
                        scanProgress = null,
                        statusMessage = "Scan failed: ${e.message ?: "unknown error"}"
                    )
                }
            }
        }
    }

    fun cancelDuplicateScan() {
        scanJob?.cancel()
        scanJob = null
    }

    fun toggleDuplicateSelection(path: String) {
        _uiState.update { s ->
            val next = if (path in s.selectedDuplicatePaths) s.selectedDuplicatePaths - path
            else s.selectedDuplicatePaths + path
            s.copy(selectedDuplicatePaths = next)
        }
    }

    /** Selects all copies except the newest file in each group. */
    fun autoSelectDuplicatesKeepNewest() {
        val toRemove = mutableSetOf<String>()
        _uiState.value.duplicates.forEach { group ->
            val sorted = group.items.sortedByDescending { it.modifiedAt }
            sorted.drop(1).forEach { toRemove.add(it.path) }
        }
        _uiState.update {
            it.copy(
                selectedDuplicatePaths = toRemove,
                statusMessage = "Selected ${toRemove.size} duplicate copies (kept newest)"
            )
        }
    }

    fun clearDuplicateSelection() {
        _uiState.update { it.copy(selectedDuplicatePaths = emptySet()) }
    }

    fun trashSelectedDuplicates() {
        val paths = _uiState.value.selectedDuplicatePaths
        if (paths.isEmpty()) return
        viewModelScope.launch {
            var trashed = 0
            var failed = 0
            val removed = mutableSetOf<String>()
            for (path in paths) {
                val res = trashManager.trash(File(path))
                if (res.isSuccess) {
                    trashed++
                    removed.add(path)
                } else {
                    failed++
                }
            }
            _uiState.update { s ->
                val remainingGroups = s.duplicates.mapNotNull { group ->
                    val kept = group.items.filterNot { it.path in removed }
                    if (kept.size >= 2) group.copy(items = kept) else null
                }
                s.copy(
                    duplicates = remainingGroups,
                    selectedDuplicatePaths = emptySet(),
                    statusMessage = when {
                        failed == 0 -> "Moved $trashed duplicate(s) to Trash"
                        trashed == 0 -> "Could not delete selected duplicates"
                        else -> "Moved $trashed to Trash, $failed failed"
                    }
                )
            }
        }
    }

    fun viewCodeFile(file: File) {
        _uiState.update { it.copy(activeCodeFile = file) }
    }

    fun closeCodeViewer() {
        _uiState.update { it.copy(activeCodeFile = null) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
