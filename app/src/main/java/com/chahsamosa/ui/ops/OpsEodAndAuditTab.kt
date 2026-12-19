package com.chahsamosa.ui.ops

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chahsamosa.domain.model.OpsOrderProfitRow
import com.chahsamosa.domain.model.OpsPendingEodVendor
import com.chahsamosa.domain.model.OpsVendorDirectoryItem
import com.chahsamosa.domain.model.formatRupees
import com.chahsamosa.ui.common.ChahFoodFirstLoadAnimation
import com.chahsamosa.ui.common.ChahPullToRefreshBox
import com.chahsamosa.ui.common.EmptyStateCard
import com.chahsamosa.ui.theme.JetBrainsMonoFontFamily
import com.chahsamosa.ui.viewmodel.OpsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpsEodAndAuditTab(
    state: OpsUiState,
    onRunEodNow: (vendorId: String?) -> Unit,
    onManualSettleVendor: (vendorId: String, utrNumber: String, paymentMode: String) -> Unit,
    onUpdateVendorRouteAndKyc: (vendorId: String, razorpayAccountId: String?, kycStatus: String?) -> Unit,
    onManualRefresh: () -> Unit = {},
) {
    val eod = state.eodDashboard
    val pendingVendors = remember(eod.pendingVendors) { eod.pendingVendors.distinctBy { it.vendorId } }
    val eodBatches = remember(eod.batches) { eod.batches.take(15).distinctBy { it.batchId } }
    val directoryVendors = remember(eod.vendors) { eod.vendors.distinctBy { it.id } }
    val auditLogs = remember(eod.auditLogs) { eod.auditLogs.take(20).distinctBy { it.id } }
    val profitLedger = remember(eod.orderProfitLedger) { eod.orderProfitLedger.distinctBy { it.id } }

    // Conditional dropdown state — ONLY collapsible when section has > 4 entries
    var pendingExpanded by remember { mutableStateOf(false) }
    var batchesExpanded by remember { mutableStateOf(false) }
    var vendorsExpanded by remember { mutableStateOf(false) }
    var auditExpanded by remember { mutableStateOf(false) }
    var ledgerExpanded by remember { mutableStateOf(true) }
    var showAllLedger by remember { mutableStateOf(false) }

    val showPendingItems = pendingVendors.size <= 4 || pendingExpanded
    val showBatchItems = eodBatches.size <= 4 || batchesExpanded
    val showVendorItems = directoryVendors.size <= 4 || vendorsExpanded
    val showAuditItems = auditLogs.size <= 4 || auditExpanded
    val showLedgerItems = profitLedger.size <= 5 || ledgerExpanded
    val visibleProfitLedger = remember(profitLedger, showAllLedger) {
        if (showAllLedger) profitLedger else profitLedger.take(5)
    }

    var showConfirmRunAll by remember { mutableStateOf(false) }
    var manualSettleTarget by remember { mutableStateOf<OpsPendingEodVendor?>(null) }
    var editVendorTarget by remember { mutableStateOf<OpsVendorDirectoryItem?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    ChahPullToRefreshBox(
        isRefreshing = state.isPullRefreshing,
        onRefresh = onManualRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "ops_eod_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = state.isPullRefreshing) {
                    ChahFoodFirstLoadAnimation(
                        title = "Refreshing EOD & P&L Ledger",
                        subtitle = "Fetching latest settlements & unit economics",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (state.isLoading && !state.isPullRefreshing && directoryVendors.isEmpty() && pendingVendors.isEmpty() && eodBatches.isEmpty()) {
                item(key = "ops_eod_first_load_anim") {
                    ChahFoodFirstLoadAnimation(
                        title = "Loading EOD Ledger",
                        subtitle = "Syncing vendor payouts & route status",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            // 1. EOD Control Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Nightly EOD Payout Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Auto Cron: 11:30 PM IST • Today IST: ${eod.todayIst.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        val latestRun = eod.runs.firstOrNull()
                        if (latestRun != null) {
                            Surface(
                                color = when (latestRun.status) {
                                    "SUCCESS" -> MaterialTheme.colorScheme.tertiaryContainer
                                    "NO_ELIGIBLE", "NO_PENDING" -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> MaterialTheme.colorScheme.errorContainer
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            "Last Run: ${latestRun.triggerMode} (${latestRun.status})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            formatRupees(latestRun.totalSettledPaise),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        "Date ${latestRun.settlementDate} • Settled: ${latestRun.settledCount} • KYC skip: ${latestRun.skippedKycCount} • Route skip: ${latestRun.skippedNoRouteCount} • API fail: ${latestRun.failedApiCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        "By ${latestRun.triggeredBy} • ${dateFmt.format(Date(latestRun.createdAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            Text(
                                "No EOD runs recorded yet. Tap below to run EOD manually anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Button(
                            onClick = { showConfirmRunAll = true },
                            enabled = !state.isEodBusy,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ops_run_eod_now_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (state.isEodBusy) "Running EOD Settlement..." else "Run EOD Payout Now",
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 1B. Platform Unit Economics & P&L Summary + Per-Order Profit Ledger
            item(key = "platform_pnl_summary") {
                val pnl = eod.profitLossSummary
                val isProfit = pnl.netProfitPaise >= 0
                val activeOrders = (pnl.totalOrders - pnl.servedOrders - pnl.cancelledOrders).coerceAtLeast(0)
                val commissionDisplayPaise = if (pnl.commissionPaise > 0 || pnl.gstOnCommissionPaise > 0) {
                    pnl.commissionPaise
                } else {
                    pnl.platformFeesPaise
                }
                val totalSubsidiesPaise = pnl.promoCostPaise + pnl.coinsCostPaise + pnl.referralCostPaise
                val poolAndPgPaise = pnl.rewardPoolPaise + pnl.gatewayFeePaise
                val marginPct = if (pnl.vendorGrossPaise > 0) {
                    (pnl.netProfitPaise * 100.0) / pnl.vendorGrossPaise
                } else {
                    0.0
                }
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("ops_platform_pnl_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isProfit) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Platform Unit Economics (Today IST)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Orders: ${pnl.totalOrders} • Served: ${pnl.servedOrders} • Active: $activeOrders • Cancelled: ${pnl.cancelledOrders}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Surface(
                                color = if (isProfit) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = (if (isProfit) "+" else "-") + formatRupees(kotlin.math.abs(pnl.netProfitPaise)),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isProfit) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        HorizontalDivider()

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Customer Paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatRupees(pnl.customerPaidPaise), style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Vendor Gross / Net Payable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${formatRupees(pnl.vendorGrossPaise)} / ${formatRupees(pnl.vendorNetPayablePaise)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Platform Commission Revenue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                            Text("+${formatRupees(commissionDisplayPaise)}", style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.tertiary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("GST on Commission (Govt)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatRupees(pnl.gstOnCommissionPaise), style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Offer Subsidies (Promo + Coins + Ref)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                Text(
                                    "-${formatRupees(totalSubsidiesPaise)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Text(
                                "Promo -${formatRupees(pnl.promoCostPaise)} • Coins -${formatRupees(pnl.coinsCostPaise)} • Ref -${formatRupees(pnl.referralCostPaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Reward Pool + Gateway Fee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            Text(
                                "-${formatRupees(poolAndPgPaise)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = if (pnl.vendorGrossPaise > 0) {
                                    String.format(Locale.US, "Net Profit / Loss (%.1f%% of Gross)", marginPct)
                                } else {
                                    "Net Profit / Loss"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = (if (isProfit) "+" else "-") + formatRupees(kotlin.math.abs(pnl.netProfitPaise)),
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isProfit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            item(key = "header_profit_ledger") {
                OpsConditionalSectionHeader(
                    title = "Order Ledger (${visibleProfitLedger.size}/${profitLedger.size})",
                    icon = Icons.Rounded.Analytics,
                    iconTint = MaterialTheme.colorScheme.primary,
                    isCollapsible = profitLedger.size > 5,
                    isExpanded = ledgerExpanded,
                    onToggle = { ledgerExpanded = !ledgerExpanded },
                    testTag = "ops_eod_toggle_profit_ledger",
                )
            }

            if (profitLedger.isEmpty()) {
                item(key = "empty_profit_ledger") {
                    EmptyStateCard(
                        title = "No Order P&L Records Yet",
                        subtitle = "Each paid, served, or stock-refunded order logs customer paid, vendor gross/payable, promo/coin costs, and net margin here.",
                    )
                }
            } else if (showLedgerItems) {
                items(visibleProfitLedger, key = { "pnl_${it.id}" }) { row: OpsOrderProfitRow ->
                    val netPos = row.platformNetProfitPaise >= 0
                    val slabLabel = if (row.commissionSlabBps <= 0) "0%"
                    else if (row.commissionSlabBps % 100 == 0) "${row.commissionSlabBps / 100}%"
                    else "${row.commissionSlabBps / 100.0}%"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (!row.cancelReason.isNullOrBlank()) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "#${row.tokenCode} • ${row.vendorName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${row.status} • Slab $slabLabel • ${row.paymentStatus} • ${dateFmt.format(Date(row.createdAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = (if (netPos) "+" else "-") + formatRupees(kotlin.math.abs(row.platformNetProfitPaise)),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (netPos) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Text(
                                "Paid ${formatRupees(row.customerPaidPaise)} • Gross ${formatRupees(row.grossPaise)} • Vendor Net ${formatRupees(row.vendorNetPayablePaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                            Text(
                                "Comm +${formatRupees(row.commissionPaise)} • GST ${formatRupees(row.gstOnCommissionPaise)} • Promo -${formatRupees(row.instantPromoPaise)} • Coins -${formatRupees(row.chahCoinsDiscountPaise)} • Pool -${formatRupees(row.rewardPoolPaise)} • Ref -${formatRupees(row.referralCostPaise)} • PG -${formatRupees(row.gatewayFeePaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!row.cancelReason.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Cancel / Auto-Refund: ${row.cancelReason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (profitLedger.size > 5) {
                    item(key = "toggle_show_all_profit_ledger") {
                        OutlinedButton(
                            onClick = { showAllLedger = !showAllLedger },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ops_profit_ledger_show_all_button"),
                        ) {
                            Text(
                                if (showAllLedger) "Show Latest 5 Orders" else "Show All ${profitLedger.size} Orders (Showing Latest 5)",
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 2. Pending Vendor Settlements (Collapsible ONLY when > 4 entries)
            item(key = "header_pending_vendors") {
                OpsConditionalSectionHeader(
                    title = "Pending Unsettled Vendors (${pendingVendors.size})",
                    icon = Icons.Rounded.Warning,
                    iconTint = MaterialTheme.colorScheme.error,
                    isCollapsible = pendingVendors.size > 4,
                    isExpanded = pendingExpanded,
                    onToggle = { pendingExpanded = !pendingExpanded },
                    testTag = "ops_eod_toggle_pending",
                )
            }

            if (pendingVendors.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "All Vendor Ledgers Settled",
                        subtitle = "No SERVED paid orders are waiting for EOD settlement right now.",
                    )
                }
            } else if (showPendingItems) {
                items(pendingVendors, key = { "pending_${it.vendorId}" }) { pv ->
                    val isReady = pv.blocker == "READY_FOR_AUTO_ROUTE"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isReady) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        ),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pv.vendorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${pv.orderCount} served orders • ${pv.oldestDate}..${pv.latestDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    formatRupees(pv.pendingNetPaise),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = if (isReady) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = pv.blocker.replace("_", " "),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Text(
                                    text = "KYC: ${pv.kycStatus} • VPA: ${pv.payoutVpa.ifBlank { "—" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isReady) {
                                    Button(
                                        onClick = { onRunEodNow(pv.vendorId) },
                                        enabled = !state.isEodBusy,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("ops_retry_auto_eod_${pv.vendorId}"),
                                    ) {
                                        Text("Auto Route EOD", maxLines = 1, softWrap = false)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { manualSettleTarget = pv },
                                    enabled = !state.isEodBusy,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("ops_manual_utr_button_${pv.vendorId}"),
                                ) {
                                    Text("Manual UTR Settle", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Settled EOD Payout Batches (Collapsible ONLY when > 4 entries)
            item(key = "header_eod_batches") {
                OpsConditionalSectionHeader(
                    title = "EOD Payout Batches (${eodBatches.size})",
                    icon = Icons.Rounded.ReceiptLong,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    isCollapsible = eodBatches.size > 4,
                    isExpanded = batchesExpanded,
                    onToggle = { batchesExpanded = !batchesExpanded },
                    testTag = "ops_eod_toggle_batches",
                )
            }

            if (eodBatches.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Payout Batches Created Yet",
                        subtitle = "Batches appear here once EOD settles a KYC-verified vendor via Razorpay Route or Manual Bank/UPI UTR.",
                    )
                }
            } else if (showBatchItems) {
                items(eodBatches, key = { "batch_${it.batchId}" }) { batch ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(batch.vendorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    formatRupees(batch.netPayoutPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            Text(
                                "${batch.settlementDate} • ${batch.orderCount} orders • ${batch.status}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "UTR: ${batch.utrNumber ?: "—"} • Transfer: ${batch.routeTransferId ?: "MANUAL"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 4. Vendor KYC & Razorpay Route Directory (Collapsible ONLY when > 4 entries)
            item(key = "header_vendor_directory") {
                OpsConditionalSectionHeader(
                    title = "Vendor KYC & Route Directory (${directoryVendors.size})",
                    icon = Icons.Rounded.Storefront,
                    iconTint = MaterialTheme.colorScheme.primary,
                    isCollapsible = directoryVendors.size > 4,
                    isExpanded = vendorsExpanded,
                    onToggle = { vendorsExpanded = !vendorsExpanded },
                    testTag = "ops_eod_toggle_vendors",
                )
            }

            if (showVendorItems) {
                items(directoryVendors, key = { "vendor_${it.id}" }) { v ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(v.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "KYC: ${v.kycStatus} • Route: ${v.razorpayAccountId ?: "NOT LINKED"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = if (v.kycStatus == "VERIFIED" && !v.razorpayAccountId.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                                Text(
                                    "PIN ${v.pincode} • VPA: ${v.payoutVpa.ifBlank { "—" }} • Today: ${v.dailyOrderCount} orders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = { editVendorTarget = v },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("ops_edit_vendor_route_${v.id}"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Link", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

            }

            // 5. Recent Ops Audit Trail (Collapsible ONLY when > 4 entries)
            item(key = "header_audit_trail") {
                OpsConditionalSectionHeader(
                    title = "Recent Ops Audit Trail (${auditLogs.size})",
                    icon = Icons.Rounded.History,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    isCollapsible = auditLogs.size > 4,
                    isExpanded = auditExpanded,
                    onToggle = { auditExpanded = !auditExpanded },
                    testTag = "ops_eod_toggle_audit",
                )
            }

            if (auditLogs.isEmpty()) {
                item {
                    Text(
                        "Every trigger pause, manual run, replay, rule edit, and EOD payout logs here (auto-pruned after 90 days).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (showAuditItems) {
                items(auditLogs, key = { "eod_audit_${it.id}" }) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.actionType, style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                Text(
                                    log.severity,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (log.severity) {
                                        "CRITICAL" -> MaterialTheme.colorScheme.error
                                        "WARNING" -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.tertiary
                                    },
                                )
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${log.adminName} • ${dateFmt.format(Date(log.createdAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    // Confirm Manual EOD Run All Dialog
    if (showConfirmRunAll) {
        AlertDialog(
            onDismissRequest = { showConfirmRunAll = false },
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
            title = { Text("Run EOD Payout Now?") },
            text = {
                Text(
                    "This runs TRG_EOD_SETTLEMENT with a global lock to prevent duplicate payouts. " +
                            "Only KYC-VERIFIED vendors with a linked Razorpay Route acc_ ID will be auto-transferred; others will be reported with exact skip reasons.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmRunAll = false
                        onRunEodNow(null)
                    },
                    modifier = Modifier.testTag("ops_confirm_run_eod_button"),
                ) {
                    Text("Run EOD Now", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRunAll = false }) { Text("Cancel") }
            },
        )
    }

    // Manual Pilot Settlement Dialog (Real Bank/UPI UTR Required)
    manualSettleTarget?.let { pv ->
        var utrDraft by remember(pv.vendorId) { mutableStateOf("") }
        var modeDraft by remember(pv.vendorId) { mutableStateOf("UPI") }
        AlertDialog(
            onDismissRequest = { manualSettleTarget = null },
            title = { Text("Manual Bank/UPI Settlement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Record a REAL payout already transferred from your business bank/UPI to ${pv.vendorName} (${formatRupees(pv.pendingNetPaise)} for ${pv.orderCount} orders).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UPI", "IMPS", "NEFT").forEach { mode ->
                            FilterChip(
                                selected = modeDraft == mode,
                                onClick = { modeDraft = mode },
                                label = { Text(mode, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = utrDraft,
                        onValueChange = { utrDraft = it },
                        label = { Text("Real Bank/UPI UTR (min 8 chars)") },
                        placeholder = { Text("e.g. 434512908761") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ops_manual_utr_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = utrDraft.trim()
                        if (cleaned.length >= 8) {
                            manualSettleTarget = null
                            onManualSettleVendor(pv.vendorId, cleaned, modeDraft)
                        }
                    },
                    enabled = utrDraft.trim().length >= 8,
                    modifier = Modifier.testTag("ops_manual_utr_confirm_button"),
                ) {
                    Text("Mark Settled", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { manualSettleTarget = null }) { Text("Cancel") }
            },
        )
    }

    // Edit Vendor Route Account & KYC Dialog
    editVendorTarget?.let { v ->
        var accDraft by remember(v.id) { mutableStateOf(v.razorpayAccountId.orEmpty()) }
        var kycDraft by remember(v.id) { mutableStateOf(v.kycStatus) }
        AlertDialog(
            onDismissRequest = { editVendorTarget = null },
            title = { Text("Route & KYC: ${v.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = accDraft,
                        onValueChange = { accDraft = it },
                        label = { Text("Razorpay Route Account ID") },
                        placeholder = { Text("acc_xxxxxxxxxxxxxx") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ops_vendor_route_input"),
                    )
                    HorizontalDivider()
                    Text("KYC Status", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("VERIFIED", "PENDING", "NOT_SUBMITTED").forEach { st ->
                            FilterChip(
                                selected = kycDraft == st,
                                onClick = { kycDraft = st },
                                label = { Text(st.replace("_", " "), maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editVendorTarget = null
                        onUpdateVendorRouteAndKyc(
                            v.id,
                            accDraft.trim().takeIf { it.isNotBlank() },
                            kycDraft,
                        )
                    },
                    modifier = Modifier.testTag("ops_vendor_route_save_button"),
                ) {
                    Text("Save", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { editVendorTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun OpsConditionalSectionHeader(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    isCollapsible: Boolean,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(220),
        label = "ops_section_arrow_rot",
    )
    if (isCollapsible) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .testTag(testTag),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (isExpanded) "Tap to Hide" else "Tap to Show",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse section" else "Expand section",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp).rotate(rotation),
                    )
                }
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = iconTint)
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
    }
}
