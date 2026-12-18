package com.chahsamosa.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.chahsamosa.R
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.BootstrapConfig
import com.chahsamosa.domain.model.MenuItem
import com.chahsamosa.domain.model.OrderToken
import com.chahsamosa.domain.model.TapriVendor
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.domain.model.formatRupees
import com.chahsamosa.ui.common.BackendStatusBanner
import com.chahsamosa.ui.common.ChahFoodFirstLoadAnimation
import com.chahsamosa.ui.common.ChahPullToRefreshBox
import com.chahsamosa.ui.common.CustomerTapriQrScannerDialog
import com.chahsamosa.ui.common.DualVerificationBanner
import com.chahsamosa.ui.common.EmptyStateCard
import com.chahsamosa.ui.common.LivePulseDot
import com.chahsamosa.ui.common.ProblemErrorCard
import com.chahsamosa.ui.common.PureVegBadge
import com.chahsamosa.ui.common.RotatingRefreshIconButton
import com.chahsamosa.ui.common.VendorBannerImage
import com.chahsamosa.ui.common.WorkspaceSwitcherChip
import com.chahsamosa.ui.common.calculateDistanceMeters
import com.chahsamosa.ui.common.formatDistanceLabel
import com.chahsamosa.ui.common.openTapriInGoogleMaps
import com.chahsamosa.ui.theme.CurrencyMonoStyle
import com.chahsamosa.ui.vendor.defaultDelhiNcrZones
import com.chahsamosa.ui.viewmodel.CustomerUiState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDiscoverScreen(
    session: UserSessionProfile,
    selectedZoneId: String,
    bootstrap: BootstrapConfig?,
    state: CustomerUiState,
    isBackendConfigured: Boolean,
    configuredBaseUrl: String,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    onSelectZone: (String) -> Unit,
    onSelectPincode: (String?) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTogglePureVeg: () -> Unit,
    onToggleNearest: () -> Unit,
    onUpdateCustomerLocation: (lat: Double, lng: Double) -> Unit,
    onOpenVendor: (vendorId: String, mode: String) -> Unit,
    onScanRegisteredVendorQr: (vendorId: String) -> Unit,
    onRepeatOrder: (OrderToken) -> Unit,
    onNavigateToProfile: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchWorkspace: (AppRole) -> Unit,
) {
    val context = LocalContext.current
    val zones = bootstrap?.zones?.takeIf { it.isNotEmpty() } ?: defaultDelhiNcrZones()
    val activeZone = zones.firstOrNull { it.id == selectedZoneId } ?: zones.first()
    val categories = bootstrap?.categories ?: listOf("All", "Combos", "Kulhad Chai", "Hot Samosa", "Snacks", "Other")
    var showQrScanner by remember { mutableStateOf(false) }

    val visibleVendors = remember(state.vendors, state.pureVegOnly, state.sortByNearest, state.userLat, state.userLng) {
        val filtered = if (state.pureVegOnly) state.vendors.filter { it.isPureVeg == true } else state.vendors
        if (state.sortByNearest && state.userLat != null && state.userLng != null) {
            filtered.sortedBy { v ->
                if (v.lat == 0.0 && v.lng == 0.0) Int.MAX_VALUE
                else calculateDistanceMeters(state.userLat, state.userLng, v.lat, v.lng)
            }
        } else {
            filtered
        }
    }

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

    ChahPullToRefreshBox(
        isRefreshing = state.isPullRefreshingDiscovery,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "discover_pull_food_anim") {
                androidx.compose.animation.AnimatedVisibility(visible = state.isPullRefreshingDiscovery) {
                    ChahFoodFirstLoadAnimation(
                        title = "Syncing Fresh Tapris",
                        subtitle = "Fetching live menus, stock & fresh batches",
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
                    RotatingRefreshIconButton(
                        isRefreshing = state.isLoadingDiscovery || state.isPullRefreshingDiscovery,
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        modifier = Modifier.testTag("discover_refresh_button"),
                    )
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

        // Global Food Item Search Bar across nearby tapris
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Search chai, samosa, maggi...",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search food items") },
                trailingIcon = {
                    when {
                        state.isSearching -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        state.searchQuery.isNotEmpty() -> IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_food_search_input"),
            )
        }

        if (state.searchQuery.isNotBlank()) {
            if (!state.isSearching && state.searchResults.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Matches for \"${state.searchQuery}\"",
                        subtitle = "Try searching another snack, chai, or switch Pure Veg filter.",
                    )
                }
            } else {
                items(state.searchResults, key = { "sr_${it.itemId}" }) { hit ->
                    val hitDist = if (state.userLat != null && state.userLng != null && hit.lat != 0.0 && hit.lng != 0.0) {
                        formatDistanceLabel(calculateDistanceMeters(state.userLat, state.userLng, hit.lat, hit.lng))
                    } else null
                    Card(
                        onClick = {
                            if (hit.isOpen) {
                                onOpenVendor(hit.vendorId, if (hit.acceptsPreorders) "PREORDER" else "WALKIN_QR")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_result_${hit.itemId}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = hit.itemName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (hit.isPureVeg == true) {
                                        PureVegBadge()
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(hit.vendorName)
                                        if (hitDist != null) append(" • $hitDist")
                                        if (!hit.isOpen) append(" • Closed")
                                        else if (!hit.acceptsPreorders) append(" • Walk-In Only")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatRupees(hit.pricePaise),
                                    style = CurrencyMonoStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = if (!hit.isOpen) "Closed" else "Open →",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!hit.isOpen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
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
                                        text = if (alert.batchQty > 0) {
                                            "${alert.batchQty} HOT LEFT • ${alert.vendorName}"
                                        } else {
                                            "FRESH BATCH • ${alert.vendorName}"
                                        },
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
                            val itemPreview = lastServedOrder.items.take(2).joinToString(", ") { "${it.qty}× ${it.itemName}" }
                            Text(
                                text = if (itemPreview.isNotBlank()) "${lastServedOrder.vendorName} • $itemPreview (Live pricing)" else "${lastServedOrder.vendorName} • Live menu pricing",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onRepeatOrder(lastServedOrder) },
                            enabled = state.reorderingOrderId == null,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("discover_repeat_last_order_button"),
                        ) {
                            if (state.reorderingOrderId == lastServedOrder.id) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Order Again", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // Pure Veg + Nearest + Dynamic Category Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.pureVegOnly,
                        onClick = onTogglePureVeg,
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Eco,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color(0xFF1B7A3E),
                            )
                        },
                        label = {
                            Text(
                                text = if (state.pureVegOnly) "Pure Veg (${visibleVendors.size})" else "Pure Veg",
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFE8F5E9),
                            selectedLabelColor = Color(0xFF1B7A3E),
                        ),
                        modifier = Modifier.testTag("filter_chip_pure_veg"),
                    )
                }
                item {
                    FilterChip(
                        selected = state.sortByNearest,
                        onClick = {
                            if (state.userLat == null) {
                                val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (hasFine || hasCoarse) captureCustomerGps()
                                else gpsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            } else {
                                onToggleNearest()
                            }
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Nearest") },
                        modifier = Modifier.testTag("filter_chip_nearest"),
                    )
                }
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

        if (state.isLoadingDiscovery && visibleVendors.isEmpty()) {
            item(key = "discover_first_load_food_anim") {
                ChahFoodFirstLoadAnimation(
                    title = "Spotting Fresh Tapris Nearby",
                    subtitle = "Fetching live menus, stock & hygiene scores",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (visibleVendors.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (state.pureVegOnly) "No Pure Veg Tapris Here Yet" else "No Live Tapris in ${state.selectedPincode ?: activeZone.name} Yet",
                    subtitle = if (state.pureVegOnly) "Turn off the Pure Veg filter to see all registered tapris in this area." else "Registered food counters and tapris in this Delhi NCR area will appear here with live menus, pincode tags, and Google Maps directions.",
                    actionLabel = if (state.pureVegOnly) "Show All Tapris" else "Refresh Zone",
                    onAction = if (state.pureVegOnly) onTogglePureVeg else onRefresh,
                )
            }
        } else {
            items(visibleVendors, key = { it.id }) { vendor ->
                val distanceLabel = if (state.userLat != null && state.userLng != null && vendor.lat != 0.0 && vendor.lng != 0.0) {
                    formatDistanceLabel(calculateDistanceMeters(state.userLat, state.userLng, vendor.lat, vendor.lng))
                } else null

                TapriVendorCard(
                    vendor = vendor,
                    bannerUrl = vendor.bannerUrl(configuredBaseUrl),
                    distanceLabel = distanceLabel,
                    modifier = Modifier.animateItem(),
                    onDirections = { openTapriInGoogleMaps(context, vendor.lat, vendor.lng, vendor.name) },
                    onPreOrder = { onOpenVendor(vendor.id, "PREORDER") },
                    onWalkInPay = { onOpenVendor(vendor.id, "WALKIN_QR") },
                )
            }
        }
        }
    }

    if (showQrScanner) {
        CustomerTapriQrScannerDialog(
            onDismiss = { showQrScanner = false },
            onTapriQrScanned = { vendorId ->
                showQrScanner = false
                onScanRegisteredVendorQr(vendorId)
            },
        )
    }
}

@Composable
private fun TapriVendorCard(
    vendor: TapriVendor,
    bannerUrl: String?,
    distanceLabel: String?,
    modifier: Modifier = Modifier,
    onDirections: () -> Unit,
    onPreOrder: () -> Unit,
    onWalkInPay: () -> Unit,
) {
    Card(
        modifier = modifier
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
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!vendor.isOpen) {
                        Surface(color = Color(0xFF616161), shape = CircleShape) {
                            Text(
                                text = "Closed",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    } else if (vendor.pincode.isNotBlank()) {
                        Surface(
                            color = Color(0xDD2B1810),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Text(
                                text = "${vendor.pincode}${if (vendor.localityName.isNotBlank()) " • ${vendor.localityName}" else ""}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Surface(color = MaterialTheme.colorScheme.tertiary, shape = CircleShape) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                            Text(
                                text = "Hyg ${vendor.hygieneScore}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    if (vendor.isPureVeg == true) {
                        PureVegBadge()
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val hasDefinedStock = vendor.totalLiveStock > 0
                        val hasAutoStockOnly = !hasDefinedStock && vendor.autoStockCount > 0
                        if (vendor.isOpen && (hasDefinedStock || hasAutoStockOnly)) {
                            LivePulseDot(color = MaterialTheme.colorScheme.tertiary, size = 6.dp)
                        }
                        Text(
                            text = when {
                                !vendor.isOpen -> "Closed"
                                hasDefinedStock -> "${vendor.totalLiveStock} in stock"
                                hasAutoStockOnly -> "Available Now"
                                else -> "Not Available"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                !vendor.isOpen || (!hasDefinedStock && !hasAutoStockOnly) -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.tertiary
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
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
                        Text(
                            text = if (vendor.isOpen) "Walk-In" else "Closed",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onPreOrder,
                        enabled = vendor.isOpen && vendor.acceptsPreorders,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1.25f).height(48.dp),
                    ) {
                        if (vendor.isOpen && vendor.acceptsPreorders) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = when {
                                !vendor.isOpen -> "Closed"
                                !vendor.acceptsPreorders -> "Only accepting walk-in orders"
                                else -> "Pre-Order"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    onSelectPickupSlot: (Int) -> Unit,
    onToggleRedeemChahCoins: (Boolean) -> Unit,
    onPlaceOrder: (lat: Double?, lng: Double?) -> Unit,
    onRefreshMenu: () -> Unit = {},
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
    val chahCoinsPreview = state.chahCoinsEarnPreview
    val samratPtsPreview = state.chahSamratPointsPreview
    val availableMenuItems = remember(state.menuItems) {
        state.menuItems.filter { it.isAvailable && it.isAvailableToday && (it.isAutoStock || it.stockQty > 0) }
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
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("menu_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = vendor.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (vendor.isPureVeg == true) PureVegBadge()
                }
                Text(
                    "${vendor.pincode.ifBlank { "Delhi NCR" }} • ${vendor.address}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RotatingRefreshIconButton(
                isRefreshing = state.menuLoading,
                onClick = onRefreshMenu,
                contentDescription = stringResource(R.string.cd_refresh),
                modifier = Modifier.testTag("menu_refresh_button"),
            )
            IconButton(
                onClick = { openTapriInGoogleMaps(context, vendor.lat, vendor.lng, vendor.name) },
                modifier = Modifier.testTag("menu_directions_button"),
            ) {
                Icon(Icons.Rounded.Directions, contentDescription = "Directions in Google Maps", tint = MaterialTheme.colorScheme.primary)
            }
        }

        ChahPullToRefreshBox(
            isRefreshing = state.menuLoading && state.menuItems.isNotEmpty(),
            onRefresh = onRefreshMenu,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "menu_pull_food_anim") {
                    androidx.compose.animation.AnimatedVisibility(visible = state.menuLoading && state.menuItems.isNotEmpty()) {
                        ChahFoodFirstLoadAnimation(
                            title = "Refreshing Live Menu",
                            subtitle = "Checking live stock & item availability",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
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
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = "Closed — This Tapri counter is not accepting orders right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            // Clear Differentiation: Walk-In QR Express Counter vs Pre-Order Pickup Slot
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                            leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Walk-In Express", maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f).testTag("mode_walkin_chip"),
                        )
                        FilterChip(
                            selected = state.orderMode == "PREORDER" && vendor.acceptsPreorders,
                            enabled = vendor.acceptsPreorders,
                            onClick = { onSelectOrderMode("PREORDER") },
                            leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = {
                                Text(
                                    text = if (vendor.acceptsPreorders) "Pre-Order Slot" else "Walk-In Only",
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("mode_preorder_chip"),
                        )
                    }

                    if (!vendor.acceptsPreorders) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "This tapri is currently only accepting walk-in orders at the counter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    } else if (state.orderMode == "PREORDER") {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Pickup Ahead Slot • Skip Counter Queue",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(5, 10, 15, 30).forEach { mins ->
                                        FilterChip(
                                            selected = state.pickupSlotMinutes == mins,
                                            onClick = { onSelectPickupSlot(mins) },
                                            label = { Text("In ${mins}m", maxLines = 1, softWrap = false) },
                                            modifier = Modifier.testTag("pickup_slot_$mins"),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Express Counter • Standing at tapri? Pay via UPI & collect instant token immediately.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            if (state.menuLoading && state.menuItems.isEmpty()) {
                item(key = "menu_first_load_food_anim") {
                    ChahFoodFirstLoadAnimation(
                        title = "Heating Up the Menu",
                        subtitle = "Fetching live stock & ChahPass offers",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (!vendor.isOpen || state.menuItems.isEmpty() || availableMenuItems.isEmpty()) {
                // Never show blank screen when all stocks are closed / 0!
                item {
                    EmptyStateCard(
                        title = "Not Available",
                        subtitle = if (!vendor.isOpen) {
                            "${vendor.name} is currently closed. Check back when the counter reopens."
                        } else {
                            "All menu items at ${vendor.name} are currently out of stock or unavailable right now."
                        },
                        actionLabel = "Back to Discover",
                        onAction = onBack,
                    )
                }
            } else {
                items(state.menuItems, key = { it.id }) { item ->
                    val qty = state.cart[item.id]?.quantity ?: 0
                    val maxAllowed = if (item.isAutoStock) 25 else item.stockQty
                    val canOrderItem = vendor.isOpen && item.isAvailable && item.isAvailableToday && (item.isAutoStock || item.stockQty > 0)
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
                                        text = when {
                                            !item.isAvailableToday -> "Unavailable today"
                                            item.isAutoStock -> "Available now"
                                            item.stockQty > 0 -> "${item.stockQty} left"
                                            else -> "Not Available"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (canOrderItem) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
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
                                AnimatedContent(
                                    targetState = qty,
                                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(100)) },
                                    label = "cart_qty_anim",
                                ) { count ->
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onUpdateQty(item, 1) },
                                    enabled = canOrderItem && qty < maxAllowed,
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
        }

        // Sticky Direct Razorpay UPI Checkout Dock (smooth slide-up entrance when items added)
        AnimatedVisibility(
            visible = state.cartItemCount > 0,
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(220)) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(180)) + fadeOut(tween(150)),
        ) {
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
                                text = "ChahPass ${state.chahPassDiscountBps / 100}% −${formatRupees(state.chahPassDiscountPaise)}",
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
                                    if (chahCoinsPreview > 0) {
                                        append("Earn +$chahCoinsPreview ChahCoin${if (chahCoinsPreview > 1) "s" else ""} (${formatRupees(chahCoinsPreview * coinValuePaise)})")
                                    } else {
                                        append("Earn +$samratPtsPreview ChahSamrat pts")
                                    }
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
