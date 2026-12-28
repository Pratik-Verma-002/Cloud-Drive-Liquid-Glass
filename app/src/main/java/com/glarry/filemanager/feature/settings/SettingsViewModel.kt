package com.glarry.filemanager.feature.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.core.preferences.AppPreferences
import com.glarry.filemanager.data.drive.OfflinePreviews
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val cacheSizeBytes: Long = 0L,
    val showHiddenFiles: Boolean = false,
    val offlinePreviews: Boolean = false,
    val isClearingCache: Boolean = false,
    val statusMessage: String? = null
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(
            offlinePreviews = OfflinePreviews.enabled(application),
            showHiddenFiles = AppPreferences.showHiddenFiles.value
        )
        computeCacheSize()
    }

    fun setShowHiddenFiles(show: Boolean) {
        AppPreferences.setShowHiddenFiles(show)
        _uiState.value = _uiState.value.copy(showHiddenFiles = show)
    }

    fun setOfflinePreviews(enabled: Boolean) {
        val app = getApplication<GlarryApp>()
        OfflinePreviews.setEnabled(app, enabled)
        _uiState.value = _uiState.value.copy(offlinePreviews = enabled)
        if (enabled) viewModelScope.launch(Dispatchers.IO) {
            app.container.repository.getDriveAccounts().first().forEach { OfflinePreviews.schedule(app, it.email) }
        }
    }

    fun computeCacheSize() {
        viewModelScope.launch {
            val size = withContext(Dispatchers.IO) {
                val cacheDir = getApplication<Application>().cacheDir
                cacheDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
            }
            _uiState.value = _uiState.value.copy(cacheSizeBytes = size)
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearCache() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isClearingCache = true)
            withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                Coil.imageLoader(app).memoryCache?.clear()
                runCatching { Coil.imageLoader(app).diskCache?.clear() }
                runCatching { OfflinePreviews.loader(app).diskCache?.clear() }
                runCatching { OfflinePreviews.loader(app).memoryCache?.clear() }
                val cacheDir = app.cacheDir
                cacheDir.listFiles()?.forEach { child ->
                    if (child.name != "image_cache" && child.name != "drive_previews") {
                        child.deleteRecursively()
                    }
                }
            }
            _uiState.value = _uiState.value.copy(
                isClearingCache = false,
                cacheSizeBytes = 0L,
                statusMessage = "Cache cleared successfully"
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }
}
