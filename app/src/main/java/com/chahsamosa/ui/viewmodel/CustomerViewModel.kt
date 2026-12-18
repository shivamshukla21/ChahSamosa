package com.chahsamosa.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chahsamosa.data.remote.RazorpayPaymentProof
import com.chahsamosa.data.repository.ChahSamosaRepository
import com.chahsamosa.domain.model.ApiResult
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.BootstrapConfig
import com.chahsamosa.domain.model.CartLine
import com.chahsamosa.domain.model.FoodSearchResult
import com.chahsamosa.domain.model.FreshBatchAlert
import com.chahsamosa.domain.model.LeaderboardEntry
import com.chahsamosa.domain.model.MenuItem
import com.chahsamosa.domain.model.OrderToken
import com.chahsamosa.domain.model.PincodeMicroDivision
import com.chahsamosa.domain.model.PushDiagnosticsStatus
import com.chahsamosa.domain.model.ReferralOverview
import com.chahsamosa.domain.model.SupportChatMessage
import com.chahsamosa.domain.model.TapriVendor
import com.chahsamosa.domain.model.VendorLeaderboardEntry
import com.chahsamosa.domain.model.WalletLedgerItem
import com.chahsamosa.domain.model.WalletSummary
import com.chahsamosa.notifications.ChahNotificationManager
import com.chahsamosa.ui.common.AppToastBus
import com.chahsamosa.ui.common.DiscountCelebrationData
import com.chahsamosa.ui.common.calculateDistanceMeters
import com.chahsamosa.domain.model.formatRupees
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class PendingRazorpayLaunch(
    val purpose: String, // "ORDER" or "CHAHPASS"
    val keyId: String,
    val razorpayOrderId: String,
    val amountPaise: Int,
    val description: String,
    val paymentProvider: String = "RAZORPAY_UPI_INTENT",
    val upiIntentUri: String? = null,
    val vendorId: String? = null,
    val orderMode: String = "PREORDER",
    val pickupSlotMinutes: Int = 10,
    val items: List<Pair<String, Int>> = emptyList(),
    val redeemChahCoins: Boolean = false,
    val userLat: Double? = null,
    val userLng: Double? = null,
    val idempotencyKey: String = UUID.randomUUID().toString(),
)

data class CustomerUiState(
    val isLoadingDiscovery: Boolean = false,
    val selectedCategory: String = "All",
    val selectedPincode: String? = null,
    val pincodes: List<PincodeMicroDivision> = emptyList(),
    val userLat: Double? = null,
    val userLng: Double? = null,
    val pureVegOnly: Boolean = false,
    val sortByNearest: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<FoodSearchResult> = emptyList(),
    val vendors: List<TapriVendor> = emptyList(),
    val freshBatches: List<FreshBatchAlert> = emptyList(),
    val discoveryError: ApiResult.Error? = null,
    // Selected tapri menu + cart (0-RBI-risk Direct Razorpay UPI + ChahPass + ChahCoins)
    val activeVendor: TapriVendor? = null,
    val menuItems: List<MenuItem> = emptyList(),
    val menuLoading: Boolean = false,
    val menuError: ApiResult.Error? = null,
    val cart: Map<String, CartLine> = emptyMap(),
    val orderMode: String = "PREORDER", // PREORDER or WALKIN_QR
    val pickupSlotMinutes: Int = 10,
    val redeemChahCoins: Boolean = false,
    val checkoutLoading: Boolean = false,
    val checkoutError: ApiResult.Error? = null,
    val pendingRazorpayLaunch: PendingRazorpayLaunch? = null,
    val lastCreatedTokenCode: String? = null,
    // Orders & Live Pickup Tokens
    val orders: List<OrderToken> = emptyList(),
    val ordersLoading: Boolean = false,
    val cancellingOrderId: String? = null,
    val ratingOrderId: String? = null,
    val reorderingOrderId: String? = null,
    val emailingOrderId: String? = null,
    val activeDirectUpiOrderId: String? = null,
    val ordersError: ApiResult.Error? = null,
    val liveWebSocketBanner: String? = null,
    // ChahPass Membership, ChahCoins, Referrals & Leaderboard
    val wallet: WalletSummary = WalletSummary(0, 0, 0, 0, 0L),
    val walletLedger: List<WalletLedgerItem> = emptyList(),
    val walletLoading: Boolean = false,
    val walletActionMessage: String? = null,
    val walletError: ApiResult.Error? = null,
    val referralOverview: ReferralOverview? = null,
    val referralLoading: Boolean = false,
    val referralApplying: Boolean = false,
    val leaderboardMonth: String = "",
    val topCustomers: List<LeaderboardEntry> = emptyList(),
    val topVendors: List<VendorLeaderboardEntry> = emptyList(),
    // Dynamic pricing rules synced from /bootstrap (1 ChahCoin = ₹1.00, >= ₹50)
    val chahPassDiscountBps: Int = 300,
    val chahPassMaxDiscountPaise: Int = 1000,
    val chahPassBonusCoins: Int = 5,
    val nonPassInstantDiscountBps: Int = 100,
    val nonPassInstantMaxPaise: Int = 1000,
    val nonPassComboMinPaise: Int = 7500,
    val chahCoinValuePaise: Int = 100,
    val chahCoinMinOrderPaise: Int = 5000,
    val chahCoinsRedeemBalancePct: Int = 20,
    val chahCoinsRedeemMaxOrderPct: Int = 15,
    // Cloudflare Workers AI Support Chat
    val chatMessages: List<SupportChatMessage> = emptyList(),
    val chatSending: Boolean = false,
    val chatError: ApiResult.Error? = null,
    // Reconnect Sync & Celebratory Discount Overlay
    val isReconnectingSync: Boolean = false,
    val isPullRefreshingDiscovery: Boolean = false,
    val isPullRefreshingOrders: Boolean = false,
    val isPullRefreshingWallet: Boolean = false,
    val discountCelebration: DiscountCelebrationData? = null,
    val pushDiagnostics: PushDiagnosticsStatus? = null,
    val pushDiagnosticsLoading: Boolean = false,
    val testPushBusy: Boolean = false,
) {
    val cartSubtotalPaise: Int get() = cart.values.sumOf { it.lineTotalPaise }
    val cartItemCount: Int get() = cart.values.sumOf { it.quantity }

    val chahPassDiscountPaise: Int
        get() = if (wallet.isChahPassActive && cartSubtotalPaise >= 2500) {
            minOf(chahPassMaxDiscountPaise, ((cartSubtotalPaise * chahPassDiscountBps) + 5_000) / 10_000)
        } else 0

    // Non-ChahPass: ₹25–₹49 gets 1% instant (cap 50p); ₹50–₹74 gets 1 ChahCoin (₹1.00) only; >=₹75 gets BOTH 50p instant + ChahCoins!
    val nonPassInstantDiscountPaise: Int
        get() {
            if (wallet.isChahPassActive || nonPassInstantDiscountBps <= 0) return 0
            val eligible = (cartSubtotalPaise in 2500 until chahCoinMinOrderPaise) || cartSubtotalPaise >= nonPassComboMinPaise
            if (!eligible) return 0
            val raw = ((cartSubtotalPaise * nonPassInstantDiscountBps) + 5_000) / 10_000
            return minOf(nonPassInstantMaxPaise, raw)
        }

    val instantPromoDiscountPaise: Int
        get() = chahPassDiscountPaise + nonPassInstantDiscountPaise

    val chahCoinsEarnPreview: Int
        get() = if (cartSubtotalPaise >= chahCoinMinOrderPaise) {
            cartSubtotalPaise / chahCoinMinOrderPaise.coerceAtLeast(1000)
        } else 0

    val chahSamratPointsPreview: Int
        get() = if (cartSubtotalPaise > 0) maxOf(2, (cartSubtotalPaise / 1000) * 5) + 2 else 0

    val chahCoinsRedeemableCount: Int
        get() {
            if (!redeemChahCoins || wallet.chahCoinsBalance <= 0 || cartSubtotalPaise < 2500) return 0
            val afterInstant = (cartSubtotalPaise - instantPromoDiscountPaise).coerceAtLeast(100)
            val coinVal = chahCoinValuePaise.coerceAtLeast(10)
            val maxByLeftBalance = maxOf(1, (wallet.chahCoinsBalance * chahCoinsRedeemBalancePct) / 100)
            val maxByOrderCap = ((afterInstant * chahCoinsRedeemMaxOrderPct) / 100) / coinVal
            val maxLeavingMinPay = ((afterInstant - 100).coerceAtLeast(0)) / coinVal
            return minOf(wallet.chahCoinsBalance, maxByLeftBalance, maxByOrderCap, maxLeavingMinPay).coerceAtLeast(0)
        }

    val chahCoinsDiscountPaise: Int
        get() = chahCoinsRedeemableCount * chahCoinValuePaise.coerceAtLeast(10)

    val totalDiscountPreviewPaise: Int
        get() = (instantPromoDiscountPaise + chahCoinsDiscountPaise).coerceAtMost((cartSubtotalPaise - 100).coerceAtLeast(0))

    val netPayablePaise: Int
        get() = (cartSubtotalPaise - totalDiscountPreviewPaise).coerceAtLeast(if (cartSubtotalPaise > 0) 100 else 0)
}

class CustomerViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerUiState())
    val uiState: StateFlow<CustomerUiState> = _uiState.asStateFlow()

    val configuredBaseUrl: String get() = repository.configuredBaseUrl
    val isOnline: StateFlow<Boolean> = repository.isOnlineFlow
    val reconnectEvents = repository.reconnectEvents

    // Room Flow collectors
    private var vendorCacheJob: Job? = null
    private var orderCacheJob: Job? = null
    private var walletCacheJob: Job? = null

    // Tracked network Jobs for deduplication & safe cancellation on rapid switches
    private var discoveryJob: Job? = null
    private var ordersJob: Job? = null
    private var walletJob: Job? = null
    private var leaderboardJob: Job? = null
    private var menuJob: Job? = null
    private var searchJob: Job? = null

    // TTL in-memory cache metadata to prevent redundant GET hits on tab switches
    private var discoveryFetchedKey: String = ""
    private var discoveryFetchedAtMs: Long = 0L
    private var ordersFetchedUserId: String = ""
    private var ordersFetchedAtMs: Long = 0L
    private var walletFetchedUserId: String = ""
    private var walletFetchedAtMs: Long = 0L
    private var leaderboardFetchedZoneId: String = ""
    private var leaderboardFetchedAtMs: Long = 0L
    private var referralsFetchedUserId: String = ""
    private var referralsFetchedAtMs: Long = 0L
    private val menuCache = mutableMapOf<String, Pair<Long, Pair<TapriVendor, List<MenuItem>>>>()

    private var currentZoneId: String = "zone_delhi"
    private var currentUserId: String = ""
    private var lastManualDiscoveryRefreshMs: Long = 0L
    private var lastManualOrdersRefreshMs: Long = 0L
    private var lastManualWalletRefreshMs: Long = 0L
    private var lastManualMenuRefreshMs: Long = 0L

    init {
        viewModelScope.launch {
            repository.webSocketClient.events.collect { event ->
                if (repository.activeWorkspaceRoleNow() != AppRole.CUSTOMER) return@collect
                when (event.type) {
                    "ORDER_STATUS_CHANGED" -> {
                        val code = event.tokenCode.orEmpty()
                        val etaText = event.vendorPrepMinutes?.takeIf { it > 0 }?.let { " • Available in ~$it mins" }.orEmpty()
                        val noteText = event.vendorNote?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        val banner = when (event.status) {
                            "READY" -> "Order #$code is READY for pickup!$noteText"
                            else -> "Order #$code (${event.status ?: "UPDATED"})$etaText$noteText"
                        }
                        _uiState.update { state ->
                            state.copy(
                                liveWebSocketBanner = banner,
                                orders = state.orders.map { o ->
                                    if (o.id == event.orderId) {
                                        o.copy(
                                            status = event.status?.takeIf { s -> s.isNotBlank() } ?: o.status,
                                            vendorPrepMinutes = event.vendorPrepMinutes ?: o.vendorPrepMinutes,
                                            vendorNote = event.vendorNote ?: o.vendorNote,
                                        )
                                    } else o
                                },
                            )
                        }
                        val isReady = event.status == "READY"
                        repository.notifySystem(
                            channelId = if (isReady) ChahNotificationManager.CHANNEL_CUSTOMER_READY else ChahNotificationManager.CHANNEL_CUSTOMER_UPDATES,
                            title = if (isReady) "Order #$code is Ready!" else "Order #$code Update",
                            body = banner,
                            seedKey = event.orderId ?: code.ifBlank { "order_status" },
                            highPriority = true,
                        )
                    }
                    "FRESH_BATCH_ALERT" -> {
                        if (!event.message.isNullOrBlank()) {
                            _uiState.update { it.copy(liveWebSocketBanner = event.message) }
                            repository.notifySystem(
                                channelId = ChahNotificationManager.CHANNEL_FRESH_BATCH,
                                title = "Fresh Hot Batch Ready!",
                                body = event.message,
                                seedKey = event.alertId ?: event.vendorId ?: "fresh_batch",
                                highPriority = true,
                            )
                            refreshDiscovery(currentZoneId, forceRefresh = true, serverBypassCache = true)
                        }
                    }
                    "FRESH_BATCH_CLOSED" -> {
                        val closedId = event.alertId
                        if (!closedId.isNullOrBlank()) {
                            _uiState.update { state ->
                                state.copy(freshBatches = state.freshBatches.filterNot { it.id == closedId })
                            }
                        }
                        refreshDiscovery(currentZoneId, forceRefresh = true, serverBypassCache = true)
                    }
                }
            }
        }
    }

    fun bindCustomerContext(userId: String, zoneId: String) {
        val zoneChanged = zoneId != currentZoneId
        val userChanged = userId != currentUserId
        currentZoneId = zoneId
        currentUserId = userId

        if (zoneChanged || vendorCacheJob == null) {
            if (zoneChanged) {
                _uiState.update { it.copy(selectedPincode = null, pincodes = emptyList()) }
            }
            vendorCacheJob?.cancel()
            vendorCacheJob = viewModelScope.launch {
                repository.observeCachedVendors(zoneId).collect { cached ->
                    if (cached.isNotEmpty() && _uiState.value.selectedPincode == null) {
                        _uiState.update { state ->
                            state.copy(vendors = sortByDistanceIfAvailable(cached, state.userLat, state.userLng))
                        }
                    }
                }
            }
            // Hydrate cached zone extras (pincodes + fresh batches) & cached leaderboard immediately
            viewModelScope.launch {
                repository.loadCachedZoneExtras(zoneId)?.let { (batches, pins) ->
                    _uiState.update { state ->
                        state.copy(
                            freshBatches = if (state.freshBatches.isEmpty()) batches else state.freshBatches,
                            pincodes = if (state.pincodes.isEmpty()) pins else state.pincodes,
                        )
                    }
                }
                repository.loadCachedLeaderboard(zoneId)?.let { (monthKey, customers, vendors) ->
                    _uiState.update { state ->
                        if (state.topCustomers.isEmpty() && state.topVendors.isEmpty()) {
                            state.copy(leaderboardMonth = monthKey, topCustomers = customers, topVendors = vendors)
                        } else state
                    }
                }
            }
            // Fetch ONLY the active initial Discover tab on startup (lazy loading for Tokens & Wallet)
            if (repository.isOnlineNow()) {
                refreshDiscovery(zoneId, pincode = null, forceRefresh = zoneChanged)
            }
        }

        if (userId.isNotBlank() && (userChanged || orderCacheJob == null)) {
            orderCacheJob?.cancel()
            orderCacheJob = viewModelScope.launch {
                repository.observeCachedOrders(userId).collect { cached ->
                    if (cached.isNotEmpty()) {
                        _uiState.update { it.copy(orders = cached) }
                    }
                }
            }
            walletCacheJob?.cancel()
            walletCacheJob = viewModelScope.launch {
                repository.observeCachedWallet(userId).collect { cached ->
                    if (cached != null) {
                        _uiState.update { it.copy(wallet = cached) }
                    }
                }
            }
            // Immediately hydrate wallet ledger, referral overview & saved support chat from local Room cache
            viewModelScope.launch {
                repository.loadCachedWalletBundle(userId)?.let { (summary, ledger) ->
                    _uiState.update { state ->
                        state.copy(
                            wallet = summary,
                            walletLedger = if (state.walletLedger.isEmpty()) ledger else state.walletLedger,
                        )
                    }
                }
                repository.loadCachedReferrals("CUSTOMER", userId)?.let { cachedRef ->
                    _uiState.update { state ->
                        if (state.referralOverview == null) state.copy(referralOverview = cachedRef) else state
                    }
                }
                val savedChat = repository.loadSavedSupportChat()
                if (savedChat.isNotEmpty()) {
                    _uiState.update { state ->
                        if (state.chatMessages.isEmpty()) state.copy(chatMessages = savedChat) else state
                    }
                }
                if (repository.hasPendingPaymentRecovery() && repository.isOnlineNow()) {
                    recoverPendingPaymentIfAny()
                }
            }
        }
    }

    fun ensureTokensTabLoaded() {
        if (!repository.isOnlineNow()) return
        refreshOrders(forceRefresh = false)
    }

    fun ensureWalletTabLoaded(zoneId: String = currentZoneId) {
        if (!repository.isOnlineNow()) return
        refreshWallet(forceRefresh = false)
        refreshLeaderboard(zoneId, forceRefresh = false)
        refreshReferrals(forceRefresh = false)
    }

    fun refreshActiveTabOnReconnect(tabName: String, zoneId: String = currentZoneId) {
        if (!repository.isOnlineNow()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isReconnectingSync = true) }
            try {
                if (repository.hasPendingPaymentRecovery()) {
                    recoverPendingPaymentIfAny()
                }
                when (tabName) {
                    "DISCOVER" -> refreshDiscovery(zoneId, forceRefresh = true)
                    "TOKENS" -> refreshOrders(forceRefresh = true)
                    "WALLET" -> {
                        refreshWallet(forceRefresh = true)
                        refreshLeaderboard(zoneId, forceRefresh = true)
                        refreshReferrals(forceRefresh = true)
                    }
                }
                val openVendor = _uiState.value.activeVendor
                if (openVendor != null) {
                    openVendorMenu(openVendor.id, _uiState.value.orderMode, forceRefresh = true)
                }
                delay(850L)
            } finally {
                _uiState.update { it.copy(isReconnectingSync = false) }
            }
        }
    }

    fun dismissDiscountCelebration() {
        _uiState.update { it.copy(discountCelebration = null) }
    }

    fun clearSessionState() {
        vendorCacheJob?.cancel()
        orderCacheJob?.cancel()
        walletCacheJob?.cancel()
        discoveryJob?.cancel()
        ordersJob?.cancel()
        walletJob?.cancel()
        leaderboardJob?.cancel()
        menuJob?.cancel()
        vendorCacheJob = null
        orderCacheJob = null
        walletCacheJob = null
        currentUserId = ""
        discoveryFetchedKey = ""
        discoveryFetchedAtMs = 0L
        ordersFetchedUserId = ""
        ordersFetchedAtMs = 0L
        walletFetchedUserId = ""
        walletFetchedAtMs = 0L
        leaderboardFetchedZoneId = ""
        leaderboardFetchedAtMs = 0L
        referralsFetchedUserId = ""
        referralsFetchedAtMs = 0L
        lastManualDiscoveryRefreshMs = 0L
        lastManualOrdersRefreshMs = 0L
        lastManualWalletRefreshMs = 0L
        lastManualMenuRefreshMs = 0L
        menuCache.clear()
        _uiState.value = CustomerUiState()
    }

    fun syncPricingRules(bootstrap: BootstrapConfig?) {
        if (bootstrap == null) return
        _uiState.update {
            it.copy(
                chahPassDiscountBps = bootstrap.chahPassDiscountBps,
                chahPassMaxDiscountPaise = bootstrap.chahPassMaxDiscountPaise,
                chahPassBonusCoins = bootstrap.chahPassBonusCoins,
                nonPassInstantDiscountBps = bootstrap.nonPassInstantDiscountBps,
                nonPassInstantMaxPaise = bootstrap.nonPassInstantMaxPaise,
                nonPassComboMinPaise = bootstrap.nonPassComboMinPaise,
                chahCoinValuePaise = bootstrap.chahCoinValuePaise,
                chahCoinMinOrderPaise = bootstrap.chahCoinMinOrderPaise,
                chahCoinsRedeemBalancePct = bootstrap.chahCoinsRedeemBalancePct,
                chahCoinsRedeemMaxOrderPct = bootstrap.chahCoinsRedeemMaxOrderPct,
            )
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun selectPincode(pincode: String?) {
        _uiState.update { it.copy(selectedPincode = pincode) }
        refreshDiscovery(currentZoneId, pincode, forceRefresh = true)
    }

    fun togglePureVegOnly() {
        val next = !_uiState.value.pureVegOnly
        _uiState.update { it.copy(pureVegOnly = next) }
        if (_uiState.value.searchQuery.isNotBlank()) {
            onSearchQueryChange(_uiState.value.searchQuery)
        }
    }

    fun toggleSortByNearest() {
        _uiState.update { state ->
            val next = !state.sortByNearest
            state.copy(
                sortByNearest = next,
                vendors = if (next) sortByDistanceIfAvailable(state.vendors, state.userLat, state.userLng) else state.vendors,
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(isSearching = false, searchResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            delay(280L)
            when (val res = repository.searchZoneItems(currentZoneId, trimmed, _uiState.value.pureVegOnly)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isSearching = false, searchResults = res.data)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isSearching = false) }
            }
        }
    }

    fun updateCustomerLocation(lat: Double, lng: Double) {
        _uiState.update { state ->
            state.copy(
                userLat = lat,
                userLng = lng,
                sortByNearest = true,
                vendors = sortByDistanceIfAvailable(state.vendors, lat, lng),
            )
        }
        AppToastBus.showSuccess("Sorted nearby tapris closest to your location!")
    }

    fun manualRefreshDiscovery() {
        if (!repository.isOnlineNow()) {
            AppToastBus.showError("No internet connection — showing saved tapris.")
            return
        }
        val now = System.currentTimeMillis()
        val elapsed = now - lastManualDiscoveryRefreshMs
        if (lastManualDiscoveryRefreshMs > 0L && elapsed < MANUAL_REFRESH_COOLDOWN_MS) {
            val remSec = ((MANUAL_REFRESH_COOLDOWN_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
            AppToastBus.showSuccess("Synced recently — next manual refresh in ${remSec}s")
            return
        }
        lastManualDiscoveryRefreshMs = now
        viewModelScope.launch {
            _uiState.update { it.copy(isPullRefreshingDiscovery = true) }
            val startMs = System.currentTimeMillis()
            try {
                refreshDiscovery(
                    zoneId = currentZoneId,
                    pincode = _uiState.value.selectedPincode,
                    forceRefresh = true,
                    serverBypassCache = true,
                )
                discoveryJob?.join()
                val spent = System.currentTimeMillis() - startMs
                if (spent < 450L) delay(450L - spent)
            } finally {
                _uiState.update { it.copy(isPullRefreshingDiscovery = false) }
            }
        }
    }

    fun manualRefreshOrders() {
        if (!repository.isOnlineNow()) {
            AppToastBus.showError("No internet connection — showing saved orders.")
            return
        }
        val now = System.currentTimeMillis()
        val elapsed = now - lastManualOrdersRefreshMs
        if (lastManualOrdersRefreshMs > 0L && elapsed < MANUAL_REFRESH_COOLDOWN_MS) {
            val remSec = ((MANUAL_REFRESH_COOLDOWN_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
            AppToastBus.showSuccess("Synced recently — next manual refresh in ${remSec}s")
            return
        }
        lastManualOrdersRefreshMs = now
        viewModelScope.launch {
            _uiState.update { it.copy(isPullRefreshingOrders = true) }
            val startMs = System.currentTimeMillis()
            try {
                refreshOrders(forceRefresh = true)
                ordersJob?.join()
                val spent = System.currentTimeMillis() - startMs
                if (spent < 450L) delay(450L - spent)
            } finally {
                _uiState.update { it.copy(isPullRefreshingOrders = false) }
            }
        }
    }

    fun manualRefreshWallet(zoneId: String = currentZoneId) {
        if (!repository.isOnlineNow()) {
            AppToastBus.showError("No internet connection — showing saved ChahPass.")
            return
        }
        val now = System.currentTimeMillis()
        val elapsed = now - lastManualWalletRefreshMs
        if (lastManualWalletRefreshMs > 0L && elapsed < MANUAL_REFRESH_COOLDOWN_MS) {
            val remSec = ((MANUAL_REFRESH_COOLDOWN_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
            AppToastBus.showSuccess("Synced recently — next manual refresh in ${remSec}s")
            return
        }
        lastManualWalletRefreshMs = now
        viewModelScope.launch {
            _uiState.update { it.copy(isPullRefreshingWallet = true) }
            val startMs = System.currentTimeMillis()
            try {
                refreshWallet(forceRefresh = true)
                refreshLeaderboard(zoneId, forceRefresh = true, serverBypassCache = true)
                refreshReferrals(forceRefresh = true)
                walletJob?.join()
                leaderboardJob?.join()
                val spent = System.currentTimeMillis() - startMs
                if (spent < 450L) delay(450L - spent)
            } finally {
                _uiState.update { it.copy(isPullRefreshingWallet = false) }
            }
        }
    }

    fun manualRefreshVendorMenu(vendorId: String) {
        if (!repository.isOnlineNow()) {
            AppToastBus.showError("No internet connection — showing saved menu.")
            return
        }
        val now = System.currentTimeMillis()
        val elapsed = now - lastManualMenuRefreshMs
        if (lastManualMenuRefreshMs > 0L && elapsed < MANUAL_REFRESH_COOLDOWN_MS) {
            val remSec = ((MANUAL_REFRESH_COOLDOWN_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
            AppToastBus.showSuccess("Synced recently — next manual refresh in ${remSec}s")
            return
        }
        lastManualMenuRefreshMs = now
        openVendorMenu(vendorId, _uiState.value.orderMode, forceRefresh = true, serverBypassCache = true)
    }

    fun refreshDiscovery(
        zoneId: String = currentZoneId,
        pincode: String? = _uiState.value.selectedPincode,
        forceRefresh: Boolean = true,
        serverBypassCache: Boolean = false,
    ) {
        val cacheKey = "$zoneId:${pincode.orEmpty()}"
        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            discoveryFetchedKey == cacheKey &&
            _uiState.value.vendors.isNotEmpty() &&
            (now - discoveryFetchedAtMs) < DISCOVERY_TTL_MS
        ) {
            return
        }
        if (!repository.isOnlineNow()) {
            viewModelScope.launch {
                repository.loadCachedZoneExtras(zoneId)?.let { (batches, pins) ->
                    _uiState.update { state ->
                        state.copy(
                            isLoadingDiscovery = false,
                            freshBatches = if (state.freshBatches.isEmpty()) batches else state.freshBatches,
                            pincodes = if (state.pincodes.isEmpty()) pins else state.pincodes,
                        )
                    }
                }
                if (forceRefresh) {
                    AppToastBus.showError("No internet connection — showing saved tapris.")
                }
            }
            return
        }
        if (discoveryJob?.isActive == true && !forceRefresh && discoveryFetchedKey == cacheKey) return
        discoveryJob?.cancel()
        discoveryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDiscovery = true, discoveryError = null) }
            when (val res = repository.fetchZoneVendors(zoneId, pincode, forceFresh = serverBypassCache)) {
                is ApiResult.Success -> {
                    discoveryFetchedKey = cacheKey
                    discoveryFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { state ->
                        state.copy(
                            isLoadingDiscovery = false,
                            vendors = sortByDistanceIfAvailable(res.data.vendors, state.userLat, state.userLng),
                            freshBatches = res.data.freshBatches,
                            pincodes = res.data.pincodes,
                            discoveryError = null,
                        )
                    }
                }
                is ApiResult.Error -> _uiState.update { state ->
                    // Keep cached vendors on screen if transient network drop occurred
                    val suppressError = state.vendors.isNotEmpty() && res.code == "NETWORK_UNREACHABLE"
                    state.copy(isLoadingDiscovery = false, discoveryError = if (suppressError) null else res)
                }
            }
        }
    }

    private fun sortByDistanceIfAvailable(
        vendors: List<TapriVendor>,
        userLat: Double?,
        userLng: Double?,
    ): List<TapriVendor> {
        if (userLat == null || userLng == null) return vendors
        return vendors.sortedBy { v ->
            if (v.lat == 0.0 && v.lng == 0.0) Int.MAX_VALUE
            else calculateDistanceMeters(userLat, userLng, v.lat, v.lng)
        }
    }

    fun openVendorMenu(
        vendorId: String,
        mode: String = "PREORDER",
        forceRefresh: Boolean = false,
        serverBypassCache: Boolean = false,
    ) {
        if (repository.isOnlineNow()) {
            viewModelScope.launch {
                repository.recordEngagement(vendorId, if (mode == "WALKIN_QR") "QR_SCAN" else "MENU_VIEW", 40)
            }
        }

        val cached = menuCache[vendorId]
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && (now - cached.first) < MENU_TTL_MS) {
            val (cachedVendor, cachedMenu) = cached.second
            val resolvedMode = if (mode == "PREORDER" && !cachedVendor.acceptsPreorders) "WALKIN_QR" else mode
            _uiState.update { state ->
                val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != vendorId
                state.copy(
                    menuLoading = false,
                    menuError = null,
                    orderMode = resolvedMode,
                    checkoutError = null,
                    lastCreatedTokenCode = null,
                    activeVendor = cachedVendor,
                    menuItems = cachedMenu,
                    cart = if (shouldClearCart) emptyMap() else state.cart,
                )
            }
            return
        }

        menuJob?.cancel()
        menuJob = viewModelScope.launch {
            val roomCached = repository.loadCachedVendorMenu(vendorId)
            val fallbackVendor = roomCached?.first ?: _uiState.value.vendors.firstOrNull { it.id == vendorId }
            val fallbackItems = roomCached?.second.orEmpty()

            if (!repository.isOnlineNow()) {
                if (fallbackVendor != null) {
                    val resolvedMode = if (mode == "PREORDER" && !fallbackVendor.acceptsPreorders) "WALKIN_QR" else mode
                    _uiState.update { state ->
                        val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != vendorId
                        state.copy(
                            menuLoading = false,
                            menuError = null,
                            orderMode = resolvedMode,
                            activeVendor = fallbackVendor,
                            menuItems = fallbackItems,
                            cart = if (shouldClearCart) emptyMap() else state.cart,
                        )
                    }
                    if (fallbackItems.isEmpty()) {
                        AppToastBus.showError("No internet connection — connect to load menu items.")
                    }
                } else {
                    AppToastBus.showError("No internet connection.")
                }
                return@launch
            }

            _uiState.update { state ->
                val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != vendorId
                state.copy(
                    menuLoading = true,
                    menuError = null,
                    orderMode = mode,
                    checkoutError = null,
                    lastCreatedTokenCode = null,
                    activeVendor = state.activeVendor?.takeIf { it.id == vendorId } ?: fallbackVendor,
                    menuItems = if (state.activeVendor?.id == vendorId && state.menuItems.isNotEmpty()) state.menuItems else fallbackItems,
                    cart = if (shouldClearCart) emptyMap() else state.cart,
                )
            }
            when (val res = repository.fetchVendorMenu(vendorId, forceFresh = forceRefresh || serverBypassCache)) {
                is ApiResult.Success -> {
                    menuCache[vendorId] = System.currentTimeMillis() to res.data
                    val resolvedMode = if (mode == "PREORDER" && !res.data.first.acceptsPreorders) "WALKIN_QR" else mode
                    _uiState.update { state ->
                        val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != vendorId
                        state.copy(
                            menuLoading = false,
                            orderMode = resolvedMode,
                            activeVendor = res.data.first,
                            menuItems = res.data.second,
                            cart = if (shouldClearCart) emptyMap() else state.cart,
                        )
                    }
                }
                is ApiResult.Error -> {
                    AppToastBus.showError(res.detail)
                    _uiState.update { it.copy(menuLoading = false, menuError = res) }
                }
            }
        }
    }

    /**
     * Strictly validates a scanned QR belongs to a registered ChahSamosa vendor
     * and opens their Express Walk-In QR Counter immediately.
     */
    fun openVendorFromRegisteredQr(vendorId: String) {
        val cleaned = vendorId.trim()
        if (!cleaned.startsWith("vnd_") && !cleaned.startsWith("vendor_")) {
            AppToastBus.showError("Invalid QR code. Scan a registered ChahSamosa Tapri counter QR.")
            return
        }
        menuJob?.cancel()
        menuJob = viewModelScope.launch {
            _uiState.update { it.copy(menuLoading = true, menuError = null) }
            when (val res = repository.fetchVendorMenu(cleaned)) {
                is ApiResult.Success -> {
                    val (vendor, items) = res.data
                    if (!vendor.isOpen) {
                        _uiState.update { it.copy(menuLoading = false) }
                        AppToastBus.showError("${vendor.name} is currently closed and not accepting orders.")
                        return@launch
                    }
                    menuCache[cleaned] = System.currentTimeMillis() to res.data
                    _uiState.update { state ->
                        val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != cleaned
                        state.copy(
                            menuLoading = false,
                            activeVendor = vendor,
                            menuItems = items,
                            orderMode = "WALKIN_QR",
                            pickupSlotMinutes = 0,
                            cart = if (shouldClearCart) emptyMap() else state.cart,
                            checkoutError = null,
                        )
                    }
                    AppToastBus.showSuccess("Connected to ${vendor.name} Express Counter!")
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(menuLoading = false) }
                    AppToastBus.showError("Unregistered QR code. Please scan an official ChahSamosa Tapri QR.")
                }
            }
        }
    }

    /**
     * Reorders a past order dynamically using LIVE menu prices & current discount/coin eligibility
     * (never checks or locks the previous discounted paidPaise amount!).
     */
    fun repeatOrder(order: OrderToken) {
        if (_uiState.value.reorderingOrderId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(reorderingOrderId = order.id) }
            // Resolve real order items if local cache snapshot did not have them populated yet
            var resolvedItems = order.items
            if (resolvedItems.isEmpty() && currentUserId.isNotBlank() && repository.isOnlineNow()) {
                val freshOrders = repository.fetchMyOrders(currentUserId)
                if (freshOrders is ApiResult.Success) {
                    resolvedItems = freshOrders.data.firstOrNull { it.id == order.id }?.items.orEmpty()
                }
            }
            when (val res = repository.fetchVendorMenu(order.vendorId)) {
                is ApiResult.Success -> {
                    val (vendor, items) = res.data
                    if (!vendor.isOpen) {
                        _uiState.update { it.copy(reorderingOrderId = null) }
                        AppToastBus.showError("${vendor.name} is currently closed.")
                        return@launch
                    }
                    menuCache[order.vendorId] = System.currentTimeMillis() to res.data
                    val menuById = items.associateBy { it.id }
                    val menuByName = items.associateBy { it.name.trim().lowercase() }
                    val restoredCart = linkedMapOf<String, CartLine>()
                    for (line in resolvedItems) {
                        val matched = menuById[line.menuItemId] ?: menuByName[line.itemName.trim().lowercase()]
                        if (matched != null && matched.isAvailable && matched.isAvailableToday) {
                            val maxAllowed = if (matched.isAutoStock) 25 else matched.stockQty
                            val targetQty = line.qty.coerceIn(0, maxAllowed)
                            if (targetQty > 0) {
                                restoredCart[matched.id] = CartLine(matched, targetQty)
                            }
                        }
                    }
                    val targetMode = if (vendor.acceptsPreorders) "PREORDER" else "WALKIN_QR"
                    var computedNet = 0
                    _uiState.update { state ->
                        val nextState = state.copy(
                            reorderingOrderId = null,
                            activeVendor = vendor,
                            menuItems = items,
                            cart = restoredCart,
                            redeemChahCoins = false,
                            orderMode = targetMode,
                            checkoutError = null,
                            menuError = null,
                        )
                        computedNet = nextState.netPayablePaise
                        nextState
                    }
                    if (restoredCart.isNotEmpty()) {
                        val totalQty = restoredCart.values.sumOf { it.quantity }
                        AppToastBus.showSuccess("Loaded $totalQty item(s) • Current payable ${formatRupees(computedNet)}")
                    } else {
                        AppToastBus.showError("Previous items are currently out of stock — pick fresh items from ${vendor.name}.")
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(reorderingOrderId = null) }
                    AppToastBus.showError("Could not load ${order.vendorName} menu. Please try again.")
                }
            }
        }
    }

    fun closeVendorMenu() {
        menuJob?.cancel()
        _uiState.update { it.copy(activeVendor = null, menuError = null, checkoutError = null) }
    }

    fun updateCartItem(item: MenuItem, delta: Int) {
        var unlockedPromo: DiscountCelebrationData? = null
        _uiState.update { state ->
            val hadPromo = state.instantPromoDiscountPaise > 0
            val current = state.cart[item.id]?.quantity ?: 0
            val maxAllowed = if (item.isAutoStock) 25 else item.stockQty
            val next = (current + delta).coerceIn(0, maxAllowed)
            val mutable = state.cart.toMutableMap()
            if (next == 0) mutable.remove(item.id) else mutable[item.id] = CartLine(item, next)
            val updated = state.copy(cart = mutable, checkoutError = null)
            val newPromo = updated.instantPromoDiscountPaise
            if (!hadPromo && newPromo > 0) {
                unlockedPromo = DiscountCelebrationData(
                    headline = if (updated.wallet.isChahPassActive) "ChahPass Discount Unlocked!" else "Instant Discount Applied!",
                    subtitle = "Yay! You save ${formatRupees(newPromo)} on this order",
                    badgeSymbol = "%",
                )
            }
            updated.copy(discountCelebration = unlockedPromo ?: updated.discountCelebration)
        }
    }

    fun setOrderMode(mode: String) {
        val vendor = _uiState.value.activeVendor
        if (mode == "PREORDER" && vendor != null && !vendor.acceptsPreorders) {
            AppToastBus.showError("This counter is currently only accepting walk-in orders.")
            return
        }
        _uiState.update { it.copy(orderMode = mode) }
    }

    fun setPickupSlotMinutes(minutes: Int) {
        _uiState.update { it.copy(pickupSlotMinutes = minutes.coerceIn(5, 60)) }
    }

    fun setRedeemChahCoins(enabled: Boolean) {
        _uiState.update { state ->
            val nextState = state.copy(redeemChahCoins = enabled, checkoutError = null)
            val celebration = if (enabled && nextState.chahCoinsDiscountPaise > 0) {
                DiscountCelebrationData(
                    headline = "ChahCoins Applied!",
                    subtitle = "You save ${formatRupees(nextState.chahCoinsDiscountPaise)} (${nextState.chahCoinsRedeemableCount} coins) on this order",
                    badgeSymbol = "₹",
                )
            } else {
                state.discountCelebration
            }
            nextState.copy(discountCelebration = celebration)
        }
    }

    /**
     * Step 1 of Direct Razorpay UPI Checkout: creates a server-side Razorpay Order (with
     * Razorpay Route split attached when vendor is linked) and triggers the native Razorpay SDK.
     */
    fun placeOrder(userLat: Double?, userLng: Double?) {
        val state = _uiState.value
        val vendor = state.activeVendor ?: return
        if (state.cart.isEmpty()) return

        val payablePaise = state.netPayablePaise
        val itemsPayload = state.cart.values.map { it.item.id to it.quantity }
        val slotMins = if (state.orderMode == "PREORDER") state.pickupSlotMinutes else 0
        val resolvedLat = userLat ?: state.userLat
        val resolvedLng = userLng ?: state.userLng
        val checkoutKey = UUID.randomUUID().toString()
        val serverCheckoutIntent: Map<String, Any> = buildMap {
            put("vendorId", vendor.id)
            put("orderMode", state.orderMode)
            put("paymentMethod", "RAZORPAY")
            put("redeemChahCoins", state.redeemChahCoins)
            put("expectedInstantPromoPaise", state.instantPromoDiscountPaise)
            put("expectedCoinsRedeemed", state.chahCoinsRedeemableCount)
            put("expectedCoinsDiscountPaise", state.chahCoinsDiscountPaise)
            put("expectedPaidPaise", payablePaise)
            put("pickupSlotMinutes", slotMins)
            put("items", itemsPayload.map { mapOf("menuItemId" to it.first, "qty" to it.second) })
            if (resolvedLat != null) put("userLat", resolvedLat)
            if (resolvedLng != null) put("userLng", resolvedLng)
        }

        viewModelScope.launch {
            _uiState.update { it.copy(checkoutLoading = true, checkoutError = null) }
            when (
                val rzpRes = repository.createRazorpayOrder(
                    amountPaise = payablePaise,
                    purpose = "ORDER",
                    vendorId = vendor.id,
                    checkoutPayload = serverCheckoutIntent,
                    idempotencyKey = checkoutKey,
                )
            ) {
                is ApiResult.Error -> {
                    AppToastBus.showError(rzpRes.detail)
                    _uiState.update { it.copy(checkoutLoading = false, checkoutError = null) }
                    openVendorMenu(
                        vendorId = vendor.id,
                        mode = state.orderMode,
                        forceRefresh = true,
                        serverBypassCache = true,
                    )
                    refreshDiscovery(currentZoneId, forceRefresh = true, serverBypassCache = true)
                }
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        pendingRazorpayLaunch = PendingRazorpayLaunch(
                            purpose = "ORDER",
                            keyId = rzpRes.data.keyId,
                            razorpayOrderId = rzpRes.data.razorpayOrderId,
                            amountPaise = rzpRes.data.amountPaise,
                            description = "Order at ${vendor.name} (${state.cartItemCount} items)",
                            paymentProvider = rzpRes.data.paymentProvider,
                            upiIntentUri = rzpRes.data.upiIntentUri,
                            vendorId = vendor.id,
                            orderMode = state.orderMode,
                            pickupSlotMinutes = slotMins,
                            items = itemsPayload,
                            redeemChahCoins = state.redeemChahCoins,
                            userLat = resolvedLat,
                            userLng = resolvedLng,
                            idempotencyKey = checkoutKey,
                        ),
                    )
                }
            }
        }
    }

    /**
     * Step 1 of ChahPass ₹99/month Membership activation via UPI Intent / Checkout.
     */
    fun startChahPassPurchase() {
        val checkoutKey = UUID.randomUUID().toString()
        viewModelScope.launch {
            _uiState.update { it.copy(walletLoading = true, walletError = null, walletActionMessage = null) }
            when (
                val orderRes = repository.createRazorpayOrder(
                    amountPaise = 9900,
                    purpose = "CHAHPASS",
                    idempotencyKey = checkoutKey,
                )
            ) {
                is ApiResult.Error -> _uiState.update { it.copy(walletLoading = false, walletError = orderRes) }
                is ApiResult.Success -> _uiState.update {
                    val pct = _uiState.value.chahPassDiscountBps / 100
                    it.copy(
                        pendingRazorpayLaunch = PendingRazorpayLaunch(
                            purpose = "CHAHPASS",
                            keyId = orderRes.data.keyId,
                            razorpayOrderId = orderRes.data.razorpayOrderId,
                            amountPaise = orderRes.data.amountPaise,
                            description = "ChahPass 30-Day Membership (${pct}% Instant Off + ${_uiState.value.chahPassBonusCoins} ChahCoins)",
                            paymentProvider = orderRes.data.paymentProvider,
                            upiIntentUri = orderRes.data.upiIntentUri,
                            idempotencyKey = checkoutKey,
                        ),
                    )
                }
            }
        }
    }

    fun consumePendingRazorpayLaunch() {
        _uiState.update { it.copy(pendingRazorpayLaunch = null) }
    }

    fun markDirectUpiIntentLaunched(gatewayOrderId: String) {
        _uiState.update { it.copy(pendingRazorpayLaunch = null, activeDirectUpiOrderId = gatewayOrderId) }
    }

    /**
     * Called automatically when the customer returns from Google Pay / PhonePe / Paytm UPI Intent.
     * Verifies payment directly with the 0% MDR PG backend and confirms the order token immediately.
     */
    fun verifyActiveDirectUpiIntent() {
        val gatewayOrderId = _uiState.value.activeDirectUpiOrderId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(checkoutLoading = true) }
            var confirmed = false
            for (attempt in 1..3) {
                when (val res = repository.verifyUpiPaymentStatus(gatewayOrderId)) {
                    is ApiResult.Success -> {
                        if (res.data.paid) {
                            confirmed = true
                            break
                        }
                    }
                    is ApiResult.Error -> Unit
                }
                if (attempt < 3) delay(1200L)
            }
            _uiState.update {
                it.copy(
                    activeDirectUpiOrderId = null,
                    checkoutLoading = false,
                    walletLoading = false,
                    cart = if (confirmed) emptyMap() else it.cart,
                    activeVendor = if (confirmed) null else it.activeVendor,
                )
            }
            if (confirmed) {
                AppToastBus.showSuccess("UPI Payment confirmed! Your pickup token is ready.")
                refreshOrders(forceRefresh = true)
                refreshWallet(forceRefresh = true)
            } else {
                AppToastBus.showError("UPI payment not confirmed yet. If deducted, pull to refresh Orders — it will auto-recover.")
                refreshOrders(forceRefresh = true)
            }
        }
    }

    fun emailOrderReceipt(orderId: String) {
        if (_uiState.value.emailingOrderId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(emailingOrderId = orderId) }
            when (val res = repository.emailOrderReceipt(orderId)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            emailingOrderId = null,
                            orders = state.orders.map { if (it.id == orderId) it.copy(receiptEmailed = true) else it },
                        )
                    }
                    AppToastBus.showSuccess("Tax invoice emailed to ${res.data.email}!")
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(emailingOrderId = null) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    fun refreshReferrals(forceRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            currentUserId.isNotBlank() &&
            referralsFetchedUserId == currentUserId &&
            _uiState.value.referralOverview != null &&
            (now - referralsFetchedAtMs) < WALLET_TTL_MS
        ) {
            return
        }
        if (!repository.isOnlineNow()) return
        viewModelScope.launch {
            _uiState.update { it.copy(referralLoading = true) }
            when (val res = repository.fetchMyReferrals(userId = currentUserId.ifBlank { "me" })) {
                is ApiResult.Success -> {
                    referralsFetchedUserId = currentUserId
                    referralsFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(referralLoading = false, referralOverview = res.data) }
                }
                is ApiResult.Error -> _uiState.update { it.copy(referralLoading = false) }
            }
        }
    }

    fun applyReferralCode(code: String) {
        val clean = code.trim().uppercase()
        if (clean.length < 6) {
            AppToastBus.showError("Enter a valid RFUSR or RFVND referral code.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(referralApplying = true) }
            when (val res = repository.applyReferralCode(clean)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            referralApplying = false,
                            discountCelebration = DiscountCelebrationData(
                                headline = "Code ${res.data.appliedCode} Applied!",
                                subtitle = "Linked cleanly • Valid on your 1st ₹100+ order within 30 days",
                                badgeSymbol = "%",
                            ),
                        )
                    }
                    AppToastBus.showSuccess("Code ${res.data.appliedCode} applied! Complete your first ₹100+ order within 30 days.")
                    refreshReferrals(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(referralApplying = false) }
                    AppToastBus.showError(res.detail)
                }
            }
        }
    }

    private fun serializePendingRecovery(launch: PendingRazorpayLaunch, proof: RazorpayPaymentProof): String {
        val itemsArr = JSONArray()
        for ((id, qty) in launch.items) {
            itemsArr.put(JSONObject().put("id", id).put("qty", qty))
        }
        return JSONObject().apply {
            put("purpose", launch.purpose)
            put("vendorId", launch.vendorId.orEmpty())
            put("orderMode", launch.orderMode)
            put("pickupSlotMinutes", launch.pickupSlotMinutes)
            put("redeemChahCoins", launch.redeemChahCoins)
            if (launch.userLat != null) put("userLat", launch.userLat)
            if (launch.userLng != null) put("userLng", launch.userLng)
            put("idempotencyKey", launch.idempotencyKey)
            put("items", itemsArr)
            put("razorpayOrderId", proof.razorpayOrderId)
            put("razorpayPaymentId", proof.razorpayPaymentId)
            put("razorpaySignature", proof.razorpaySignature)
        }.toString()
    }

    fun recoverPendingPaymentIfAny() {
        viewModelScope.launch {
            val raw = repository.getPendingPaymentRecoveryJson() ?: return@launch
            if (raw.isBlank()) return@launch
            val parsed = runCatching {
                val obj = JSONObject(raw)
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until itemsArr.length()) {
                        val itemObj = itemsArr.optJSONObject(i) ?: continue
                        val id = itemObj.optString("id", "")
                        val qty = itemObj.optInt("qty", 0)
                        if (id.isNotBlank() && qty > 0) add(id to qty)
                    }
                }
                val launch = PendingRazorpayLaunch(
                    purpose = obj.optString("purpose", "ORDER"),
                    keyId = "",
                    razorpayOrderId = obj.optString("razorpayOrderId", ""),
                    amountPaise = 0,
                    description = "",
                    vendorId = obj.optString("vendorId", "").takeIf { it.isNotBlank() },
                    orderMode = obj.optString("orderMode", "PREORDER"),
                    pickupSlotMinutes = obj.optInt("pickupSlotMinutes", 0),
                    items = items,
                    redeemChahCoins = obj.optBoolean("redeemChahCoins", false),
                    userLat = if (obj.has("userLat")) obj.optDouble("userLat") else null,
                    userLng = if (obj.has("userLng")) obj.optDouble("userLng") else null,
                    idempotencyKey = obj.optString("idempotencyKey", UUID.randomUUID().toString()),
                )
                val proof = RazorpayPaymentProof(
                    razorpayOrderId = obj.optString("razorpayOrderId", ""),
                    razorpayPaymentId = obj.optString("razorpayPaymentId", ""),
                    razorpaySignature = obj.optString("razorpaySignature", ""),
                )
                launch to proof
            }.getOrNull() ?: run {
                repository.clearPendingPaymentRecoveryJson()
                return@launch
            }
            onRazorpayPaymentSuccess(parsed.first, parsed.second)
        }
    }

    fun onRazorpayPaymentSuccess(launch: PendingRazorpayLaunch, proof: RazorpayPaymentProof) {
        viewModelScope.launch {
            // Execute inside NonCancellable so pressing Back or navigating away NEVER drops a confirmed UPI payment!
            withContext(NonCancellable) {
                repository.savePendingPaymentRecoveryJson(serializePendingRecovery(launch, proof))
                if (launch.purpose == "CHAHPASS") {
                    when (
                        val res = repository.activateChahPass(
                            razorpayOrderId = proof.razorpayOrderId,
                            razorpayPaymentId = proof.razorpayPaymentId,
                            razorpaySignature = proof.razorpaySignature,
                        )
                    ) {
                        is ApiResult.Success -> {
                            repository.clearPendingPaymentRecoveryJson()
                            _uiState.update {
                                it.copy(
                                    walletLoading = false,
                                    walletActionMessage = "ChahPass activated for 30 days! +${res.data.bonusChahCoins} bonus ChahCoins credited.",
                                    discountCelebration = DiscountCelebrationData(
                                        headline = "ChahPass Activated!",
                                        subtitle = "${it.chahPassDiscountBps / 100}% instant OFF + ${res.data.bonusChahCoins} bonus ChahCoins unlocked",
                                        badgeSymbol = "★",
                                    ),
                                )
                            }
                            refreshWallet(forceRefresh = true)
                        }
                        is ApiResult.Error -> {
                            if (res.code == "DUPLICATE_PAYMENT_PROOF") {
                                repository.clearPendingPaymentRecoveryJson()
                                _uiState.update { it.copy(walletLoading = false) }
                                refreshWallet(forceRefresh = true)
                            } else {
                                _uiState.update { it.copy(walletLoading = false, walletError = res) }
                            }
                        }
                    }
                } else {
                    val vendorId = launch.vendorId ?: run {
                        repository.clearPendingPaymentRecoveryJson()
                        return@withContext
                    }
                    when (
                        val res = repository.executeCheckoutTrigger(
                            vendorId = vendorId,
                            orderMode = launch.orderMode,
                            paymentMethod = "RAZORPAY",
                            items = launch.items,
                            userLat = launch.userLat,
                            userLng = launch.userLng,
                            redeemChahCoins = launch.redeemChahCoins,
                            pickupSlotMinutes = launch.pickupSlotMinutes,
                            razorpayOrderId = proof.razorpayOrderId,
                            razorpayPaymentId = proof.razorpayPaymentId,
                            razorpaySignature = proof.razorpaySignature,
                            idempotencyKey = launch.idempotencyKey,
                        )
                    ) {
                        is ApiResult.Success -> {
                            repository.clearPendingPaymentRecoveryJson()
                            val tokenCode = res.data.result?.tokenCode
                            menuCache.remove(vendorId)
                            _uiState.update {
                                it.copy(
                                    checkoutLoading = false,
                                    cart = emptyMap(),
                                    redeemChahCoins = false,
                                    activeVendor = null,
                                    lastCreatedTokenCode = tokenCode,
                                )
                            }
                            AppToastBus.showSuccess(tokenCode?.let { "Order #$it confirmed! Tracking counter live." } ?: "Order confirmed!")
                            repository.webSocketClient.connect(vendorId, "CUSTOMER")
                            refreshOrders(forceRefresh = true)
                            refreshWallet(forceRefresh = true)
                            refreshDiscovery(currentZoneId, forceRefresh = true)
                        }
                        is ApiResult.Error -> {
                            when (res.code) {
                                "DUPLICATE_PAYMENT_PROOF" -> {
                                    repository.clearPendingPaymentRecoveryJson()
                                    _uiState.update {
                                        it.copy(
                                            checkoutLoading = false,
                                            cart = emptyMap(),
                                            redeemChahCoins = false,
                                            activeVendor = null,
                                        )
                                    }
                                    AppToastBus.showSuccess("Order confirmed! Loading your live pickup token.")
                                    refreshOrders(forceRefresh = true)
                                    refreshWallet(forceRefresh = true)
                                }
                                "STOCK_FAILED_AUTO_REFUNDED" -> {
                                    repository.clearPendingPaymentRecoveryJson()
                                    menuCache.remove(vendorId)
                                    _uiState.update {
                                        it.copy(
                                            checkoutLoading = false,
                                            cart = emptyMap(),
                                            redeemChahCoins = false,
                                            activeVendor = null,
                                            checkoutError = null,
                                        )
                                    }
                                    AppToastBus.showError(res.detail)
                                    refreshOrders(forceRefresh = true)
                                    refreshWallet(forceRefresh = true)
                                    refreshDiscovery(currentZoneId, forceRefresh = true, serverBypassCache = true)
                                }
                                else -> {
                                    AppToastBus.showError(res.detail)
                                    _uiState.update { it.copy(checkoutLoading = false, checkoutError = null) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun onRazorpayPaymentFailed(launch: PendingRazorpayLaunch, code: Int, message: String) {
        android.util.Log.w("ChahPay", "Razorpay payment did not complete: code=$code msg=$message")
        val cleanMsg = if (code == 0 || message.contains("cancel", ignoreCase = true)) {
            "Payment was cancelled."
        } else {
            "UPI payment did not complete. Please try again."
        }
        AppToastBus.showError(cleanMsg)
        if (launch.purpose == "CHAHPASS") {
            _uiState.update { it.copy(walletLoading = false, walletError = null) }
        } else {
            _uiState.update { it.copy(checkoutLoading = false, checkoutError = null) }
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(cancellingOrderId = orderId, ordersError = null) }
            when (val res = repository.cancelOrder(orderId)) {
                is ApiResult.Success -> {
                    val refundNote = res.data.refundId?.let { " Refund ID: $it." }.orEmpty()
                    val coinsNote = if (res.data.restoredChahCoins > 0) " +${res.data.restoredChahCoins} ChahCoins restored." else ""
                    _uiState.update { it.copy(cancellingOrderId = null) }
                    AppToastBus.showSuccess("${res.data.message}$refundNote$coinsNote")
                    refreshOrders(forceRefresh = true)
                    refreshWallet(forceRefresh = true)
                }
                is ApiResult.Error -> {
                    AppToastBus.showError(res.detail)
                    _uiState.update { it.copy(cancellingOrderId = null, ordersError = null) }
                }
            }
        }
    }

    fun rateOrder(
        orderId: String,
        foodRating: Int,
        hygieneScore: Int,
        freshnessScore: Int = 100,
        reviewNote: String? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(ratingOrderId = orderId, ordersError = null) }
            when (val res = repository.rateServedOrder(orderId, foodRating, hygieneScore, freshnessScore, reviewNote)) {
                is ApiResult.Success -> {
                    val now = System.currentTimeMillis()
                    menuCache.remove(res.data.vendorId)
                    _uiState.update { state ->
                        state.copy(
                            ratingOrderId = null,
                            orders = state.orders.map { o ->
                                if (o.id == orderId) {
                                    o.copy(
                                        foodRating = res.data.foodRating,
                                        hygieneRating = res.data.hygieneScore,
                                        freshnessRating = res.data.freshnessScore,
                                        ratedAt = now,
                                    )
                                } else o
                            },
                            vendors = state.vendors.map { v ->
                                if (v.id == res.data.vendorId) {
                                    v.copy(
                                        rating = res.data.vendorAvgRating,
                                        hygieneScore = res.data.vendorAvgHygiene,
                                        avgFreshnessScore = res.data.vendorAvgFreshness,
                                        ratingCount = res.data.vendorRatingCount,
                                    )
                                } else v
                            },
                        )
                    }
                    AppToastBus.showSuccess("Thanks! Rated ${res.data.foodRating}★ Food, ${res.data.hygieneScore}% Hygiene & ${res.data.freshnessScore}% Freshness.")
                    refreshOrders(forceRefresh = true)
                    refreshDiscovery(currentZoneId, forceRefresh = true)
                }
                is ApiResult.Error -> {
                    AppToastBus.showError(res.detail)
                    _uiState.update { it.copy(ratingOrderId = null, ordersError = null) }
                }
            }
        }
    }

    fun consumeLastCreatedToken() {
        _uiState.update { it.copy(lastCreatedTokenCode = null) }
    }

    fun refreshOrders(forceRefresh: Boolean = true) {
        if (currentUserId.isBlank()) return
        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            ordersFetchedUserId == currentUserId &&
            (now - ordersFetchedAtMs) < ORDERS_TTL_MS
        ) {
            return
        }
        if (!repository.isOnlineNow()) {
            if (forceRefresh) AppToastBus.showError("No internet connection — showing saved orders.")
            return
        }
        if (ordersJob?.isActive == true && !forceRefresh) return
        ordersJob?.cancel()
        ordersJob = viewModelScope.launch {
            _uiState.update { it.copy(ordersLoading = true, ordersError = null) }
            when (val res = repository.fetchMyOrders(currentUserId)) {
                is ApiResult.Success -> {
                    ordersFetchedUserId = currentUserId
                    ordersFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(ordersLoading = false, orders = res.data) }
                    val activeOrder = res.data.firstOrNull { it.status in listOf("NEW", "FRYING", "READY") }
                    if (activeOrder != null) {
                        repository.webSocketClient.connect(activeOrder.vendorId, "CUSTOMER")
                    }
                }
                is ApiResult.Error -> _uiState.update { state ->
                    val suppressError = state.orders.isNotEmpty() && res.code == "NETWORK_UNREACHABLE"
                    state.copy(ordersLoading = false, ordersError = if (suppressError) null else res)
                }
            }
        }
    }

    fun refreshWallet(forceRefresh: Boolean = true) {
        if (currentUserId.isBlank()) return
        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            walletFetchedUserId == currentUserId &&
            (now - walletFetchedAtMs) < WALLET_TTL_MS
        ) {
            return
        }
        if (!repository.isOnlineNow()) {
            if (forceRefresh) AppToastBus.showError("No internet connection — showing saved ChahPass.")
            return
        }
        if (walletJob?.isActive == true && !forceRefresh) return
        walletJob?.cancel()
        walletJob = viewModelScope.launch {
            _uiState.update { it.copy(walletLoading = true, walletError = null) }
            when (val res = repository.fetchMyWallet(currentUserId)) {
                is ApiResult.Success -> {
                    walletFetchedUserId = currentUserId
                    walletFetchedAtMs = System.currentTimeMillis()
                    _uiState.update {
                        it.copy(walletLoading = false, wallet = res.data.first, walletLedger = res.data.second)
                    }
                }
                is ApiResult.Error -> _uiState.update { state ->
                    val suppressError = (state.walletLedger.isNotEmpty() || state.wallet.chahCoinsBalance > 0) && res.code == "NETWORK_UNREACHABLE"
                    state.copy(walletLoading = false, walletError = if (suppressError) null else res)
                }
            }
        }
    }

    fun refreshLeaderboard(
        zoneId: String = currentZoneId,
        forceRefresh: Boolean = true,
        serverBypassCache: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            leaderboardFetchedZoneId == zoneId &&
            (now - leaderboardFetchedAtMs) < LEADERBOARD_TTL_MS
        ) {
            return
        }
        if (!repository.isOnlineNow()) return
        if (leaderboardJob?.isActive == true && !forceRefresh) return
        leaderboardJob?.cancel()
        leaderboardJob = viewModelScope.launch {
            when (val res = repository.fetchLeaderboard(zoneId, forceFresh = serverBypassCache)) {
                is ApiResult.Success -> {
                    leaderboardFetchedZoneId = zoneId
                    leaderboardFetchedAtMs = System.currentTimeMillis()
                    _uiState.update {
                        it.copy(
                            leaderboardMonth = res.data.first,
                            topCustomers = res.data.second,
                            topVendors = res.data.third,
                        )
                    }
                }
                is ApiResult.Error -> Unit
            }
        }
    }

    fun sendSupportMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val userMsg = SupportChatMessage(UUID.randomUUID().toString(), true, trimmed, System.currentTimeMillis())
        val activeOrderId = _uiState.value.orders.firstOrNull()?.id

        viewModelScope.launch {
            var afterUser: List<SupportChatMessage> = emptyList()
            _uiState.update {
                afterUser = it.chatMessages + userMsg
                it.copy(
                    chatMessages = afterUser,
                    chatSending = true,
                    chatError = null,
                )
            }
            repository.saveSupportChat(afterUser)
            when (val res = repository.sendAiSupportMessage(trimmed, activeOrderId, currentZoneId)) {
                is ApiResult.Success -> {
                    val replyMsg = SupportChatMessage(UUID.randomUUID().toString(), false, res.data, System.currentTimeMillis())
                    var afterReply: List<SupportChatMessage> = emptyList()
                    _uiState.update {
                        afterReply = it.chatMessages + replyMsg
                        it.copy(chatMessages = afterReply, chatSending = false)
                    }
                    repository.saveSupportChat(afterReply)
                }
                is ApiResult.Error -> _uiState.update { it.copy(chatSending = false, chatError = res) }
            }
        }
    }

    fun deleteChatMessage(messageId: String) {
        viewModelScope.launch {
            var updated: List<SupportChatMessage> = emptyList()
            _uiState.update { state ->
                updated = state.chatMessages.filterNot { it.id == messageId }
                state.copy(chatMessages = updated)
            }
            repository.saveSupportChat(updated)
        }
    }

    fun clearAllSupportChat() {
        viewModelScope.launch {
            _uiState.update { it.copy(chatMessages = emptyList(), chatError = null) }
            repository.clearSupportChat()
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(liveWebSocketBanner = null, walletActionMessage = null) }
    }

    fun syncPushToken(fcmToken: String, role: String = "CUSTOMER", zoneId: String = currentZoneId) {
        if (fcmToken.isBlank()) return
        viewModelScope.launch {
            repository.registerDevicePushToken(fcmToken, role, zoneId)
            refreshPushDiagnostics()
        }
    }

    fun refreshPushDiagnostics() {
        if (!repository.isOnlineNow()) return
        viewModelScope.launch {
            _uiState.update { it.copy(pushDiagnosticsLoading = true) }
            when (val res = repository.fetchPushDiagnostics("CUSTOMER")) {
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
            when (val res = repository.sendTestPush("CUSTOMER")) {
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
        private const val DISCOVERY_TTL_MS = 120_000L
        private const val ORDERS_TTL_MS = 120_000L
        private const val WALLET_TTL_MS = 120_000L
        private const val LEADERBOARD_TTL_MS = 180_000L
        private const val MENU_TTL_MS = 120_000L
        private const val MANUAL_REFRESH_COOLDOWN_MS = 60_000L
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CustomerViewModel(repository) as T
    }
}
