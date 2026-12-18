package com.chahsamosa.ui.vendor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chahsamosa.domain.model.MenuItem
import com.chahsamosa.domain.model.VendorHistoryData
import com.chahsamosa.domain.model.VendorHistoryOrder
import com.chahsamosa.domain.model.formatRupees
import com.chahsamosa.ui.common.ChahFoodFirstLoadAnimation
import com.chahsamosa.ui.common.EmptyStateCard
import com.chahsamosa.ui.common.RotatingRefreshIconButton
import com.chahsamosa.ui.theme.CurrencyMonoStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 1-tap Low Stock Alert Strip right inside the Live Queue screen
 * so vendors can restock (+20) or mark Sold Out without switching tabs.
 */
@Composable
fun VendorLowStockQuickStrip(
    lowStockItems: List<MenuItem>,
    isMutating: Boolean,
    onQuickRestock: (itemId: String, delta: Int) -> Unit,
    onMarkSoldOut: (itemId: String) -> Unit,
) {
    if (lowStockItems.isEmpty()) return
    Card(
        modifier = Modifier.fillMaxWidth().testTag("vendor_low_stock_alert_strip"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Low Stock Alert (${lowStockItems.size} item${if (lowStockItems.size > 1) "s" else ""})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            lowStockItems.take(4).forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (item.stockQty <= 0) "Sold Out (0 left)" else "Only ${item.stockQty} left",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onQuickRestock(item.id, 20) },
                            enabled = !isMutating,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp).testTag("vendor_quick_restock_${item.id}"),
                        ) {
                            Text("+20", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        if (item.stockQty > 0) {
                            OutlinedButton(
                                onClick = { onMarkSoldOut(item.id) },
                                enabled = !isMutating,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(38.dp).testTag("vendor_quick_soldout_${item.id}"),
                            ) {
                                Text("0", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Daily Transaction History Card (Date Filter + Full Order & Item Details)
 * Shown inside the EOD/Settlement tab so today's live view stays crisp while full history is 1 tap away.
 */
@Composable
fun VendorDailyTransactionsSection(
    historyData: VendorHistoryData?,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectDate: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val availableDates = remember(historyData) {
        val base = buildList {
            if (!historyData?.todayIst.isNullOrBlank()) add(historyData!!.todayIst)
            historyData?.monthlyDailyIncome?.forEach { add(it.settlementDate) }
        }.distinct()
        base
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("vendor_daily_transactions_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Daily Transaction History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = historyData?.selectedDate?.ifBlank { "Today" } ?: "Loading...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                RotatingRefreshIconButton(
                    isRefreshing = isLoading,
                    onClick = onRefresh,
                    contentDescription = "Refresh history",
                )
            }

            if (availableDates.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableDates, key = { it }) { dateKey ->
                        val isToday = dateKey == historyData?.todayIst
                        FilterChip(
                            selected = dateKey == historyData?.selectedDate,
                            onClick = { onSelectDate(dateKey) },
                            label = {
                                Text(
                                    text = if (isToday) "Today ($dateKey)" else dateKey,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.testTag("vendor_history_date_$dateKey"),
                        )
                    }
                }
            }

            if (isLoading && historyData == null) {
                ChahFoodFirstLoadAnimation(
                    title = "Loading Settlement Ledger",
                    subtitle = "Fetching daily orders & net payouts",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (!errorMessage.isNullOrBlank()) {
                Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else if (historyData != null) {
                val sum = historyData.daySummary
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Orders (${sum.servedCount} served)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${sum.orderCount} total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Gross Sales", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatRupees(sum.grossPaise), style = CurrencyMonoStyle, maxLines = 1, softWrap = false)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Earning", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatRupees(sum.netPaise), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                if (historyData.orders.isEmpty()) {
                    EmptyStateCard(
                        title = "No Orders on ${historyData.selectedDate}",
                        subtitle = "Select another date chip above or wait for live prepaid orders today.",
                    )
                } else {
                    historyData.orders.forEach { order ->
                        VendorHistoryOrderCard(order = order)
                    }
                }
            }
        }
    }
}

@Composable
private fun VendorHistoryOrderCard(order: VendorHistoryOrder) {
    val timeText = remember(order.createdAt) {
        if (order.createdAt <= 0L) "" else {
            val fmt = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Kolkata") }
            fmt.format(Date(order.createdAt))
        }
    }
    val isCancelled = order.status == "CANCELLED"
    val statusColor = when (order.status) {
        "SERVED" -> MaterialTheme.colorScheme.tertiary
        "CANCELLED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("vendor_history_order_${order.tokenCode}"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Order #${order.tokenCode} • ${order.customerName.ifBlank { "Customer" }}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(color = statusColor.copy(alpha = 0.14f), shape = CircleShape) {
                        Text(
                            text = if (isCancelled) "ORDER CANCELLED" else order.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "$timeText • ${if (order.orderMode == "PREORDER") "Pre-Order" else "Walk-In"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (order.items.isNotEmpty()) {
                order.items.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${line.qty}× ${line.itemName}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatRupees(line.lineTotalPaise),
                            style = MaterialTheme.typography.labelSmall,
                            textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Gross ${formatRupees(order.grossPaise)} • Fee -${formatRupees(order.commissionPaise + order.gstPaise)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = if (isCancelled) "Net ₹0" else "Net ${formatRupees(order.vendorNetPayablePaise)}",
                    style = CurrencyMonoStyle,
                    color = if (isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Profile Income Section: Lifetime Accumulated Earnings + 30-Day Daily EOD Income Breakdown
 */
@Composable
fun VendorProfileIncomeSection(
    historyData: VendorHistoryData?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenDateHistory: (String) -> Unit,
) {
    val lifetime = historyData?.lifetimeIncome
    val monthly = historyData?.monthlyDailyIncome.orEmpty()
    val maxDayNet = remember(monthly) { (monthly.maxOfOrNull { it.netPaise } ?: 1).coerceAtLeast(1) }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("vendor_profile_income_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Column {
                        Text("Tapri Income & 30-Day Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Lifetime total + daily EOD net earnings", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RotatingRefreshIconButton(
                    isRefreshing = isLoading,
                    onClick = onRefresh,
                    contentDescription = "Refresh income",
                )
            }

            if (isLoading && historyData == null) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp))
                }
            } else if (lifetime != null) {
                // Lifetime Accumulated Earnings Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "LIFETIME ACCUMULATED NET INCOME",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = formatRupees(lifetime.totalNetPaise),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = "${lifetime.totalOrders} orders",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.15f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Settled: ${formatRupees(lifetime.totalSettledPaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = "Pending: ${formatRupees(lifetime.totalPendingPaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                // Last 30 Days Daily Income Breakdown
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Last 30 Days Daily EOD Income", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                if (monthly.isEmpty()) {
                    Text(
                        "No completed sales in the last 30 days yet. Your daily EOD earnings will appear here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    monthly.forEach { day ->
                        val ratio = (day.netPaise.toFloat() / maxDayNet.toFloat()).coerceIn(0.05f, 1f)
                        Surface(
                            onClick = { onOpenDateHistory(day.settlementDate) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${day.settlementDate} • ${day.orderCount} orders",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = formatRupees(day.netPaise),
                                        style = CurrencyMonoStyle,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Gross ${formatRupees(day.grossPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (day.pendingPaise > 0) "Pending ${formatRupees(day.pendingPaise)}" else "Settled ✓",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (day.pendingPaise > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.SemiBold,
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
