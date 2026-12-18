package com.chahsamosa.ui.vendor

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chahsamosa.R
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.MenuItem
import com.chahsamosa.domain.model.MicroZone
import com.chahsamosa.domain.model.OrderToken
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.domain.model.VendorDashboardData
import com.chahsamosa.domain.model.formatRupees
import com.chahsamosa.notifications.ChahNotificationManager
import com.chahsamosa.ui.common.AccountVerificationCard
import com.chahsamosa.ui.common.ChahExpressiveScreenTransition
import com.chahsamosa.ui.common.ChahFoodFirstLoadAnimation
import com.chahsamosa.ui.common.ChahPullToRefreshBox
import com.chahsamosa.ui.common.CollapsibleSectionCard
import com.chahsamosa.ui.common.ConnectivityStatusBanner
import com.chahsamosa.ui.common.DualVerificationBanner
import com.chahsamosa.ui.common.EmptyStateCard
import com.chahsamosa.ui.common.LegalComplianceCard
import com.chahsamosa.ui.common.ProblemErrorCard
import com.chahsamosa.ui.common.PureVegBadge
import com.chahsamosa.ui.common.PushNotificationStatusCard
import com.chahsamosa.ui.common.RoleReferralProgramCard
import com.chahsamosa.ui.common.RotatingRefreshIconButton
import com.chahsamosa.ui.common.TokenQrMatrix
import com.chahsamosa.ui.common.VendorOrderQrScannerDialog
import com.chahsamosa.ui.common.WorkspaceSwitcherChip
import com.chahsamosa.ui.common.openTapriInGoogleMaps
import com.chahsamosa.ui.theme.CurrencyMonoStyle
import com.chahsamosa.ui.theme.TokenDisplayStyle
import com.chahsamosa.ui.viewmodel.AppSessionUiState
import com.chahsamosa.ui.viewmodel.VendorUiState
import com.chahsamosa.ui.viewmodel.VendorViewModel

