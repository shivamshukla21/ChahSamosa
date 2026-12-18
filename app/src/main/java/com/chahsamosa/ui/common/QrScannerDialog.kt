package com.chahsamosa.ui.common

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/**
 * Customer-only live CameraX + ML Kit QR scanner to scan a Tapri Counter QR (`CHAH_TAPRI:<vendorId>`).
 */
@Composable
fun CustomerTapriQrScannerDialog(
    onDismiss: () -> Unit,
    onTapriQrScanned: (vendorId: String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var scanHint by remember { mutableStateOf("Point at any ChahSamosa Tapri Counter QR") }
    var handledScan by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("customer_qr_scanner_dialog"),
            color = Color.Black,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasCameraPermission) {
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    val scanner = remember {
                        BarcodeScanning.getClient(
                            BarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .build(),
                        )
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching { scanner.close() }
                            runCatching { executor.shutdown() }
                        }
                    }

                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener(
                                {
                                    val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull()
                                        ?: return@addListener
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analysis.setAnalyzer(executor) { imageProxy ->
                                        processQrImageProxy(
                                            imageProxy = imageProxy,
                                            scanner = scanner,
                                            onRawValue = { raw ->
                                                if (handledScan) return@processQrImageProxy
                                                val parsedVendorId = parseTapriQrVendorId(raw)
                                                if (parsedVendorId != null) {
                                                    handledScan = true
                                                    onTapriQrScanned(parsedVendorId)
                                                } else {
                                                    scanHint = "Not a ChahSamosa Tapri QR. Scan the counter QR board."
                                                }
                                            },
                                        )
                                    }
                                    runCatching {
                                        cameraProvider.unbindAll()
                                        boundCamera = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis,
                                        )
                                    }
                                },
                                ContextCompat.getMainExecutor(ctx),
                            )
                            previewView
                        },
                    )

                    // Scanner frame overlay
                    Box(
                        modifier = Modifier
                            .size(250.dp)
                            .align(Alignment.Center),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
                        ) {}
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Camera permission needed",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = "Camera Permission Needed",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Allow camera access to scan Tapri Counter QRs and unlock Walk-In QR cashback.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.testTag("grant_camera_permission_button"),
                        ) {
                            Text("Grant Camera Permission")
                        }
                    }
                }

                // Top bar: Close & Torch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Scan Tapri Counter QR",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasCameraPermission) {
                            IconButton(
                                onClick = {
                                    torchEnabled = !torchEnabled
                                    boundCamera?.cameraControl?.enableTorch(torchEnabled)
                                },
                                modifier = Modifier.testTag("qr_scanner_torch_button"),
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                    contentDescription = "Toggle flashlight",
                                    tint = Color.White,
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("qr_scanner_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close scanner",
                                tint = Color.White,
                            )
                        }
                    }
                }

                // Bottom hint
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = scanHint,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Opens Tapri menu directly in Walk-In QR mode",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.78f),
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

@OptIn(ExperimentalGetImage::class)
private fun processQrImageProxy(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    onRawValue: (String) -> Unit,
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
            if (value != null) {
                onRawValue(value)
            }
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}

fun parseTapriQrVendorId(raw: String): String? {
    val trimmed = raw.trim()
    return when {
        trimmed.startsWith("CHAH_TAPRI:", ignoreCase = true) ->
            trimmed.substringAfter(':').trim().takeIf { it.isNotBlank() }
        trimmed.startsWith("CHAH_WALLET_REF:", ignoreCase = true) ->
            trimmed.substringAfter(':').trim().takeIf { it.isNotBlank() }
        trimmed.startsWith("vnd_") -> trimmed
        else -> null
    }
}

data class ScannedCustomerOrderQr(
    val orderId: String,
    val tokenCode: String,
)

fun parseCustomerOrderQr(raw: String): ScannedCustomerOrderQr? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("CHAH:", ignoreCase = true)) return null
    val parts = trimmed.split(':')
    if (parts.size < 3) return null
    val orderId = parts[1].trim()
    val tokenCode = parts[2].trim().uppercase()
    if (orderId.isBlank() || tokenCode.isBlank()) return null
    return ScannedCustomerOrderQr(orderId = orderId, tokenCode = tokenCode)
}

/**
 * Vendor-side CameraX + ML Kit QR scanner to verify the customer's Order Token QR (`CHAH:<orderId>:<tokenCode>`)
 * before marking that specific order SERVED.
 */
@Composable
fun VendorOrderQrScannerDialog(
    expectedOrderId: String,
    expectedTokenCode: String,
    onDismiss: () -> Unit,
    onVerifiedMatch: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var scanHint by remember(expectedOrderId) {
        mutableStateOf("Scan Customer QR for Order #${expectedTokenCode.uppercase()}")
    }
    var isMismatchError by remember { mutableStateOf(false) }
    var handledScan by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("vendor_order_qr_scanner_dialog"),
            color = Color.Black,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasCameraPermission) {
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    val scanner = remember {
                        BarcodeScanning.getClient(
                            BarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .build(),
                        )
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching { scanner.close() }
                            runCatching { executor.shutdown() }
                        }
                    }

                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener(
                                {
                                    val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull()
                                        ?: return@addListener
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analysis.setAnalyzer(executor) { imageProxy ->
                                        processQrImageProxy(
                                            imageProxy = imageProxy,
                                            scanner = scanner,
                                            onRawValue = { raw ->
                                                if (handledScan) return@processQrImageProxy
                                                val parsed = parseCustomerOrderQr(raw)
                                                mainExecutor.execute {
                                                    if (handledScan) return@execute
                                                    if (parsed == null) {
                                                        isMismatchError = true
                                                        scanHint = "Not a ChahSamosa Order QR"
                                                    } else if (
                                                        parsed.orderId == expectedOrderId &&
                                                        parsed.tokenCode.equals(expectedTokenCode, ignoreCase = true)
                                                    ) {
                                                        handledScan = true
                                                        isMismatchError = false
                                                        scanHint = "Verified Order #${parsed.tokenCode}!"
                                                        onVerifiedMatch()
                                                    } else {
                                                        isMismatchError = true
                                                        scanHint = "Wrong QR (#${parsed.tokenCode}) — expected #${expectedTokenCode.uppercase()}"
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    runCatching {
                                        cameraProvider.unbindAll()
                                        boundCamera = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis,
                                        )
                                    }
                                },
                                mainExecutor,
                            )
                            previewView
                        },
                    )

                    Box(
                        modifier = Modifier
                            .size(250.dp)
                            .align(Alignment.Center),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(
                                3.dp,
                                if (isMismatchError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                            ),
                        ) {}
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Camera permission needed",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = "Camera Permission Needed",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Allow camera access to scan customer pickup QR codes for instant serving.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.testTag("vendor_grant_camera_permission_button"),
                        ) {
                            Text("Grant Camera Permission")
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Scan Order #${expectedTokenCode.uppercase()} QR",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasCameraPermission) {
                            IconButton(
                                onClick = {
                                    torchEnabled = !torchEnabled
                                    boundCamera?.cameraControl?.enableTorch(torchEnabled)
                                },
                                modifier = Modifier.testTag("vendor_qr_scanner_torch_button"),
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                    contentDescription = "Toggle flashlight",
                                    tint = Color.White,
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("vendor_qr_scanner_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close scanner",
                                tint = Color.White,
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isMismatchError) Color(0xCC9B1C1C) else Color.Black.copy(alpha = 0.72f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = scanHint,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Matches customer token QR & marks order Served instantly",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.78f),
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
