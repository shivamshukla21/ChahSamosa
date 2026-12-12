package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AccountBalanceWallet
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AppRole
import com.example.domain.model.BootstrapConfig
import com.example.domain.model.UserSessionProfile
import com.example.ui.viewmodel.AppSessionUiState
import com.example.ui.viewmodel.CustomerViewModel

private enum class CustomerTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DISCOVER(R.string.nav_discover, Icons.Rounded.Explore, Icons.Outlined.Explore, "customer_tab_discover"),
    TOKENS(R.string.nav_tokens, Icons.Rounded.ConfirmationNumber, Icons.Outlined.ConfirmationNumber, "customer_tab_tokens"),
    WALLET(R.string.nav_wallet, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "customer_tab_wallet"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "customer_tab_profile"),
}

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
    onSwitchWorkspace: (AppRole) -> Unit,
    onLoadSessions: () -> Unit,
    onRevokeSession: (String) -> Unit,
    onLogout: () -> Unit,
) {
    var currentTab by rememberSaveable { mutableStateOf(CustomerTab.DISCOVER) }
    val state by customerViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(session.userId, selectedZoneId) {
        customerViewModel.bindCustomerContext(session.userId, selectedZoneId)
    }

    LaunchedEffect(state.lastCreatedTokenCode) {
        if (!state.lastCreatedTokenCode.isNullOrBlank()) {
            currentTab = CustomerTab.TOKENS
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

    BackHandler(enabled = state.activeVendor != null || currentTab != CustomerTab.DISCOVER) {
        if (state.activeVendor != null) {
            customerViewModel.closeVendorMenu()
        } else {
            currentTab = CustomerTab.DISCOVER
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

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
                                label = { Text(stringResource(tab.labelRes)) },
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
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                when {
                    state.activeVendor != null -> CustomerTapriMenuScreen(
                        vendor = state.activeVendor!!,
                        state = state,
                        bootstrap = bootstrap,
                        onBack = customerViewModel::closeVendorMenu,
                        onUpdateQty = customerViewModel::updateCartItem,
                        onSelectOrderMode = customerViewModel::setOrderMode,
                        onSelectPaymentMethod = customerViewModel::setPaymentMethod,
                        onPlaceOrder = customerViewModel::placeOrder,
                    )
                    currentTab == CustomerTab.DISCOVER -> CustomerDiscoverScreen(
                        session = session,
                        selectedZoneId = selectedZoneId,
                        bootstrap = bootstrap,
                        state = state,
                        isBackendConfigured = isBackendConfigured,
                        configuredBaseUrl = configuredBaseUrl,
                        onSelectZone = onSelectZone,
                        onSelectCategory = customerViewModel::selectCategory,
                        onOpenVendor = { id, mode -> customerViewModel.openVendorMenu(id, mode) },
                        onRefresh = { customerViewModel.refreshDiscovery(selectedZoneId) },
                        onSwitchWorkspace = onSwitchWorkspace,
                    )
                    currentTab == CustomerTab.TOKENS -> CustomerTokensScreen(
                        state = state,
                        onRefresh = customerViewModel::refreshOrders,
                        onReorderVendor = { vendorId -> customerViewModel.openVendorMenu(vendorId, "PREORDER") },
                    )
                    currentTab == CustomerTab.WALLET -> CustomerWalletAndRankScreen(
                        state = state,
                        onRefresh = {
                            customerViewModel.refreshWallet()
                            customerViewModel.refreshLeaderboard(selectedZoneId)
                        },
                        onTopUp = { amountPaise -> customerViewModel.topUpChahWallet(amountPaise) },
                    )
                    currentTab == CustomerTab.PROFILE -> CustomerProfileAndAiScreen(
                        session = session,
                        customerState = state,
                        sessionUiState = sessionUiState,
                        onLoadSessions = onLoadSessions,
                        onRevokeSession = onRevokeSession,
                        onSendChat = customerViewModel::sendSupportMessage,
                        onSwitchWorkspace = onSwitchWorkspace,
                        onLogout = onLogout,
                    )
                }
            }
        }
    }
}
