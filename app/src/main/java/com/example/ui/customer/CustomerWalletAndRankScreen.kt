package com.example.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.formatRupees
import com.example.ui.common.EmptyStateCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.theme.CurrencyMonoStyle
import com.example.ui.theme.TokenDisplayStyle
import com.example.ui.viewmodel.CustomerUiState

@Composable
fun CustomerWalletAndRankScreen(
    state: CustomerUiState,
    onRefresh: () -> Unit,
    onTopUp: (amountPaise: Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("ChahWallet & Zone Ranks", style = MaterialTheme.typography.headlineMedium)
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("wallet_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                }
            }
        }

        if (state.walletError != null) {
            item { ProblemErrorCard(error = state.walletError, onRetry = onRefresh) }
        }

        // Prepaid ChahWallet Hero Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color.White)
                            Text("ChahWallet Prepaid", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        Surface(color = Color(0x33FFFFFF), shape = CircleShape) {
                            Text(
                                "₹0 GATEWAY FEE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = formatRupees(state.wallet.balancePaise),
                        style = TokenDisplayStyle,
                        color = Color.White,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = Color(0x26FFFFFF),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text("ChahCoins", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDF7F0))
                                Text("${state.wallet.chahCoinsBalance} pts", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = Color(0x26FFFFFF),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color(0xFFF6B95E), modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Chai Streak", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDF7F0))
                                }
                                Text("${state.wallet.streakCount} visits", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onTopUp(30_000) },
                            enabled = !state.walletLoading,
                            border = BorderStroke(1.dp, Color.White),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("wallet_topup_300"),
                        ) {
                            Text("Load ₹300", color = Color.White)
                        }
                        Button(
                            onClick = { onTopUp(50_000) },
                            enabled = !state.walletLoading,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("wallet_topup_500"),
                        ) {
                            Text("Load ₹500")
                        }
                    }
                }
            }
        }

        // ChahSamrat Customer Leaderboard
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    "ChahSamrat of the Zone ${if (state.leaderboardMonth.isNotBlank()) "(${state.leaderboardMonth})" else ""}",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (state.topCustomers.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Be the First ChahSamrat This Month",
                    subtitle = "Orders ≥ ₹30 earn ChahCoins and streak points toward free monthly chai passes.",
                )
            }
        } else {
            itemsIndexed(state.topCustomers.take(5)) { idx, entry ->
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                                Text(
                                    "#${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                            Column {
                                Text(entry.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${entry.verifiedOrders} orders • ${entry.streakDays}d streak",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text("${entry.points} pts", style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Golden Kulhad Tapri Leaderboard
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text("Golden Kulhad Tapris (Top Vendors)", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (state.topVendors.isNotEmpty()) {
            itemsIndexed(state.topVendors.take(5)) { idx, vendor ->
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
                            Text("#${idx + 1} ${vendor.vendorName}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${vendor.verifiedOrders} orders • Hygiene ${vendor.hygieneScore}/100 • Freshness ${vendor.freshnessSlaPct}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("${vendor.score}", style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }

        // Wallet Ledger
        item { Text("ChahWallet Ledger", style = MaterialTheme.typography.titleMedium) }
        if (state.walletLedger.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Wallet Transactions Yet",
                    subtitle = "Load ₹300+ once via UPI for 1-second counter checkout and 3% instant cashback.",
                )
            }
        } else {
            itemsIndexed(state.walletLedger) { _, item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.description.ifBlank { item.entryType }, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${item.entryType}${if (item.deltaChahCoins > 0) " • +${item.deltaChahCoins} ChahCoins" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${if (item.deltaPaise >= 0) "+" else ""}${formatRupees(item.deltaPaise)}",
                            style = CurrencyMonoStyle,
                            color = if (item.deltaPaise >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
