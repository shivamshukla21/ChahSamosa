package com.example.ui.ops

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AppRole
import com.example.domain.model.UserSessionProfile
import com.example.ui.common.EmptyStateCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.common.WorkspaceSwitcherChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.OpsUiState
import com.example.ui.viewmodel.OpsViewModel

private enum class OpsTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    PIPELINES(R.string.nav_ops_pipelines, Icons.Rounded.AccountTree, Icons.Outlined.AccountTree, "ops_tab_pipelines"),
    RULES(R.string.nav_ops_rules, Icons.Rounded.Tune, Icons.Outlined.Tune, "ops_tab_rules"),
    TRACES(R.string.nav_ops_traces, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "ops_tab_traces"),
}

@Composable
fun OpsWorkspaceShell(
    session: UserSessionProfile,
    opsViewModel: OpsViewModel,
    onSwitchWorkspace: (AppRole) -> Unit,
    onLogout: () -> Unit,
) {
    var currentTab by rememberSaveable { mutableStateOf(OpsTab.PIPELINES) }
    val state by opsViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(session.userId) { opsViewModel.refreshAll() }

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
        val useRail = maxWidth >= 600.dp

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
                                label = { Text(stringResource(tab.labelRes)) },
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
                                label = { Text(stringResource(tab.labelRes)) },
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
                                "DB-Driven Saga Orchestration • Instant KV Purge",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            WorkspaceSwitcherChip(
                                activeRole = session.activeWorkspace,
                                availableRoles = session.roles,
                                onSelectRole = onSwitchWorkspace,
                            )
                            IconButton(onClick = opsViewModel::refreshAll) {
                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                            }
                        }
                    }

                    if (state.error != null) {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ProblemErrorCard(error = state.error!!, onRetry = opsViewModel::refreshAll)
                        }
                    }

                    when (currentTab) {
                        OpsTab.PIPELINES -> OpsPipelinesTab(
                            state = state,
                            onSelectTrigger = opsViewModel::selectTrigger,
                            onToggleStep = opsViewModel::toggleStepEnabled,
                            onMoveStep = opsViewModel::moveStep,
                            onCommit = opsViewModel::commitActivePipeline,
                        )
                        OpsTab.RULES -> OpsRulesAndBypassTab(
                            state = state,
                            onUpdateRule = opsViewModel::updateRule,
                            onLogout = onLogout,
                        )
                        OpsTab.TRACES -> OpsTracesTab(state = state)
                    }
                }
            }
        }
    }
}

@Composable
private fun OpsPipelinesTab(
    state: OpsUiState,
    onSelectTrigger: (String) -> Unit,
    onToggleStep: (String) -> Unit,
    onMoveStep: (String, Int) -> Unit,
    onCommit: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.triggers.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.triggers, key = { it.triggerCode }) { trg ->
                        FilterChip(
                            selected = trg.triggerCode == state.selectedTriggerCode,
                            onClick = { onSelectTrigger(trg.triggerCode) },
                            label = { Text(trg.triggerCode, fontFamily = JetBrainsMonoFontFamily) },
                        )
                    }
                }
            }
        }

        if (state.activeTriggerSteps.isEmpty()) {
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
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${step.stepOrder}. ${step.handlerKey}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                            Text(
                                text = step.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "timeout=${step.timeoutMs}ms • retries=${step.maxRetries} • ${if (step.supportsRollback) "SAGA ROLLBACK" else "NO ROLLBACK"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onMoveStep(step.id, -1) }) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move step up")
                            }
                            IconButton(onClick = { onMoveStep(step.id, 1) }) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move step down")
                            }
                            Switch(
                                checked = step.isEnabled,
                                onCheckedChange = { onToggleStep(step.id) },
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onCommit,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ops_save_pipeline_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Commit Order to D1 & Purge KV")
                }
            }
        }
    }
}

@Composable
private fun OpsRulesAndBypassTab(
    state: OpsUiState,
    onUpdateRule: (ruleKey: String, newValue: String) -> Unit,
    onLogout: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("Anti-Bypass Vendor Leakage Telemetry", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (state.bypassAlerts.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Vendor Leakage Alerts",
                    subtitle = "Cron evaluates nearby QR/menu opens vs paid checkouts every 5 minutes to catch personal-UPI diversion.",
                )
            }
        } else {
            items(state.bypassAlerts, key = { it.vendorId }) { alert ->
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

        item { Text("Live Dynamic Business Rules (Zero Hardcoding)", style = MaterialTheme.typography.titleMedium) }
        items(state.rules, key = { it.ruleKey }) { rule ->
            var draft by remember(rule.ruleKey, rule.ruleValueJson) { mutableStateOf(rule.ruleValueJson) }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rule.ruleKey, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily)
                    Text(rule.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Button(
                        onClick = { onUpdateRule(rule.ruleKey, draft) },
                        enabled = !state.isSaving && draft != rule.ruleValueJson,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Save Rule & Purge /bootstrap")
                    }
                }
            }
        }

        item {
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out Ops Console")
            }
        }
    }
}

@Composable
private fun OpsTracesTab(state: OpsUiState) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.traces.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Trigger Execution Traces Yet",
                    subtitle = "Every order checkout, ChahWallet top-up, and fresh batch alert logs millisecond step traces via ctx.waitUntil().",
                )
            }
        } else {
            items(state.traces, key = { it.execId }) { trace ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(trace.triggerCode, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily)
                            Text(
                                "${trace.status} • ${trace.totalMs}ms",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (trace.status == "SUCCESS") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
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
                    }
                }
            }
        }
    }
}
