package com.glarry.filemanager.domain.operations

import com.glarry.filemanager.domain.model.StorageItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ClipboardAction {
    COPY,
    CUT
}

data class ClipboardState(
    val items: List<StorageItem> = emptyList(),
    val action: ClipboardAction = ClipboardAction.COPY,
    val isActive: Boolean = false
)

object ClipboardManager {
    private val _state = MutableStateFlow(ClipboardState())
    val state: StateFlow<ClipboardState> = _state.asStateFlow()

    fun copy(items: List<StorageItem>) {
        if (items.isNotEmpty()) {
            _state.value = ClipboardState(items = items, action = ClipboardAction.COPY, isActive = true)
        }
    }

    fun cut(items: List<StorageItem>) {
        if (items.isNotEmpty()) {
            _state.value = ClipboardState(items = items, action = ClipboardAction.CUT, isActive = true)
        }
    }

    fun clear() {
        _state.value = ClipboardState()
    }
}
