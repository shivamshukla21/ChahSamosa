package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.RazorpayPaymentProof
import com.example.data.repository.ChahSamosaRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.BootstrapConfig
import com.example.domain.model.CartLine
import com.example.domain.model.FreshBatchAlert
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.MenuItem
import com.example.domain.model.OrderToken
import com.example.domain.model.PincodeMicroDivision
import com.example.domain.model.SupportChatMessage
import com.example.domain.model.TapriVendor
import com.example.domain.model.VendorLeaderboardEntry
import com.example.domain.model.WalletLedgerItem
import com.example.domain.model.WalletSummary
import com.example.ui.common.calculateDistanceMeters
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingRazorpayLaunch(
    val purpose: String, // "ORDER" or "CHAHPASS"
    val keyId: String,
    val razorpayOrderId: String,
    val amountPaise: Int,
    val description: String,
    val vendorId: String? = null,
    val orderMode: String = "PREORDER",
    val items: List<Pair<String, Int>> = emptyList(),
    val redeemChahCoins: Boolean = false,
    val userLat: Double? = null,
    val userLng: Double? = null,
)

data class CustomerUiState(
    val isLoadingDiscovery: Boolean = false,
    val selectedCategory: String = "All",
    val selectedPincode: String? = null,
    val pincodes: List<PincodeMicroDivision> = emptyList(),
    val userLat: Double? = null,
    val userLng: Double? = null,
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
    val ordersError: ApiResult.Error? = null,
    val liveWebSocketBanner: String? = null,
    // ChahPass Membership, ChahCoins & Leaderboard
    val wallet: WalletSummary = WalletSummary(0, 0, 0, 0, 0L),
    val walletLedger: List<WalletLedgerItem> = emptyList(),
    val walletLoading: Boolean = false,
    val walletActionMessage: String? = null,
    val walletError: ApiResult.Error? = null,
    val leaderboardMonth: String = "",
    val topCustomers: List<LeaderboardEntry> = emptyList(),
    val topVendors: List<VendorLeaderboardEntry> = emptyList(),
    // Dynamic pricing rules synced from /bootstrap (0-hardcoding)
    val chahPassDiscountBps: Int = 500,
    val chahPassMaxDiscountPaise: Int = 1500,
    val chahPassBonusCoins: Int = 10,
    val nonPassInstantDiscountBps: Int = 0,
    val chahCoinValuePaise: Int = 50,
    val chahCoinsRedeemBalancePct: Int = 20,
    val chahCoinsRedeemMaxOrderPct: Int = 15,
    // Cloudflare Workers AI Support Chat
    val chatMessages: List<SupportChatMessage> = emptyList(),
    val chatSending: Boolean = false,
    val chatError: ApiResult.Error? = null,
) {
    val cartSubtotalPaise: Int get() = cart.values.sumOf { it.lineTotalPaise }
    val cartItemCount: Int get() = cart.values.sumOf { it.quantity }

    val chahPassDiscountPaise: Int
        get() = if (wallet.isChahPassActive && cartSubtotalPaise >= 2500) {
            minOf(chahPassMaxDiscountPaise, ((cartSubtotalPaise * chahPassDiscountBps) + 5_000) / 10_000)
        } else 0

    val nonPassInstantDiscountPaise: Int
        get() = if (!wallet.isChahPassActive && cartSubtotalPaise >= 2500 && nonPassInstantDiscountBps > 0) {
            ((cartSubtotalPaise * nonPassInstantDiscountBps) + 5_000) / 10_000
        } else 0

    val instantPromoDiscountPaise: Int
        get() = chahPassDiscountPaise + nonPassInstantDiscountPaise

    val chahCoinsRedeemableCount: Int
        get() {
            if (!redeemChahCoins || wallet.chahCoinsBalance <= 0 || cartSubtotalPaise < 2500) return 0
            val afterInstant = (cartSubtotalPaise - instantPromoDiscountPaise).coerceAtLeast(100)
            val coinVal = chahCoinValuePaise.coerceAtLeast(10)
            val maxByLeftBalance = (wallet.chahCoinsBalance * chahCoinsRedeemBalancePct) / 100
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

    // TTL in-memory cache metadata to prevent redundant GET hits on tab switches
    private var discoveryFetchedKey: String = ""
    private var discoveryFetchedAtMs: Long = 0L
    private var ordersFetchedUserId: String = ""
    private var ordersFetchedAtMs: Long = 0L
    private var walletFetchedUserId: String = ""
    private var walletFetchedAtMs: Long = 0L
    private var leaderboardFetchedZoneId: String = ""
    private var leaderboardFetchedAtMs: Long = 0L
    private val menuCache = mutableMapOf<String, Pair<Long, Pair<TapriVendor, List<MenuItem>>>>()

    private var currentZoneId: String = "zone_delhi"
    private var currentUserId: String = ""

    init {
        viewModelScope.launch {
            repository.webSocketClient.events.collect { event ->
                when (event.type) {
                    "ORDER_STATUS_CHANGED" -> {
                        val banner = "Token #${event.tokenCode} is now ${event.status}!"
                        _uiState.update { state ->
                            state.copy(
                                liveWebSocketBanner = banner,
                                orders = state.orders.map { o ->
                                    if (o.id == event.orderId && !event.status.isNullOrBlank()) o.copy(status = event.status) else o
                                },
                            )
                        }
                    }
                    "FRESH_BATCH_ALERT" -> {
                        if (!event.message.isNullOrBlank()) {
                            _uiState.update { it.copy(liveWebSocketBanner = event.message) }
                            refreshDiscovery(currentZoneId, forceRefresh = true)
                        }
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
            refreshDiscovery(zoneId, pincode = null, forceRefresh = zoneChanged)
            refreshLeaderboard(zoneId, forceRefresh = zoneChanged)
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
            refreshOrders(forceRefresh = userChanged)
            refreshWallet(forceRefresh = userChanged)
            viewModelScope.launch {
                val savedChat = repository.loadSavedSupportChat()
                if (savedChat.isNotEmpty()) {
                    _uiState.update { state ->
                        if (state.chatMessages.isEmpty()) state.copy(chatMessages = savedChat) else state
                    }
                }
            }
        }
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
                chahCoinValuePaise = bootstrap.chahCoinValuePaise,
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

    fun updateCustomerLocation(lat: Double, lng: Double) {
        _uiState.update { state ->
            state.copy(
                userLat = lat,
                userLng = lng,
                vendors = sortByDistanceIfAvailable(state.vendors, lat, lng),
                liveWebSocketBanner = "Sorted nearby Tapris closest to your GPS location!",
            )
        }
    }

    fun refreshDiscovery(
        zoneId: String = currentZoneId,
        pincode: String? = _uiState.value.selectedPincode,
        forceRefresh: Boolean = true,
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
        if (discoveryJob?.isActive == true && !forceRefresh && discoveryFetchedKey == cacheKey) return
        discoveryJob?.cancel()
        discoveryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDiscovery = true, discoveryError = null) }
            when (val res = repository.fetchZoneVendors(zoneId, pincode)) {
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
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoadingDiscovery = false, discoveryError = res)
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

    fun openVendorMenu(vendorId: String, mode: String = "PREORDER", forceRefresh: Boolean = false) {
        // Fire non-blocking telemetry in background so menu fetch starts immediately
        viewModelScope.launch {
            repository.recordEngagement(vendorId, if (mode == "WALKIN_QR") "QR_SCAN" else "MENU_VIEW", 40)
        }

        val cached = menuCache[vendorId]
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && (now - cached.first) < MENU_TTL_MS) {
            val (cachedVendor, cachedMenu) = cached.second
            _uiState.update { state ->
                val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != vendorId
                state.copy(
                    menuLoading = false,
                    menuError = null,
                    orderMode = mode,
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
            _uiState.update {
                it.copy(
                    menuLoading = true,
                    menuError = null,
                    orderMode = mode,
                    checkoutError = null,
                    lastCreatedTokenCode = null,
                )
            }
            when (val res = repository.fetchVendorMenu(vendorId)) {
                is ApiResult.Success -> {
                    menuCache[vendorId] = System.currentTimeMillis() to res.data
                    _uiState.update { state ->
                        val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != vendorId
                        state.copy(
                            menuLoading = false,
                            activeVendor = res.data.first,
                            menuItems = res.data.second,
                            cart = if (shouldClearCart) emptyMap() else state.cart,
                        )
                    }
                }
                is ApiResult.Error -> _uiState.update { it.copy(menuLoading = false, menuError = res) }
            }
        }
    }

    fun closeVendorMenu() {
        menuJob?.cancel()
        _uiState.update { it.copy(activeVendor = null, menuError = null, checkoutError = null) }
    }

    fun updateCartItem(item: MenuItem, delta: Int) {
        _uiState.update { state ->
            val current = state.cart[item.id]?.quantity ?: 0
            val next = (current + delta).coerceIn(0, item.stockQty)
            val mutable = state.cart.toMutableMap()
            if (next == 0) mutable.remove(item.id) else mutable[item.id] = CartLine(item, next)
            state.copy(cart = mutable, checkoutError = null)
        }
    }

    fun setOrderMode(mode: String) {
        _uiState.update { it.copy(orderMode = mode) }
    }

    fun setRedeemChahCoins(enabled: Boolean) {
        _uiState.update { it.copy(redeemChahCoins = enabled, checkoutError = null) }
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

        viewModelScope.launch {
            _uiState.update { it.copy(checkoutLoading = true, checkoutError = null) }
            when (
                val rzpRes = repository.createRazorpayOrder(
                    amountPaise = payablePaise,
                    purpose = "ORDER",
                    vendorId = vendor.id,
                )
            ) {
                is ApiResult.Error -> _uiState.update { it.copy(checkoutLoading = false, checkoutError = rzpRes) }
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        pendingRazorpayLaunch = PendingRazorpayLaunch(
                            purpose = "ORDER",
                            keyId = rzpRes.data.keyId,
                            razorpayOrderId = rzpRes.data.razorpayOrderId,
                            amountPaise = rzpRes.data.amountPaise,
                            description = "Order at ${vendor.name} (${state.cartItemCount} items)",
                            vendorId = vendor.id,
                            orderMode = state.orderMode,
                            items = itemsPayload,
                            redeemChahCoins = state.redeemChahCoins,
                            userLat = userLat ?: state.userLat,
                            userLng = userLng ?: state.userLng,
                        ),
                    )
                }
            }
        }
    }

    /**
     * Step 1 of ChahPass ₹99/month Membership activation via native Razorpay UPI Checkout.
     */
    fun startChahPassPurchase() {
        viewModelScope.launch {
            _uiState.update { it.copy(walletLoading = true, walletError = null, walletActionMessage = null) }
            when (val orderRes = repository.createRazorpayOrder(amountPaise = 9900, purpose = "CHAHPASS")) {
                is ApiResult.Error -> _uiState.update { it.copy(walletLoading = false, walletError = orderRes) }
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        pendingRazorpayLaunch = PendingRazorpayLaunch(
                            purpose = "CHAHPASS",
                            keyId = orderRes.data.keyId,
                            razorpayOrderId = orderRes.data.razorpayOrderId,
                            amountPaise = orderRes.data.amountPaise,
                            description = "ChahPass 30-Day Membership (5% Instant Off + ${_uiState.value.chahPassBonusCoins} ChahCoins)",
                        ),
                    )
                }
            }
        }
    }

    fun consumePendingRazorpayLaunch() {
        _uiState.update { it.copy(pendingRazorpayLaunch = null) }
    }

    fun onRazorpayPaymentSuccess(launch: PendingRazorpayLaunch, proof: RazorpayPaymentProof) {
        viewModelScope.launch {
            if (launch.purpose == "CHAHPASS") {
                when (
                    val res = repository.activateChahPass(
                        razorpayOrderId = proof.razorpayOrderId,
                        razorpayPaymentId = proof.razorpayPaymentId,
                        razorpaySignature = proof.razorpaySignature,
                    )
                ) {
                    is ApiResult.Success -> {
                        _uiState.update {
                            it.copy(
                                walletLoading = false,
                                walletActionMessage = "ChahPass activated for 30 days! +${res.data.bonusChahCoins} bonus ChahCoins credited.",
                            )
                        }
                        refreshWallet(forceRefresh = true)
                    }
                    is ApiResult.Error -> _uiState.update { it.copy(walletLoading = false, walletError = res) }
                }
            } else {
                val vendorId = launch.vendorId ?: return@launch
                when (
                    val res = repository.executeCheckoutTrigger(
                        vendorId = vendorId,
                        orderMode = launch.orderMode,
                        paymentMethod = "RAZORPAY",
                        items = launch.items,
                        userLat = launch.userLat,
                        userLng = launch.userLng,
                        redeemChahCoins = launch.redeemChahCoins,
                        razorpayOrderId = proof.razorpayOrderId,
                        razorpayPaymentId = proof.razorpayPaymentId,
                        razorpaySignature = proof.razorpaySignature,
                    )
                ) {
                    is ApiResult.Success -> {
                        val tokenCode = res.data.result?.tokenCode
                        menuCache.remove(vendorId)
                        _uiState.update {
                            it.copy(
                                checkoutLoading = false,
                                cart = emptyMap(),
                                redeemChahCoins = false,
                                activeVendor = null,
                                lastCreatedTokenCode = tokenCode,
                                liveWebSocketBanner = tokenCode?.let { code -> "Token #$code paid & confirmed! Tracking counter live." },
                            )
                        }
                        repository.webSocketClient.connect(vendorId, "CUSTOMER")
                        refreshOrders(forceRefresh = true)
                        refreshWallet(forceRefresh = true)
                        refreshDiscovery(currentZoneId, forceRefresh = true)
                    }
                    is ApiResult.Error -> _uiState.update { it.copy(checkoutLoading = false, checkoutError = res) }
                }
            }
        }
    }

    fun onRazorpayPaymentFailed(launch: PendingRazorpayLaunch, code: Int, message: String) {
        val err = ApiResult.Error(
            code = "RAZORPAY_PAYMENT_FAILED_$code",
            title = "UPI Payment Not Completed",
            detail = message,
        )
        if (launch.purpose == "CHAHPASS") {
            _uiState.update { it.copy(walletLoading = false, walletError = err) }
        } else {
            _uiState.update { it.copy(checkoutLoading = false, checkoutError = err) }
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(cancellingOrderId = orderId, ordersError = null) }
            when (val res = repository.cancelOrder(orderId)) {
                is ApiResult.Success -> {
                    val refundNote = res.data.refundId?.let { " Refund ID: $it." }.orEmpty()
                    val coinsNote = if (res.data.restoredChahCoins > 0) " +${res.data.restoredChahCoins} ChahCoins restored." else ""
                    _uiState.update {
                        it.copy(
                            cancellingOrderId = null,
                            liveWebSocketBanner = "${res.data.message}$refundNote$coinsNote",
                        )
                    }
                    refreshOrders(forceRefresh = true)
                    refreshWallet(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(cancellingOrderId = null, ordersError = res) }
            }
        }
    }

    fun rateOrder(orderId: String, foodRating: Int, hygieneScore: Int, reviewNote: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(ratingOrderId = orderId, ordersError = null) }
            when (val res = repository.rateServedOrder(orderId, foodRating, hygieneScore, reviewNote)) {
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
                                        ratedAt = now,
                                    )
                                } else o
                            },
                            vendors = state.vendors.map { v ->
                                if (v.id == res.data.vendorId) {
                                    v.copy(
                                        rating = res.data.vendorAvgRating,
                                        hygieneScore = res.data.vendorAvgHygiene,
                                        ratingCount = res.data.vendorRatingCount,
                                    )
                                } else v
                            },
                            liveWebSocketBanner = "Thanks! Rated ${res.data.foodRating}★ Food & ${res.data.hygieneScore}/100 Hygiene.",
                        )
                    }
                    refreshOrders(forceRefresh = true)
                    refreshDiscovery(currentZoneId, forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(ratingOrderId = null, ordersError = res) }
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
                is ApiResult.Error -> _uiState.update { it.copy(ordersLoading = false, ordersError = res) }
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
                is ApiResult.Error -> _uiState.update { it.copy(walletLoading = false, walletError = res) }
            }
        }
    }

    fun refreshLeaderboard(zoneId: String = currentZoneId, forceRefresh: Boolean = true) {
        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            leaderboardFetchedZoneId == zoneId &&
            (now - leaderboardFetchedAtMs) < LEADERBOARD_TTL_MS
        ) {
            return
        }
        if (leaderboardJob?.isActive == true && !forceRefresh) return
        leaderboardJob?.cancel()
        leaderboardJob = viewModelScope.launch {
            when (val res = repository.fetchLeaderboard(zoneId)) {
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
            when (val res = repository.sendAiSupportMessage(trimmed, activeOrderId)) {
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

    companion object {
        private const val DISCOVERY_TTL_MS = 45_000L
        private const val ORDERS_TTL_MS = 30_000L
        private const val WALLET_TTL_MS = 45_000L
        private const val LEADERBOARD_TTL_MS = 120_000L
        private const val MENU_TTL_MS = 30_000L
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CustomerViewModel(repository) as T
    }
}
