package com.example.ui.customer

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.OrderToken
import com.example.domain.model.formatRupees
import com.example.ui.common.EmptyStateCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.common.TokenQrMatrix
import com.example.ui.theme.CurrencyMonoStyle
import com.example.ui.theme.TokenDisplayStyle
import com.example.ui.viewmodel.CustomerUiState

@Composable
fun CustomerTokensScreen(
    state: CustomerUiState,
    onRefresh: () -> Unit,
    onReorderVendor: (String) -> Unit,
) {
    var receiptOrder by remember { mutableStateOf<OrderToken?>(null) }
    val context = LocalContext.current

    val activeTokens = state.orders.filter { it.status in listOf("NEW", "FRYING", "READY") }
    val pastOrders = state.orders.filter { it.status !in listOf("NEW", "FRYING", "READY") }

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
                    Text("Pickup Tokens & Bills", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Live counter sync via Cloudflare Durable Objects",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("tokens_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                }
            }
        }

        if (state.ordersError != null) {
            item { ProblemErrorCard(error = state.ordersError, onRetry = onRefresh) }
        }

        if (activeTokens.isNotEmpty()) {
            item { Text("Live Counter Pickup", style = MaterialTheme.typography.titleMedium) }
            items(activeTokens, key = { it.id }) { order ->
                DigitalPickupTokenCard(
                    order = order,
                    onShowReceipt = { receiptOrder = order },
                )
            }
        }

        if (pastOrders.isNotEmpty()) {
            item { Text("Order History • 1-Tap Reorder", style = MaterialTheme.typography.titleMedium) }
            items(pastOrders, key = { it.id }) { order ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${order.vendorName} • #${order.tokenCode}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${order.status} • Paid ${formatRupees(order.paidPaise)} • +${order.chahCoinsEarned} ChahCoins",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(onClick = { receiptOrder = order }) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = "View tax receipt")
                            }
                            OutlinedButton(onClick = { onReorderVendor(order.vendorId) }) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reorder")
                            }
                        }
                    }
                }
            }
        }

        if (state.orders.isEmpty() && !state.ordersLoading) {
            item {
                EmptyStateCard(
                    title = "No Active Pickup Tokens",
                    subtitle = "Pre-order piping hot chai & samosas from any verified tapri to receive a queue-skipping digital token.",
                )
            }
        }
    }

    receiptOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { receiptOrder = null },
            title = { Text("Digital Tax Receipt • #${order.tokenCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(order.vendorName, style = MaterialTheme.typography.titleMedium)
                    Text(order.vendorAddress, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    ReceiptRow("Subtotal", formatRupees(order.grossPaise))
                    ReceiptRow("Instant Discount", "-${formatRupees(order.instantDiscountPaise)}")
                    ReceiptRow("Net Paid (${order.paymentMethod})", formatRupees(order.paidPaise), bold = true)
                    ReceiptRow("ChahCoins Credited", "+${order.chahCoinsEarned} pts")
                    ReceiptRow("Email Receipt", if (order.receiptEmailed) "Dispatched via Resend" else "Queued")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shareText = "ChahSamosa Receipt #${order.tokenCode}\n" +
                            "${order.vendorName}\nPaid: ${formatRupees(order.paidPaise)} " +
                            "(Saved ${formatRupees(order.instantDiscountPaise)}, +${order.chahCoinsEarned} ChahCoins)"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Tax Receipt"))
                    },
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            },
            dismissButton = {
                TextButton(onClick = { receiptOrder = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun DigitalPickupTokenCard(
    order: OrderToken,
    onShowReceipt: () -> Unit,
) {
    val statusSteps = listOf("NEW" to "Confirmed", "FRYING" to "Frying Hot", "READY" to "Ready at Counter")
    val currentIdx = when (order.status) {
        "FRYING" -> 1
        "READY", "SERVED" -> 2
        else -> 0
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pickup_token_card_${order.tokenCode}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SHOW AT TAPRI COUNTER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "#${order.tokenCode}",
                        style = TokenDisplayStyle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(order.vendorName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Paid ${formatRupees(order.paidPaise)} • +${order.chahCoinsEarned} ChahCoins",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TokenQrMatrix(payload = "CHAH:${order.id}:${order.tokenCode}", size = 112.dp)
            }

            // 3-Step Counter Status Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                statusSteps.forEachIndexed { idx, (_, label) ->
                    val reached = idx <= currentIdx
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (reached) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reached) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onShowReceipt,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("View & Share Digital Tax Receipt")
            }
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
        Text(value, style = if (bold) CurrencyMonoStyle else MaterialTheme.typography.labelMedium)
    }
}
