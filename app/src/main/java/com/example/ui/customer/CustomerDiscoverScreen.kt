package com.example.ui.customer

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AppRole
import com.example.domain.model.BootstrapConfig
import com.example.domain.model.MenuItem
import com.example.domain.model.TapriVendor
import com.example.domain.model.UserSessionProfile
import com.example.domain.model.formatRupees
import com.example.ui.common.BackendStatusBanner
import com.example.ui.common.EmptyStateCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.common.WorkspaceSwitcherChip
import com.example.ui.theme.CurrencyMonoStyle
import com.example.ui.viewmodel.CustomerUiState

@Composable
fun CustomerDiscoverScreen(
    session: UserSessionProfile,
    selectedZoneId: String,
    bootstrap: BootstrapConfig?,
    state: CustomerUiState,
    isBackendConfigured: Boolean,
    configuredBaseUrl: String,
    onSelectZone: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onOpenVendor: (vendorId: String, mode: String) -> Unit,
    onRefresh: () -> Unit,
    onSwitchWorkspace: (AppRole) -> Unit,
) {
    val zones = bootstrap?.zones.orEmpty()
    val activeZone = zones.firstOrNull { it.id == selectedZoneId }
    val categories = bootstrap?.categories ?: listOf("All", "Combos", "Kulhad Chai", "Hot Samosa", "Snacks")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = "Micro-zone",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = activeZone?.name ?: "Select Micro-Zone",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = activeZone?.tagline?.ifBlank { "Verified tapris • zero delivery burn" }
                            ?: "Hi ${session.fullName.substringBefore(" ")}, grab hot chai & skip the line",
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
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("discover_refresh_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                    }
                }
            }
        }

        if (!isBackendConfigured) {
            item {
                BackendStatusBanner(isConfigured = false, baseUrl = configuredBaseUrl)
            }
        }

        // Micro-zone horizontal selector
        if (zones.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(zones, key = { it.id }) { zone ->
                        FilterChip(
                            selected = zone.id == selectedZoneId,
                            onClick = { onSelectZone(zone.id) },
                            label = { Text("${zone.name} (${zone.city})") },
                            modifier = Modifier.testTag("zone_chip_${zone.id}"),
                        )
                    }
                }
            }
        }

        // Editorial Banner + Quick Counter QR Scan CTA
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(MaterialTheme.shapes.large),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_chai_1797090947633),
                    contentDescription = stringResource(R.string.cd_hero_chai),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(Color(0xDD2B1810), Color(0x442B1810)))),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = bootstrap?.banners?.firstOrNull()?.title ?: "Piping Hot Combos, Zero Queue",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = bootstrap?.banners?.firstOrNull()?.subtitle
                            ?: "Pay via ChahWallet for 3% instant cashback + 2x streaks",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDF7F0),
                    )
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = {
                            val firstVendorId = state.vendors.firstOrNull()?.id
                            if (firstVendorId != null) onOpenVendor(firstVendorId, "WALKIN_QR")
                        },
                        enabled = state.vendors.isNotEmpty(),
                        modifier = Modifier.testTag("scan_pay_counter_cta"),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scan & Pay at Tapri")
                    }
                }
            }
        }

        // Live "Fresh Batch Frying Now!" Ticker
        if (state.freshBatches.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Whatshot, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("Fresh Batch Frying Now!", style = MaterialTheme.typography.titleMedium)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.freshBatches, key = { it.id }) { alert ->
                            Surface(
                                onClick = { onOpenVendor(alert.vendorId, "PREORDER") },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            ) {
                                Column(modifier = Modifier.padding(14.dp).width(240.dp)) {
                                    Text(
                                        text = "${alert.batchQty} HOT LEFT • ${alert.vendorName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(alert.message, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Category Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = state.selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat) },
                    )
                }
            }
        }

        if (state.discoveryError != null) {
            item {
                ProblemErrorCard(error = state.discoveryError, onRetry = onRefresh)
            }
        }

        if (state.isLoadingDiscovery && state.vendors.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (state.vendors.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Live Tapris in This Zone Yet",
                    subtitle = "Once your Cloudflare D1 database has active tapris for this micro-zone, live stock and walk-in pre-orders appear here.",
                    actionLabel = "Refresh Zone",
                    onAction = onRefresh,
                )
            }
        } else {
            items(state.vendors, key = { it.id }) { vendor ->
                TapriVendorCard(
                    vendor = vendor,
                    onPreOrder = { onOpenVendor(vendor.id, "PREORDER") },
                    onWalkInPay = { onOpenVendor(vendor.id, "WALKIN_QR") },
                )
            }
        }
    }
}

