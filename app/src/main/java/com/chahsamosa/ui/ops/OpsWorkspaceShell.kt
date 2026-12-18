package com.chahsamosa.ui.ops

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chahsamosa.R
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.ui.common.ChahExpressiveScreenTransition
import com.chahsamosa.ui.common.ChahFoodFirstLoadAnimation
import com.chahsamosa.ui.common.ChahPullToRefreshBox
import com.chahsamosa.ui.common.ConnectivityStatusBanner
import com.chahsamosa.ui.common.EmptyStateCard
import com.chahsamosa.ui.common.ProblemErrorCard
import com.chahsamosa.ui.common.RotatingRefreshIconButton
import com.chahsamosa.ui.common.WorkspaceSwitcherChip
import com.chahsamosa.ui.theme.JetBrainsMonoFontFamily
import com.chahsamosa.ui.viewmodel.OpsUiState
import com.chahsamosa.ui.viewmodel.OpsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class OpsTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    PIPELINES(R.string.nav_ops_pipelines, Icons.Rounded.AccountTree, Icons.Outlined.AccountTree, "ops_tab_pipelines"),
    EOD(R.string.nav_ops_eod, Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, "ops_tab_eod"),
    RULES(R.string.nav_ops_rules, Icons.Rounded.Tune, Icons.Outlined.Tune, "ops_tab_rules"),
    TRACES(R.string.nav_ops_traces, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "ops_tab_traces"),
    PROFILE(R.string.nav_profile, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "ops_tab_profile"),
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OpsWorkspaceShell(
    session: UserSessionProfile,
    opsViewModel: OpsViewModel,
    onSwitchWorkspace: (AppRole) -> Unit,
    onLogout: () -> Unit,
) {
    var currentTab by rememberSaveable { mutableStateOf(OpsTab.PIPELINES) }
    val state by opsViewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by opsViewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(session.userId, currentTab) {
        opsViewModel.bindAndLoadTab(currentTab.name, session.userId)
    }

    LaunchedEffect(Unit) {
        opsViewModel.reconnectEvents.collect {
            opsViewModel.refreshOnReconnect(currentTab.name)
        }
    }

    LaunchedEffect(state.bannerMessage) {
        val msg = state.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            opsViewModel.dismissBanner()
        }
    }

    BackHandler(enabled = currentTab != OpsTab.PIPELINES) {
        currentTab = OpsTab.PIPELINES
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = this.maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        OpsTab.entries.forEach { tab ->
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
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            letterSpacing = (-0.2).sp,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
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
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        OpsTab.entries.forEach { tab ->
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
                            Text("Ops & Trigger Console", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Saga Orchestration • Conflict Locks • EOD",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            WorkspaceSwitcherChip(
                                activeRole = session.activeWorkspace,
                                availableRoles = session.roles,
                                onSelectRole = onSwitchWorkspace,
                            )
                            RotatingRefreshIconButton(
                                isRefreshing = state.isPullRefreshing,
                                onClick = { opsViewModel.manualRefreshTab(currentTab.name) },
                                contentDescription = stringResource(R.string.cd_refresh),
                                modifier = Modifier.testTag("ops_topbar_refresh_button"),
                            )
                            IconButton(
                                onClick = onLogout,
                                modifier = Modifier.testTag("ops_topbar_logout_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Sign out Ops Console",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    ConnectivityStatusBanner(
                        isOnline = isOnline,
                        isSyncing = state.isReconnectingSync,
                        hasCachedData = state.triggers.isNotEmpty() || state.rules.isNotEmpty() || state.eodDashboard.vendors.isNotEmpty() || state.traces.isNotEmpty(),
                        onRetry = { opsViewModel.manualRefreshTab(currentTab.name) },
                    )

                    if (state.error != null) {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ProblemErrorCard(error = state.error!!, onRetry = { opsViewModel.manualRefreshTab(currentTab.name) })
                        }
                    }

                    ChahExpressiveScreenTransition(
                        targetState = currentTab,
                        label = "ops_tab_transition",
                        modifier = Modifier.weight(1f),
                    ) { activeTab ->
                        when (activeTab) {
                            OpsTab.PIPELINES -> OpsPipelinesTab(
                                state = state,
                                onSelectTrigger = opsViewModel::selectTrigger,
                                onToggleTriggerActive = opsViewModel::toggleTriggerActive,
                                onRunTriggerManually = opsViewModel::runTriggerManually,
                                onToggleStep = opsViewModel::toggleStepEnabled,
                                onMoveStep = opsViewModel::moveStep,
                                onCommit = opsViewModel::commitActivePipeline,
                                onManualRefresh = { opsViewModel.manualRefreshTab(OpsTab.PIPELINES.name) },
                            )
                            OpsTab.EOD -> OpsEodAndAuditTab(
                                state = state,
                                onRunEodNow = opsViewModel::runEodNow,
                                onManualSettleVendor = opsViewModel::manualSettleVendor,
                                onUpdateVendorRouteAndKyc = opsViewModel::updateVendorRouteAndKyc,
                                onManualRefresh = { opsViewModel.manualRefreshTab(OpsTab.EOD.name) },
                            )
                            OpsTab.RULES -> OpsRulesAndBypassTab(
                                state = state,
                                onUpdateRule = opsViewModel::updateRule,
                                onManualRefresh = { opsViewModel.manualRefreshTab(OpsTab.RULES.name) },
                            )
                            OpsTab.TRACES -> OpsTracesTab(
                                state = state,
                                onSelectFilter = opsViewModel::setTraceFilter,
                                onReplayTrace = opsViewModel::replayTrace,
                                onDismissTrace = opsViewModel::dismissTrace,
                                onManualRefresh = { opsViewModel.manualRefreshTab(OpsTab.TRACES.name) },
                            )
                            OpsTab.PROFILE -> OpsProfileTab(
                                session = session,
                                state = state,
                                onRefresh = { opsViewModel.manualRefreshTab(OpsTab.PROFILE.name) },
                                onLogout = onLogout,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun samplePayloadForTrigger(triggerCode: String): String = when (triggerCode) {
    "TRG_EOD_SETTLEMENT" -> """{"triggerMode":"MANUAL"}"""
    "TRG_FRESH_BATCH_ALERT" -> """{"vendorId":"vnd_...","itemName":"Hot Samosa","batchQty":30}"""
    "TRG_ORDER_CANCEL_REFUND" -> """{"orderId":"ord_..."}"""
    "TRG_ORDER_SERVED" -> """{"orderId":"ord_..."}"""
    "TRG_CHAHPASS_ACTIVATE" -> """{"razorpayOrderId":"order_...","razorpayPaymentId":"pay_...","razorpaySignature":"..."}"""
    else -> """{"vendorId":"vnd_...","orderMode":"WALK_IN","paymentMethod":"RAZORPAY","items":[]}"""
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpsPipelinesTab(
    state: OpsUiState,
    onSelectTrigger: (String) -> Unit,
    onToggleTriggerActive: (String, Boolean) -> Unit,
    onRunTriggerManually: (String, String) -> Unit,
    onToggleStep: (String) -> Unit,
    onMoveStep: (String, Int) -> Unit,
    onCommit: () -> Unit,
    onManualRefresh: () -> Unit,
) {
    var showManualRunDialog by remember { mutableStateOf(false) }
    val activeTrigger = state.activeTrigger
    val orderedTriggers = remember(state.triggers) {
        com.chahsamosa.ui.viewmodel.sortOpsTriggers(state.triggers)
    }

    ChahPullToRefreshBox(
        isRefreshing = state.isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "ops_pipelines_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = state.isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Refreshing Saga Pipelines",
                        subtitle = "Fetching latest triggers & orchestration state",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        if (orderedTriggers.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(orderedTriggers, key = { it.triggerCode }) { trg ->
                        FilterChip(
                            selected = trg.triggerCode == state.selectedTriggerCode,
                            onClick = { onSelectTrigger(trg.triggerCode) },
                            label = {
                                Text(
                                    text = if (trg.isActive) trg.triggerCode else "${trg.triggerCode} (PAUSED)",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
            }
        }

        if (activeTrigger != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (activeTrigger.isActive) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(activeTrigger.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    activeTrigger.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    color = if (activeTrigger.isActive) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = if (activeTrigger.isActive) "ACTIVE" else "PAUSED",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                                Switch(
                                    checked = activeTrigger.isActive,
                                    enabled = !state.isSaving,
                                    onCheckedChange = { onToggleTriggerActive(activeTrigger.triggerCode, it) },
                                    modifier = Modifier.testTag("ops_trigger_pause_switch"),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Rollback: ${activeTrigger.rollbackStrategy}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = { showManualRunDialog = true },
                                enabled = !state.isSaving,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("ops_manual_trigger_run_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run Manually", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        if (state.isLoading && state.activeTriggerSteps.isEmpty()) {
            item(key = "ops_pipelines_first_load") {
                ChahFoodFirstLoadAnimation(
                    title = "Loading Saga Pipelines",
                    subtitle = "Syncing triggers & workflow steps",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (state.activeTriggerSteps.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Pipeline Steps Loaded",
                    subtitle = "Sign in with an OPS_ADMIN account on your deployed Cloudflare Worker to live-edit DB-configured Saga pipelines.",
                )
            }
        } else {
            items(state.activeTriggerSteps, key = { it.id }) { step ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (step.isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${step.stepOrder}. ${step.handlerKey}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onMoveStep(step.id, -1) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move step up", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onMoveStep(step.id, 1) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move step down", modifier = Modifier.size(18.dp))
                                }
                                Switch(
                                    checked = step.isEnabled,
                                    onCheckedChange = { onToggleStep(step.id) },
                                )
                            }
                        }
                        if (step.description.isNotBlank()) {
                            Text(
                                text = step.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${step.timeoutMs}ms • ${step.maxRetries} retries • ${if (step.supportsRollback) "Saga Rollback" else "No Rollback"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = onCommit,
                    enabled = !state.isSaving,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ops_save_pipeline_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Pipeline & Purge KV", maxLines = 1, softWrap = false)
                }
            }
        }
        }
    }

    if (showManualRunDialog && activeTrigger != null) {
        var jsonDraft by remember(activeTrigger.triggerCode) {
            mutableStateOf(samplePayloadForTrigger(activeTrigger.triggerCode))
        }
        AlertDialog(
            onDismissRequest = { showManualRunDialog = false },
            title = { Text("Run ${activeTrigger.triggerCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter JSON payload. If an entity lock conflict occurs, execution parks in WAITING and retries automatically via 5-min Cron (or replay manually).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = jsonDraft,
                        onValueChange = { jsonDraft = it },
                        label = { Text("Payload JSON") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("ops_manual_trigger_payload_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showManualRunDialog = false
                        onRunTriggerManually(activeTrigger.triggerCode, jsonDraft)
                    },
                    modifier = Modifier.testTag("ops_manual_trigger_confirm_button"),
                ) {
                    Text("Execute Now", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualRunDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpsRulesAndBypassTab(
    state: OpsUiState,
    onUpdateRule: (ruleKey: String, newValue: String) -> Unit,
    onManualRefresh: () -> Unit,
) {
    val safeBypassAlerts = remember(state.bypassAlerts) { state.bypassAlerts.distinctBy { it.vendorId } }
    val safeRules = remember(state.rules) { state.rules.distinctBy { it.ruleKey } }
    var editingRule by remember { mutableStateOf<com.chahsamosa.domain.model.PlatformRuleItem?>(null) }

    ChahPullToRefreshBox(
        isRefreshing = state.isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "ops_rules_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = state.isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Refreshing Platform Rules",
                        subtitle = "Fetching latest rules & leakage alerts",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        item(key = "header_bypass") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("Anti-Bypass Vendor Leakage Telemetry", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (state.isLoading && safeBypassAlerts.isEmpty() && safeRules.isEmpty()) {
            item(key = "ops_rules_first_load") {
                ChahFoodFirstLoadAnimation(
                    title = "Loading Platform Rules",
                    subtitle = "Syncing dynamic configs & leakage alerts",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (safeBypassAlerts.isEmpty()) {
            item(key = "empty_bypass") {
                EmptyStateCard(
                    title = "No Vendor Leakage Alerts",
                    subtitle = "Cron evaluates nearby QR/menu opens vs paid checkouts every 5 minutes to catch personal-UPI diversion.",
                )
            }
        } else {
            items(safeBypassAlerts, key = { "bypass_${it.vendorId}" }) { alert ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(alert.vendorName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${alert.zoneId} • ${alert.dailyOrderCount} orders today • Risk ${alert.bypassRiskScore}/100",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            color = if (alert.bypassFlagStatus == "CLEAN") MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = alert.bypassFlagStatus,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        item(key = "header_rules") {
            Text("Live Dynamic Business Rules (${safeRules.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (safeRules.isEmpty() && !state.isLoading) {
            item(key = "empty_rules") {
                EmptyStateCard(
                    title = "No Rules Loaded Yet",
                    subtitle = "Tap Refresh in the top bar to load live platform_rules from Cloudflare D1.",
                )
            }
        } else if (safeRules.isNotEmpty()) {
            items(safeRules, key = { "rule_${it.ruleKey}" }) { rule ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rule.ruleKey,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { editingRule = rule },
                                enabled = !state.isSaving,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("ops_edit_rule_${rule.ruleKey}"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", maxLines = 1, softWrap = false)
                            }
                        }
                        if (rule.description.isNotBlank()) {
                            Text(
                                text = rule.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = rule.ruleValueJson,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        }
    }

    editingRule?.let { rule ->
        var draft by remember(rule.ruleKey, rule.ruleValueJson) { mutableStateOf(rule.ruleValueJson) }
        AlertDialog(
            onDismissRequest = { editingRule = null },
            title = {
                Text(
                    text = rule.ruleKey,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (rule.description.isNotBlank()) {
                        Text(
                            text = rule.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("Rule Value / JSON") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("ops_rule_edit_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editingRule = null
                        onUpdateRule(rule.ruleKey, draft.trim())
                    },
                    enabled = !state.isSaving && draft.trim().isNotEmpty() && draft.trim() != rule.ruleValueJson,
                    modifier = Modifier.testTag("ops_rule_save_confirm_button"),
                ) {
                    Text("Save Rule", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingRule = null }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpsTracesTab(
    state: OpsUiState,
    onSelectFilter: (String) -> Unit,
    onReplayTrace: (String) -> Unit,
    onDismissTrace: (String) -> Unit,
    onManualRefresh: () -> Unit,
) {
    val summary = state.tracesSummary24h
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault()) }
    val filters = listOf("PROBLEMS", "ALL", "CRITICAL", "WARNING", "WAITING", "ROLLED_BACK")
    var logSection by rememberSaveable { mutableStateOf("TRACES") } // "TRACES" or "AUDIT"
    val safeTraces = remember(state.traces) { state.traces.distinctBy { it.execId } }
    val safeAuditLogs = remember(state.eodDashboard.auditLogs) { state.eodDashboard.auditLogs.distinctBy { it.id } }

    ChahPullToRefreshBox(
        isRefreshing = state.isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "ops_traces_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = state.isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Refreshing Traces & Audit Logs",
                        subtitle = "Fetching latest Saga execution telemetry",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        // Section Switcher: Trigger Traces vs Ops Audit Logs
        item(key = "logs_section_switcher") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = logSection == "TRACES",
                    onClick = { logSection = "TRACES" },
                    label = { Text("Trigger Traces (${safeTraces.size})", maxLines = 1, softWrap = false) },
                    modifier = Modifier.weight(1f).testTag("ops_logs_tab_traces"),
                )
                FilterChip(
                    selected = logSection == "AUDIT",
                    onClick = { logSection = "AUDIT" },
                    leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Audit Logs (${safeAuditLogs.size})", maxLines = 1, softWrap = false) },
                    modifier = Modifier.weight(1f).testTag("ops_logs_tab_audit"),
                )
            }
        }

        if (logSection == "AUDIT") {
            if (safeAuditLogs.isEmpty()) {
                item(key = "empty_audit_logs") {
                    EmptyStateCard(
                        title = "No Ops Audit Actions Yet",
                        subtitle = "Every trigger pause/resume, manual run, replay, rule edit, EOD payout, or vendor KYC link is logged here for 90 days.",
                    )
                }
            } else {
                items(safeAuditLogs, key = { "audit_${it.id}" }) { log ->
                    val sevColor = when (log.severity) {
                        "CRITICAL" -> MaterialTheme.colorScheme.error
                        "WARNING" -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.tertiary
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.35f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = log.actionType,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = log.severity,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = sevColor,
                                )
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "By ${log.adminName} • Target: ${log.targetId} • ${timeFmt.format(Date(log.createdAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            // 24h Severity Summary Card
            item(key = "traces_summary_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SeverityStatPill("CRITICAL", summary.criticalCount, MaterialTheme.colorScheme.error)
                        SeverityStatPill("WARNING", summary.warningCount, MaterialTheme.colorScheme.primary)
                        SeverityStatPill("QUEUED", summary.queuedCount, MaterialTheme.colorScheme.secondary)
                        SeverityStatPill("INFO", summary.infoCount, MaterialTheme.colorScheme.tertiary)
                    }
                }
            }

            // Filter Chips
            item(key = "traces_filter_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters, key = { it }) { flt ->
                        FilterChip(
                            selected = state.traceFilter == flt,
                            onClick = { onSelectFilter(flt) },
                            label = {
                                Text(
                                    text = flt.replace("_", " "),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.testTag("ops_trace_filter_$flt"),
                        )
                    }
                }
            }

            if (state.isLoading && safeTraces.isEmpty()) {
                item(key = "ops_traces_first_load") {
                    ChahFoodFirstLoadAnimation(
                        title = "Loading Trigger Traces",
                        subtitle = "Syncing recent executions & audit logs",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (safeTraces.isEmpty()) {
                item(key = "empty_traces") {
                    EmptyStateCard(
                        title = if (state.traceFilter == "PROBLEMS") "All Systems Healthy (0 Problems)" else "No Matching Traces",
                        subtitle = if (state.traceFilter == "PROBLEMS") {
                            "Zero CRITICAL, WARNING, WAITING, or ROLLED_BACK triggers right now. Tap below to inspect all INFO execution logs."
                        } else {
                            "No execution logs found under ${state.traceFilter} filter. INFO logs auto-prune after 7 days to save D1 storage."
                        },
                        actionLabel = if (state.traceFilter != "ALL") "Show All Logs (incl. INFO)" else null,
                        onAction = if (state.traceFilter != "ALL") ({ onSelectFilter("ALL") }) else null,
                    )
                }
            } else {
                items(safeTraces, key = { "trace_${it.execId}" }) { trace ->
                    val sevColor = when (trace.severity) {
                        "CRITICAL" -> MaterialTheme.colorScheme.error
                        "WARNING" -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.tertiary
                    }
                    val sevBg = when (trace.severity) {
                        "CRITICAL" -> MaterialTheme.colorScheme.errorContainer
                        "WARNING" -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.tertiaryContainer
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.35f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = trace.triggerCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Surface(color = sevBg, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = trace.severity,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = sevColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDismissTrace(trace.execId) },
                                    enabled = !state.isSaving,
                                    modifier = Modifier.testTag("ops_dismiss_trace_${trace.execId}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss trace",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${trace.executionState} • ${trace.totalMs}ms • retry ${trace.retryCount}/${trace.maxRetries}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = sevColor,
                                )
                                Text(
                                    text = timeFmt.format(Date(trace.createdAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (!trace.entityLockKey.isNullOrBlank()) {
                                Text(
                                    text = "Lock Key: ${trace.entityLockKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (!trace.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = trace.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            trace.steps.forEach { st ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${st.stepOrder}. ${st.handlerKey}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                    )
                                    Text(
                                        "${st.status} (${st.durationMs}ms)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (trace.canReplay) {
                                OutlinedButton(
                                    onClick = { onReplayTrace(trace.execId) },
                                    enabled = !state.isSaving,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_replay_trace_${trace.execId}"),
                                ) {
                                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Replay Trigger Now", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SeverityStatPill(
    label: String,
    count: Int,
    color: androidx.compose.ui.graphics.Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpsProfileTab(
    session: UserSessionProfile,
    state: OpsUiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    ChahPullToRefreshBox(
        isRefreshing = state.isPullRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "ops_profile_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = state.isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Refreshing Control Plane",
                        subtitle = "Syncing Ops summary from server",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                            Column {
                                Text(
                                    text = session.fullName.ifBlank { "Ops Administrator" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "ChahSamosa Platform Control Plane",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "OPS_ADMIN",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Email,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = session.email.ifBlank { "No email linked" },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    if (session.phone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "+91-${session.phone}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Session: ${session.sessionId.take(14).ifBlank { "Active" }}… • Single-Device Secured",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Live Console Snapshot", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Saga Pipelines", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${state.triggers.size}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Pending EOD Vendors", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${state.eodDashboard.pendingVendors.size}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Dynamic Platform Rules", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${state.rules.size}", style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("24h Critical / Queued", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${state.tracesSummary24h.criticalCount} / ${state.tracesSummary24h.queuedCount}",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                        )
                    }
                    OutlinedButton(
                        onClick = onRefresh,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_profile_refresh_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Refresh Control Plane", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        item {
            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("ops_profile_logout_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", maxLines = 1, softWrap = false)
            }
        }
        }
    }
}