private enum class VendorTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    QUEUE(R.string.nav_vendor_queue, Icons.Rounded.ConfirmationNumber, Icons.Outlined.ConfirmationNumber, "vendor_tab_queue"),
    BATCH(R.string.nav_vendor_stock, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "vendor_tab_batch"),
    SETTLEMENTS(R.string.nav_vendor_settlement, Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, "vendor_tab_eod"),
    HUB(R.string.nav_vendor_hub, Icons.Rounded.Storefront, Icons.Outlined.Storefront, "vendor_tab_hub"),
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun VendorWorkspaceShell(
    session: UserSessionProfile,
    sessionUiState: AppSessionUiState,
    zones: List<MicroZone>,
    vendorViewModel: VendorViewModel,
    onSendContactOtp: (channel: String, target: String) -> Unit,
    onVerifyAndLinkContact: (channel: String, target: String, otpCode: String) -> Unit,
    onSwitchWorkspace: (AppRole) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(VendorTab.QUEUE) }
    var soundboxEnabled by rememberSaveable { mutableStateOf(true) }
    var soundboxLanguage by rememberSaveable { mutableStateOf(SoundboxLanguage.HINDI) }
    var notifPermissionRequested by rememberSaveable { mutableStateOf(false) }
    val state by vendorViewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by vendorViewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val soundbox = rememberVendorSoundboxController()

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            ChahNotificationManager.fetchFcmTokenIfConfigured(context) { token ->
                vendorViewModel.syncPushToken(token, session.activeWorkspace.wireValue)
            }
        }
    }

    LaunchedEffect(session.userId) {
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
            vendorViewModel.syncPushToken(token, session.activeWorkspace.wireValue)
        }
        vendorViewModel.refreshDashboard(forceRefresh = false, userId = session.userId)
    }

    LaunchedEffect(currentTab, state.dashboard?.vendor?.id) {
        if (state.dashboard != null) {
            when (currentTab) {
                VendorTab.SETTLEMENTS -> vendorViewModel.ensureSettlementsLoaded()
                VendorTab.HUB -> {
                    vendorViewModel.ensureHubLoaded()
                    vendorViewModel.refreshPushDiagnostics()
                }
                VendorTab.QUEUE, VendorTab.BATCH -> Unit
            }
        }
    }

    LaunchedEffect(Unit) {
        vendorViewModel.reconnectEvents.collect {
            vendorViewModel.refreshOnReconnect(currentTab.name)
        }
    }

    LaunchedEffect(state.soundboxAnnouncement?.id) {
        val alert = state.soundboxAnnouncement ?: return@LaunchedEffect
        if (soundboxEnabled) {
            soundbox.announceOrderPayment(
                amountPaise = alert.amountPaise,
                tokenCode = alert.tokenCode,
                language = soundboxLanguage,
            )
        }
        vendorViewModel.consumeSoundboxAnnouncement()
    }

    LaunchedEffect(state.actionBanner) {
        val msg = state.actionBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vendorViewModel.dismissBanner()
        }
    }

    BackHandler(enabled = currentTab != VendorTab.QUEUE) {
        currentTab = VendorTab.QUEUE
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = this.maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail && state.dashboard != null) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        VendorTab.entries.forEach { tab ->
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
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && state.dashboard != null) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        VendorTab.entries.forEach { tab ->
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

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.dashboard?.vendor?.name ?: "Tapri Counter Portal",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = state.dashboard?.vendor?.let {
                                    "${it.localityName.ifBlank { "Delhi NCR" }} • ${it.pincode.ifBlank { "Pin Pending" }} • Live Sync"
                                } ?: "Tapri Counter Portal • Delhi NCR",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            WorkspaceSwitcherChip(
                                activeRole = session.activeWorkspace,
                                availableRoles = session.roles,
                                onSelectRole = onSwitchWorkspace,
                            )
                            IconButton(
                                onClick = { soundboxEnabled = !soundboxEnabled },
                                modifier = Modifier.testTag("vendor_header_soundbox_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (soundboxEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = if (soundboxEnabled) "Mute Voice Soundbox" else "Unmute Voice Soundbox",
                                    tint = if (soundboxEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RotatingRefreshIconButton(
                                isRefreshing = state.isLoading || state.isPullRefreshing,
                                onClick = {
                                    if (state.dashboard == null) vendorViewModel.refreshDashboard(forceRefresh = true)
                                    else vendorViewModel.manualRefresh(currentTab.name)
                                },
                                contentDescription = stringResource(R.string.cd_refresh),
                            )
                        }
                    }

                    ConnectivityStatusBanner(
                        isOnline = isOnline,
                        isSyncing = state.isReconnectingSync,
                        hasCachedData = state.dashboard != null,
                        onRetry = {
                            if (state.dashboard == null) vendorViewModel.refreshDashboard(forceRefresh = true)
                            else vendorViewModel.manualRefresh(currentTab.name)
                        },
                    )

                    if (!session.isDualVerified && state.dashboard != null) {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            DualVerificationBanner(
                                session = session,
                                onVerifyNow = { currentTab = VendorTab.HUB },
                            )
                        }
                    }

                    if (state.error != null && state.error?.code != "VENDOR_PROFILE_NOT_FOUND") {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ProblemErrorCard(
                                error = state.error!!,
                                onRetry = {
                                    if (state.dashboard == null) vendorViewModel.refreshDashboard(forceRefresh = true)
                                    else vendorViewModel.manualRefresh(currentTab.name)
                                },
                            )
                        }
                    }

                    if (state.isLoading && state.dashboard == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ChahFoodFirstLoadAnimation(
                                title = "Warming Up Your Tapri Counter",
                                subtitle = "Loading live orders, stock & menu...",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else if (state.dashboard == null && state.error?.code == "VENDOR_PROFILE_NOT_FOUND") {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (!session.isDualVerified) {
                                AccountVerificationCard(
                                    session = session,
                                    isBusy = sessionUiState.profileVerifyBusy,
                                    statusMessage = sessionUiState.profileVerifyStatus,
                                    errorMessage = sessionUiState.profileVerifyError,
                                    onSendContactOtp = onSendContactOtp,
                                    onVerifyAndLinkContact = onVerifyAndLinkContact,
                                )
                            }
                            VendorTapriProfileForm(
                                title = "Launch Your Tapri Counter",
                                submitLabel = "Launch Tapri Counter",
                                zones = zones,
                                isMutating = state.isMutating,
                                isDualVerified = session.isDualVerified,
                                pincodeBusy = state.pincodeBusy,
                                pincodeValidation = state.pincodeValidation,
                                pincodeError = state.pincodeError,
                                onValidatePincode = vendorViewModel::validatePincode,
                                onClearPincodeValidation = vendorViewModel::clearPincodeValidation,
                                onSubmit = { name, specialty, address, zoneId, pincode, lat, lng, vpa, _, isPureVeg, acceptsPreorders ->
                                    vendorViewModel.createTapriProfile(
                                        name = name,
                                        specialty = specialty,
                                        address = address,
                                        zoneId = zoneId,
                                        pincode = pincode,
                                        lat = lat,
                                        lng = lng,
                                        payoutVpa = vpa,
                                        isPureVeg = isPureVeg,
                                        acceptsPreorders = acceptsPreorders,
                                    )
                                },
                            )
                            OutlinedButton(
                                onClick = onLogout,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sign Out")
                            }
                        }
                    } else if (state.dashboard == null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            EmptyStateCard(
                                title = if (!isOnline) "You're Offline" else "Unable to Load Tapri Counter",
                                subtitle = if (!isOnline) {
                                    "No saved tapri snapshot found yet on this device. Connect to internet and tap Retry to sync your counter."
                                } else {
                                    state.error?.detail ?: "Tap Retry below to reload your Tapri Counter dashboard."
                                },
                                actionLabel = "Retry",
                                onAction = { vendorViewModel.refreshDashboard(forceRefresh = true) },
                            )
                            OutlinedButton(
                                onClick = onLogout,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sign Out")
                            }
                        }
                    } else {
                        val dashboard = state.dashboard!!
                        ChahExpressiveScreenTransition(
                            targetState = currentTab,
                            label = "vendor_tab_transition",
                            modifier = Modifier.weight(1f),
                        ) { activeTab ->
                            when (activeTab) {
                                VendorTab.QUEUE -> VendorQueueTab(
                                    dashboard = dashboard,
                                    isMutating = state.isMutating,
                                    isPullRefreshing = state.isPullRefreshing,
                                    soundboxEnabled = soundboxEnabled,
                                    soundboxLanguage = soundboxLanguage,
                                    onManualRefresh = { vendorViewModel.manualRefresh(VendorTab.QUEUE.name) },
                                    onPauseCounterOrders = vendorViewModel::pauseCounterOrders,
                                    onUpdatePreferences = vendorViewModel::updatePreferences,
                                    onSelectSoundboxLanguage = { soundboxLanguage = it },
                                    onTestSoundbox = {
                                        soundbox.announceOrderPayment(
                                            amountPaise = 4500,
                                            tokenCode = "A24",
                                            language = soundboxLanguage,
                                        )
                                    },
                                    onQuickRestock = { itemId, delta -> vendorViewModel.updateStock(itemId, delta = delta) },
                                    onMarkSoldOut = { itemId -> vendorViewModel.updateStock(itemId, setQty = 0) },
                                    onAdvanceStatus = { orderId, nextStatus, tokenCode, prepMins, note ->
                                        vendorViewModel.advanceOrderStatus(orderId, nextStatus, tokenCode, prepMins, note)
                                    },
                                )
                                VendorTab.BATCH -> VendorBatchAndStockTab(
                                    dashboard = dashboard,
                                    isMutating = state.isMutating,
                                    isPullRefreshing = state.isPullRefreshing,
                                    onManualRefresh = { vendorViewModel.manualRefresh(VendorTab.BATCH.name) },
                                    onUpdateStock = { itemId, delta, setQty, isAutoStock ->
                                        vendorViewModel.updateStock(itemId, delta = delta, setQty = setQty, isAutoStock = isAutoStock)
                                    },
                                    onAnnounceBatch = vendorViewModel::announceFreshBatch,
                                    onCloseFreshBatch = vendorViewModel::closeFreshBatchAlert,
                                    onDailyToggleMenu = vendorViewModel::dailyToggleMenu,
                                    onAddMenuItem = { name, cat, desc, priceRs, qty, defaultQty, isCombo, savingsRs, isAuto ->
                                        vendorViewModel.addMenuItem(name, cat, desc, priceRs, qty, isCombo, savingsRs, defaultQty, true, isAuto)
                                    },
                                    onUpdateMenuItem = { id, name, cat, desc, priceRs, qty, defaultQty, isCombo, savingsRs, isAuto ->
                                        vendorViewModel.updateMenuItem(id, name, cat, desc, priceRs, qty, isCombo, savingsRs, defaultQty, true, isAuto)
                                    },
                                    onDeleteMenuItem = vendorViewModel::deleteMenuItem,
                                )
                                VendorTab.SETTLEMENTS -> VendorSettlementTab(
                                    dashboard = dashboard,
                                    state = state,
                                    isPullRefreshing = state.isPullRefreshing,
                                    onManualRefresh = { vendorViewModel.manualRefresh(VendorTab.SETTLEMENTS.name) },
                                    onOpenKyc = { currentTab = VendorTab.HUB },
                                    onSelectHistoryDate = { date -> vendorViewModel.loadHistory(date = date, forceRefresh = true) },
                                    onRefreshHistory = { vendorViewModel.loadHistory(date = state.historyData?.selectedDate, forceRefresh = true) },
                                )
                                VendorTab.HUB -> VendorGrowthHubTab(
                                    session = session,
                                    sessionUiState = sessionUiState,
                                    zones = zones,
                                    state = state,
                                    dashboard = dashboard,
                                    isPullRefreshing = state.isPullRefreshing,
                                    onManualRefresh = { vendorViewModel.manualRefresh(VendorTab.HUB.name) },
                                    configuredBaseUrl = vendorViewModel.configuredBaseUrl,
                                    soundboxEnabled = soundboxEnabled,
                                    soundboxLanguage = soundboxLanguage,
                                    onToggleSoundbox = { soundboxEnabled = it },
                                    onSelectSoundboxLanguage = { soundboxLanguage = it },
                                    onTestSoundbox = {
                                        soundbox.announceOrderPayment(
                                            amountPaise = 4500,
                                            tokenCode = "A24",
                                            language = soundboxLanguage,
                                        )
                                    },
                                    onRefreshIncome = { vendorViewModel.loadHistory(forceRefresh = true) },
                                    onOpenDateHistory = { date ->
                                        vendorViewModel.loadHistory(date = date, forceRefresh = true)
                                        currentTab = VendorTab.SETTLEMENTS
                                    },
                                    onUploadFoodBanner = vendorViewModel::uploadFoodBanner,
                                    onSendContactOtp = onSendContactOtp,
                                    onVerifyAndLinkContact = onVerifyAndLinkContact,
                                    onRequestPushPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onReSyncPush = {
                                        ChahNotificationManager.fetchFcmTokenIfConfigured(context) { token ->
                                            vendorViewModel.syncPushToken(token, session.activeWorkspace.wireValue)
                                        }
                                        vendorViewModel.refreshPushDiagnostics()
                                    },
                                    onSendTestPush = vendorViewModel::sendTestPush,
                                    onValidatePincode = vendorViewModel::validatePincode,
                                    onClearPincodeValidation = vendorViewModel::clearPincodeValidation,
                                    onUpdateProfile = vendorViewModel::updateTapriProfile,
                                    onVerifyPan = vendorViewModel::verifyPan,
                                    onSendAadhaarOtp = vendorViewModel::sendAadhaarOtp,
                                    onVerifyAadhaarOtp = vendorViewModel::verifyAadhaarOtp,
                                    onSaveKycPayout = vendorViewModel::saveKycPayout,
                                    onLogout = onLogout,
                                    onDeleteAccount = onDeleteAccount,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VendorQueueTab(
    dashboard: VendorDashboardData,
    isMutating: Boolean,
    isPullRefreshing: Boolean,
    soundboxEnabled: Boolean,
    soundboxLanguage: SoundboxLanguage,
    onManualRefresh: () -> Unit,
    onPauseCounterOrders: (paused: Boolean) -> Unit,
    onUpdatePreferences: (acceptsPreorders: Boolean?, isPureVeg: Boolean?) -> Unit,
    onSelectSoundboxLanguage: (SoundboxLanguage) -> Unit,
    onTestSoundbox: () -> Unit,
    onQuickRestock: (itemId: String, delta: Int) -> Unit,
    onMarkSoldOut: (itemId: String) -> Unit,
    onAdvanceStatus: (orderId: String, nextStatus: String?, tokenCode: String?, vendorPrepMinutes: Int?, vendorNote: String?) -> Unit,
) {
    var verifyServeOrder by remember { mutableStateOf<OrderToken?>(null) }
    var enteredToken by remember { mutableStateOf("") }
    var qrScanServeOrder by remember { mutableStateOf<OrderToken?>(null) }
    var etaEditOrder by remember { mutableStateOf<OrderToken?>(null) }
    val vendor = dashboard.vendor
    val isOpen = vendor.isOpen
    val isPausedByMenu = isOpen && dashboard.menuItems.isNotEmpty() && dashboard.menuItems.none { it.isAvailableToday }
    val isAcceptingLive = isOpen && !isPausedByMenu
    val lowStockItems = remember(dashboard.menuItems) {
        dashboard.menuItems.filter { it.isAvailableToday && !it.isAutoStock && it.stockQty <= 3 }
    }

    ChahPullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "vendor_queue_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Refreshing Live Counter",
                        subtitle = "Fetching latest orders & stock from server",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Mandatory Pure Veg Selection Banner (if not yet set on existing tapri)
            if (vendor.isPureVeg == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("vendor_mandatory_pure_veg_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Action Required: Is your counter Pure Veg?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "Choose Yes or No before accepting orders. Pure Veg counters display a green Pure Veg badge to customers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onUpdatePreferences(null, true) },
                                    enabled = !isMutating,
                                    modifier = Modifier.weight(1f).height(44.dp).testTag("vendor_queue_pure_veg_yes"),
                                ) { Text("Pure Veg (Yes)", maxLines = 1, softWrap = false) }
                                OutlinedButton(
                                    onClick = { onUpdatePreferences(null, false) },
                                    enabled = !isMutating,
                                    modifier = Modifier.weight(1f).height(44.dp).testTag("vendor_queue_pure_veg_no"),
                                ) { Text("No (Veg + Non-Veg)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
            }

            // 1-Tap Pause Counter Orders Switch (shows Not Available on Discover; Batch Close All shows Closed)
            item {
                val cardBg = when {
                    !isOpen -> MaterialTheme.colorScheme.errorContainer
                    isPausedByMenu -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.tertiaryContainer
                }
                val cardBorder = when {
                    !isOpen -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                    isPausedByMenu -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                }
                val cardTextColor = when {
                    !isOpen -> MaterialTheme.colorScheme.onErrorContainer
                    isPausedByMenu -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                }
                val iconTint = when {
                    !isOpen -> MaterialTheme.colorScheme.error
                    isPausedByMenu -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.tertiary
                }
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("vendor_accepting_orders_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(width = 1.2.dp, color = cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isAcceptingLive) Icons.Rounded.PowerSettingsNew else Icons.Rounded.PauseCircle,
                                contentDescription = null,
                                tint = iconTint,
                            )
                            Column {
                                Text(
                                    text = when {
                                        !isOpen -> "Counter CLOSED (Batch)"
                                        isPausedByMenu -> "Orders Paused (Not Available)"
                                        else -> "Accepting Orders (LIVE)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = cardTextColor,
                                )
                                Text(
                                    text = when {
                                        !isOpen -> "Tap Open All Today in Batch tab to reopen"
                                        isPausedByMenu -> "Customers see Not Available — tap switch to resume"
                                        else -> "Customers can order live from Discover & QR"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = cardTextColor.copy(alpha = 0.85f),
                                )
                            }
                        }
                        if (isOpen) {
                            Switch(
                                checked = isAcceptingLive,
                                onCheckedChange = { checked -> onPauseCounterOrders(!checked) },
                                enabled = !isMutating,
                                modifier = Modifier.testTag("vendor_queue_open_switch"),
                            )
                        }
                    }
                }
            }

        // Order Preference Toggle: Both (Walk-In + Pre-Order) OR Walk-In Only (never Pre-Order Only)
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("vendor_order_preference_card"),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Order Preference",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = vendor.acceptsPreorders,
                            enabled = !isMutating,
                            onClick = { if (!vendor.acceptsPreorders) onUpdatePreferences(true, null) },
                            label = {
                                Text(
                                    text = "Walk-In + Pre-Order",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("vendor_pref_both"),
                        )
                        FilterChip(
                            selected = !vendor.acceptsPreorders,
                            enabled = !isMutating,
                            onClick = { if (vendor.acceptsPreorders) onUpdatePreferences(false, null) },
                            label = {
                                Text(
                                    text = "Walk-In Only",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("vendor_pref_walkin_only"),
                        )
                    }
                }
            }
        }

        // Quick Hindi / Indian English Voice Soundbox Strip
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (soundboxEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (soundboxEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    SoundboxLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = soundboxLanguage == lang,
                            onClick = { onSelectSoundboxLanguage(lang) },
                            label = {
                                Text(
                                    text = if (lang == SoundboxLanguage.HINDI) "हिन्दी" else "Eng (IN)",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedButton(
                        onClick = onTestSoundbox,
                        enabled = soundboxEnabled,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp).testTag("vendor_queue_test_soundbox"),
                    ) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Low-Stock Quick Controls (counted stock <= 3; Auto items excluded)
        if (lowStockItems.isNotEmpty()) {
            item {
                VendorLowStockQuickStrip(
                    lowStockItems = lowStockItems,
                    isMutating = isMutating,
                    onQuickRestock = onQuickRestock,
                    onMarkSoldOut = onMarkSoldOut,
                )
            }
        }

        if (dashboard.queue.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Counter Queue Clear",
                    subtitle = "New prepaid customer orders appear here instantly with Voice Soundbox announcement (₹ amount + Order Number)!",
                )
            }
        } else {
            items(dashboard.queue, key = { it.id }) { order ->
                val (nextStatus, ctaLabel, ctaColor) = when (order.status) {
                    "NEW" -> Triple("FRYING", "Start Preparing", MaterialTheme.colorScheme.secondary)
                    "FRYING", "PREPARING" -> Triple("READY", "Mark Ready", MaterialTheme.colorScheme.primary)
                    else -> Triple("SERVED", "Serve #${order.tokenCode}", MaterialTheme.colorScheme.tertiary)
                }
                val modePill = if (order.orderMode == "PREORDER") {
                    "Pre-Order • Pickup in ${order.pickupSlotMinutes ?: 10}m"
                } else {
                    "Walk-In Express"
                }

                Card(
                    modifier = Modifier.fillMaxWidth().testTag("vendor_queue_card_${order.tokenCode}"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, ctaColor.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = modePill,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Order #${order.tokenCode}",
                                style = TokenDisplayStyle.copy(
                                    fontSize = 30.sp,
                                    lineHeight = 36.sp,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = ctaColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(color = ctaColor.copy(alpha = 0.14f), shape = CircleShape) {
                                    Text(
                                        text = order.status,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ctaColor,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                                Text(
                                    text = "${order.customerName.ifBlank { "Customer" }} • ${formatRupees(order.grossPaise)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        if (order.items.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    order.items.forEach { line ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "${line.qty}× ${line.itemName}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = formatRupees(line.lineTotalPaise),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (order.vendorPrepMinutes != null || !order.vendorNote.isNullOrBlank()) {
                            val currentEtaSummary = buildString {
                                if (order.vendorPrepMinutes != null && order.vendorPrepMinutes > 0) {
                                    append("ETA ~${order.vendorPrepMinutes} mins")
                                }
                                if (!order.vendorNote.isNullOrBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(order.vendorNote)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Customer sees: $currentEtaSummary",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }

                        if (nextStatus == "SERVED") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { qrScanServeOrder = order },
                                    enabled = !isMutating,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .height(54.dp)
                                        .testTag("vendor_scan_qr_serve_${order.id}"),
                                ) {
                                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scan QR", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = {
                                        verifyServeOrder = order
                                        enteredToken = order.tokenCode
                                    },
                                    enabled = !isMutating,
                                    colors = ButtonDefaults.buttonColors(containerColor = ctaColor),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .height(54.dp)
                                        .testTag("vendor_manual_serve_${order.id}"),
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = ctaLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { etaEditOrder = order },
                                    enabled = !isMutating,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .height(54.dp)
                                        .testTag("vendor_order_eta_btn_${order.id}"),
                                ) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ETA / Note", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = { onAdvanceStatus(order.id, nextStatus, null, null, null) },
                                    enabled = !isMutating,
                                    colors = ButtonDefaults.buttonColors(containerColor = ctaColor),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .height(54.dp)
                                        .testTag("vendor_advance_status_${order.id}"),
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = ctaLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    qrScanServeOrder?.let { target ->
        VendorOrderQrScannerDialog(
            expectedOrderId = target.id,
            expectedTokenCode = target.tokenCode,
            onDismiss = { qrScanServeOrder = null },
            onVerifiedMatch = {
                qrScanServeOrder = null
                onAdvanceStatus(target.id, "SERVED", target.tokenCode, null, null)
            },
        )
    }

    etaEditOrder?.let { target ->
        var prepMinsText by remember(target.id) {
            mutableStateOf(target.vendorPrepMinutes?.toString().orEmpty())
        }
        var noteText by remember(target.id) {
            mutableStateOf(target.vendorNote.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { etaEditOrder = null },
            title = { Text("Update ETA & Note • #${target.tokenCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Customer immediately sees this on their live Order Token screen (e.g. Available in 15 mins).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("5", "10", "15", "20", "30").forEach { mins ->
                            FilterChip(
                                selected = prepMinsText == mins,
                                onClick = { prepMinsText = if (prepMinsText == mins) "" else mins },
                                label = { Text("${mins}m", maxLines = 1, softWrap = false) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = prepMinsText,
                        onValueChange = { raw -> prepMinsText = raw.filter(Char::isDigit).take(3) },
                        label = { Text("Available in (minutes)") },
                        placeholder = { Text("e.g. 15") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("vendor_eta_minutes_input"),
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(140) },
                        label = { Text("Comment for customer (optional)") },
                        placeholder = { Text("e.g. Fresh batch frying, pickup at side window") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_eta_note_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedMins = prepMinsText.toIntOrNull()?.takeIf { it > 0 }
                        val cleanNote = noteText.trim().takeIf { it.isNotBlank() }
                        etaEditOrder = null
                        onAdvanceStatus(target.id, null, null, parsedMins, cleanNote)
                    },
                    modifier = Modifier.testTag("vendor_eta_save_button"),
                ) {
                    Text("Send Update", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { etaEditOrder = null }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            },
        )
    }

    verifyServeOrder?.let { target ->
        AlertDialog(
            onDismissRequest = { verifyServeOrder = null },
            title = { Text("Confirm Customer Order #") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Confirm the Order Number / Pickup Token called out by the customer before handing over.")
                    OutlinedTextField(
                        value = enteredToken,
                        onValueChange = { enteredToken = it.uppercase().take(6) },
                        label = { Text("Order # (e.g. ${target.tokenCode})") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdvanceStatus(target.id, "SERVED", enteredToken, null, null)
                        verifyServeOrder = null
                    },
                ) { Text("Confirm Served", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { verifyServeOrder = null }) { Text("Cancel", maxLines = 1, softWrap = false) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VendorBatchAndStockTab(
    dashboard: VendorDashboardData,
    isMutating: Boolean,
    isPullRefreshing: Boolean,
    onManualRefresh: () -> Unit,
    onUpdateStock: (itemId: String, delta: Int?, setQty: Int?, isAutoStock: Boolean?) -> Unit,
    onAnnounceBatch: (itemName: String, qty: Int?) -> Unit,
    onCloseFreshBatch: (alertId: String) -> Unit,
    onDailyToggleMenu: (mode: String, itemId: String?, isAvailableToday: Boolean?, resetStockToDefault: Boolean) -> Unit,
    onAddMenuItem: (name: String, category: String, description: String, priceRupees: Int, stockQty: Int, defaultDailyQty: Int, isCombo: Boolean, comboSavingsRupees: Int, isAutoStock: Boolean) -> Unit,
    onUpdateMenuItem: (itemId: String, name: String, category: String, description: String, priceRupees: Int, stockQty: Int, defaultDailyQty: Int, isCombo: Boolean, comboSavingsRupees: Int, isAutoStock: Boolean) -> Unit,
    onDeleteMenuItem: (itemId: String) -> Unit,
) {
    var batchItemName by rememberSaveable { mutableStateOf("Fresh Samosa available") }
    var batchQtyInput by rememberSaveable { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MenuItem?>(null) }
    var deletingItem by remember { mutableStateOf<MenuItem?>(null) }

    val openTodayCount = dashboard.menuItems.count { it.isAvailableToday }
    val totalSavedCount = dashboard.menuItems.size

    ChahPullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "vendor_batch_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Syncing Batch & Stock",
                        subtitle = "Fetching fresh stock & active alerts",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Daily Master Menu Quick Selector Card
            if (totalSavedCount > 0) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("vendor_daily_master_menu_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Daily Master Menu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "$openTodayCount of $totalSavedCount saved items open today",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onDailyToggleMenu("OPEN_ALL", null, true, true) },
                                    enabled = !isMutating,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("vendor_open_all_today_button"),
                                ) {
                                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open All Today", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = { onDailyToggleMenu("CLOSE_ALL", null, false, false) },
                                    enabled = !isMutating && (dashboard.vendor.isOpen || openTodayCount > 0),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("vendor_close_all_today_button"),
                                ) {
                                    Text("Close All", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Whatshot, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("1-Tap Fresh Batch Blast", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Alert nearby Delhi NCR customers when a fresh hot batch is ready at your counter.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            value = batchItemName,
                            onValueChange = { batchItemName = it },
                            label = { Text("Fresh Batch Message / Item") },
                            placeholder = { Text("e.g. Fresh Samosa available") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("vendor_fresh_batch_name_input"),
                        )
                        val parsedBatchQty = batchQtyInput.toIntOrNull()?.takeIf { it > 0 }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("" to "No Qty", "15" to "15 pcs", "25" to "25 pcs", "50" to "50 pcs").forEach { (qtyVal, label) ->
                                FilterChip(
                                    selected = batchQtyInput == qtyVal,
                                    onClick = { batchQtyInput = qtyVal },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = batchQtyInput,
                            onValueChange = { raw -> batchQtyInput = raw.filter(Char::isDigit).take(4) },
                            label = { Text("Qty (optional — leave blank for no qty)") },
                            placeholder = { Text("e.g. 25 or leave empty") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("vendor_fresh_batch_qty_input"),
                        )
                        Button(
                            onClick = { onAnnounceBatch(batchItemName.trim(), parsedBatchQty) },
                            enabled = !isMutating && batchItemName.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("vendor_fresh_batch_button"),
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (parsedBatchQty != null) {
                                    "Announce $parsedBatchQty Hot Pieces"
                                } else {
                                    "Broadcast Fresh Batch Alert"
                                },
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        if (dashboard.activeFreshBatches.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                            Text(
                                text = "Live Customer Alerts (${dashboard.activeFreshBatches.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            dashboard.activeFreshBatches.forEach { alert ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = if (alert.batchQty > 0) {
                                                    "${alert.batchQty} pcs • ${alert.itemName}"
                                                } else {
                                                    "Fresh Alert • ${alert.itemName}"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = alert.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onCloseFreshBatch(alert.id) },
                                            enabled = !isMutating,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("close_fresh_batch_${alert.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.vendor_close_fresh_batch_alert),
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Saved Items & Daily Stock", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Button(
                    onClick = { showAddDialog = true },
                    enabled = !isMutating,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("vendor_add_menu_item_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Item", maxLines = 1, softWrap = false)
                }
            }
        }

        if (dashboard.menuItems.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Saved Menu Items Yet",
                    subtitle = "Save your items once with price & default daily qty — then every morning just tap \"Open All Today\" or toggle individual items!",
                    actionLabel = "Add First Item",
                    onAction = { showAddDialog = true },
                )
            }
        }

        items(dashboard.menuItems, key = { it.id }) { item ->
            val isTodayOpen = item.isAvailableToday
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isTodayOpen) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ),
                border = if (!isTodayOpen) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${formatRupees(item.pricePaise)} • Default ${item.defaultDailyQty}/day",
                                style = CurrencyMonoStyle,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isTodayOpen) "Open" else "Off",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTodayOpen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Switch(
                                    checked = isTodayOpen,
                                    onCheckedChange = { checked ->
                                        onDailyToggleMenu("TOGGLE_ITEM", item.id, checked, false)
                                    },
                                    enabled = !isMutating,
                                    modifier = Modifier.testTag("vendor_item_today_switch_${item.id}"),
                                )
                            }
                            IconButton(
                                onClick = { editingItem = item },
                                modifier = Modifier.testTag("vendor_edit_item_${item.id}"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit menu item")
                            }
                            IconButton(
                                onClick = { deletingItem = item },
                                modifier = Modifier.testTag("vendor_delete_item_${item.id}"),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete menu item", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = when {
                                !isTodayOpen -> MaterialTheme.colorScheme.errorContainer
                                item.isAutoStock -> MaterialTheme.colorScheme.tertiaryContainer
                                item.stockQty > 0 -> MaterialTheme.colorScheme.tertiaryContainer
                                else -> MaterialTheme.colorScheme.errorContainer
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = when {
                                    !isTodayOpen -> "Paused Today"
                                    item.isAutoStock -> "Auto (Always Available)"
                                    else -> "Today Stock: ${item.stockQty}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    if (isTodayOpen) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (item.isAutoStock) {
                                Button(
                                    onClick = { onUpdateStock(item.id, null, null, false) },
                                    enabled = !isMutating,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("vendor_item_auto_${item.id}"),
                                ) { Text("Auto ✓ (Tap for Count)", maxLines = 1, softWrap = false) }
                            } else {
                                Button(
                                    onClick = { onUpdateStock(item.id, 10, null, null) },
                                    enabled = !isMutating,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text("+10", maxLines = 1, softWrap = false) }
                                OutlinedButton(
                                    onClick = { onUpdateStock(item.id, -5, null, null) },
                                    enabled = !isMutating && item.stockQty > 0,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text("-5", maxLines = 1, softWrap = false) }
                                OutlinedButton(
                                    onClick = { onUpdateStock(item.id, null, 0, null) },
                                    enabled = !isMutating && item.stockQty > 0,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text("0", maxLines = 1, softWrap = false) }
                                OutlinedButton(
                                    onClick = { onUpdateStock(item.id, null, null, true) },
                                    enabled = !isMutating,
                                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1.1f).height(48.dp).testTag("vendor_item_auto_${item.id}"),
                                ) {
                                    Text(
                                        text = "Auto",
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddDialog) {
        MenuItemEditorDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, category, desc, priceRs, qty, defaultQty, isCombo, isAuto ->
                onAddMenuItem(name, category, desc, priceRs, qty, defaultQty, isCombo, if (isCombo) 5 else 0, isAuto)
                showAddDialog = false
            },
        )
    }

    editingItem?.let { item ->
        MenuItemEditorDialog(
            initialItem = item,
            onDismiss = { editingItem = null },
            onSave = { name, category, desc, priceRs, qty, defaultQty, isCombo, isAuto ->
                onUpdateMenuItem(item.id, name, category, desc, priceRs, qty, defaultQty, isCombo, if (isCombo) 5 else 0, isAuto)
                editingItem = null
            },
        )
    }

    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("Remove Menu Item?") },
            text = { Text("Remove \"${item.name}\" permanently from your saved master menu?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMenuItem(item.id)
                        deletingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Remove", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) { Text("Cancel", maxLines = 1, softWrap = false) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VendorSettlementTab(
    dashboard: VendorDashboardData,
    state: VendorUiState,
    isPullRefreshing: Boolean,
    onManualRefresh: () -> Unit,
    onOpenKyc: () -> Unit,
    onSelectHistoryDate: (String) -> Unit,
    onRefreshHistory: () -> Unit,
) {
    val ordersToday = dashboard.vendor.dailyOrderCount
    val activeSlabLabel = when {
        ordersToday >= 75 -> "2% VIP Volume Slab (Unlocked!)"
        ordersToday >= 30 -> "5% Growth Slab (${75 - ordersToday} orders to 2%)"
        else -> "8% Base Slab (${30 - ordersToday} orders to 5%)"
    }
    val slabProgress = (ordersToday / 75f).coerceIn(0f, 1f)
    val s = dashboard.todaySettlement
    val kycVerified = dashboard.kyc.isVerified

    ChahPullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "vendor_settlements_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Syncing EOD & Earnings",
                        subtitle = "Fetching latest settlement & payout batches",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            // Pending e-KYC Payout Hold Banner (earnings are shown transparently while held!)
        if (!kycVerified) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("kyc_payout_hold_banner"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                "Earnings Held Pending Automated e-KYC",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Text(
                            text = "Held Balance: ${formatRupees(dashboard.pendingHoldPaise)} • All your live sales are tracked below. EOD bank payouts at 11:30 PM IST stay safely on hold until PAN + Aadhaar OTP e-KYC is verified.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Button(
                            onClick = onOpenKyc,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settlement_open_kyc_button"),
                        ) {
                            Text("Complete Instant e-KYC", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Anti-Bypass Commission & Route Split", style = MaterialTheme.typography.titleMedium)
                    Text(activeSlabLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                    LinearProgressIndicator(
                        progress = { slabProgress },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                    )
                    Text(
                        "8% on first new customer discovery order • Only 2% on every repeat customer order • 0% on Golden Kulhad days! Settled directly via Razorpay Route.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (kycVerified) {
                            "Today's Settlement (Razorpay Route Direct Split)"
                        } else {
                            "Today's Live Earnings (Held Until e-KYC Verified)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    HorizontalDivider()
                    SettlementRow("Gross Collected via Razorpay UPI", formatRupees(s.grossPaise))
                    SettlementRow("Platform Commission (2% Repeat / 8% New)", "-${formatRupees(s.commissionPaise)}")
                    SettlementRow("GST on Commission (18%)", "-${formatRupees(s.gstPaise)}")
                    SettlementRow("Tapri Growth & Referral Bonuses", "+${formatRupees(s.bonusPaise)}")
                    HorizontalDivider()
                    SettlementRow(
                        label = if (kycVerified) "Net Payable to Tapri Bank / VPA" else "Net Earnings (On Hold)",
                        value = formatRupees(s.netPayablePaise),
                        highlight = true,
                    )
                }
            }
        }

        item(key = "vendor_eod_payout_history_collapsible") {
            CollapsibleSectionCard(
                title = "Settled EOD Payout History",
                subtitle = if (dashboard.payoutBatches.isEmpty()) {
                    if (kycVerified) "First EOD payout settles tonight at 11:30 PM IST"
                    else "Complete PAN + Aadhaar e-KYC in Hub to unlock payouts"
                } else {
                    "Tap to view Bank UTR payout batches (${dashboard.payoutBatches.size})"
                },
                icon = Icons.Rounded.AccountBalance,
                badgeText = if (dashboard.payoutBatches.isNotEmpty()) "${dashboard.payoutBatches.size} settled" else null,
                badgeColor = MaterialTheme.colorScheme.tertiary,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_eod_payout_history_card"),
            ) {
                if (dashboard.payoutBatches.isEmpty()) {
                    EmptyStateCard(
                        title = if (kycVerified) "First EOD Payout Scheduled Tonight" else "Payouts Release After e-KYC",
                        subtitle = if (kycVerified) {
                            "All served orders settle automatically at 11:30 PM IST with bank UTR confirmation."
                        } else {
                            "Complete automated PAN + Aadhaar e-KYC in the Hub tab to unlock automatic 11:30 PM IST payouts."
                        },
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        dashboard.payoutBatches.forEach { batch ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${batch.settlementDate} • ${batch.orderCount} orders",
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                                        )
                                        Text(
                                            text = formatRupees(batch.netPayoutPaise),
                                            style = CurrencyMonoStyle,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    Text(
                                        "VPA: ${batch.payoutVpa} • UTR: ${batch.utrNumber ?: "Processing"} (${batch.status})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            VendorDailyTransactionsSection(
                historyData = state.historyData,
                isLoading = state.historyLoading,
                errorMessage = state.historyError,
                onSelectDate = onSelectHistoryDate,
                onRefresh = onRefreshHistory,
            )
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VendorGrowthHubTab(
    session: UserSessionProfile,
    sessionUiState: AppSessionUiState,
    zones: List<MicroZone>,
    state: VendorUiState,
    dashboard: VendorDashboardData,
    isPullRefreshing: Boolean,
    onManualRefresh: () -> Unit,
    configuredBaseUrl: String,
    soundboxEnabled: Boolean,
    soundboxLanguage: SoundboxLanguage,
    onToggleSoundbox: (Boolean) -> Unit,
    onSelectSoundboxLanguage: (SoundboxLanguage) -> Unit,
    onTestSoundbox: () -> Unit,
    onRefreshIncome: () -> Unit,
    onOpenDateHistory: (String) -> Unit,
    onUploadFoodBanner: (mimeType: String, imageBase64: String) -> Unit,
    onSendContactOtp: (channel: String, target: String) -> Unit,
    onVerifyAndLinkContact: (channel: String, target: String, otpCode: String) -> Unit,
    onRequestPushPermission: () -> Unit,
    onReSyncPush: () -> Unit,
    onSendTestPush: () -> Unit,
    onValidatePincode: (pincode: String, zoneId: String) -> Unit,
    onClearPincodeValidation: () -> Unit,
    onUpdateProfile: (String, String, String, String, String, Double, Double, String, Boolean, Boolean?, Boolean?, () -> Unit) -> Unit,
    onVerifyPan: (pan: String, legalName: String) -> Unit,
    onSendAadhaarOtp: (aadhaar: String) -> Unit,
    onVerifyAadhaarOtp: (otp: String) -> Unit,
    onSaveKycPayout: (vpa: String, ifsc: String?, accountNumber: String?, fssai: String?, razorpayAccountId: String?) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val context = LocalContext.current
    var showEditProfileDialog by remember { mutableStateOf(false) }
    val vendor = dashboard.vendor
    val activeOrderCount = dashboard.queue.count { it.status in listOf("NEW", "FRYING", "PREPARING", "READY") }
    val cupStats = dashboard.monthlyCupProgress
    val totalOrdersProgress by animateFloatAsState(
        targetValue = (cupStats.servedOrders.toFloat() / cupStats.ordersTarget.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "kulhad_total_orders_progress",
    )
    val highValueOrdersProgress by animateFloatAsState(
        targetValue = (cupStats.highValueOrders.toFloat() / cupStats.highValueTarget.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "kulhad_high_value_progress",
    )

    ChahPullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "vendor_hub_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Refreshing Tapri Hub",
                        subtitle = "Syncing KYC, referrals & income summary",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            // 1. Account Identity + Dual Verification (expanded only when verification is pending)
        item(key = "hub_section_verification") {
            CollapsibleSectionCard(
                title = "Account Verification",
                subtitle = if (session.isDualVerified) "Mobile & Email verified" else "Verify mobile & email to unlock payouts",
                icon = Icons.Rounded.VerifiedUser,
                badgeText = if (session.isDualVerified) "VERIFIED" else "PENDING",
                badgeColor = if (session.isDualVerified) Color(0xFF1B7A3E) else Color(0xFFE65100),
                initiallyExpanded = !session.isDualVerified,
                modifier = Modifier.testTag("vendor_hub_section_verification"),
            ) {
                AccountVerificationCard(
                    session = session,
                    isBusy = sessionUiState.profileVerifyBusy,
                    statusMessage = sessionUiState.profileVerifyStatus,
                    errorMessage = sessionUiState.profileVerifyError,
                    onSendContactOtp = onSendContactOtp,
                    onVerifyAndLinkContact = onVerifyAndLinkContact,
                )
            }
        }

        // 1B. Background Order Alerts & Push Notification Setup Check
        item(key = "hub_section_push") {
            val pushConfigured = state.pushDiagnostics?.serverFcmConfigured == true &&
                (state.pushDiagnostics?.registeredTokenCountForRole ?: 0) > 0 &&
                ChahNotificationManager.isFirebaseMessagingConfigured(context) &&
                ChahNotificationManager.hasNotificationPermission(context)
            CollapsibleSectionCard(
                title = "Order & Background Notifications",
                subtitle = if (pushConfigured) "Active even when app is closed" else "Check FCM setup & send a test notification",
                icon = Icons.Rounded.NotificationsActive,
                badgeText = if (pushConfigured) "ACTIVE" else "CHECK",
                badgeColor = if (pushConfigured) Color(0xFF1B7A3E) else Color(0xFFE65100),
                initiallyExpanded = !pushConfigured,
                modifier = Modifier.testTag("vendor_hub_section_push"),
            ) {
                PushNotificationStatusCard(
                    roleLabel = "Vendor",
                    diagnostics = state.pushDiagnostics,
                    diagnosticsLoading = state.pushDiagnosticsLoading,
                    testPushBusy = state.testPushBusy,
                    onRequestPermission = onRequestPushPermission,
                    onReSyncToken = onReSyncPush,
                    onSendTestPush = onSendTestPush,
                )
            }
        }

        // 2. Tapri Profile, Pincode & Google Maps Pin
        item(key = "hub_section_profile") {
            CollapsibleSectionCard(
                title = vendor.name,
                subtitle = "${vendor.localityName.ifBlank { vendor.zoneId }} • ${if (vendor.acceptsPreorders) "Walk-In + Pre-Order" else "Walk-In Only"}",
                icon = Icons.Rounded.Storefront,
                badgeText = if (vendor.isOpen) "OPEN" else "CLOSED",
                badgeColor = if (vendor.isOpen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_profile"),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().testTag("vendor_profile_summary_card"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = vendor.specialty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (vendor.isPureVeg == true) {
                            PureVegBadge()
                        }
                    }

                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Column {
                            Text(vendor.address, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Pincode ${vendor.pincode.ifBlank { "Not set" }} • ${vendor.localityName.ifBlank { vendor.zoneId }} • GPS (${"%.4f".format(vendor.lat)}, ${"%.4f".format(vendor.lng)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showEditProfileDialog = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("vendor_edit_profile_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Tapri & Pin", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { openTapriInGoogleMaps(context, vendor.lat, vendor.lng, vendor.name) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("vendor_hub_open_maps_button"),
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Maps", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // 3. Scannable ISO Tapri Counter QR
        item(key = "hub_section_qr") {
            CollapsibleSectionCard(
                title = "Tapri Counter QR",
                subtitle = "Scan-to-order QR for walk-in customers",
                icon = Icons.Rounded.QrCode2,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_qr"),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("vendor_counter_qr_card"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Tap QR to Enlarge & Print", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Walk-in customers scan this ISO QR with ChahSamosa to pay via UPI with ChahPass instant discounts & get spoken Voice Soundbox confirmation at just 2% repeat fee.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TokenQrMatrix(
                            payload = "CHAH_TAPRI:${vendor.id}",
                            size = 168.dp,
                            zoomTitle = vendor.name,
                            zoomSubtitle = "Scan with ChahSamosa App to Order & Pay",
                        )
                        Text(
                            text = "ID: CHAH_TAPRI:${vendor.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }

        // 4. Tapri Food Banner Upload Card (Zero-Permission Photo Picker)
        item(key = "hub_section_banner") {
            CollapsibleSectionCard(
                title = "Tapri Food Banner",
                subtitle = if (!vendor.bannerUrl(configuredBaseUrl).isNullOrBlank()) "Live cover photo set" else "Upload a tapri photo for Discover",
                icon = Icons.Rounded.PhotoCamera,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_banner"),
            ) {
                VendorFoodBannerCard(
                    bannerUrl = vendor.bannerUrl(configuredBaseUrl),
                    vendorName = vendor.name,
                    isUploading = state.bannerUploading,
                    onUploadBanner = onUploadFoodBanner,
                )
            }
        }

        // 5. Profile Income Section (Lazy loaded ONLY when expanded to save server hits!)
        item(key = "hub_section_income") {
            CollapsibleSectionCard(
                title = "Lifetime & 30-Day Income",
                subtitle = state.historyData?.let { "Lifetime net: ${formatRupees(it.lifetimeIncome.totalNetPaise)}" } ?: "Tap to load lifetime & 30-day ledger",
                icon = Icons.Rounded.TrendingUp,
                initiallyExpanded = false,
                onExpand = {
                    if (state.historyData == null && !state.historyLoading) {
                        onRefreshIncome()
                    }
                },
                modifier = Modifier.testTag("vendor_hub_section_income"),
            ) {
                VendorProfileIncomeSection(
                    historyData = state.historyData,
                    isLoading = state.historyLoading,
                    onRefresh = onRefreshIncome,
                    onOpenDateHistory = onOpenDateHistory,
                )
            }
        }

        // 6. Free Voice Soundbox
        item(key = "hub_section_soundbox") {
            CollapsibleSectionCard(
                title = "Free Voice Soundbox",
                subtitle = if (soundboxEnabled) "Active (${soundboxLanguage.shortLabel})" else "Muted",
                icon = if (soundboxEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                badgeText = if (soundboxEnabled) "ON" else "OFF",
                badgeColor = if (soundboxEnabled) Color(0xFF1B7A3E) else MaterialTheme.colorScheme.onSurfaceVariant,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_soundbox"),
            ) {
                VendorVoiceSoundboxCard(
                    enabled = soundboxEnabled,
                    language = soundboxLanguage,
                    onToggleEnabled = onToggleSoundbox,
                    onSelectLanguage = onSelectSoundboxLanguage,
                    onTestSoundbox = onTestSoundbox,
                )
            }
        }

        // 7. Automated PAN + Aadhaar e-KYC & Bank Payout Setup
        item(key = "hub_section_kyc") {
            val kycDone = dashboard.kyc.kycStatus == "VERIFIED"
            CollapsibleSectionCard(
                title = "PAN, Aadhaar e-KYC & Bank Payout",
                subtitle = if (kycDone) "Verified for automatic EOD transfers" else "Status: ${dashboard.kyc.kycStatus}",
                icon = Icons.Rounded.Badge,
                badgeText = dashboard.kyc.kycStatus,
                badgeColor = if (kycDone) Color(0xFF1B7A3E) else Color(0xFFE65100),
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_kyc"),
            ) {
                VendorAutomatedKycCard(
                    kyc = dashboard.kyc,
                    initialRazorpayAccountId = vendor.razorpayAccountId,
                    isBusy = state.kycBusy,
                    aadhaarOtpSent = state.kycAadhaarOtpSent,
                    message = state.kycMessage,
                    error = state.kycError,
                    onVerifyPan = onVerifyPan,
                    onSendAadhaarOtp = onSendAadhaarOtp,
                    onVerifyAadhaarOtp = onVerifyAadhaarOtp,
                    onSavePayout = onSaveKycPayout,
                )
            }
        }

        // 8. Free Branded Kulhad Cups Monthly Milestone (500 SERVED orders + 100 orders >= ₹100)
        item(key = "hub_section_cups") {
            val badgeLabel = if (cupStats.milestoneAwarded) "UNLOCKED" else "${cupStats.servedOrders}/${cupStats.ordersTarget}"
            CollapsibleSectionCard(
                title = "Free Branded Kulhads / Cups",
                subtitle = "${vendor.freeCupCredits} free cups earned • ${cupStats.servedOrders}/${cupStats.ordersTarget} orders & ${cupStats.highValueOrders}/${cupStats.highValueTarget} ₹100+ orders",
                icon = Icons.Rounded.LocalCafe,
                badgeText = badgeLabel,
                badgeColor = if (cupStats.milestoneAwarded) Color(0xFF1B7A3E) else MaterialTheme.colorScheme.primary,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_cups"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Total Credits: ${vendor.freeCupCredits} free cups",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            color = if (cupStats.milestoneAwarded) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = if (cupStats.milestoneAwarded) "500 Cups Credited!" else vendor.tapriProTier,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cupStats.milestoneAwarded) Color(0xFF1B7A3E) else MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = "Qualify every month (${cupStats.monthKey.ifBlank { "Current Month" }}): Hit BOTH targets below on verified SERVED orders to auto-unlock +500 free ChahSamosa branded kulhad cups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("1. Monthly SERVED Orders", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${cupStats.servedOrders} / ${cupStats.ordersTarget}",
                                style = CurrencyMonoStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { totalOrdersProgress },
                            modifier = Modifier.fillMaxWidth().height(10.dp),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "2. High-Value Orders (≥ ${formatRupees(cupStats.highValueMinPaise)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${cupStats.highValueOrders} / ${cupStats.highValueTarget}",
                                style = CurrencyMonoStyle,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { highValueOrdersProgress },
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.fillMaxWidth().height(10.dp),
                        )
                    }
                }
            }
        }

        // 9. Tapri Partner Referral Program (Permanent RFVND Code — 0% Commission + 5% Cashback up to ₹25)
        item(key = "hub_section_referral") {
            val activeCode = state.referralOverview?.myReferralCode?.takeIf { it.isNotBlank() } ?: dashboard.referralCode
            CollapsibleSectionCard(
                title = "Partner Referral Rewards",
                subtitle = if (activeCode.isNotBlank()) "Code $activeCode • 0% fee + 5% cashback (up to ₹25)" else "Invite customers & earn 0% fee + 5% cashback",
                icon = Icons.Rounded.CardGiftcard,
                badgeText = activeCode.ifBlank { "RFVND" },
                badgeColor = MaterialTheme.colorScheme.primary,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_referral"),
            ) {
                RoleReferralProgramCard(
                    overview = state.referralOverview,
                    fallbackCode = dashboard.referralCode,
                    isVendor = true,
                    isLoading = state.referralLoading,
                )
            }
        }

        // 10. Play Store & Payment Gateway Mandatory Legal Policies + Account Deletion
        item(key = "hub_section_legal") {
            CollapsibleSectionCard(
                title = "Legal Policies & Account Deletion",
                subtitle = "Privacy, Terms, Refund Policy & Delete Account",
                icon = Icons.Rounded.Gavel,
                initiallyExpanded = false,
                modifier = Modifier.testTag("vendor_hub_section_legal"),
            ) {
                LegalComplianceCard(
                    isDeletingAccount = sessionUiState.isAuthBusy,
                    onDeleteAccount = onDeleteAccount,
                )
            }
        }

        item {
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", maxLines = 1, softWrap = false)
            }
        }
        }
    }

    if (showEditProfileDialog) {
        VendorEditProfileDialog(
            vendor = vendor,
            zones = zones,
            activeOrderCount = activeOrderCount,
            isMutating = state.isMutating,
            isDualVerified = session.isDualVerified,
            pincodeBusy = state.pincodeBusy,
            pincodeValidation = state.pincodeValidation,
            pincodeError = state.pincodeError,
            onValidatePincode = onValidatePincode,
            onClearPincodeValidation = onClearPincodeValidation,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, specialty, address, zoneId, pincode, lat, lng, vpa, isOpen, isPureVeg, acceptsPreorders ->
                onUpdateProfile(name, specialty, address, zoneId, pincode, lat, lng, vpa, isOpen, isPureVeg, acceptsPreorders) {
                    showEditProfileDialog = false
                }
            },
        )
    }
}

@Composable
private fun SettlementRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(
            text = value,
            style = if (highlight) CurrencyMonoStyle else MaterialTheme.typography.labelMedium,
            color = if (highlight) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}
