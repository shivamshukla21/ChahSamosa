package com.chahsamosa.ui.vendor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import com.chahsamosa.domain.model.MenuItem
import com.chahsamosa.domain.model.MicroZone
import com.chahsamosa.domain.model.PincodeValidationInfo
import com.chahsamosa.domain.model.TapriVendor
import com.chahsamosa.domain.model.VendorKycInfo
import com.chahsamosa.ui.common.VendorBannerImage
import com.chahsamosa.ui.common.isValidDelhiNcrCoordinate
import com.chahsamosa.ui.common.openTapriInGoogleMaps
import com.chahsamosa.ui.common.parseGoogleMapsCoordinates
import com.chahsamosa.ui.theme.JetBrainsMonoFontFamily
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun defaultDelhiNcrZones(): List<MicroZone> = listOf(
    MicroZone("zone_delhi", "Delhi", "New Delhi", 28.6139, 77.2090, 25000, true, "All Delhi Tapris & Street Food"),
    MicroZone("zone_gurugram", "Gurugram", "Gurugram", 28.4595, 77.0266, 20000, true, "Cyber City, Golf Course & Sectors"),
    MicroZone("zone_noida", "Noida", "Noida", 28.5355, 77.3910, 20000, true, "Sector 18, 62, 63 & Expressways"),
    MicroZone("zone_greater_noida", "Greater Noida", "Greater Noida", 28.4744, 77.5040, 22000, true, "Knowledge Park, Pari Chowk & West"),
    MicroZone("zone_ghaziabad", "Ghaziabad", "Ghaziabad", 28.6692, 77.4538, 20000, true, "Indirapuram, Vaishali & Raj Nagar"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VendorTapriProfileForm(
    title: String,
    submitLabel: String,
    zones: List<MicroZone>,
    initialVendor: TapriVendor? = null,
    activeOrderCount: Int = 0,
    isMutating: Boolean,
    isDualVerified: Boolean,
    pincodeBusy: Boolean,
    pincodeValidation: PincodeValidationInfo?,
    pincodeError: String?,
    onValidatePincode: (pincode: String, zoneId: String) -> Unit,
    onClearPincodeValidation: () -> Unit,
    onSubmit: (
        name: String,
        specialty: String,
        address: String,
        zoneId: String,
        pincode: String,
        lat: Double,
        lng: Double,
        payoutVpa: String,
        isOpen: Boolean,
        isPureVeg: Boolean,
        acceptsPreorders: Boolean,
    ) -> Unit,
) {
    val locationLocked = initialVendor != null && activeOrderCount > 0
    val context = LocalContext.current
    val availableZones = zones.ifEmpty { defaultDelhiNcrZones() }

    var tapriName by rememberSaveable(initialVendor?.id) { mutableStateOf(initialVendor?.name.orEmpty()) }
    var specialty by rememberSaveable(initialVendor?.id) {
        mutableStateOf(initialVendor?.specialty?.ifBlank { "Fresh Street Food, Chai & Snacks" } ?: "Fresh Street Food, Chai & Snacks")
    }
    var address by rememberSaveable(initialVendor?.id) { mutableStateOf(initialVendor?.address.orEmpty()) }
    var payoutVpa by rememberSaveable(initialVendor?.id) { mutableStateOf(initialVendor?.payoutVpa.orEmpty()) }
    var selectedZoneId by rememberSaveable(initialVendor?.id) {
        mutableStateOf(initialVendor?.zoneId?.takeIf { z -> availableZones.any { it.id == z } } ?: availableZones.first().id)
    }
    var pincode by rememberSaveable(initialVendor?.id) { mutableStateOf(initialVendor?.pincode.orEmpty()) }
    var isOpen by rememberSaveable(initialVendor?.id) { mutableStateOf(initialVendor?.isOpen ?: true) }
    var isPureVegChoice by rememberSaveable(initialVendor?.id) { mutableStateOf(initialVendor?.isPureVeg) }
    var acceptsPreorders by rememberSaveable(initialVendor?.id) { mutableStateOf(initialVendor?.acceptsPreorders ?: true) }

    var lat by rememberSaveable(initialVendor?.id) {
        mutableStateOf(initialVendor?.lat?.takeIf { it != 0.0 })
    }
    var lng by rememberSaveable(initialVendor?.id) {
        mutableStateOf(initialVendor?.lng?.takeIf { it != 0.0 })
    }
    var mapsPasteInput by rememberSaveable(initialVendor?.id) { mutableStateOf("") }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var gpsLoading by remember { mutableStateOf(false) }

    @SuppressLint("MissingPermission")
    fun captureCurrentGps() {
        gpsLoading = true
        gpsStatus = "Fetching accurate GPS coordinates..."
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    lat = loc.latitude
                    lng = loc.longitude
                    gpsLoading = false
                    gpsStatus = if (isValidDelhiNcrCoordinate(loc.latitude, loc.longitude)) {
                        "GPS pinned inside Delhi NCR!"
                    } else {
                        "Captured (${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)}) — outside Delhi NCR Phase 1 bounds. Paste your Delhi NCR Google Maps link below if testing from outside NCR."
                    }
                } else {
                    client.lastLocation.addOnSuccessListener { last ->
                        gpsLoading = false
                        if (last != null) {
                            lat = last.latitude
                            lng = last.longitude
                            gpsStatus = if (isValidDelhiNcrCoordinate(last.latitude, last.longitude)) {
                                "GPS pinned inside Delhi NCR!"
                            } else {
                                "Captured last GPS outside Delhi NCR bounds. Paste a Delhi NCR Google Maps link or lat,lng below."
                            }
                        } else {
                            gpsStatus = "Could not get GPS fix. Turn on device Location or paste a Google Maps link below."
                        }
                    }.addOnFailureListener {
                        gpsLoading = false
                        gpsStatus = "GPS unavailable. Paste your Google Maps link or lat,lng below."
                    }
                }
            }
            .addOnFailureListener {
                gpsLoading = false
                gpsStatus = "GPS fetch failed. Paste your Google Maps link or lat,lng below."
            }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            captureCurrentGps()
        } else {
            gpsStatus = "Location permission denied. You can paste a Google Maps link or lat,lng coordinates below."
        }
    }

    val currentLat = lat
    val currentLng = lng
    val hasValidNcrCoords = currentLat != null && currentLng != null && isValidDelhiNcrCoordinate(currentLat, currentLng)
    val canSubmit = !isMutating &&
        isDualVerified &&
        tapriName.trim().length >= 3 &&
        address.trim().length >= 4 &&
        pincode.length == 6 &&
        payoutVpa.contains("@") &&
        isPureVegChoice != null &&
        hasValidNcrCoords

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(
                "Phase 1 live across 5 Delhi NCR zones. Map pin & valid NCR pincode are compulsory so customers can navigate straight to your counter via Google Maps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = tapriName,
                onValueChange = { tapriName = it },
                label = { Text("Tapri / Food Counter Name") },
                placeholder = { Text("e.g. Sharma Ji Chai, Chaat & Snacks") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("vendor_profile_name"),
            )

            OutlinedTextField(
                value = specialty,
                onValueChange = { specialty = it },
                label = { Text("What You Serve (Specialty)") },
                placeholder = { Text("e.g. Kulhad Chai, Samosa, Parathe, Chaat, Kachori...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("vendor_profile_specialty"),
            )

            if (locationLocked) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("vendor_location_locked_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Location locked",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Location Locked ($activeOrderCount active prepaid order(s)): Serve all active orders first before changing Address, Zone, Pincode, or GPS Pin so waiting customers can collect their order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                enabled = !locationLocked,
                label = { Text("Exact Counter Address / Landmark") },
                placeholder = { Text("e.g. Gate 2, Sector 62 Metro Pillar 45") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("vendor_profile_address"),
            )

            Text("1. Select Delhi NCR Zone", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                availableZones.forEach { zone ->
                    FilterChip(
                        selected = selectedZoneId == zone.id,
                        enabled = !locationLocked,
                        onClick = {
                            selectedZoneId = zone.id
                            onClearPincodeValidation()
                        },
                        label = { Text(zone.name) },
                        modifier = Modifier.testTag("vendor_zone_${zone.id}"),
                    )
                }
            }

            // 6-digit Pincode Micro-Division Lookup
            Text("2. Pincode Micro-Division (India Post Verified)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val validGreen = MaterialTheme.colorScheme.tertiary
                val validColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = validGreen,
                    unfocusedBorderColor = validGreen,
                    focusedLabelColor = validGreen,
                    unfocusedLabelColor = validGreen,
                )
                val isPinComplete = pincode.length == 6
                OutlinedTextField(
                    value = pincode,
                    onValueChange = {
                        pincode = it.filter(Char::isDigit).take(6)
                        onClearPincodeValidation()
                    },
                    enabled = !locationLocked,
                    label = { Text("6-Digit NCR Pincode", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = { Text("e.g. 201301") },
                    trailingIcon = if (isPinComplete) {
                        { Icon(Icons.Rounded.CheckCircle, contentDescription = "6 digits entered", tint = validGreen) }
                    } else null,
                    colors = if (isPinComplete) validColors else OutlinedTextFieldDefaults.colors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("vendor_profile_pincode"),
                )
                OutlinedButton(
                    onClick = { onValidatePincode(pincode, selectedZoneId) },
                    enabled = !locationLocked && !pincodeBusy && isPinComplete,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(54.dp).testTag("vendor_verify_pincode_button"),
                ) {
                    if (pincodeBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Verify", maxLines = 1, softWrap = false)
                    }
                }
            }
            pincodeValidation?.let { info ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${info.pincode} • ${info.localityName} (${info.zoneName})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (info.existingTapriCount > 0) {
                                "Existing micro-division with ${info.existingTapriCount} tapri(s) — your stall joins this pincode cleanly (no duplicate entry)."
                            } else {
                                "Verified via ${info.source}. You'll be the first tapri launching this pincode!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            pincodeError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            // Compulsory Map Location Pin
            Text("3. Compulsory Counter Map Pin (Google Maps)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) {
                            captureCurrentGps()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    },
                    enabled = !locationLocked && !gpsLoading,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("vendor_capture_gps_button"),
                ) {
                    if (gpsLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use My GPS", maxLines = 1, softWrap = false)
                    }
                }
                if (currentLat != null && currentLng != null) {
                    OutlinedButton(
                        onClick = { openTapriInGoogleMaps(context, currentLat, currentLng, tapriName.ifBlank { "My Tapri" }) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("vendor_preview_maps_button"),
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview", maxLines = 1, softWrap = false)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = mapsPasteInput,
                    onValueChange = { mapsPasteInput = it },
                    enabled = !locationLocked,
                    label = { Text("Google Maps Link / lat,lng", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = { Text("28.6279, 77.3649") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("vendor_maps_paste_input"),
                )
                OutlinedButton(
                    onClick = {
                        val parsed = parseGoogleMapsCoordinates(mapsPasteInput)
                        if (parsed != null) {
                            lat = parsed.first
                            lng = parsed.second
                            gpsStatus = if (isValidDelhiNcrCoordinate(parsed.first, parsed.second)) {
                                "Coordinates parsed inside Delhi NCR!"
                            } else {
                                "Parsed (${"%.5f".format(parsed.first)}, ${"%.5f".format(parsed.second)}) — must be within Delhi NCR Phase 1."
                            }
                        } else {
                            gpsStatus = "Could not extract lat,lng. Paste a full Google Maps URL or format like 28.6279, 77.3649."
                        }
                    },
                    enabled = !locationLocked && mapsPasteInput.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(54.dp).testTag("vendor_parse_maps_button"),
                ) {
                    Text("Set Pin", maxLines = 1, softWrap = false)
                }
            }

            if (currentLat != null && currentLng != null) {
                Text(
                    text = "Pinned GPS: ${"%.5f".format(currentLat)}, ${"%.5f".format(currentLng)} ${if (hasValidNcrCoords) "✓ Delhi NCR" else "✕ Outside NCR"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = if (hasValidNcrCoords) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                )
            } else {
                Text(
                    text = "Map location is required before publishing your counter.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            gpsStatus?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            OutlinedTextField(
                value = payoutVpa,
                onValueChange = { payoutVpa = it },
                label = { Text("EOD Settlement UPI ID (VPA)") },
                placeholder = { Text("e.g. sharmachai@okaxis") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("vendor_profile_vpa"),
            )

            // Mandatory Pure Veg Selection
            Text(
                text = "4. Pure Veg Counter? (Mandatory)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = isPureVegChoice == true,
                    onClick = { isPureVegChoice = true },
                    label = { Text("Pure Veg (Yes)", maxLines = 1, softWrap = false) },
                    modifier = Modifier.weight(1f).testTag("vendor_form_pure_veg_yes"),
                )
                FilterChip(
                    selected = isPureVegChoice == false,
                    onClick = { isPureVegChoice = false },
                    label = { Text("No (Veg + Non-Veg/Egg)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f).testTag("vendor_form_pure_veg_no"),
                )
            }
            if (isPureVegChoice == null) {
                Text(
                    text = "Required: choose Yes or No before launching or accepting orders.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Order Preference Toggle (Both or Walk-In Only — never Pre-Order Only)
            Text(
                text = "5. Order Preference",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = acceptsPreorders,
                    onClick = { acceptsPreorders = true },
                    label = { Text("Walk-In + Pre-Order", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f).testTag("vendor_form_mode_both"),
                )
                FilterChip(
                    selected = !acceptsPreorders,
                    onClick = { acceptsPreorders = false },
                    label = { Text("Walk-In Only", maxLines = 1, softWrap = false) },
                    modifier = Modifier.weight(1f).testTag("vendor_form_mode_walkin"),
                )
            }

            if (initialVendor != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Counter Open for Orders", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (isOpen) "Visible to nearby customers right now" else "Temporarily paused / closed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isOpen,
                        onCheckedChange = { isOpen = it },
                        modifier = Modifier.testTag("vendor_is_open_switch"),
                    )
                }
            }

            if (!isDualVerified) {
                Text(
                    text = "Verify both Mobile SMS OTP and Email OTP above before saving your Tapri profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                )
            }

            Button(
                onClick = {
                    val pureVeg = isPureVegChoice
                    if (currentLat != null && currentLng != null && pureVeg != null) {
                        onSubmit(
                            tapriName,
                            specialty,
                            address,
                            selectedZoneId,
                            pincode,
                            currentLat,
                            currentLng,
                            payoutVpa,
                            isOpen,
                            pureVeg,
                            acceptsPreorders,
                        )
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("vendor_profile_submit"),
            ) {
                if (isMutating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(submitLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun VendorEditProfileDialog(
    vendor: TapriVendor,
    zones: List<MicroZone>,
    activeOrderCount: Int = 0,
    isMutating: Boolean,
    isDualVerified: Boolean,
    pincodeBusy: Boolean,
    pincodeValidation: PincodeValidationInfo?,
    pincodeError: String?,
    onValidatePincode: (pincode: String, zoneId: String) -> Unit,
    onClearPincodeValidation: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        specialty: String,
        address: String,
        zoneId: String,
        pincode: String,
        lat: Double,
        lng: Double,
        payoutVpa: String,
        isOpen: Boolean,
        isPureVeg: Boolean,
        acceptsPreorders: Boolean,
    ) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Edit Tapri Profile & Map Pin", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close edit dialog")
                    }
                }
                VendorTapriProfileForm(
                    title = "Update Counter Details",
                    submitLabel = "Save Tapri Changes",
                    zones = zones,
                    initialVendor = vendor,
                    activeOrderCount = activeOrderCount,
                    isMutating = isMutating,
                    isDualVerified = isDualVerified,
                    pincodeBusy = pincodeBusy,
                    pincodeValidation = pincodeValidation,
                    pincodeError = pincodeError,
                    onValidatePincode = onValidatePincode,
                    onClearPincodeValidation = onClearPincodeValidation,
                    onSubmit = onSave,
                )
            }
        }
    }
}

@Composable
fun VendorAutomatedKycCard(
    kyc: VendorKycInfo,
    initialRazorpayAccountId: String?,
    isBusy: Boolean,
    aadhaarOtpSent: Boolean,
    message: String?,
    error: String?,
    onVerifyPan: (pan: String, legalName: String) -> Unit,
    onSendAadhaarOtp: (aadhaar: String) -> Unit,
    onVerifyAadhaarOtp: (otp: String) -> Unit,
    onSavePayout: (vpa: String, ifsc: String?, accountNumber: String?, fssai: String?, razorpayAccountId: String?) -> Unit,
) {
    var legalName by rememberSaveable(kyc.vendorId) {
        mutableStateOf(kyc.legalName.takeIf { it.isNotBlank() } ?: kyc.panHolderName.orEmpty())
    }
    var panInput by rememberSaveable(kyc.vendorId) { mutableStateOf("") }
    var aadhaarInput by rememberSaveable(kyc.vendorId) { mutableStateOf("") }
    var aadhaarOtp by rememberSaveable(kyc.vendorId) { mutableStateOf("") }
    var vpaInput by rememberSaveable(kyc.vendorId) { mutableStateOf(kyc.payoutVpa) }
    var ifscInput by rememberSaveable(kyc.vendorId) { mutableStateOf(kyc.bankIfsc.orEmpty()) }
    var accountInput by rememberSaveable(kyc.vendorId) { mutableStateOf("") }
    var fssaiInput by rememberSaveable(kyc.vendorId) { mutableStateOf(kyc.fssaiNumber.orEmpty()) }
    var rzpRouteAccountInput by rememberSaveable(kyc.vendorId) { mutableStateOf(initialRazorpayAccountId.orEmpty()) }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("vendor_automated_kyc_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (kyc.isVerified) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (kyc.isVerified) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (kyc.isVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text("Automated System e-KYC", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Zero manual review • Instant PAN + Aadhaar OTP",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (kyc.isVerified) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = kyc.kycStatus,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (kyc.isVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = if (kyc.isVerified) {
                    "e-KYC Complete! Your nightly 11:30 PM IST EOD settlements release automatically to your verified VPA."
                } else {
                    "Your live earnings are safely tracked even while e-KYC is pending, and payouts are held until PAN + Aadhaar OTP are both verified."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()

            // Step 1: PAN Verification
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (kyc.panVerified) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = if (kyc.panVerified) {
                        val holder = kyc.panHolderName?.takeIf { it.isNotBlank() } ?: kyc.legalName.orEmpty()
                        "Step 1: PAN Verified (${kyc.panMasked.orEmpty()} • $holder)"
                    } else {
                        "Step 1: Instant PAN Verification"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (kyc.panVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                )
            }
            val kycValidGreen = MaterialTheme.colorScheme.tertiary
            val kycValidColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = kycValidGreen,
                unfocusedBorderColor = kycValidGreen,
                focusedLabelColor = kycValidGreen,
                unfocusedLabelColor = kycValidGreen,
            )
            val kycDefaultColors = OutlinedTextFieldDefaults.colors()

            if (!kyc.panVerified) {
                val isPanComplete = panInput.length == 10
                OutlinedTextField(
                    value = legalName,
                    onValueChange = { legalName = it },
                    label = { Text("Full Legal Name (as on PAN)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("kyc_legal_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = panInput,
                        onValueChange = { panInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(10) },
                        label = { Text("10-Char PAN", maxLines = 1) },
                        placeholder = { Text("ABCDE1234F") },
                        trailingIcon = if (isPanComplete) {
                            { Icon(Icons.Rounded.CheckCircle, contentDescription = "10 characters entered", tint = kycValidGreen) }
                        } else null,
                        colors = if (isPanComplete) kycValidColors else kycDefaultColors,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1f).testTag("kyc_pan_input"),
                    )
                    Button(
                        onClick = { onVerifyPan(panInput, legalName) },
                        enabled = !isBusy && isPanComplete && legalName.trim().length >= 3,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(54.dp).testTag("kyc_verify_pan_button"),
                    ) {
                        Text("Verify", maxLines = 1, softWrap = false)
                    }
                }
            }

            HorizontalDivider()

            // Step 2: Aadhaar OTP Verification (UIDAI Masked Only)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (kyc.aadhaarVerified) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = if (kyc.aadhaarVerified) {
                        "Step 2: Aadhaar Verified (${kyc.aadhaarMasked.orEmpty()})"
                    } else {
                        "Step 2: Automated Aadhaar OTP e-KYC"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (kyc.aadhaarVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                )
            }
            if (!kyc.aadhaarVerified) {
                val isAadhaarComplete = aadhaarInput.length == 12
                val isAadhaarOtpComplete = aadhaarOtp.length == 6
                Text(
                    text = "UIDAI Privacy Guarantee: Your 12-digit Aadhaar is sent securely to the verification gateway for OTP check only and is NEVER stored in our database (masked last-4 only).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = aadhaarInput,
                        onValueChange = { aadhaarInput = it.filter(Char::isDigit).take(12) },
                        label = { Text("12-Digit Aadhaar", maxLines = 1) },
                        trailingIcon = if (isAadhaarComplete) {
                            { Icon(Icons.Rounded.CheckCircle, contentDescription = "12 digits entered", tint = kycValidGreen) }
                        } else null,
                        colors = if (isAadhaarComplete) kycValidColors else kycDefaultColors,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("kyc_aadhaar_input"),
                    )
                    OutlinedButton(
                        onClick = { onSendAadhaarOtp(aadhaarInput) },
                        enabled = !isBusy && isAadhaarComplete,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(54.dp).testTag("kyc_send_aadhaar_otp_button"),
                    ) {
                        Text(if (aadhaarOtpSent) "Resend" else "Send OTP", maxLines = 1, softWrap = false)
                    }
                }
                if (aadhaarOtpSent) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = aadhaarOtp,
                            onValueChange = { aadhaarOtp = it.filter(Char::isDigit).take(6) },
                            label = { Text("6-Digit UIDAI OTP", maxLines = 1) },
                            trailingIcon = if (isAadhaarOtpComplete) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = "6 digits entered", tint = kycValidGreen) }
                            } else null,
                            colors = if (isAadhaarOtpComplete) kycValidColors else kycDefaultColors,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("kyc_aadhaar_otp_input"),
                        )
                        Button(
                            onClick = {
                                onVerifyAadhaarOtp(aadhaarOtp)
                                aadhaarInput = ""
                                aadhaarOtp = ""
                            },
                            enabled = !isBusy && isAadhaarOtpComplete,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(54.dp).testTag("kyc_verify_aadhaar_otp_button"),
                        ) {
                            Text("Confirm", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            HorizontalDivider()

            // Step 3: Payout VPA, Optional Bank IFSC / Account / FSSAI
            Text("Step 3: EOD Payout & Compliance Details", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = vpaInput,
                onValueChange = { vpaInput = it.trim() },
                label = { Text("Settlement UPI VPA") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("kyc_vpa_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ifscInput,
                    onValueChange = { ifscInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(11) },
                    label = { Text("IFSC (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = accountInput,
                    onValueChange = { accountInput = it.filter(Char::isDigit).take(18) },
                    label = { Text(if (!kyc.bankAccountLast4.isNullOrBlank()) "A/C ****${kyc.bankAccountLast4}" else "Bank A/C (opt.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = fssaiInput,
                onValueChange = { fssaiInput = it.filter(Char::isDigit).take(14) },
                label = { Text("14-Digit FSSAI Reg. No. (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = rzpRouteAccountInput,
                onValueChange = { rzpRouteAccountInput = it.trim() },
                label = { Text("Razorpay Route Linked Account ID (optional)") },
                placeholder = { Text("e.g. acc_N1234567890abc") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("kyc_razorpay_account_input"),
            )
            OutlinedButton(
                onClick = { onSavePayout(vpaInput, ifscInput, accountInput, fssaiInput, rzpRouteAccountInput) },
                enabled = !isBusy && vpaInput.contains("@"),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("kyc_save_payout_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Save Settlement Details", maxLines = 1, softWrap = false)
                }
            }

            message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Medium)
            }
            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun VendorFoodBannerCard(
    bannerUrl: String?,
    vendorName: String,
    isUploading: Boolean,
    onUploadBanner: (mimeType: String, imageBase64: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val encoded = withContext(Dispatchers.IO) {
                compressBannerImageToBase64(context, uri)
            }
            if (encoded != null) {
                onUploadBanner("image/jpeg", encoded)
            } else {
                Toast.makeText(context, "Could not read selected image. Please try another photo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vendor_food_banner_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Tapri Food Banner Photo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Showcase your steaming chai, samosas, chaat, or counter! Customers see this banner on the Discover feed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(MaterialTheme.shapes.medium),
            ) {
                VendorBannerImage(
                    bannerUrl = bannerUrl,
                    contentDescription = "$vendorName food banner",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Button(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                enabled = !isUploading,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("vendor_upload_banner_button"),
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (bannerUrl.isNullOrBlank()) "Upload Food Banner" else "Change Food Banner",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private fun compressBannerImageToBase64(context: Context, uri: Uri): String? = runCatching {
    val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
    } ?: return null

    val maxDim = 800
    val scaled = if (rawBitmap.width > maxDim || rawBitmap.height > maxDim) {
        val ratio = minOf(maxDim.toFloat() / rawBitmap.width, maxDim.toFloat() / rawBitmap.height)
        val newW = (rawBitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
        rawBitmap.scale(newW, newH, filter = true)
    } else {
        rawBitmap
    }

    var quality = 78
    var bytes: ByteArray
    do {
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        bytes = out.toByteArray()
        quality -= 12
    } while (bytes.size > 180_000 && quality >= 36)

    if (scaled !== rawBitmap) scaled.recycle()
    rawBitmap.recycle()

    Base64.encodeToString(bytes, Base64.NO_WRAP)
}.getOrNull()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuItemEditorDialog(
    initialItem: MenuItem? = null,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        desc: String,
        priceRupees: Int,
        stockQty: Int,
        defaultDailyQty: Int,
        isCombo: Boolean,
        isAutoStock: Boolean,
    ) -> Unit,
) {
    var name by remember(initialItem?.id) { mutableStateOf(initialItem?.name.orEmpty()) }
    var description by remember(initialItem?.id) { mutableStateOf(initialItem?.description.orEmpty()) }
    var priceText by remember(initialItem?.id) {
        mutableStateOf(initialItem?.let { (it.pricePaise / 100).toString() } ?: "25")
    }
    var stockText by remember(initialItem?.id) {
        mutableStateOf(initialItem?.stockQty?.toString() ?: "30")
    }
    var defaultDailyText by remember(initialItem?.id) {
        mutableStateOf(initialItem?.defaultDailyQty?.toString() ?: initialItem?.stockQty?.coerceAtLeast(1)?.toString() ?: "30")
    }
    var category by remember(initialItem?.id) { mutableStateOf(initialItem?.category ?: "Kulhad Chai") }
    var isCombo by remember(initialItem?.id) { mutableStateOf(initialItem?.isCombo ?: false) }
    var isAutoStock by remember(initialItem?.id) { mutableStateOf(initialItem?.isAutoStock ?: false) }

    val categories = listOf("Kulhad Chai", "Hot Samosa", "Snacks", "Combos", "Other")
    val priceRupees = priceText.toIntOrNull() ?: 0
    val stockQty = stockText.toIntOrNull() ?: 0
    val defaultDailyQty = (defaultDailyText.toIntOrNull() ?: stockQty).coerceAtLeast(1)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialItem == null) "Save to Daily Master Menu" else "Edit Menu Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    placeholder = { Text("e.g. Kulhad Chai, Kachori, Chaat, Paratha...") },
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
                        onValueChange = { priceText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Price (₹)", maxLines = 1) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = if (isAutoStock) "Auto" else stockText,
                        onValueChange = { if (!isAutoStock) stockText = it.filter(Char::isDigit).take(4) },
                        enabled = !isAutoStock,
                        label = { Text("Today Qty", maxLines = 1) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto (Always Available)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Made fresh continuously — no stock count deduction",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isAutoStock,
                        onCheckedChange = { isAutoStock = it },
                        modifier = Modifier.testTag("menu_item_auto_stock_switch"),
                    )
                }
                if (!isAutoStock) {
                    OutlinedTextField(
                        value = defaultDailyText,
                        onValueChange = { defaultDailyText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Saved Daily Default Qty (for 1-Tap Open All)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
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
                onClick = { onSave(name, category, description, priceRupees, stockQty, defaultDailyQty, isCombo, isAutoStock) },
                enabled = name.trim().length >= 2 && priceRupees in 5..1000,
            ) { Text(if (initialItem == null) "Save Item" else "Save Changes", maxLines = 1, softWrap = false) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", maxLines = 1, softWrap = false) }
        },
    )
}
