package com.example.ui.vendor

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.ui.text.input.KeyboardType
import com.example.R
import com.example.domain.model.AppRole
import com.example.domain.model.MicroZone
import com.example.domain.model.OrderToken
import com.example.domain.model.UserSessionProfile
import com.example.domain.model.VendorDashboardData
import com.example.domain.model.formatRupees
import com.example.ui.common.EmptyStateCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.common.TokenQrMatrix
import com.example.ui.common.WorkspaceSwitcherChip
import com.example.ui.theme.CurrencyMonoStyle
import com.example.ui.theme.TokenDisplayStyle
import com.example.ui.viewmodel.VendorViewModel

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

@Composable
fun VendorWorkspaceShell(
    session: UserSessionProfile,
    zones: List<MicroZone>,
    vendorViewModel: VendorViewModel,
    onSwitchWorkspace: (AppRole) -> Unit,
    onLogout: () -> Unit,
) {
    var currentTab by rememberSaveable { mutableStateOf(VendorTab.QUEUE) }
    val state by vendorViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(session.userId) {
        vendorViewModel.refreshDashboard()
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
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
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
                    // Dedicated Vendor Counter Header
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
                                text = "One-Handed Rush Board • Live Durable Object Sync",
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
                            IconButton(onClick = vendorViewModel::refreshDashboard) {
                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                            }
                        }
                    }

                    if (state.error != null && state.error?.code != "VENDOR_PROFILE_NOT_FOUND") {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ProblemErrorCard(error = state.error!!, onRetry = vendorViewModel::refreshDashboard)
                        }
                    }

                    if (state.isLoading && state.dashboard == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (state.dashboard == null) {
                        VendorOnboardingForm(
                            zones = zones,
                            isMutating = state.isMutating,
                            onCreateTapri = vendorViewModel::createTapriProfile,
                            onLogout = onLogout,
                        )
                    } else {
                        val dashboard = state.dashboard!!
                        when (currentTab) {
                            VendorTab.QUEUE -> VendorQueueTab(
                                dashboard = dashboard,
                                isMutating = state.isMutating,
                                onAdvanceStatus = vendorViewModel::advanceOrderStatus,
                            )
                            VendorTab.BATCH -> VendorBatchAndStockTab(
                                dashboard = dashboard,
                                isMutating = state.isMutating,
                                onUpdateStock = vendorViewModel::updateStock,
                                onAnnounceBatch = vendorViewModel::announceFreshBatch,
                                onAddMenuItem = vendorViewModel::addMenuItem,
                            )
                            VendorTab.SETTLEMENTS -> VendorSettlementTab(dashboard = dashboard)
                            VendorTab.HUB -> VendorGrowthHubTab(
                                dashboard = dashboard,
                                onLogout = onLogout,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VendorQueueTab(
    dashboard: VendorDashboardData,
    isMutating: Boolean,
    onAdvanceStatus: (orderId: String, nextStatus: String, tokenCode: String?) -> Unit,
) {
    var verifyServeOrder by remember { mutableStateOf<OrderToken?>(null) }
    var enteredToken by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (dashboard.queue.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Counter Queue Clear",
                    subtitle = "New prepaid customer tokens appear here instantly via WebSocket — zero fake UPI screenshots!",
                )
            }
        } else {
            items(dashboard.queue, key = { it.id }) { order ->
                val (nextStatus, ctaLabel, ctaColor) = when (order.status) {
                    "NEW" -> Triple("FRYING", "Start Frying / Pouring", MaterialTheme.colorScheme.secondary)
                    "FRYING" -> Triple("READY", "Mark READY at Counter", MaterialTheme.colorScheme.primary)
                    else -> Triple("SERVED", "Verify #${order.tokenCode} & Serve", MaterialTheme.colorScheme.tertiary)
                }

                Card(
                    modifier = Modifier.fillMaxWidth().testTag("vendor_queue_card_${order.tokenCode}"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, ctaColor.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("#${order.tokenCode}", style = TokenDisplayStyle, color = ctaColor)
                                Text(
                                    "${order.customerName.ifBlank { "Walk-In Customer" }} • PREPAID ${formatRupees(order.grossPaise)}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            Surface(color = ctaColor.copy(alpha = 0.14f), shape = CircleShape) {
                                Text(
                                    text = order.status,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ctaColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }

                        // Oversized 56dp rush-hour counter button
                        Button(
                            onClick = {
                                if (nextStatus == "SERVED") {
                                    verifyServeOrder = order
                                    enteredToken = order.tokenCode
                                } else {
                                    onAdvanceStatus(order.id, nextStatus, null)
                                }
                            },
                            enabled = !isMutating,
                            colors = ButtonDefaults.buttonColors(containerColor = ctaColor),
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(ctaLabel, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }

    verifyServeOrder?.let { target ->
        AlertDialog(
            onDismissRequest = { verifyServeOrder = null },
            title = { Text("Verify Customer Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Confirm the 4-character pickup token shown on the customer's phone before handing over.")
                    OutlinedTextField(
                        value = enteredToken,
                        onValueChange = { enteredToken = it.uppercase().take(6) },
                        label = { Text("Token Code (e.g. ${target.tokenCode})") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdvanceStatus(target.id, "SERVED", enteredToken)
                        verifyServeOrder = null
                    },
                ) { Text("Confirm Served") }
            },
            dismissButton = {
                TextButton(onClick = { verifyServeOrder = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun VendorBatchAndStockTab(
    dashboard: VendorDashboardData,
    isMutating: Boolean,
    onUpdateStock: (itemId: String, delta: Int?, setQty: Int?) -> Unit,
    onAnnounceBatch: (itemName: String, qty: Int) -> Unit,
    onAddMenuItem: (name: String, category: String, description: String, priceRupees: Int, stockQty: Int, isCombo: Boolean, comboSavingsRupees: Int) -> Unit,
) {
    var batchItemName by rememberSaveable { mutableStateOf("Hot Paneer & Aloo Samosa") }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1-Tap "Announce Fresh Samosa Batch!" Blast
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Whatshot, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("1-Tap Fresh Batch Blast (Dead-Hour Revenue)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Alert nearby office-goers & students when samosas come out of the kadhai so zero snacks go cold.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = batchItemName,
                        onValueChange = { batchItemName = it },
                        label = { Text("Batch Item Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onAnnounceBatch(batchItemName, 25) },
                        enabled = !isMutating && batchItemName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("vendor_fresh_batch_button"),
                    ) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Announce 25 Hot Pieces Now!")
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
                Text("Live Counter Menu & Stock", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = { showAddDialog = true },
                    enabled = !isMutating,
                    modifier = Modifier.testTag("vendor_add_menu_item_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Item")
                }
            }
        }

        if (dashboard.menuItems.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Chai or Samosa Items Yet",
                    subtitle = "Tap \"Add Item\" above to publish your first Kulhad Chai, Hot Samosa, or Tapri Combo live to nearby customers.",
                    actionLabel = "Add First Item",
                    onAction = { showAddDialog = true },
                )
            }
        }

        items(dashboard.menuItems, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text(formatRupees(item.pricePaise), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.primary)
                        }
                        Surface(
                            color = if (item.stockQty > 0) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Stock: ${item.stockQty}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onUpdateStock(item.id, 10, null) },
                            enabled = !isMutating,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("+10") }
                        OutlinedButton(
                            onClick = { onUpdateStock(item.id, -5, null) },
                            enabled = !isMutating && item.stockQty > 0,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("-5") }
                        OutlinedButton(
                            onClick = { onUpdateStock(item.id, null, 0) },
                            enabled = !isMutating && item.stockQty > 0,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Sold Out") }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddMenuItemDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, category, desc, priceRs, qty, isCombo ->
                onAddMenuItem(name, category, desc, priceRs, qty, isCombo, if (isCombo) 5 else 0)
                showAddDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VendorOnboardingForm(
    zones: List<MicroZone>,
    isMutating: Boolean,
    onCreateTapri: (name: String, specialty: String, address: String, zoneId: String, payoutVpa: String) -> Unit,
    onLogout: () -> Unit,
) {
    var tapriName by rememberSaveable { mutableStateOf("") }
    var specialty by rememberSaveable { mutableStateOf("Kadak Adrak Kulhad Chai & Crispy Samosa") }
    var address by rememberSaveable { mutableStateOf("") }
    var payoutVpa by rememberSaveable { mutableStateOf("") }
    var selectedZoneId by rememberSaveable { mutableStateOf(zones.firstOrNull()?.id ?: "zone_blr_hsr") }

    val availableZones = zones.ifEmpty {
        listOf(
            MicroZone("zone_blr_hsr", "HSR Tech Corridor", "Bengaluru", 12.9121, 77.6446, 2000, true, "Tech Park Tapris"),
            MicroZone("zone_pune_hinjewadi", "Hinjewadi Phase 1", "Pune", 18.5913, 73.7389, 2500, true, "IT Park Chai Hub"),
            MicroZone("zone_del_northcampus", "DU North Campus", "New Delhi", 28.6880, 77.2100, 1800, true, "Campus Samosa Strip"),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Launch Your Tapri Counter", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Set up your real tapri profile on Cloudflare D1 so nearby customers can discover you, prepay tokens, and settle directly to your UPI VPA.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = tapriName,
                    onValueChange = { tapriName = it },
                    label = { Text("Tapri / Stall Name") },
                    placeholder = { Text("e.g. Sharma Ji Kulhad Chai") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vendor_onboard_name"),
                )

                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text("Signature Specialty") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Exact Counter Location / Landmark") },
                    placeholder = { Text("e.g. Gate 2, 27th Main Road, HSR Layout") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vendor_onboard_address"),
                )

                OutlinedTextField(
                    value = payoutVpa,
                    onValueChange = { payoutVpa = it },
                    label = { Text("EOD Settlement UPI ID (VPA)") },
                    placeholder = { Text("e.g. sharmachai@okaxis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vendor_onboard_vpa"),
                )

                Text("Select Your Micro-Zone", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableZones.forEach { zone ->
                        FilterChip(
                            selected = selectedZoneId == zone.id,
                            onClick = { selectedZoneId = zone.id },
                            label = { Text(zone.name) },
                        )
                    }
                }

                Button(
                    onClick = { onCreateTapri(tapriName, specialty, address, selectedZoneId, payoutVpa) },
                    enabled = !isMutating && tapriName.trim().length >= 3 && address.trim().length >= 4 && payoutVpa.contains("@"),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("vendor_onboard_submit"),
                ) {
                    if (isMutating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text("Open My Tapri Counter Live")
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Sign Out")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMenuItemDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, desc: String, priceRupees: Int, stockQty: Int, isCombo: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("25") }
    var stockText by remember { mutableStateOf("30") }
    var category by remember { mutableStateOf("Kulhad Chai") }
    var isCombo by remember { mutableStateOf(false) }

    val categories = listOf("Kulhad Chai", "Hot Samosa", "Combos", "Snacks")
    val priceRupees = priceText.toIntOrNull() ?: 0
    val stockQty = stockText.toIntOrNull() ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Live Menu Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    placeholder = { Text("e.g. Adrak Kulhad Chai + 2 Samosa") },
                    singleLine = true,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (cat == "Combos") isCombo = true
                            },
                            label = { Text(cat) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Initial Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Short Description (optional)") },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isCombo, onCheckedChange = { isCombo = it })
                    Text("Mark as High-Margin Combo Deal", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, category, description, priceRupees, stockQty, isCombo) },
                enabled = name.trim().length >= 2 && priceRupees in 5..1000,
            ) { Text("Publish Item") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun VendorSettlementTab(dashboard: VendorDashboardData) {
    val ordersToday = dashboard.vendor.dailyOrderCount
    val activeSlabLabel = when {
        ordersToday >= 75 -> "2% VIP Volume Slab (Unlocked!)"
        ordersToday >= 30 -> "5% Growth Slab (${75 - ordersToday} orders to 2%)"
        else -> "8% Base Slab (${30 - ordersToday} orders to 5%)"
    }
    val slabProgress = (ordersToday / 75f).coerceIn(0f, 1f)
    val s = dashboard.todaySettlement

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Progressive Daily Commission Slab Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Progressive Daily Commission Slab", style = MaterialTheme.typography.titleMedium)
                    Text(activeSlabLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                    LinearProgressIndicator(
                        progress = { slabProgress },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                    )
                    Text(
                        "More app orders = lower commission (8% → 5% → 2% + 0% Golden Kulhad days). Higher net earnings than personal UPI!",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // Today's Transparent EOD Settlement Ledger
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Today's EOD Settlement (Auto-Payout 11:30 PM IST)", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    SettlementRow("Gross Collected via ChahSamosa", formatRupees(s.grossPaise))
                    SettlementRow("Platform Commission (Slab Applied)", "-${formatRupees(s.commissionPaise)}")
                    SettlementRow("GST on Commission (18%)", "-${formatRupees(s.gstPaise)}")
                    SettlementRow("Walk-In Wallet Referral Bonuses (+₹20/user)", "+${formatRupees(s.bonusPaise)}")
                    HorizontalDivider()
                    SettlementRow("Net EOD Payable to Tapri", formatRupees(s.netPayablePaise), highlight = true)
                }
            }
        }

        item { Text("Settled EOD Payout History (Bank UTR)", style = MaterialTheme.typography.titleMedium) }
        if (dashboard.payoutBatches.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "First EOD Payout Pending Tonight",
                    subtitle = "All served orders settle automatically at 11:30 PM IST with RazorpayX / Route UTR confirmation.",
                )
            }
        } else {
            items(dashboard.payoutBatches, key = { it.batchId }) { batch ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${batch.settlementDate} • ${batch.orderCount} orders", style = MaterialTheme.typography.titleSmall)
                            Text(formatRupees(batch.netPayoutPaise), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.tertiary)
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

@Composable
private fun VendorGrowthHubTab(
    dashboard: VendorDashboardData,
    onLogout: () -> Unit,
) {
    val cupProgress = (dashboard.vendor.dailyOrderCount.toFloat() / dashboard.vendor.monthlyCupTarget.coerceAtLeast(1)).coerceIn(0f, 1f)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ₹20 Walk-In ChahWallet Referral QR
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Earn ₹20 Per New Wallet Walk-In", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Have walk-in customers scan your Tapri QR & load ₹300+ ChahWallet. ₹20 credits straight to tonight's EOD settlement!",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    TokenQrMatrix(payload = "CHAH_REF:${dashboard.vendor.id}", size = 96.dp)
                }
            }
        }

        // Free Branded Cups Milestone
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Free Branded Kulhads / Paper Cups", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Credits Earned: ${dashboard.vendor.freeCupCredits} free cups • Tier: ${dashboard.vendor.tapriProTier}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LinearProgressIndicator(progress = { cupProgress }, modifier = Modifier.fillMaxWidth().height(10.dp))
                    Text(
                        "Saves ₹1,500–₹3,000/month in disposable cup costs — turning ChahSamosa into net profit over cash/UPI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out Vendor Counter")
            }
        }
    }
}

@Composable
private fun SettlementRow(label: String, value: String, highlight: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = if (highlight) CurrencyMonoStyle else MaterialTheme.typography.labelMedium,
            color = if (highlight) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
