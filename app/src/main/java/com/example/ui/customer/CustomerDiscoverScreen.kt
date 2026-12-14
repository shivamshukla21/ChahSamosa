package com.example.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.AppRole
import com.example.domain.model.BootstrapConfig
import com.example.domain.model.MenuItem
import com.example.domain.model.TapriVendor
import com.example.domain.model.UserSessionProfile
import com.example.domain.model.formatRupees
import com.example.ui.common.BackendStatusBanner
import com.example.ui.common.CustomerTapriQrScannerDialog
import com.example.ui.common.DualVerificationBanner
import com.example.ui.common.EmptyStateCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.common.VendorBannerImage
import com.example.ui.common.WorkspaceSwitcherChip
import com.example.ui.common.calculateDistanceMeters
import com.example.ui.common.formatDistanceLabel
import com.example.ui.common.openTapriInGoogleMaps
import com.example.ui.theme.CurrencyMonoStyle
import com.example.ui.vendor.defaultDelhiNcrZones
import com.example.ui.viewmodel.CustomerUiState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

@Composable
fun CustomerDiscoverScreen(
    session: UserSessionProfile,
    selectedZoneId: String,
    bootstrap: BootstrapConfig?,
    state: CustomerUiState,
    isBackendConfigured: Boolean,
    configuredBaseUrl: String,
    onSelectZone: (String) -> Unit,
    onSelectPincode: (String?) -> Unit,
    onSelectCategory: (String) -> Unit,
    onUpdateCustomerLocation: (lat: Double, lng: Double) -> Unit,
    onOpenVendor: (vendorId: String, mode: String) -> Unit,
    onNavigateToProfile: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchWorkspace: (AppRole) -> Unit,
) {
    val context = LocalContext.current
    val zones = bootstrap?.zones?.takeIf { it.isNotEmpty() } ?: defaultDelhiNcrZones()
    val activeZone = zones.firstOrNull { it.id == selectedZoneId } ?: zones.first()
    val categories = bootstrap?.categories ?: listOf("All", "Combos", "Kulhad Chai", "Hot Samosa", "Snacks", "Other")
    var showQrScanner by remember { mutableStateOf(false) }

    @SuppressLint("MissingPermission")
    fun captureCustomerGps() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    onUpdateCustomerLocation(loc.latitude, loc.longitude)
                } else {
                    client.lastLocation.addOnSuccessListener { last ->
                        if (last != null) onUpdateCustomerLocation(last.latitude, last.longitude)
                    }
                }
            }
    }

    val gpsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            captureCustomerGps()
        }
    }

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
                            contentDescription = "Delhi NCR Zone",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${activeZone.name} • Delhi NCR",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = activeZone.tagline.ifBlank { "Nearby registered Tapris & food counters" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    WorkspaceSwitcherChip(
                        activeRole = session.activeWorkspace,
                        availableRoles = session.roles,
                        onSelectRole = onSwitchWorkspace,
                    )
                    IconButton(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) captureCustomerGps()
                            else gpsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        },
                        modifier = Modifier.testTag("discover_near_me_button"),
                    ) {
                        Icon(
                            Icons.Rounded.MyLocation,
                            contentDescription = "Sort nearest tapris by GPS",
                            tint = if (state.userLat != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { showQrScanner = true },
                        modifier = Modifier.testTag("discover_scan_qr_button"),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan Tapri Counter QR")
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("discover_refresh_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                    }
                }
            }
        }

        if (!session.isDualVerified) {
            item {
                DualVerificationBanner(
                    session = session,
                    onVerifyNow = onNavigateToProfile,
                )
            }
        }

        if (!isBackendConfigured) {
            item {
                BackendStatusBanner(isConfigured = false, baseUrl = configuredBaseUrl)
            }
        }

        // 5 Delhi NCR Zone Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(zones, key = { it.id }) { zone ->
                    FilterChip(
                        selected = zone.id == selectedZoneId,
                        onClick = { onSelectZone(zone.id) },
                        label = { Text(zone.name) },
                        modifier = Modifier.testTag("zone_chip_${zone.id}"),
                    )
                }
            }
        }

        // Deduplicated Pincode Micro-Division Chips inside active Delhi NCR Zone
        if (state.pincodes.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.selectedPincode == null,
                            onClick = { onSelectPincode(null) },
                            label = { Text("All ${activeZone.name} Pincodes") },
                            modifier = Modifier.testTag("pincode_chip_all"),
                        )
                    }
                    items(state.pincodes, key = { it.pincode }) { pin ->
                        FilterChip(
                            selected = state.selectedPincode == pin.pincode,
                            onClick = { onSelectPincode(pin.pincode) },
                            label = { Text("${pin.pincode} • ${pin.localityName} (${pin.tapriCount})") },
                            modifier = Modifier.testTag("pincode_chip_${pin.pincode}"),
                        )
                    }
                }
            }
        }

        // Editorial Banner + Live Camera QR Scan CTA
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
                        text = bootstrap?.banners?.firstOrNull()?.title ?: "Nearby Tapris & Street Food",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = bootstrap?.banners?.firstOrNull()?.subtitle
                            ?: "Discover nearby food counters across Delhi NCR, navigate via Maps, or scan counter QR",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDF7F0),
                    )
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = { showQrScanner = true },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("scan_pay_counter_cta"),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scan Counter QR", maxLines = 1, softWrap = false)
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
                        Text("Fresh Batch Ready Now!", style = MaterialTheme.typography.titleMedium)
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

        // 1-Tap Repeat Last Served Order CTA
        val lastServedOrder = state.orders.firstOrNull { it.status == "SERVED" }
        if (lastServedOrder != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Repeat Last Order",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${lastServedOrder.vendorName} • ${formatRupees(lastServedOrder.paidPaise)}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onOpenVendor(lastServedOrder.vendorId, "PREORDER") },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("discover_repeat_last_order_button"),
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Order Again", maxLines = 1, softWrap = false)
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
                    title = "No Live Tapris in ${state.selectedPincode ?: activeZone.name} Yet",
                    subtitle = "Registered food counters and tapris in this Delhi NCR area will appear here with live menus, pincode tags, and Google Maps directions.",
                    actionLabel = "Refresh Zone",
                    onAction = onRefresh,
                )
            }
        } else {
            items(state.vendors, key = { it.id }) { vendor ->
                val distanceLabel = if (state.userLat != null && state.userLng != null && vendor.lat != 0.0 && vendor.lng != 0.0) {
                    formatDistanceLabel(calculateDistanceMeters(state.userLat, state.userLng, vendor.lat, vendor.lng))
                } else null

                TapriVendorCard(
                    vendor = vendor,
                    bannerUrl = vendor.bannerUrl(configuredBaseUrl),
                    distanceLabel = distanceLabel,
                    onDirections = { openTapriInGoogleMaps(context, vendor.lat, vendor.lng, vendor.name) },
                    onPreOrder = { onOpenVendor(vendor.id, "PREORDER") },
                    onWalkInPay = { onOpenVendor(vendor.id, "WALKIN_QR") },
                )
            }
        }
    }

    if (showQrScanner) {
        CustomerTapriQrScannerDialog(
            onDismiss = { showQrScanner = false },
            onTapriQrScanned = { vendorId ->
                showQrScanner = false
                onOpenVendor(vendorId, "WALKIN_QR")
            },
        )
    }
}

