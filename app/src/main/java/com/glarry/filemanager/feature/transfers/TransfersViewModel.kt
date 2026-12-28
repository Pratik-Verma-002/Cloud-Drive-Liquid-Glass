package com.glarry.filemanager.feature.transfers

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.domain.model.TransferJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class TransfersViewModel(application: Application) : AndroidViewModel(application) {

    private val manager = (application as GlarryApp).container.transferManager

    val transfers: StateFlow<List<TransferJob>> = manager.transfers.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    fun retry(id: String) = manager.retry(id)
    fun cancel(id: String) = manager.cancel(id)
    fun remove(id: String) = manager.remove(id)
    fun clearFinished() = manager.clearFinished()
}
