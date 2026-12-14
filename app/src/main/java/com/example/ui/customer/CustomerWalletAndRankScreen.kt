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
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.formatRupees
import com.example.ui.common.EmptyStateCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.theme.CurrencyMonoStyle
import com.example.ui.theme.TokenDisplayStyle
import com.example.ui.viewmodel.CustomerUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomerWalletAndRankScreen(
    state: CustomerUiState,
    isDualVerified: Boolean,
    onRefresh: () -> Unit,
    onActivateChahPass: () -> Unit,
) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val passActive = state.wallet.isChahPassActive
    val expiryLabel = if (passActive) dateFormatter.format(Date(state.wallet.chahPassExpiresAt)) else null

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
                Column {
                    Text("ChahPass & Zone Ranks", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Direct UPI rewards • Zero cash-wallet lock-in",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("wallet_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                }
            }
        }

        if (state.walletError != null) {
            item { ProblemErrorCard(error = state.walletError, onRetry = onRefresh) }
        }

        // 0-RBI-Risk ChahPass Membership + ChahCoins Hero Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("chahpass_hero_card"),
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
                            Icon(Icons.Rounded.CardMembership, contentDescription = null, tint = Color.White)
                            Text("ChahPass Membership", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        Surface(
                            color = if (passActive) Color(0xFF2E7D32) else Color(0x33FFFFFF),
                            shape = CircleShape,
                        ) {
                            Text(
                                text = if (passActive) "ACTIVE" else "₹99 / 30 DAYS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = "${state.wallet.chahCoinsBalance} ChahCoins",
                        style = TokenDisplayStyle,
                        color = Color.White,
                    )
                    Text(
                        text = if (passActive && expiryLabel != null) {
                            "Active until $expiryLabel • Auto 5% OFF on every order ≥ ₹25 (cap ₹15) + redeem up to 20% of left ChahCoins (${formatRupees(state.chahCoinValuePaise)}/coin)."
                        } else {
                            "Get 5% instant OFF on every order ≥ ₹25 (cap ₹15) across all Delhi NCR tapris + ${state.chahPassBonusCoins} instant bonus ChahCoins!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDF7F0),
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Stars, contentDescription = null, tint = Color(0xFFF6B95E), modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Redeem Value", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDF7F0))
                                }
                                Text(
                                    "${formatRupees(state.wallet.chahCoinsBalance * state.chahCoinValuePaise)} (20% bal/order)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                )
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
                                    Text("Tapri Streak", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDF7F0))
                                }
                                Text("${state.wallet.streakCount} visits", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                        }
                    }

                    Button(
                        onClick = onActivateChahPass,
                        enabled = !state.walletLoading && isDualVerified,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("activate_chahpass_button"),
                    ) {
                        if (state.walletLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = if (passActive) Icons.Rounded.CheckCircle else Icons.Rounded.CardMembership,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (passActive) "Extend ChahPass • ₹99" else "Activate ChahPass • ₹99",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!isDualVerified) {
                        Text(
                            text = "Verify both Mobile & Email OTP in Profile to activate ChahPass.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFE0B2),
                        )
                    }
                }
            }
        }

        // ChahSamrat Customer Leaderboard
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        "ChahSamrat of the Zone ${if (state.leaderboardMonth.isNotBlank()) "(${state.leaderboardMonth})" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    "Scoring: 5 pts per ₹10 spent (min 2 pts) + 2 streak pts on every paid order",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.topCustomers.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Be the First ChahSamrat This Month",
                    subtitle = "Every paid UPI order earns 5 pts per ₹10 spent + 2 streak pts toward monthly rewards.",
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Text("Golden Kulhad Tapris (Top Vendors)", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Scoring: 10 base + Hygiene bonus + Food Rating bonus per verified order",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

        // ChahCoins & Membership Ledger
        item { Text("ChahCoins & Membership Activity", style = MaterialTheme.typography.titleMedium) }
        if (state.walletLedger.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No ChahCoins Activity Yet",
                    subtitle = "Activate ChahPass (₹99/month) or place UPI orders at nearby tapris to earn and redeem ChahCoins.",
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
                                item.entryType,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val rightText = when {
                            item.deltaChahCoins != 0 -> "${if (item.deltaChahCoins > 0) "+" else ""}${item.deltaChahCoins} coins"
                            else -> "${if (item.deltaPaise >= 0) "+" else ""}${formatRupees(item.deltaPaise)}"
                        }
                        val positive = if (item.deltaChahCoins != 0) item.deltaChahCoins > 0 else item.deltaPaise >= 0
                        Text(
                            text = rightText,
                            style = CurrencyMonoStyle,
                            color = if (positive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