@Composable
private fun TapriVendorCard(
    vendor: TapriVendor,
    bannerUrl: String?,
    distanceLabel: String?,
    onDirections: () -> Unit,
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
            Box(modifier = Modifier.fillMaxWidth().height(138.dp)) {
                VendorBannerImage(
                    bannerUrl = bannerUrl,
                    contentDescription = vendor.name,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0x22000000), Color(0xBB2B1810)))),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!vendor.isOpen) {
                        Surface(color = Color(0xFFE65100), shape = CircleShape) {
                            Text(
                                text = "On Break",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    } else if (vendor.pincode.isNotBlank()) {
                        Surface(color = Color(0xDD2B1810), shape = CircleShape) {
                            Text(
                                text = "${vendor.pincode}${if (vendor.localityName.isNotBlank()) " • ${vendor.localityName}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                                maxLines = 1,
                                softWrap = false,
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
                        Text(vendor.name, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(vendor.specialty, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFDF7F0), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(color = Color(0xEE2B1810), shape = RoundedCornerShape(10.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFF6B95E), modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = if (vendor.ratingCount > 0) "${"%.1f".format(vendor.rating)} (${vendor.ratingCount})" else "${"%.1f".format(vendor.rating)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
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
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildString {
                            if (distanceLabel != null) append("$distanceLabel away • ")
                            append(vendor.address)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (vendor.isOpen) "${vendor.totalLiveStock} in stock" else "Paused",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (vendor.isOpen) MaterialTheme.colorScheme.tertiary else Color(0xFFE65100),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDirections,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("vendor_directions_${vendor.id}"),
                    ) {
                        Icon(Icons.Rounded.Directions, contentDescription = "Open in Google Maps", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Maps", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onWalkInPay,
                        enabled = vendor.isOpen,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Walk-In", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onPreOrder,
                        enabled = vendor.isOpen,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (vendor.isOpen) "Order" else "On Break",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerTapriMenuScreen(
    session: UserSessionProfile,
    vendor: TapriVendor,
    state: CustomerUiState,
    bootstrap: BootstrapConfig?,
    configuredBaseUrl: String,
    onBack: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onUpdateQty: (MenuItem, Int) -> Unit,
    onSelectOrderMode: (String) -> Unit,
    onToggleRedeemChahCoins: (Boolean) -> Unit,
    onPlaceOrder: (lat: Double?, lng: Double?) -> Unit,
) {
    val context = LocalContext.current
    var locationGranted by remember { mutableStateOf(false) }
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    val discountPreviewPaise = state.totalDiscountPreviewPaise
    val payablePaise = state.netPayablePaise
    val coinValuePaise = (bootstrap?.chahCoinValuePaise ?: state.chahCoinValuePaise).coerceAtLeast(10)
    val chahCoinsPreview = if (state.cartSubtotalPaise >= (bootstrap?.minOrderPaiseForPoints ?: 2500)) {
        ((state.cartSubtotalPaise * (bootstrap?.chahCoinsBps ?: 100)) / 10_000) / coinValuePaise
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
                Text(vendor.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${vendor.pincode.ifBlank { "Delhi NCR" }} • ${vendor.address}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { openTapriInGoogleMaps(context, vendor.lat, vendor.lng, vendor.name) },
                modifier = Modifier.testTag("menu_directions_button"),
            ) {
                Icon(Icons.Rounded.Directions, contentDescription = "Directions in Google Maps", tint = MaterialTheme.colorScheme.primary)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(MaterialTheme.shapes.large),
                ) {
                    VendorBannerImage(
                        bannerUrl = vendor.bannerUrl(configuredBaseUrl),
                        contentDescription = vendor.name,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB2B1810)))),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(color = MaterialTheme.colorScheme.tertiary, shape = CircleShape) {
                            Text(
                                text = "Hygiene ${vendor.hygieneScore}/100",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Surface(color = Color(0xEE2B1810), shape = CircleShape) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFF6B95E), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (vendor.ratingCount > 0) "${"%.1f".format(vendor.rating)} (${vendor.ratingCount} ratings)" else "${"%.1f".format(vendor.rating)} ★",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            if (!vendor.isOpen) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = Color(0xFFFFF3E0),
                        border = BorderStroke(1.dp, Color(0xFFE65100)),
                    ) {
                        Text(
                            text = "This Tapri counter is currently on a short break and not accepting new orders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFBF360C),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            if (!session.isDualVerified) {
                item {
                    DualVerificationBanner(
                        session = session,
                        onVerifyNow = {
                            onBack()
                            onNavigateToProfile()
                        },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.orderMode == "PREORDER",
                        onClick = { onSelectOrderMode("PREORDER") },
                        label = { Text("Pre-Order", maxLines = 1, softWrap = false) },
                        modifier = Modifier.weight(1f),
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
                        label = { Text("Walk-In QR", maxLines = 1, softWrap = false) },
                        modifier = Modifier.weight(1f),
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
                                if (item.description.isNotBlank()) {
                                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(formatRupees(item.pricePaise), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = if (item.stockQty > 0) "${item.stockQty} left" else "Sold out",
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

        // Sticky Direct Razorpay UPI Checkout Dock (0% MDR • Route Split • ChahPass • ChahCoins)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "Direct Razorpay UPI • 0% MDR • Auto-Refund Protected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        if (state.wallet.isChahPassActive && state.chahPassDiscountPaise > 0) {
                            Text(
                                text = "ChahPass 5% −${formatRupees(state.chahPassDiscountPaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        } else if (state.nonPassInstantDiscountPaise > 0) {
                            Text(
                                text = "Instant −${formatRupees(state.nonPassInstantDiscountPaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    if (state.wallet.chahCoinsBalance > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Redeem ChahCoins (${state.wallet.chahCoinsBalance} left • ${formatRupees(state.wallet.chahCoinsBalance * coinValuePaise)})",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = when {
                                        state.redeemChahCoins && state.chahCoinsRedeemableCount > 0 ->
                                            "Using ${state.chahCoinsRedeemableCount} coins (−${formatRupees(state.chahCoinsDiscountPaise)} • ${state.chahCoinsRedeemBalancePct}% of left balance)"
                                        state.redeemChahCoins && state.cartSubtotalPaise < 2500 ->
                                            "Add ₹${(2500 - state.cartSubtotalPaise + 99) / 100} more (min ₹25) to redeem ChahCoins"
                                        state.redeemChahCoins && state.wallet.chahCoinsBalance < 5 ->
                                            "Collect ≥ 5 coins to redeem 20% of balance (1 coin = ${formatRupees(coinValuePaise)})"
                                        else ->
                                            "1 ChahCoin = ${formatRupees(coinValuePaise)} • Redeem up to ${state.chahCoinsRedeemBalancePct}% of left balance"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.redeemChahCoins,
                                onCheckedChange = onToggleRedeemChahCoins,
                                modifier = Modifier.testTag("redeem_chahcoins_switch"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = buildString {
                                    if (discountPreviewPaise > 0) append("Saved ${formatRupees(discountPreviewPaise)} • ")
                                    append("Earn +$chahCoinsPreview ChahCoins")
                                },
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
                                    state.userLat ?: if (locationGranted) vendor.lat else null,
                                    state.userLng ?: if (locationGranted) vendor.lng else null,
                                )
                            },
                            enabled = !state.checkoutLoading && session.isDualVerified && vendor.isOpen,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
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
                                Text("Pay via UPI", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}
