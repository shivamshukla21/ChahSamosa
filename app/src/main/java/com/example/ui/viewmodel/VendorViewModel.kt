package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ChahSamosaRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.VendorDashboardData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VendorUiState(
    val isLoading: Boolean = false,
    val dashboard: VendorDashboardData? = null,
    val error: ApiResult.Error? = null,
    val actionBanner: String? = null,
    val isMutating: Boolean = false,
)

class VendorViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorUiState())
    val uiState: StateFlow<VendorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.webSocketClient.events.collect { event ->
                if (event.type == "NEW_ORDER_TOKEN" || event.type == "ORDER_STATUS_CHANGED") {
                    _uiState.update {
                        it.copy(actionBanner = "Live Counter Update: Token #${event.tokenCode ?: ""} (${event.status ?: "NEW"})")
                    }
                    refreshDashboard()
                }
            }
        }
    }

    fun refreshDashboard() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val res = repository.fetchVendorDashboard()) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, dashboard = res.data, error = null) }
                    repository.webSocketClient.connect(res.data.vendor.id, "VENDOR")
                }
                is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, error = res) }
            }
        }
    }

    fun advanceOrderStatus(orderId: String, nextStatus: String, tokenCode: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.updateVendorOrderStatus(orderId, nextStatus, tokenCode)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false, actionBanner = "Token moved to $nextStatus") }
                    refreshDashboard()
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun updateStock(itemId: String, delta: Int? = null, setQty: Int? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.updateVendorStock(itemId, delta = delta, setQty = setQty)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false, actionBanner = "Live counter stock updated & synced") }
                    refreshDashboard()
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun announceFreshBatch(itemName: String, qty: Int) {
        val vendorId = _uiState.value.dashboard?.vendor?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.broadcastFreshBatch(vendorId, itemName, qty)) {
                is ApiResult.Success -> _uiState.update { it.copy(isMutating = false, actionBanner = res.data) }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(actionBanner = null) }
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VendorViewModel(repository) as T
    }
}
