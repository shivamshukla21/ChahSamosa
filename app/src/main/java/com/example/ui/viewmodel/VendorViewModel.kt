package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ChahSamosaRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.PincodeValidationInfo
import com.example.domain.model.VendorDashboardData
import com.example.domain.model.VendorHistoryData
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SoundboxAnnouncement(
    val id: Long = System.currentTimeMillis(),
    val tokenCode: String,
    val amountPaise: Int = 0,
)

data class VendorUiState(
    val isLoading: Boolean = false,
    val dashboard: VendorDashboardData? = null,
    val error: ApiResult.Error? = null,
    val actionBanner: String? = null,
    val soundboxAnnouncement: SoundboxAnnouncement? = null,
    val isMutating: Boolean = false,
    val bannerUploading: Boolean = false,
    val pincodeBusy: Boolean = false,
    val pincodeValidation: PincodeValidationInfo? = null,
    val pincodeError: String? = null,
    val kycBusy: Boolean = false,
    val kycAadhaarOtpSent: Boolean = false,
    val kycMessage: String? = null,
    val kycError: String? = null,
    val historyLoading: Boolean = false,
    val historyData: VendorHistoryData? = null,
    val historyError: String? = null,
)

class VendorViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorUiState())
    val uiState: StateFlow<VendorUiState> = _uiState.asStateFlow()

    val configuredBaseUrl: String get() = repository.configuredBaseUrl

    private var dashboardJob: Job? = null
    private var dashboardFetchedUserId: String = ""
    private var dashboardFetchedAtMs: Long = 0L
    private var historyJob: Job? = null
    private var historyFetchedDate: String = ""
    private var historyFetchedAtMs: Long = 0L

    init {
        viewModelScope.launch {
            repository.webSocketClient.events.collect { event ->
                if (event.type == "NEW_ORDER_TOKEN" || event.type == "ORDER_STATUS_CHANGED") {
                    val code = event.tokenCode.orEmpty()
                    val speech = if (event.type == "NEW_ORDER_TOKEN" && code.isNotBlank()) {
                        SoundboxAnnouncement(
                            tokenCode = code,
                            amountPaise = event.paidPaise ?: event.grossPaise ?: 0,
                        )
                    } else null
                    _uiState.update {
                        it.copy(
                            actionBanner = "Live Counter Update: Order #$code (${event.status ?: "NEW"})",
                            soundboxAnnouncement = speech ?: it.soundboxAnnouncement,
                        )
                    }
                    refreshDashboard(forceRefresh = true)
                }
            }
        }
    }

    fun refreshDashboard(forceRefresh: Boolean = true, userId: String? = null) {
        val now = System.currentTimeMillis()
        val sameUser = userId == null || userId == dashboardFetchedUserId
        if (
            !forceRefresh &&
            sameUser &&
            _uiState.value.dashboard != null &&
            (now - dashboardFetchedAtMs) < DASHBOARD_TTL_MS
        ) {
            return
        }
        if (dashboardJob?.isActive == true && !forceRefresh) return
        dashboardJob?.cancel()
        dashboardJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val res = repository.fetchVendorDashboard()) {
                is ApiResult.Success -> {
                    if (userId != null) dashboardFetchedUserId = userId
                    dashboardFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(isLoading = false, dashboard = res.data, error = null) }
                    repository.webSocketClient.connect(res.data.vendor.id, "VENDOR")
                }
                is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, error = res) }
            }
        }
    }

    fun loadHistory(date: String? = null, forceRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        val key = date.orEmpty()
        if (
            !forceRefresh &&
            key == historyFetchedDate &&
            _uiState.value.historyData != null &&
            (now - historyFetchedAtMs) < DASHBOARD_TTL_MS
        ) {
            return
        }
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            _uiState.update { it.copy(historyLoading = true, historyError = null) }
            when (val res = repository.fetchVendorHistory(date = date)) {
                is ApiResult.Success -> {
                    historyFetchedDate = res.data.selectedDate
                    historyFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(historyLoading = false, historyData = res.data, historyError = null) }
                }
                is ApiResult.Error -> _uiState.update { it.copy(historyLoading = false, historyError = res.detail) }
            }
        }
    }

    fun clearSessionState() {
        dashboardJob?.cancel()
        historyJob?.cancel()
        dashboardFetchedUserId = ""
        dashboardFetchedAtMs = 0L
        historyFetchedDate = ""
        historyFetchedAtMs = 0L
        _uiState.value = VendorUiState()
    }

    fun validatePincode(pincode: String, zoneId: String) {
        val clean = pincode.filter(Char::isDigit).take(6)
        if (clean.length != 6) {
            _uiState.update { it.copy(pincodeError = "Enter a valid 6-digit Delhi NCR pincode.", pincodeValidation = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(pincodeBusy = true, pincodeError = null) }
            when (val res = repository.validateNcrPincode(clean, zoneId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(pincodeBusy = false, pincodeValidation = res.data, pincodeError = null)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(pincodeBusy = false, pincodeValidation = null, pincodeError = res.detail)
                }
            }
        }
    }

    fun clearPincodeValidation() {
        _uiState.update { it.copy(pincodeValidation = null, pincodeError = null) }
    }

    fun advanceOrderStatus(orderId: String, nextStatus: String, tokenCode: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.updateVendorOrderStatus(orderId, nextStatus, tokenCode)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false, actionBanner = "Token moved to $nextStatus") }
                    refreshDashboard(forceRefresh = true)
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
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun createTapriProfile(
        name: String,
        specialty: String,
        address: String,
        zoneId: String,
        pincode: String,
        lat: Double,
        lng: Double,
        payoutVpa: String,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (
                val res = repository.createVendorProfile(
                    name = name,
                    specialty = specialty,
                    address = address,
                    zoneId = zoneId,
                    pincode = pincode,
                    lat = lat,
                    lng = lng,
                    payoutVpa = payoutVpa,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pincodeValidation = null,
                            actionBanner = "Tapri counter launched in Delhi NCR! Add your menu items now.",
                        )
                    }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun updateTapriProfile(
        name: String,
        specialty: String,
        address: String,
        zoneId: String,
        pincode: String,
        lat: Double,
        lng: Double,
        payoutVpa: String,
        isOpen: Boolean,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (
                val res = repository.updateVendorProfile(
                    name = name,
                    specialty = specialty,
                    address = address,
                    zoneId = zoneId,
                    pincode = pincode,
                    lat = lat,
                    lng = lng,
                    payoutVpa = payoutVpa,
                    isOpen = isOpen,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pincodeValidation = null,
                            actionBanner = "Tapri profile & map pin updated!",
                        )
                    }
                    onSaved()
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun toggleAcceptingOrders(isOpen: Boolean) {
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isMutating = true,
                    error = null,
                    dashboard = state.dashboard?.copy(vendor = state.dashboard.vendor.copy(isOpen = isOpen)),
                )
            }
            when (val res = repository.toggleVendorOpenStatus(isOpen)) {
                is ApiResult.Success -> {
                    val msg = if (res.data) "Counter OPEN — now accepting orders!" else "On Break — incoming orders paused."
                    _uiState.update { it.copy(isMutating = false, actionBanner = msg) }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isMutating = false,
                            error = res,
                            dashboard = state.dashboard?.copy(vendor = state.dashboard.vendor.copy(isOpen = !isOpen)),
                        )
                    }
                }
            }
        }
    }

    fun uploadFoodBanner(mimeType: String, imageBase64: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(bannerUploading = true, error = null) }
            when (val res = repository.uploadVendorBanner(mimeType, imageBase64)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            bannerUploading = false,
                            actionBanner = "Food banner photo updated! Customers will see it live.",
                            dashboard = state.dashboard?.copy(
                                vendor = state.dashboard.vendor.copy(bannerUpdatedAt = res.data),
                            ),
                        )
                    }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(bannerUploading = false, error = res) }
            }
        }
    }

    fun dailyToggleMenu(
        mode: String,
        itemId: String? = null,
        isAvailableToday: Boolean? = null,
        resetStockToDefault: Boolean = false,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (
                val res = repository.dailyToggleVendorMenu(
                    mode = mode,
                    itemId = itemId,
                    isAvailableToday = isAvailableToday,
                    resetStockToDefault = resetStockToDefault,
                )
            ) {
                is ApiResult.Success -> {
                    val label = when (mode) {
                        "OPEN_ALL" -> "All saved items opened for today with daily stock!"
                        "CLOSE_ALL" -> "All items paused for today (saved safely in master menu)."
                        else -> if (isAvailableToday == true) "Item opened for today's menu." else "Item paused for today."
                    }
                    _uiState.update { it.copy(isMutating = false, actionBanner = label) }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun addMenuItem(
        name: String,
        category: String,
        description: String,
        priceRupees: Int,
        stockQty: Int,
        isCombo: Boolean,
        comboSavingsRupees: Int = 0,
        defaultDailyQty: Int = stockQty.coerceAtLeast(1),
        isAvailableToday: Boolean = true,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (
                val res = repository.createVendorMenuItem(
                    name = name,
                    category = category,
                    description = description,
                    pricePaise = priceRupees * 100,
                    stockQty = stockQty,
                    isCombo = isCombo,
                    comboSavingsPaise = comboSavingsRupees * 100,
                    defaultDailyQty = defaultDailyQty,
                    isAvailableToday = isAvailableToday,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false, actionBanner = "Saved \"$name\" to Daily Master Menu!") }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun updateMenuItem(
        itemId: String,
        name: String,
        category: String,
        description: String,
        priceRupees: Int,
        stockQty: Int,
        isCombo: Boolean,
        comboSavingsRupees: Int = 0,
        defaultDailyQty: Int = stockQty.coerceAtLeast(1),
        isAvailableToday: Boolean = true,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (
                val res = repository.updateVendorMenuItem(
                    itemId = itemId,
                    name = name,
                    category = category,
                    description = description,
                    pricePaise = priceRupees * 100,
                    stockQty = stockQty,
                    isCombo = isCombo,
                    comboSavingsPaise = comboSavingsRupees * 100,
                    defaultDailyQty = defaultDailyQty,
                    isAvailableToday = isAvailableToday,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false, actionBanner = "Updated \"$name\" on menu.") }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun deleteMenuItem(itemId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.deleteVendorMenuItem(itemId)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false, actionBanner = "Menu item removed.") }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isMutating = false, error = res) }
            }
        }
    }

    fun verifyPan(pan: String, legalName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(kycBusy = true, kycError = null, kycMessage = null) }
            when (val res = repository.verifyVendorPan(pan, legalName)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            kycBusy = false,
                            kycMessage = "PAN (${res.data.first}) verified! e-KYC status: ${res.data.second}",
                            kycError = null,
                        )
                    }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
            }
        }
    }

    fun sendAadhaarOtp(aadhaarNumber: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(kycBusy = true, kycError = null, kycMessage = null) }
            when (val res = repository.sendVendorAadhaarOtp(aadhaarNumber)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(kycBusy = false, kycAadhaarOtpSent = true, kycMessage = res.data, kycError = null)
                }
                is ApiResult.Error -> _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
            }
        }
    }

    fun verifyAadhaarOtp(otp: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(kycBusy = true, kycError = null, kycMessage = null) }
            when (val res = repository.verifyVendorAadhaarOtp(otp)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            kycBusy = false,
                            kycAadhaarOtpSent = false,
                            kycMessage = "Aadhaar OTP verified! Automated e-KYC status: ${res.data}",
                            kycError = null,
                        )
                    }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
            }
        }
    }

    fun saveKycPayout(
        payoutVpa: String,
        bankIfsc: String?,
        bankAccountNumber: String?,
        fssaiNumber: String?,
        razorpayAccountId: String? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(kycBusy = true, kycError = null, kycMessage = null) }
            when (
                val res = repository.updateVendorKycPayout(
                    payoutVpa = payoutVpa,
                    bankIfsc = bankIfsc,
                    bankAccountNumber = bankAccountNumber,
                    fssaiNumber = fssaiNumber,
                    razorpayAccountId = razorpayAccountId,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            kycBusy = false,
                            kycMessage = "Settlement VPA / Route details saved!",
                            kycError = null,
                        )
                    }
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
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

    fun consumeSoundboxAnnouncement() {
        _uiState.update { it.copy(soundboxAnnouncement = null) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(actionBanner = null) }
    }

    companion object {
        private const val DASHBOARD_TTL_MS = 45_000L
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VendorViewModel(repository) as T
    }
}
