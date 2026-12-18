package com.chahsamosa.ui.customer

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chahsamosa.R
import com.chahsamosa.domain.model.OrderToken
import com.chahsamosa.domain.model.formatRupees
import com.chahsamosa.ui.common.ChahFoodFirstLoadAnimation
import com.chahsamosa.ui.common.ChahPdfInvoiceGenerator
import com.chahsamosa.ui.common.ChahPullToRefreshBox
import com.chahsamosa.ui.common.EmptyStateCard
import com.chahsamosa.ui.common.ProblemErrorCard
import com.chahsamosa.ui.common.RotatingRefreshIconButton
import com.chahsamosa.ui.common.TokenQrMatrix
import com.chahsamosa.ui.common.openTapriInGoogleMaps
import com.chahsamosa.ui.theme.CurrencyMonoStyle
import com.chahsamosa.ui.theme.TokenDisplayStyle
import com.chahsamosa.ui.viewmodel.CustomerUiState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerTokensScreen(
    state: CustomerUiState,
    onRefresh: () -> Unit,
    onRepeatOrder: (OrderToken) -> Unit,
    onCancelOrder: (orderId: String) -> Unit,
    onEmailReceipt: (orderId: String) -> Unit,
    onRateOrder: (orderId: String, foodRating: Int, hygieneScore: Int, freshnessScore: Int) -> Unit,
) {
    var receiptOrder by remember { mutableStateOf<OrderToken?>(null) }
    var cancelTargetOrder by remember { mutableStateOf<OrderToken?>(null) }
    val context = LocalContext.current

    val activeTokens = state.orders.filter { it.status in listOf("NEW", "FRYING", "PREPARING", "READY") }
    val readyTokens = activeTokens.filter { it.status == "READY" }
    val pastOrders = state.orders.filter { it.status !in listOf("NEW", "FRYING", "PREPARING", "READY") }

    ChahPullToRefreshBox(
        isRefreshing = state.isPullRefreshingOrders,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "orders_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = state.isPullRefreshingOrders) {
                    ChahFoodFirstLoadAnimation(
                        title = "Syncing Order Tokens",
                        subtitle = "Fetching live status, receipts & refunds",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Orders & Live Tokens", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Your Order Number is your Pickup Token • Tap QR to enlarge",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RotatingRefreshIconButton(
                        isRefreshing = state.ordersLoading || state.isPullRefreshingOrders,
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        modifier = Modifier.testTag("tokens_refresh_button"),
                    )
                }
            }

        if (state.ordersError != null) {
            item { ProblemErrorCard(error = state.ordersError, onRetry = onRefresh) }
        }

        if (readyTokens.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("order_ready_pickup_banner"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Order ready for pickup",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Order Ready for Pickup!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = readyTokens.joinToString(" • ") { "#${it.tokenCode} at ${it.vendorName}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }
        }

        if (activeTokens.isNotEmpty()) {
            item {
                Text("Live Counter Pickup", style = MaterialTheme.typography.titleMedium)
            }
            items(activeTokens, key = { it.id }) { order ->
                DigitalPickupTokenCard(
                    order = order,
                    isCancelling = state.cancellingOrderId == order.id,
                    onDirections = { openTapriInGoogleMaps(context, order.vendorLat, order.vendorLng, order.vendorName) },
                    onShowReceipt = { receiptOrder = order },
                    onRequestCancel = { cancelTargetOrder = order },
                )
            }
        }

        if (pastOrders.isNotEmpty()) {
            item { Text("Order History • Rate & Reorder", style = MaterialTheme.typography.titleMedium) }
            items(pastOrders, key = { it.id }) { order ->
                PastOrderCard(
                    order = order,
                    isRatingSubmitting = state.ratingOrderId == order.id,
                    isReordering = state.reorderingOrderId == order.id,
                    anyReorderInFlight = state.reorderingOrderId != null,
                    onShowReceipt = { receiptOrder = order },
                    onReorder = { onRepeatOrder(order) },
                    onSubmitRating = { food, hygiene, freshness ->
                        onRateOrder(order.id, food, hygiene, freshness)
                    },
                )
            }
        }

        if (state.ordersLoading && state.orders.isEmpty()) {
            item(key = "orders_first_load_food_anim") {
                ChahFoodFirstLoadAnimation(
                    title = "Loading Your Pickup Tokens",
                    subtitle = "Syncing live counter numbers & receipts",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (state.orders.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Orders Yet",
                    subtitle = "Walk in via QR or pre-order a pickup slot at any registered Delhi NCR tapri to get a live Order Number token.",
                )
            }
        }
        }
    }

    receiptOrder?.let { selectedOrder ->
        val order = state.orders.firstOrNull { it.id == selectedOrder.id } ?: selectedOrder
        val totalDiscountPaise = order.instantDiscountPaise.coerceIn(0, order.grossPaise)
        val coinDiscountPaise = (order.chahCoinsRedeemed * state.chahCoinValuePaise).coerceIn(0, totalDiscountPaise)
        val pureInstantDiscountPaise = (totalDiscountPaise - coinDiscountPaise).coerceAtLeast(0)
        val finalPaidPaise = (order.grossPaise - totalDiscountPaise).coerceAtLeast(0)
        val modeLabel = if (order.orderMode == "PREORDER") {
            "Pre-Order • Pickup in ${if (order.pickupSlotMinutes > 0) order.pickupSlotMinutes else 10}m"
        } else {
            "Walk-In Express Counter"
        }
        AlertDialog(
            onDismissRequest = { receiptOrder = null },
            title = { Text("Digital Tax Receipt • #${order.tokenCode}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(order.vendorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (order.vendorAddress.isNotBlank()) {
                        Text(order.vendorAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(modeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    HorizontalDivider()

                    Text("Itemized Summary", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    if (order.items.isNotEmpty()) {
                        order.items.forEach { line ->
                            ReceiptRow(
                                label = "${line.qty}× ${line.itemName} (@ ${formatRupees(line.unitPricePaise)})",
                                value = formatRupees(line.lineTotalPaise),
                            )
                        }
                    } else {
                        ReceiptRow("Counter Order", formatRupees(order.grossPaise))
                    }

                    HorizontalDivider()
                    ReceiptRow("Items Subtotal", formatRupees(order.grossPaise))
                    if (pureInstantDiscountPaise > 0) {
                        ReceiptRow("Instant / ChahPass Discount", "-${formatRupees(pureInstantDiscountPaise)}")
                    }
                    if (order.chahCoinsRedeemed > 0) {
                        ReceiptRow(
                            "ChahCoins Redeemed (${order.chahCoinsRedeemed} coins)",
                            "-${formatRupees(coinDiscountPaise)}",
                        )
                    } else if (pureInstantDiscountPaise == 0 && totalDiscountPaise > 0) {
                        ReceiptRow("Total Discount", "-${formatRupees(totalDiscountPaise)}")
                    }
                    ReceiptRow("Final Paid (${order.paymentMethod})", formatRupees(finalPaidPaise), bold = true)
                    ReceiptRow("ChahCoins Credited", "+${order.chahCoinsEarned} coins")
                    if (order.status == "CANCELLED") {
                        ReceiptRow(
                            label = "Refund Status",
                            value = if (!order.refundId.isNullOrBlank()) "Initiated (${order.refundId})" else "Initiated (3–5d)",
                        )
                        if (!order.cancelReason.isNullOrBlank()) {
                            ReceiptRow("Reason", order.cancelReason)
                        }
                    }
                    ReceiptRow("Email Receipt", if (order.receiptEmailed) "Emailed" else "On-Demand (Free)")
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { onEmailReceipt(order.id) },
                        enabled = !order.receiptEmailed && state.emailingOrderId != order.id,
                        modifier = Modifier.fillMaxWidth().testTag("email_receipt_button"),
                    ) {
                        if (state.emailingOrderId == order.id) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Sending Email...", maxLines = 1, softWrap = false)
                        } else {
                            Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (order.receiptEmailed) "Invoice Sent to Email" else "Email Tax Receipt",
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ChahPdfInvoiceGenerator.generateAndShareInvoice(
                            context = context,
                            order = order,
                            chahCoinValuePaise = state.chahCoinValuePaise,
                        )
                    },
                    modifier = Modifier.testTag("share_pdf_invoice_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { receiptOrder = null }) { Text("Close", maxLines = 1, softWrap = false) }
            },
        )
    }

    cancelTargetOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { cancelTargetOrder = null },
            title = { Text("Cancel Order #${order.tokenCode}?") },
            text = {
                Text(
                    "This will cancel your order before preparation starts, restore stock & redeemed ChahCoins, and trigger an automatic Razorpay UPI refund of ${formatRupees(order.paidPaise)} to your original bank/UPI account (3–5 working days).",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelOrder(order.id)
                        cancelTargetOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_cancel_order_button"),
                ) {
                    Text("Cancel & Refund", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTargetOrder = null }) { Text("Keep Order", maxLines = 1, softWrap = false) }
            },
        )
    }
}

@Composable
private fun PastOrderCard(
    order: OrderToken,
    isRatingSubmitting: Boolean,
    isReordering: Boolean,
    anyReorderInFlight: Boolean,
    onShowReceipt: () -> Unit,
    onReorder: () -> Unit,
    onSubmitRating: (foodRating: Int, hygieneScore: Int, freshnessScore: Int) -> Unit,
) {
    val isCancelled = order.status == "CANCELLED"
    Card(
        modifier = Modifier.fillMaxWidth().testTag("past_order_card_${order.tokenCode}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isCancelled) BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)) else null,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${order.vendorName} • #${order.tokenCode}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(if (order.orderMode == "PREORDER") "Pre-Order" else "Walk-In")
                            append(" • ${order.status} • Paid ${formatRupees(order.paidPaise)}")
                            if (!isCancelled && order.chahCoinsEarned > 0) {
                                append(" • +${order.chahCoinsEarned} coins")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onShowReceipt,
                        modifier = Modifier.testTag("order_receipt_${order.tokenCode}"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = "View tax receipt")
                    }
                    OutlinedButton(
                        onClick = onReorder,
                        enabled = !anyReorderInFlight,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("order_reorder_${order.tokenCode}"),
                    ) {
                        if (isReordering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reorder", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // Itemized Order Lines + Transparent Discount & Exact Paid Breakdown
            if (order.items.isNotEmpty() || order.instantDiscountPaise > 0) {
                val totalDiscPaise = order.instantDiscountPaise.coerceIn(0, order.grossPaise)
                val coinsDiscPaise = (order.chahCoinsRedeemed * 100).coerceIn(0, totalDiscPaise)
                val promoDiscPaise = (totalDiscPaise - coinsDiscPaise).coerceAtLeast(0)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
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
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        if (totalDiscPaise > 0) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            if (promoDiscPaise > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Instant / ChahPass Discount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                    Text(
                                        text = "-${formatRupees(promoDiscPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            if (order.chahCoinsRedeemed > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "ChahCoins Redeemed (${order.chahCoinsRedeemed} coins)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                    Text(
                                        text = "-${formatRupees(coinsDiscPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            } else if (promoDiscPaise == 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Saved (Discount & Coins)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                    Text(
                                        text = "-${formatRupees(totalDiscPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Final Paid",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = formatRupees(order.paidPaise),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Customer-only Refund Status Badge for Cancelled Orders (including Stock-Race Auto-Refunds)
            if (isCancelled) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!order.cancelReason.isNullOrBlank()) {
                            Text(
                                text = order.cancelReason,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = if (!order.refundId.isNullOrBlank()) {
                                "Refund Initiated (${formatRupees(order.paidPaise)}) • Ref: ${order.refundId}"
                            } else {
                                "Refund Initiated (${formatRupees(order.paidPaise)}) • Credits to original UPI in 3–5 working days"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (order.status == "SERVED") {
                if (order.isRated) {
                    val fEmoji = foodEmojiForStars(order.foodRating ?: 5)
                    val hScore = order.hygieneRating ?: 100
                    val frScore = order.freshnessRating ?: 100
                    val (hEmoji, _) = hygieneMetaForScore(hScore)
                    val (frEmoji, _) = freshnessMetaForScore(frScore)
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Rated: $fEmoji ${order.foodRating ?: 5}★ • $hEmoji $hScore% Hygiene • $frEmoji $frScore% Fresh",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    InteractiveEmojiOrderRatingBox(
                        orderId = order.id,
                        isSubmitting = isRatingSubmitting,
                        onSubmit = onSubmitRating,
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveEmojiOrderRatingBox(
    orderId: String,
    isSubmitting: Boolean,
    onSubmit: (foodRating: Int, hygieneScore: Int, freshnessScore: Int) -> Unit,
) {
    var selectedFoodStars by remember(orderId) { mutableIntStateOf(5) }
    var hygieneSlider by remember(orderId) { mutableFloatStateOf(100f) }
    var freshnessSlider by remember(orderId) { mutableFloatStateOf(100f) }

    val foodOptions = remember {
        listOf(
            Triple(1, "😖", "Poor"),
            Triple(2, "😕", "Fair"),
            Triple(3, "🙂", "Good"),
            Triple(4, "😋", "Tasty"),
            Triple(5, "🤤", "Awesome"),
        )
    }
    val hygieneInt = hygieneSlider.roundToInt().coerceIn(0, 100)
    val (hygieneEmoji, hygieneLabel) = hygieneMetaForScore(hygieneInt)
    val freshnessInt = freshnessSlider.roundToInt().coerceIn(0, 100)
    val (freshnessEmoji, freshnessLabel) = freshnessMetaForScore(freshnessInt)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_rating_box_$orderId"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Rate Your Served Order",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${foodEmojiForStars(selectedFoodStars)} $selectedFoodStars/5 Food",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            // 5-Star Interactive Emoji Food Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                foodOptions.forEach { (stars, emoji, label) ->
                    val selected = stars == selectedFoodStars
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedFoodStars = stars }
                            .testTag("rate_food_${orderId}_$stars"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                            Text(
                                text = "${stars}★",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (selected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 0-100 Tapri Hygiene Rating Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tapri Hygiene (0–100)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = "$hygieneEmoji $hygieneInt/100 • $hygieneLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Slider(
                    value = hygieneSlider,
                    onValueChange = { hygieneSlider = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.tertiary,
                        activeTrackColor = MaterialTheme.colorScheme.tertiary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rate_hygiene_slider_$orderId"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("🤢 0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("😐 50", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("✨ 100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // 0-100 Freshness Rating Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Food Freshness (0–100)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = "$freshnessEmoji $freshnessInt/100 • $freshnessLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Slider(
                    value = freshnessSlider,
                    onValueChange = { freshnessSlider = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rate_freshness_slider_$orderId"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("🥶 0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("♨️ 50", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("🔥 100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Button(
                onClick = { onSubmit(selectedFoodStars, hygieneInt, freshnessInt) },
                enabled = !isSubmitting,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_order_rating_$orderId"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Submit Rating", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private fun foodEmojiForStars(stars: Int): String = when (stars) {
    1 -> "😖"
    2 -> "😕"
    3 -> "🙂"
    4 -> "😋"
    else -> "🤤"
}

private fun hygieneMetaForScore(score: Int): Pair<String, String> = when {
    score < 30 -> "🤢" to "Poor"
    score < 55 -> "😟" to "Needs Work"
    score < 75 -> "😐" to "Average"
    score < 90 -> "🧼" to "Clean"
    else -> "✨" to "Spotless"
}

private fun freshnessMetaForScore(score: Int): Pair<String, String> = when {
    score < 30 -> "🥶" to "Cold"
    score < 55 -> "😐" to "Lukewarm"
    score < 75 -> "♨️" to "Warm"
    score < 90 -> "🔥" to "Fresh"
    else -> "✨" to "Piping Hot"
}

@Composable
private fun DigitalPickupTokenCard(
    order: OrderToken,
    isCancelling: Boolean,
    onDirections: () -> Unit,
    onShowReceipt: () -> Unit,
    onRequestCancel: () -> Unit,
) {
    val statusSteps = listOf(
        "NEW" to "Paid",
        "FRYING" to "Making",
        "READY" to "Ready",
        "SERVED" to "Served",
    )
    val currentIdx = when (order.status) {
        "FRYING", "PREPARING" -> 1
        "READY" -> 2
        "SERVED" -> 3
        else -> 0
    }
    val modeBadgeText = if (order.orderMode == "PREORDER") {
        "Pre-Order • Pickup in ${order.pickupSlotMinutes ?: 10}m"
    } else {
        "Walk-In Express"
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = modeBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                letterSpacing = 0.sp,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = "Order #${order.tokenCode}",
                        style = TokenDisplayStyle.copy(fontSize = 28.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(order.vendorName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = buildString {
                            append("Paid ${formatRupees(order.paidPaise)}")
                            if (order.instantDiscountPaise > 0) {
                                append(" • Saved ${formatRupees(order.instantDiscountPaise)}")
                            }
                            if (order.chahCoinsEarned > 0) {
                                append(" • +${order.chahCoinsEarned} ChahCoins")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(8.dp))
                TokenQrMatrix(
                    payload = "CHAH:${order.id}:${order.tokenCode}",
                    size = 112.dp,
                    zoomTitle = "Order #${order.tokenCode}",
                    zoomSubtitle = "${order.vendorName} • Show at counter to collect",
                )
            }

            if (order.vendorPrepMinutes != null || !order.vendorNote.isNullOrBlank()) {
                val etaMsg = buildString {
                    if (order.vendorPrepMinutes != null && order.vendorPrepMinutes > 0) {
                        append("Available in ~${order.vendorPrepMinutes} mins")
                    }
                    if (!order.vendorNote.isNullOrBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(order.vendorNote)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("customer_order_vendor_eta_${order.id}"),
                ) {
                    Text(
                        text = "Tapri Update: $etaMsg",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (order.items.isNotEmpty() || order.instantDiscountPaise > 0) {
                val totalDiscPaise = order.instantDiscountPaise.coerceIn(0, order.grossPaise)
                val coinsDiscPaise = (order.chahCoinsRedeemed * 100).coerceIn(0, totalDiscPaise)
                val promoDiscPaise = (totalDiscPaise - coinsDiscPaise).coerceAtLeast(0)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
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
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatRupees(line.lineTotalPaise),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        if (totalDiscPaise > 0) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            if (promoDiscPaise > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Instant / ChahPass Discount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                    Text("-${formatRupees(promoDiscPaise)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (order.chahCoinsRedeemed > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("ChahCoins Redeemed (${order.chahCoinsRedeemed})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                    Text("-${formatRupees(coinsDiscPaise)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                }
                            } else if (promoDiscPaise == 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Discount & Coins Applied", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                    Text("-${formatRupees(totalDiscPaise)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Final Paid", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(formatRupees(order.paidPaise), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // 4-Stage Post-Payment Live Status Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                statusSteps.forEachIndexed { idx, (_, label) ->
                    val reached = idx <= currentIdx
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (reached) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = if (reached) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (order.vendorLat != 0.0 || order.vendorLng != 0.0) {
                    Button(
                        onClick = onDirections,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("token_directions_${order.tokenCode}"),
                    ) {
                        Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Directions", maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = onShowReceipt,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Receipt", maxLines = 1, softWrap = false)
                }
            }

            if (order.status == "NEW") {
                OutlinedButton(
                    onClick = onRequestCancel,
                    enabled = !isCancelling,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("token_cancel_${order.tokenCode}"),
                ) {
                    if (isCancelling) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.error)
                    } else {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel & Auto-Refund", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(
            text = value,
            style = if (bold) CurrencyMonoStyle else MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
        )
    }
}
