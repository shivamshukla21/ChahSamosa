package com.chahsamosa.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chahsamosa.data.repository.ChahSamosaRepository
import com.chahsamosa.domain.model.ApiResult
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.PincodeValidationInfo
import com.chahsamosa.domain.model.PushDiagnosticsStatus
import com.chahsamosa.domain.model.ReferralOverview
import com.chahsamosa.domain.model.VendorDashboardData
import com.chahsamosa.domain.model.VendorHistoryData
import com.chahsamosa.notifications.ChahNotificationManager
import com.chahsamosa.ui.common.AppToastBus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val referralOverview: ReferralOverview? = null,
    val referralLoading: Boolean = false,
    val isReconnectingSync: Boolean = false,
    val isPullRefreshing: Boolean = false,
    val pushDiagnostics: PushDiagnosticsStatus? = null,
    val pushDiagnosticsLoading: Boolean = false,
    val testPushBusy: Boolean = false,
)

class VendorViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorUiState())
    val uiState: StateFlow<VendorUiState> = _uiState.asStateFlow()

    val configuredBaseUrl: String get() = repository.configuredBaseUrl
    val isOnline: StateFlow<Boolean> = repository.isOnlineFlow
    val reconnectEvents = repository.reconnectEvents

    private var currentUserId: String = ""
    private var dashboardJob: Job? = null
    private var dashboardFetchedUserId: String = ""
    private var dashboardFetchedAtMs: Long = 0L
    private var historyJob: Job? = null
    private var historyFetchedDate: String = ""
    private var historyFetchedAtMs: Long = 0L
    private var referralsFetchedAtMs: Long = 0L
    private var lastManualRefreshMs: Long = 0L

    init {
        viewModelScope.launch {
            repository.webSocketClient.events.collect { event ->
                if (repository.activeWorkspaceRoleNow() != AppRole.VENDOR) return@collect
                if (event.type == "NEW_ORDER_TOKEN" || event.type == "ORDER_STATUS_CHANGED") {
                    val code = event.tokenCode.orEmpty()
                    val speech = if (event.type == "NEW_ORDER_TOKEN" && code.isNotBlank()) {
                        SoundboxAnnouncement(
                            tokenCode = code,
                            amountPaise = event.grossPaise ?: event.paidPaise ?: 0,
                        )
                    } else null
                    if (event.type == "NEW_ORDER_TOKEN" && code.isNotBlank()) {
                        val orderAmt = (event.grossPaise ?: event.paidPaise ?: 0) / 100
                        repository.notifySystem(
                            channelId = ChahNotificationManager.CHANNEL_VENDOR_ORDERS,
                            title = "New Order #$code (₹$orderAmt)",
                            body = "Payment received! Tap to start preparing in queue.",
                            seedKey = event.orderId ?: code,
                            highPriority = true,
                        )
                    }
                    AppToastBus.showSuccess("Live Counter Update: Order #$code (${event.status ?: "NEW"})")
                    _uiState.update {
                        it.copy(soundboxAnnouncement = speech ?: it.soundboxAnnouncement)
                    }
                    refreshDashboard(forceRefresh = true)
                }
            }
        }
    }

    fun manualRefresh(activeTabName: String) {
        if (!repository.isOnlineNow()) {
            AppToastBus.showError("No internet connection — showing saved counter.")
            return
        }
        val now = System.currentTimeMillis()
        val elapsed = now - lastManualRefreshMs
        if (lastManualRefreshMs > 0L && elapsed < MANUAL_REFRESH_COOLDOWN_MS) {
            val remSec = ((MANUAL_REFRESH_COOLDOWN_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
            AppToastBus.showSuccess("Synced recently — next manual refresh in ${remSec}s")
            return
        }
        lastManualRefreshMs = now
        viewModelScope.launch {
            _uiState.update { it.copy(isPullRefreshing = true) }
            val startMs = System.currentTimeMillis()
            try {
                refreshDashboard(forceRefresh = true)
                when (activeTabName) {
                    "SETTLEMENTS" -> loadHistory(date = _uiState.value.historyData?.selectedDate, forceRefresh = true)
                    "HUB" -> refreshReferrals(forceRefresh = true)
                }
                val spent = System.currentTimeMillis() - startMs
                if (spent < 450L) delay(450L - spent)
            } finally {
                _uiState.update { it.copy(isPullRefreshing = false) }
            }
        }
    }

    fun refreshDashboard(forceRefresh: Boolean = true, userId: String? = null) {
        val activeRole = repository.activeWorkspaceRoleNow()
        if (activeRole != null && activeRole != AppRole.VENDOR) return
        val resolvedUserId = userId?.takeIf { it.isNotBlank() } ?: currentUserId
        if (!userId.isNullOrBlank()) {
            currentUserId = userId
        }
        val now = System.currentTimeMillis()
        val sameUser = resolvedUserId.isBlank() || resolvedUserId == dashboardFetchedUserId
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
            // Hydrate cached vendor dashboard, history & referrals immediately BEFORE any network check
            // so logged-in vendors NEVER fall onto onboarding when offline or reopening cold.
            if (resolvedUserId.isNotBlank() && _uiState.value.dashboard == null) {
                val cachedDash = repository.loadCachedVendorDashboard(resolvedUserId)
                val cachedHist = repository.loadCachedVendorHistory(resolvedUserId)
                val cachedRef = repository.loadCachedReferrals("VENDOR", resolvedUserId)
                if (cachedDash != null || cachedHist != null || cachedRef != null) {
                    _uiState.update { state ->
                        state.copy(
                            dashboard = state.dashboard ?: cachedDash,
                            historyData = state.historyData ?: cachedHist,
                            referralOverview = state.referralOverview ?: cachedRef,
                            error = null,
                        )
                    }
                }
            }

            if (!repository.isOnlineNow()) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = if (state.dashboard == null) {
                            ApiResult.Error(
                                code = "NETWORK_UNREACHABLE",
                                title = "No Internet Connection",
                                detail = "Connect to internet to load your Tapri Counter.",
                            )
                        } else null,
                    )
                }
                if (forceRefresh && _uiState.value.dashboard != null) {
                    AppToastBus.showError("No internet connection — showing saved counter.")
                }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val res = repository.fetchVendorDashboard(userId = resolvedUserId.ifBlank { "vendor" })) {
                is ApiResult.Success -> {
                    if (resolvedUserId.isNotBlank()) dashboardFetchedUserId = resolvedUserId
                    dashboardFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(isLoading = false, dashboard = res.data, error = null) }
                    repository.webSocketClient.connect(res.data.vendor.id, "VENDOR")
                }
                is ApiResult.Error -> {
                    _uiState.update { state ->
                        val keepCachedOnly = state.dashboard != null && res.code == "NETWORK_UNREACHABLE"
                        state.copy(isLoading = false, error = if (keepCachedOnly) null else res)
                    }
                    val roleNow = repository.activeWorkspaceRoleNow()
                    if (res.code != "VENDOR_PROFILE_NOT_FOUND" && (roleNow == null || roleNow == AppRole.VENDOR)) {
                        AppToastBus.showError(res.detail)
                    }
                }
            }
        }
    }

    fun ensureSettlementsLoaded() {
        if (!repository.isOnlineNow()) {
            if (_uiState.value.historyData == null && currentUserId.isNotBlank()) {
                viewModelScope.launch {
                    repository.loadCachedVendorHistory(currentUserId)?.let { cached ->
                        _uiState.update { state -> if (state.historyData == null) state.copy(historyData = cached) else state }
                    }
                }
            }
            return
        }
        loadHistory(forceRefresh = false)
    }

    fun ensureHubLoaded() {
        if (!repository.isOnlineNow()) {
            if (_uiState.value.referralOverview == null && currentUserId.isNotBlank()) {
                viewModelScope.launch {
                    repository.loadCachedReferrals("VENDOR", currentUserId)?.let { cached ->
                        _uiState.update { state -> if (state.referralOverview == null) state.copy(referralOverview = cached) else state }
                    }
                }
            }
            return
        }
        refreshReferrals(forceRefresh = false)
    }

    fun refreshOnReconnect(activeTabName: String) {
        if (!repository.isOnlineNow()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isReconnectingSync = true) }
            try {
                refreshDashboard(forceRefresh = true)
                when (activeTabName) {
                    "SETTLEMENTS" -> loadHistory(forceRefresh = true)
                    "HUB" -> refreshReferrals(forceRefresh = true)
                }
                delay(850L)
            } finally {
                _uiState.update { it.copy(isReconnectingSync = false) }
            }
        }
    }

    fun refreshReferrals(forceRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && _uiState.value.referralOverview != null && (now - referralsFetchedAtMs) < DASHBOARD_TTL_MS) return
        if (!repository.isOnlineNow()) return
        viewModelScope.launch {
            _uiState.update { it.copy(referralLoading = true) }
            when (val res = repository.fetchMyReferrals(userId = currentUserId.ifBlank { "me" })) {
                is ApiResult.Success -> {
                    referralsFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(referralLoading = false, referralOverview = res.data) }
                }
                is ApiResult.Error -> _uiState.update { it.copy(referralLoading = false) }
            }
        }
    }

    fun loadHistory(date: String? = null, forceRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        val key = date.orEmpty()
        if (
            !forceRefresh &&
            (key == historyFetchedDate || key.isEmpty()) &&
            _uiState.value.historyData != null &&
            (now - historyFetchedAtMs) < DASHBOARD_TTL_MS
        ) {
            return
        }
        if (!repository.isOnlineNow()) {
            if (forceRefresh) AppToastBus.showError("No internet connection — showing saved ledger.")
            return
        }
        if (historyJob?.isActive == true && !forceRefresh && (key == historyFetchedDate || key.isEmpty())) {
            return
        }
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            _uiState.update { it.copy(historyLoading = true, historyError = null) }
            when (val res = repository.fetchVendorHistory(date = date, userId = currentUserId.ifBlank { "vendor" })) {
                is ApiResult.Success -> {
                    historyFetchedDate = res.data.selectedDate
                    historyFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(historyLoading = false, historyData = res.data, historyError = null) }
                }
                is ApiResult.Error -> {
                    _uiState.update { state ->
                        val suppress = state.historyData != null && res.code == "NETWORK_UNREACHABLE"
                        state.copy(historyLoading = false, historyError = if (suppress) null else res.detail)
                    }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun clearSessionState() {
        dashboardJob?.cancel()
        historyJob?.cancel()
        currentUserId = ""
        dashboardFetchedUserId = ""
        dashboardFetchedAtMs = 0L
        historyFetchedDate = ""
        historyFetchedAtMs = 0L
        referralsFetchedAtMs = 0L
        lastManualRefreshMs = 0L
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

    fun advanceOrderStatus(
        orderId: String,
        nextStatus: String? = null,
        tokenCode: String? = null,
        vendorPrepMinutes: Int? = null,
        vendorNote: String? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (
                val res = repository.updateVendorOrderStatus(
                    orderId = orderId,
                    nextStatus = nextStatus,
                    tokenCode = tokenCode,
                    vendorPrepMinutes = vendorPrepMinutes,
                    vendorNote = vendorNote,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    val msg = if (!nextStatus.isNullOrBlank()) {
                        "Order moved to $nextStatus"
                    } else {
                        "Customer ETA & note updated"
                    }
                    AppToastBus.showSuccess(msg)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun updateStock(
        itemId: String,
        delta: Int? = null,
        setQty: Int? = null,
        isAutoStock: Boolean? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.updateVendorStock(itemId, delta = delta, setQty = setQty, isAutoStock = isAutoStock)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    val msg = when (isAutoStock) {
                        true -> "Auto stock enabled (always available)"
                        false -> "Switched back to counted stock"
                        null -> "Live counter stock updated"
                    }
                    AppToastBus.showSuccess(msg)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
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
        isPureVeg: Boolean,
        acceptsPreorders: Boolean = true,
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
                    isPureVeg = isPureVeg,
                    acceptsPreorders = acceptsPreorders,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pincodeValidation = null,
                        )
                    }
                    AppToastBus.showSuccess("Tapri counter launched in Delhi NCR! Add your menu items now.")
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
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
        isPureVeg: Boolean? = null,
        acceptsPreorders: Boolean? = null,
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
                    isPureVeg = isPureVeg,
                    acceptsPreorders = acceptsPreorders,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pincodeValidation = null,
                        )
                    }
                    AppToastBus.showSuccess("Tapri profile & preferences updated!")
                    onSaved()
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun updatePreferences(acceptsPreorders: Boolean? = null, isPureVeg: Boolean? = null) {
        val currentVendor = _uiState.value.dashboard?.vendor ?: return
        viewModelScope.launch {
            _uiState.update { state ->
                val v = state.dashboard?.vendor ?: return@update state
                state.copy(
                    isMutating = true,
                    error = null,
                    dashboard = state.dashboard.copy(
                        vendor = v.copy(
                            acceptsPreorders = acceptsPreorders ?: v.acceptsPreorders,
                            isPureVeg = isPureVeg ?: v.isPureVeg,
                        ),
                    ),
                )
            }
            when (val res = repository.updateVendorPreferences(acceptsPreorders = acceptsPreorders, isPureVeg = isPureVeg)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    val msg = when {
                        isPureVeg != null -> if (isPureVeg) "Counter marked as Pure Veg" else "Counter dietary preference saved"
                        acceptsPreorders == true -> "Now accepting Walk-In + Pre-Orders"
                        acceptsPreorders == false -> "Switched to Walk-In Only orders"
                        else -> "Preferences updated"
                    }
                    AppToastBus.showSuccess(msg)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isMutating = false,
                            error = res,
                            dashboard = state.dashboard?.copy(vendor = currentVendor),
                        )
                    }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun toggleAcceptingOrders(isOpen: Boolean) {
        val currentVendor = _uiState.value.dashboard?.vendor
        if (isOpen && currentVendor?.isPureVeg == null) {
            AppToastBus.showError("Select Pure Veg (Yes / No) first before opening your counter for orders.")
            return
        }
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
                    val msg = if (res.data) "Counter OPEN — now accepting orders!" else "Counter CLOSED — incoming orders paused."
                    _uiState.update { it.copy(isMutating = false) }
                    AppToastBus.showSuccess(msg)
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
                    AppToastBus.showError(res.detail)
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
                            dashboard = state.dashboard?.copy(
                                vendor = state.dashboard.vendor.copy(bannerUpdatedAt = res.data),
                            ),
                        )
                    }
                    AppToastBus.showSuccess("Food banner photo updated!")
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(bannerUploading = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun pauseCounterOrders(paused: Boolean) {
        val currentDash = _uiState.value.dashboard ?: return
        if (!paused && currentDash.vendor.isPureVeg == null) {
            AppToastBus.showError("Select Pure Veg (Yes / No) first before accepting orders.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            if (!currentDash.vendor.isOpen && !paused) {
                repository.toggleVendorOpenStatus(true)
            }
            when (
                val res = repository.dailyToggleVendorMenu(
                    mode = if (paused) "CLOSE_ALL" else "OPEN_ALL",
                    isAvailableToday = !paused,
                    resetStockToDefault = false,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    AppToastBus.showSuccess(
                        if (paused) "Orders paused — customers see Not Available" else "Orders resumed — counter is live!",
                    )
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun dailyToggleMenu(
        mode: String,
        itemId: String? = null,
        isAvailableToday: Boolean? = null,
        resetStockToDefault: Boolean = false,
    ) {
        val currentVendor = _uiState.value.dashboard?.vendor
        if (mode == "OPEN_ALL" && currentVendor?.isPureVeg == null) {
            AppToastBus.showError("Select Pure Veg (Yes / No) first before opening your counter for orders.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            if (mode == "OPEN_ALL") {
                val statusRes = repository.toggleVendorOpenStatus(true)
                if (statusRes is ApiResult.Error) {
                    _uiState.update { it.copy(isMutating = false, error = statusRes) }
                    AppToastBus.showError(statusRes.detail)
                    return@launch
                }
            } else if (mode == "CLOSE_ALL") {
                val statusRes = repository.toggleVendorOpenStatus(false)
                if (statusRes is ApiResult.Error) {
                    _uiState.update { it.copy(isMutating = false, error = statusRes) }
                    AppToastBus.showError(statusRes.detail)
                    return@launch
                }
            }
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
                        "OPEN_ALL" -> "Counter OPEN & all items opened for today!"
                        "CLOSE_ALL" -> "Counter CLOSED — customers see Closed."
                        else -> if (isAvailableToday == true) "Item opened for today." else "Item paused for today."
                    }
                    _uiState.update { it.copy(isMutating = false) }
                    AppToastBus.showSuccess(label)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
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
        isAutoStock: Boolean = false,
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
                    isAutoStock = isAutoStock,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    AppToastBus.showSuccess("Saved \"$name\" to Master Menu!")
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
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
        isAutoStock: Boolean = false,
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
                    isAutoStock = isAutoStock,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    AppToastBus.showSuccess("Updated \"$name\" on menu.")
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun deleteMenuItem(itemId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.deleteVendorMenuItem(itemId)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    AppToastBus.showSuccess("Menu item removed.")
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun verifyPan(pan: String, legalName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(kycBusy = true, kycError = null, kycMessage = null) }
            when (val res = repository.verifyVendorPan(pan, legalName)) {
                is ApiResult.Success -> {
                    val msg = "PAN (${res.data.first}) verified! e-KYC status: ${res.data.second}"
                    _uiState.update {
                        it.copy(kycBusy = false, kycMessage = msg, kycError = null)
                    }
                    AppToastBus.showSuccess(msg)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun sendAadhaarOtp(aadhaarNumber: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(kycBusy = true, kycError = null, kycMessage = null) }
            when (val res = repository.sendVendorAadhaarOtp(aadhaarNumber)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(kycBusy = false, kycAadhaarOtpSent = true, kycMessage = res.data, kycError = null)
                    }
                    AppToastBus.showSuccess(res.data)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun verifyAadhaarOtp(otp: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(kycBusy = true, kycError = null, kycMessage = null) }
            when (val res = repository.verifyVendorAadhaarOtp(otp)) {
                is ApiResult.Success -> {
                    val msg = "Aadhaar OTP verified! Automated e-KYC status: ${res.data}"
                    _uiState.update {
                        it.copy(kycBusy = false, kycAadhaarOtpSent = false, kycMessage = msg, kycError = null)
                    }
                    AppToastBus.showSuccess(msg)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
                    AppToastBus.showError(res.detail)
                }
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
                    val msg = "Settlement VPA / Route details saved!"
                    _uiState.update { it.copy(kycBusy = false, kycMessage = msg, kycError = null) }
                    AppToastBus.showSuccess(msg)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(kycBusy = false, kycError = res.detail) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun announceFreshBatch(itemName: String, qty: Int?) {
        val vendorId = _uiState.value.dashboard?.vendor?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.broadcastFreshBatch(vendorId, itemName, qty)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    AppToastBus.showSuccess(res.data)
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun closeFreshBatchAlert(alertId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, error = null) }
            when (val res = repository.closeVendorFreshBatch(alertId)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isMutating = false,
                            dashboard = state.dashboard?.copy(
                                activeFreshBatches = state.dashboard.activeFreshBatches.filterNot { it.id == alertId },
                            ),
                        )
                    }
                    AppToastBus.showSuccess("Fresh batch alert closed for customers.")
                    refreshDashboard(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, error = res) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun consumeSoundboxAnnouncement() {
        _uiState.update { it.copy(soundboxAnnouncement = null) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(actionBanner = null) }
    }

    fun syncPushToken(fcmToken: String, role: String = "VENDOR") {
        if (fcmToken.isBlank()) return
        val vendorZone = _uiState.value.dashboard?.vendor?.zoneId
        viewModelScope.launch {
            repository.registerDevicePushToken(fcmToken, role, vendorZone)
            refreshPushDiagnostics()
        }
    }

    fun refreshPushDiagnostics() {
        if (!repository.isOnlineNow()) return
        viewModelScope.launch {
            _uiState.update { it.copy(pushDiagnosticsLoading = true) }
            when (val res = repository.fetchPushDiagnostics("VENDOR")) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(pushDiagnosticsLoading = false, pushDiagnostics = res.data)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(pushDiagnosticsLoading = false)
                }
            }
        }
    }

    fun sendTestPush() {
        if (!repository.isOnlineNow()) {
            AppToastBus.showError("Connect to internet to test push notifications.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(testPushBusy = true) }
            when (val res = repository.sendTestPush("VENDOR")) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(testPushBusy = false) }
                    AppToastBus.showSuccess("Test push sent to ${res.data.sent}/${res.data.tokenCount} device(s)!")
                    refreshPushDiagnostics()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(testPushBusy = false) }
                    AppToastBus.showError(res.detail)
                    refreshPushDiagnostics()
                }
            }
        }
    }

    companion object {
        private const val DASHBOARD_TTL_MS = 90_000L
        private const val MANUAL_REFRESH_COOLDOWN_MS = 60_000L
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VendorViewModel(repository) as T
    }
}