@Composable
private fun TapriVendorCard(
    vendor: TapriVendor,
    onPreOrder: () -> Unit,
    onWalkInPay: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vendor_card_${vendor.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(126.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.img_tapri_counter_1797090946039),
                    contentDescription = stringResource(R.string.cd_tapri_counter),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA2B1810)))),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (vendor.isSponsored) {
                        Surface(color = MaterialTheme.colorScheme.secondary, shape = CircleShape) {
                            Text(
                                "HOT BATCH BOOST",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Surface(color = MaterialTheme.colorScheme.tertiary, shape = CircleShape) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Text(
                                "Hygiene ${vendor.hygieneScore}/100",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(vendor.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(vendor.specialty, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFDF7F0))
                    }
                    Surface(color = Color(0xEE2B1810), shape = RoundedCornerShape(10.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFF6B95E), modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${vendor.rating}", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${vendor.walkMinutesEstimate} min walk • ${vendor.address}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${vendor.totalLiveStock} hot in stock",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onWalkInPay,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Walk-In QR")
                    }
                    Button(
                        onClick = onPreOrder,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pre-Order")
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerTapriMenuScreen(
    vendor: TapriVendor,
    state: CustomerUiState,
    bootstrap: BootstrapConfig?,
    onBack: () -> Unit,
    onUpdateQty: (MenuItem, Int) -> Unit,
    onSelectOrderMode: (String) -> Unit,
    onSelectPaymentMethod: (String) -> Unit,
    onPlaceOrder: (lat: Double?, lng: Double?) -> Unit,
) {
    var locationGranted by remember { mutableStateOf(false) }
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    val instantBps = if (state.paymentMethod == "CHAH_WALLET") {
        bootstrap?.instantWalletBps ?: 300
    } else {
        bootstrap?.instantRazorpayBps ?: 200
    }
    val discountPreviewPaise = (state.cartSubtotalPaise * instantBps) / 10_000
    val payablePaise = (state.cartSubtotalPaise - discountPreviewPaise).coerceAtLeast(0)
    val chahCoinsPreview = if (state.cartSubtotalPaise >= (bootstrap?.minOrderPaiseForPoints ?: 3000)) {
        maxOf(1, ((state.cartSubtotalPaise * (bootstrap?.chahCoinsBps ?: 250)) / 10_000) / 100)
    } else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("menu_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(vendor.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    "Hygiene ${vendor.hygieneScore}/100 • ${vendor.address}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.orderMode == "PREORDER",
                        onClick = { onSelectOrderMode("PREORDER") },
                        label = { Text("Pre-Order (Skip Queue)") },
                    )
                    FilterChip(
                        selected = state.orderMode == "WALKIN_QR",
                        onClick = {
                            onSelectOrderMode("WALKIN_QR")
                            if (!locationGranted) {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    ),
                                )
                            }
                        },
                        label = { Text("Walk-In Counter QR") },
                    )
                }
            }

            if (state.menuError != null) {
                item { ProblemErrorCard(error = state.menuError) }
            }
            if (state.checkoutError != null) {
                item { ProblemErrorCard(error = state.checkoutError) }
            }

            if (state.menuLoading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                items(state.menuItems, key = { it.id }) { item ->
                    val qty = state.cart[item.id]?.quantity ?: 0
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                    if (item.isCombo) {
                                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "COMBO",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(formatRupees(item.pricePaise), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = if (item.stockQty > 0) "${item.stockQty} left hot" else "Sold out",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (item.stockQty > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateQty(item, -1) },
                                    enabled = qty > 0,
                                    modifier = Modifier.testTag("cart_minus_${item.id}"),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                                }
                                Text(
                                    text = "$qty",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                )
                                IconButton(
                                    onClick = { onUpdateQty(item, 1) },
                                    enabled = qty < item.stockQty,
                                    modifier = Modifier.testTag("cart_plus_${item.id}"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Checkout Dock
        if (state.cartItemCount > 0) {
            Surface(
                tonalElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.paymentMethod == "CHAH_WALLET",
                            onClick = { onSelectPaymentMethod("CHAH_WALLET") },
                            label = { Text("ChahWallet (3% + ₹0 Fee)") },
                            modifier = Modifier.weight(1f).testTag("pay_method_wallet"),
                        )
                        FilterChip(
                            selected = state.paymentMethod == "RAZORPAY",
                            onClick = { onSelectPaymentMethod("RAZORPAY") },
                            label = { Text("Razorpay UPI (2%)") },
                            modifier = Modifier.weight(1f).testTag("pay_method_razorpay"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                "Save ${formatRupees(discountPreviewPaise)} + Earn $chahCoinsPreview ChahCoins",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                "Pay ${formatRupees(payablePaise)} (${state.cartItemCount} items)",
                                style = CurrencyMonoStyle,
                            )
                        }
                        Button(
                            onClick = {
                                onPlaceOrder(
                                    if (locationGranted) vendor.lat else null,
                                    if (locationGranted) vendor.lng else null,
                                )
                            },
                            enabled = !state.checkoutLoading,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("checkout_pay_button"),
                        ) {
                            if (state.checkoutLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text("Pay & Get Token")
                            }
                        }
                    }
                }
            }
        }
    }
}
