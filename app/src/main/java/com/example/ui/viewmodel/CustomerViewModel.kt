package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ChahSamosaRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.CartLine
import com.example.domain.model.FreshBatchAlert
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.MenuItem
import com.example.domain.model.OrderToken
import com.example.domain.model.SupportChatMessage
import com.example.domain.model.TapriVendor
import com.example.domain.model.VendorLeaderboardEntry
import com.example.domain.model.WalletLedgerItem
import com.example.domain.model.WalletSummary
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerUiState(
    val isLoadingDiscovery: Boolean = false,
    val selectedCategory: String = "All",
    val vendors: List<TapriVendor> = emptyList(),
    val freshBatches: List<FreshBatchAlert> = emptyList(),
    val discoveryError: ApiResult.Error? = null,
    // Selected tapri menu + cart
    val activeVendor: TapriVendor? = null,
    val menuItems: List<MenuItem> = emptyList(),
    val menuLoading: Boolean = false,
    val menuError: ApiResult.Error? = null,
    val cart: Map<String, CartLine> = emptyMap(),
    val orderMode: String = "PREORDER", // PREORDER or WALKIN_QR
    val paymentMethod: String = "CHAH_WALLET", // CHAH_WALLET or RAZORPAY
    val checkoutLoading: Boolean = false,
    val checkoutError: ApiResult.Error? = null,
    val lastCreatedTokenCode: String? = null,
    // Orders & Live Pickup Tokens
    val orders: List<OrderToken> = emptyList(),
    val ordersLoading: Boolean = false,
    val ordersError: ApiResult.Error? = null,
    val liveWebSocketBanner: String? = null,
    // ChahWallet & Leaderboard
    val wallet: WalletSummary = WalletSummary(0, 0, 0, 0),
    val walletLedger: List<WalletLedgerItem> = emptyList(),
    val walletLoading: Boolean = false,
    val walletActionMessage: String? = null,
    val walletError: ApiResult.Error? = null,
    val leaderboardMonth: String = "",
    val topCustomers: List<LeaderboardEntry> = emptyList(),
    val topVendors: List<VendorLeaderboardEntry> = emptyList(),
    // Cloudflare Workers AI Support Chat
    val chatMessages: List<SupportChatMessage> = emptyList(),
    val chatSending: Boolean = false,
    val chatError: ApiResult.Error? = null,
) {
    val cartSubtotalPaise: Int get() = cart.values.sumOf { it.lineTotalPaise }
    val cartItemCount: Int get() = cart.values.sumOf { it.quantity }
}

class CustomerViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerUiState())
    val uiState: StateFlow<CustomerUiState> = _uiState.asStateFlow()

    private var vendorCacheJob: Job? = null
    private var orderCacheJob: Job? = null
    private var walletCacheJob: Job? = null
    private var currentZoneId: String = "zone_blr_hsr"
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
                            refreshDiscovery(currentZoneId)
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
            vendorCacheJob?.cancel()
            vendorCacheJob = viewModelScope.launch {
                repository.observeCachedVendors(zoneId).collect { cached ->
                    if (cached.isNotEmpty()) {
                        _uiState.update { it.copy(vendors = cached) }
                    }
                }
            }
            refreshDiscovery(zoneId)
            refreshLeaderboard(zoneId)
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
            refreshOrders()
            refreshWallet()
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun refreshDiscovery(zoneId: String = currentZoneId) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDiscovery = true, discoveryError = null) }
            when (val res = repository.fetchZoneVendors(zoneId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isLoadingDiscovery = false,
                        vendors = res.data.first,
                        freshBatches = res.data.second,
                        discoveryError = null,
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoadingDiscovery = false, discoveryError = res)
                }
            }
        }
    }

    fun openVendorMenu(vendorId: String, mode: String = "PREORDER") {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    menuLoading = true,
                    menuError = null,
                    orderMode = mode,
                    checkoutError = null,
                    lastCreatedTokenCode = null,
                )
            }
            repository.recordEngagement(vendorId, if (mode == "WALKIN_QR") "QR_SCAN" else "MENU_VIEW", 40)
            when (val res = repository.fetchVendorMenu(vendorId)) {
                is ApiResult.Success -> _uiState.update { state ->
                    val shouldClearCart = state.activeVendor?.id != null && state.activeVendor.id != vendorId
                    state.copy(
                        menuLoading = false,
                        activeVendor = res.data.first,
                        menuItems = res.data.second,
                        cart = if (shouldClearCart) emptyMap() else state.cart,
                    )
                }
                is ApiResult.Error -> _uiState.update { it.copy(menuLoading = false, menuError = res) }
            }
        }
    }

    fun closeVendorMenu() {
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

    fun setPaymentMethod(method: String) {
        _uiState.update { it.copy(paymentMethod = method, checkoutError = null) }
    }

    fun placeOrder(userLat: Double?, userLng: Double?) {
        val state = _uiState.value
        val vendor = state.activeVendor ?: return
        if (state.cart.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(checkoutLoading = true, checkoutError = null) }
            val itemsPayload = state.cart.values.map { it.item.id to it.quantity }

            // For Razorpay, create a server-side Razorpay Order ID first (secrets stay on Cloudflare Worker)
            var rzpOrderId: String? = null
            if (state.paymentMethod == "RAZORPAY") {
                val rzpRes = repository.createRazorpayOrder(state.cartSubtotalPaise)
                when (rzpRes) {
                    is ApiResult.Success -> rzpOrderId = rzpRes.data.razorpayOrderId
                    is ApiResult.Error -> {
                        _uiState.update { it.copy(checkoutLoading = false, checkoutError = rzpRes) }
                        return@launch
                    }
                }
            }

            when (
                val res = repository.executeCheckoutTrigger(
                    vendorId = vendor.id,
                    orderMode = state.orderMode,
                    paymentMethod = state.paymentMethod,
                    items = itemsPayload,
                    userLat = userLat,
                    userLng = userLng,
                    razorpayOrderId = rzpOrderId,
                )
            ) {
                is ApiResult.Success -> {
                    val tokenCode = res.data.result?.tokenCode
                    _uiState.update {
                        it.copy(
                            checkoutLoading = false,
                            cart = emptyMap(),
                            activeVendor = null,
                            lastCreatedTokenCode = tokenCode,
                            liveWebSocketBanner = tokenCode?.let { code -> "Token #$code confirmed! Tracking counter live." },
                        )
                    }
                    repository.webSocketClient.connect(vendor.id, "CUSTOMER")
                    refreshOrders()
                    refreshWallet()
                    refreshDiscovery(currentZoneId)
                }
                is ApiResult.Error -> _uiState.update { it.copy(checkoutLoading = false, checkoutError = res) }
            }
        }
    }

    fun refreshOrders() {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(ordersLoading = true, ordersError = null) }
            when (val res = repository.fetchMyOrders(currentUserId)) {
                is ApiResult.Success -> {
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

    fun refreshWallet() {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(walletLoading = true, walletError = null) }
            when (val res = repository.fetchMyWallet(currentUserId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(walletLoading = false, wallet = res.data.first, walletLedger = res.data.second)
                }
                is ApiResult.Error -> _uiState.update { it.copy(walletLoading = false, walletError = res) }
            }
        }
    }

    fun topUpChahWallet(amountPaise: Int, referringVendorId: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(walletLoading = true, walletError = null, walletActionMessage = null) }
            // Step 1: Create a real server-side Razorpay Order (never credit wallet without verified payment!)
            when (val orderRes = repository.createRazorpayOrder(amountPaise)) {
                is ApiResult.Error -> _uiState.update { it.copy(walletLoading = false, walletError = orderRes) }
                is ApiResult.Success -> {
                    // Server order created; await Razorpay Checkout payment callback (orderId, paymentId, signature)
                    _uiState.update {
                        it.copy(
                            walletLoading = false,
                            walletError = ApiResult.Error(
                                code = "AWAITING_RAZORPAY_PAYMENT",
                                title = "Razorpay Order Ready (${orderRes.data.razorpayOrderId})",
                                detail = "Payment proof (razorpayPaymentId + HMAC signature) is required from Razorpay Checkout before ₹${amountPaise / 100} can be credited.",
                            ),
                        )
                    }
                }
            }
        }
    }

    fun confirmVerifiedWalletTopup(
        amountPaise: Int,
        razorpayOrderId: String,
        razorpayPaymentId: String,
        razorpaySignature: String,
        referringVendorId: String? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(walletLoading = true, walletError = null, walletActionMessage = null) }
            when (
                val res = repository.executeWalletTopup(
                    amountPaise = amountPaise,
                    referringVendorId = referringVendorId,
                    razorpayOrderId = razorpayOrderId,
                    razorpayPaymentId = razorpayPaymentId,
                    razorpaySignature = razorpaySignature,
                )
            ) {
                is ApiResult.Success -> {
                    val bonusMsg = res.data.result?.vendorReferralBonusAwardedPaise?.let {
                        " • Referring tapri earned ₹${it / 100} onboarding bonus!"
                    }.orEmpty()
                    _uiState.update {
                        it.copy(
                            walletLoading = false,
                            walletActionMessage = "ChahWallet credited ₹${amountPaise / 100}$bonusMsg",
                        )
                    }
                    refreshWallet()
                }
                is ApiResult.Error -> _uiState.update { it.copy(walletLoading = false, walletError = res) }
            }
        }
    }

    fun refreshLeaderboard(zoneId: String = currentZoneId) {
        viewModelScope.launch {
            when (val res = repository.fetchLeaderboard(zoneId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        leaderboardMonth = res.data.first,
                        topCustomers = res.data.second,
                        topVendors = res.data.third,
                    )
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
            _uiState.update {
                it.copy(
                    chatMessages = it.chatMessages + userMsg,
                    chatSending = true,
                    chatError = null,
                )
            }
            when (val res = repository.sendAiSupportMessage(trimmed, activeOrderId)) {
                is ApiResult.Success -> {
                    val replyMsg = SupportChatMessage(UUID.randomUUID().toString(), false, res.data, System.currentTimeMillis())
                    _uiState.update { it.copy(chatMessages = it.chatMessages + replyMsg, chatSending = false) }
                }
                is ApiResult.Error -> _uiState.update { it.copy(chatSending = false, chatError = res) }
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(liveWebSocketBanner = null, walletActionMessage = null) }
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CustomerViewModel(repository) as T
    }
}
