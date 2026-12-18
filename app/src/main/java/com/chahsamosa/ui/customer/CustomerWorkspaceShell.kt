package com.chahsamosa.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chahsamosa.R
import com.chahsamosa.data.remote.RazorpayCheckoutBridge
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.BootstrapConfig
import com.chahsamosa.domain.model.TapriVendor
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.notifications.ChahNotificationManager
import com.chahsamosa.ui.common.ChahDiscountCelebrationOverlay
import com.chahsamosa.ui.common.ChahExpressiveScreenTransition
import com.chahsamosa.ui.common.ConnectivityStatusBanner
import com.chahsamosa.ui.viewmodel.AppSessionUiState
import com.chahsamosa.ui.viewmodel.CustomerViewModel

private enum class CustomerTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DISCOVER(R.string.nav_discover, Icons.Rounded.Explore, Icons.Outlined.Explore, "customer_tab_discover"),
    TOKENS(R.string.nav_tokens, Icons.Rounded.ConfirmationNumber, Icons.Outlined.ConfirmationNumber, "customer_tab_tokens"),
    WALLET(R.string.nav_wallet, Icons.Rounded.CardMembership, Icons.Outlined.CardMembership, "customer_tab_wallet"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "customer_tab_profile"),
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun CustomerWorkspaceShell(
    session: UserSessionProfile,
    selectedZoneId: String,
    bootstrap: BootstrapConfig?,
    sessionUiState: AppSessionUiState,
    isBackendConfigured: Boolean,
    configuredBaseUrl: String,
    customerViewModel: CustomerViewModel,
    onSelectZone: (String) -> Unit,
    onSendContactOtp: (channel: String, target: String) -> Unit,
    onVerifyAndLinkContact: (channel: String, target: String, otpCode: String) -> Unit,
    onSwitchWorkspace: (AppRole) -> Unit,
    onLoadSessions: (Boolean) -> Unit,
    onRevokeSession: (String) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentTab by rememberSaveable { mutableStateOf(CustomerTab.DISCOVER) }
    var notifPermissionRequested by rememberSaveable { mutableStateOf(false) }
    val state by customerViewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by customerViewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val discoverListState = rememberLazyListState()
    var lastOpenedVendor by remember { mutableStateOf<TapriVendor?>(null) }
    if (state.activeVendor != null) {
        lastOpenedVendor = state.activeVendor
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            ChahNotificationManager.fetchFcmTokenIfConfigured(context) { token ->
                customerViewModel.syncPushToken(token, session.activeWorkspace.wireValue, selectedZoneId)
            }
        }
    }

    LaunchedEffect(session.userId, selectedZoneId) {
        ChahNotificationManager.createChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted && !notifPermissionRequested) {
                notifPermissionRequested = true
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        ChahNotificationManager.fetchFcmTokenIfConfigured(context) { token ->
            customerViewModel.syncPushToken(token, session.activeWorkspace.wireValue, selectedZoneId)
        }
        customerViewModel.bindCustomerContext(session.userId, selectedZoneId)
    }

    LaunchedEffect(bootstrap) {
        customerViewModel.syncPricingRules(bootstrap)
    }

    // Lazy on-demand tab loading: only fetch tab data when first visited (or via explicit refresh)
    LaunchedEffect(currentTab) {
        when (currentTab) {
            CustomerTab.TOKENS -> customerViewModel.ensureTokensTabLoaded()
            CustomerTab.WALLET -> customerViewModel.ensureWalletTabLoaded(selectedZoneId)
            CustomerTab.PROFILE -> customerViewModel.refreshPushDiagnostics()
            CustomerTab.DISCOVER -> Unit
        }
    }

    // Auto-refresh active screen/tab smoothly as soon as internet reconnects
    LaunchedEffect(Unit) {
        customerViewModel.reconnectEvents.collect {
            customerViewModel.refreshActiveTabOnReconnect(currentTab.name, selectedZoneId)
        }
    }

    // Auto-verify 0% MDR Direct UPI Intent (PhonePe / Cashfree / GPay / Paytm) as soon as user returns to ChahSamosa
    DisposableEffect(lifecycleOwner, state.activeDirectUpiOrderId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !state.activeDirectUpiOrderId.isNullOrBlank()) {
                customerViewModel.verifyActiveDirectUpiIntent()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Swiggy-style UPI-Intent-first Checkout launcher (0% MDR direct UPI Intent or Razorpay UPI Intent)
    LaunchedEffect(state.pendingRazorpayLaunch) {
        val launch = state.pendingRazorpayLaunch ?: return@LaunchedEffect
        customerViewModel.consumePendingRazorpayLaunch()
        val activity = context.findActivity()
        if (activity == null) {
            customerViewModel.onRazorpayPaymentFailed(launch, -1, "Unable to open UPI Checkout Activity.")
            return@LaunchedEffect
        }
        val directUri = launch.upiIntentUri
        if (!directUri.isNullOrBlank()) {
            val launched = RazorpayCheckoutBridge.launchDirectUpiIntent(
                activity = activity,
                upiIntentUri = directUri,
                onError = { errMsg -> customerViewModel.onRazorpayPaymentFailed(launch, -3, errMsg) },
            )
            if (launched) {
                customerViewModel.markDirectUpiIntentLaunched(launch.razorpayOrderId)
            }
        } else {
            RazorpayCheckoutBridge.launchCheckout(
                activity = activity,
                keyId = launch.keyId,
                razorpayOrderId = launch.razorpayOrderId,
                amountPaise = launch.amountPaise,
                description = launch.description,
                customerEmail = session.email,
                customerPhone = session.phone,
                onSuccess = { proof -> customerViewModel.onRazorpayPaymentSuccess(launch, proof) },
                onError = { code, message -> customerViewModel.onRazorpayPaymentFailed(launch, code, message) },
            )
        }
    }

    LaunchedEffect(state.lastCreatedTokenCode) {
        if (!state.lastCreatedTokenCode.isNullOrBlank()) {
            currentTab = CustomerTab.TOKENS
            customerViewModel.consumeLastCreatedToken()
        }
    }

    LaunchedEffect(state.liveWebSocketBanner) {
        val msg = state.liveWebSocketBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            customerViewModel.dismissBanner()
        }
    }

    LaunchedEffect(state.walletActionMessage) {
        val msg = state.walletActionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            customerViewModel.dismissBanner()
        }
    }

    BackHandler(enabled = state.checkoutLoading || state.activeVendor != null || currentTab != CustomerTab.DISCOVER) {
        if (state.checkoutLoading) {
            // Keep screen stable while confirmed UPI payment is finalizing
            return@BackHandler
        }
        if (state.activeVendor != null) {
            customerViewModel.closeVendorMenu()
        } else {
            currentTab = CustomerTab.DISCOVER
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = this.maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail && state.activeVendor == null) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        CustomerTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && state.activeVendor == null) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        CustomerTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    // Base tab layer stays mounted behind the menu overlay so Discover retains exact scroll offset
                    // and Back never flashes an unrelated tab like Profile.
                    ChahExpressiveScreenTransition(
                        targetState = currentTab,
                        label = "customer_tab_transition",
                        modifier = Modifier.fillMaxSize(),
                    ) { activeTab ->
                        when (activeTab) {
                            CustomerTab.DISCOVER -> CustomerDiscoverScreen(
                                session = session,
                                selectedZoneId = selectedZoneId,
                                bootstrap = bootstrap,
                                state = state,
                                isBackendConfigured = isBackendConfigured,
                                configuredBaseUrl = configuredBaseUrl,
                                listState = discoverListState,
                                onSelectZone = onSelectZone,
                                onSelectPincode = customerViewModel::selectPincode,
                                onSelectCategory = customerViewModel::selectCategory,
                                onSearchQueryChange = customerViewModel::onSearchQueryChange,
                                onTogglePureVeg = customerViewModel::togglePureVegOnly,
                                onToggleNearest = customerViewModel::toggleSortByNearest,
                                onUpdateCustomerLocation = customerViewModel::updateCustomerLocation,
                                onOpenVendor = { id, mode -> customerViewModel.openVendorMenu(id, mode) },
                                onScanRegisteredVendorQr = customerViewModel::openVendorFromRegisteredQr,
                                onRepeatOrder = customerViewModel::repeatOrder,
                                onNavigateToProfile = { currentTab = CustomerTab.PROFILE },
                                onRefresh = customerViewModel::manualRefreshDiscovery,
                                onSwitchWorkspace = onSwitchWorkspace,
                            )
                            CustomerTab.TOKENS -> CustomerTokensScreen(
                                state = state,
                                onRefresh = customerViewModel::manualRefreshOrders,
                                onRepeatOrder = customerViewModel::repeatOrder,
                                onCancelOrder = customerViewModel::cancelOrder,
                                onEmailReceipt = customerViewModel::emailOrderReceipt,
                                onRateOrder = { orderId, food, hygiene, freshness ->
                                    customerViewModel.rateOrder(orderId, food, hygiene, freshness)
                                },
                            )
                            CustomerTab.WALLET -> CustomerWalletAndRankScreen(
                                state = state,
                                isDualVerified = session.isDualVerified,
                                onRefresh = { customerViewModel.manualRefreshWallet(selectedZoneId) },
                                onActivateChahPass = customerViewModel::startChahPassPurchase,
                                onApplyReferralCode = customerViewModel::applyReferralCode,
                            )
                            CustomerTab.PROFILE -> CustomerProfileAndAiScreen(
                                session = session,
                                customerState = state,
                                sessionUiState = sessionUiState,
                                onLoadSessions = onLoadSessions,
                                onRevokeSession = onRevokeSession,
                                onSendChat = customerViewModel::sendSupportMessage,
                                onClearAllChat = customerViewModel::clearAllSupportChat,
                                onSendContactOtp = onSendContactOtp,
                                onVerifyAndLinkContact = onVerifyAndLinkContact,
                                onRequestPushPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onReSyncPush = {
                                    ChahNotificationManager.fetchFcmTokenIfConfigured(context) { token ->
                                        customerViewModel.syncPushToken(token, session.activeWorkspace.wireValue, selectedZoneId)
                                    }
                                    customerViewModel.refreshPushDiagnostics()
                                },
                                onSendTestPush = customerViewModel::sendTestPush,
                                onSwitchWorkspace = onSwitchWorkspace,
                                onLogout = onLogout,
                                onDeleteAccount = onDeleteAccount,
                            )
                        }
                    }

                    // Menu & Cart slides cleanly over the base tab without unmounting Discover or flashing Profile
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.activeVendor != null,
                        enter = slideInHorizontally(
                            initialOffsetX = { it / 3 },
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(180)),
                        exit = slideOutHorizontally(
                            targetOffsetX = { it / 3 },
                            animationSpec = tween(190, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(150)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val menuVendor = state.activeVendor ?: lastOpenedVendor
                        if (menuVendor != null) {
                            CustomerTapriMenuScreen(
                                session = session,
                                vendor = menuVendor,
                                state = state,
                                bootstrap = bootstrap,
                                configuredBaseUrl = configuredBaseUrl,
                                onBack = customerViewModel::closeVendorMenu,
                                onNavigateToProfile = {
                                    customerViewModel.closeVendorMenu()
                                    currentTab = CustomerTab.PROFILE
                                },
                                onUpdateQty = customerViewModel::updateCartItem,
                                onSelectOrderMode = customerViewModel::setOrderMode,
                                onSelectPickupSlot = customerViewModel::setPickupSlotMinutes,
                                onToggleRedeemChahCoins = customerViewModel::setRedeemChahCoins,
                                onPlaceOrder = customerViewModel::placeOrder,
                                onRefreshMenu = { customerViewModel.manualRefreshVendorMenu(menuVendor.id) },
                            )
                        }
                    }

                    val hasCachedTab = when {
                        state.activeVendor != null -> state.menuItems.isNotEmpty()
                        currentTab == CustomerTab.DISCOVER -> state.vendors.isNotEmpty()
                        currentTab == CustomerTab.TOKENS -> state.orders.isNotEmpty()
                        currentTab == CustomerTab.WALLET -> state.walletLedger.isNotEmpty() || state.topCustomers.isNotEmpty() || state.referralOverview != null
                        else -> true
                    }
                    ConnectivityStatusBanner(
                        isOnline = isOnline,
                        isSyncing = state.isReconnectingSync,
                        hasCachedData = hasCachedTab,
                        onRetry = {
                            when {
                                state.activeVendor != null -> state.activeVendor?.let {
                                    customerViewModel.manualRefreshVendorMenu(it.id)
                                }
                                currentTab == CustomerTab.DISCOVER -> customerViewModel.manualRefreshDiscovery()
                                currentTab == CustomerTab.TOKENS -> customerViewModel.manualRefreshOrders()
                                currentTab == CustomerTab.WALLET -> customerViewModel.manualRefreshWallet(selectedZoneId)
                                else -> customerViewModel.refreshActiveTabOnReconnect(currentTab.name, selectedZoneId)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 4.dp),
                    )
                }
            }
        }

        ChahDiscountCelebrationOverlay(
            celebration = state.discountCelebration,
            onDismiss = customerViewModel::dismissDiscountCelebration,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
