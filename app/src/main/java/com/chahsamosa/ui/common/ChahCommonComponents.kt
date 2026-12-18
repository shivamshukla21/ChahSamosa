package com.chahsamosa.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.chahsamosa.R
import com.chahsamosa.domain.model.ApiResult
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.PushDiagnosticsStatus
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.notifications.ChahNotificationManager
import com.chahsamosa.ui.theme.JetBrainsMonoFontFamily
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class AppToastType { SUCCESS, ERROR }

data class AppToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val type: AppToastType,
)

object AppToastBus {
    private val _currentToast = MutableStateFlow<AppToastMessage?>(null)
    val currentToast: StateFlow<AppToastMessage?> = _currentToast.asStateFlow()

    fun showSuccess(message: String) {
        val clean = message.trim()
        if (clean.isNotEmpty()) {
            _currentToast.value = AppToastMessage(id = System.nanoTime(), text = clean, type = AppToastType.SUCCESS)
        }
    }

    fun showError(message: String) {
        val clean = message.trim()
        if (clean.isNotEmpty()) {
            _currentToast.value = AppToastMessage(id = System.nanoTime(), text = clean, type = AppToastType.ERROR)
        }
    }

    fun dismiss() {
        _currentToast.value = null
    }
}

@Composable
fun AppToastHost(modifier: Modifier = Modifier) {
    val toast by AppToastBus.currentToast.collectAsStateWithLifecycle()

    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(3800L)
            AppToastBus.dismiss()
        }
    }

    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(180)),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(180)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        val current = toast ?: return@AnimatedVisibility
        val isSuccess = current.type == AppToastType.SUCCESS
        val bgColor = if (isSuccess) Color(0xFF1B7A3E) else Color(0xFFC62828)
        Surface(
            color = bgColor,
            contentColor = Color.White,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag(if (isSuccess) "toast_success_banner" else "toast_error_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = if (isSuccess) "Success" else "Error",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = current.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { AppToastBus.dismiss() },
                    modifier = Modifier.testTag("toast_dismiss_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss notification",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun RotatingRefreshIconButton(
    isRefreshing: Boolean,
    onClick: () -> Unit,
    contentDescription: String = "Refresh",
    modifier: Modifier = Modifier,
) {
    val rotation = if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "refresh_angle",
        ).value
    } else {
        0f
    }

    IconButton(
        onClick = onClick,
        enabled = !isRefreshing,
        modifier = modifier,
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = contentDescription,
            modifier = Modifier.rotate(rotation),
        )
    }
}

@Composable
fun PureVegBadge(modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFFE8F5E9),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, Color(0xFF2E7D32).copy(alpha = 0.45f)),
        modifier = modifier.testTag("pure_veg_badge"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .border(1.dp, Color(0xFF1B7A3E), RoundedCornerShape(2.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1B7A3E)),
                )
            }
            Text(
                text = "Pure Veg",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1B7A3E),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Collapsible accordion card with smooth expand/collapse animation and on-demand callback
 * so heavy sections (like 30-day income history) fetch data only when the user opens them.
 */
@Composable
fun CollapsibleSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    initiallyExpanded: Boolean = false,
    onExpand: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "accordion_arrow",
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val next = !expanded
                        expanded = next
                        if (next) onExpand()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = badgeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp).rotate(arrowRotation),
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(200)) + fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140)),
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
fun BackendStatusBanner(
    isConfigured: Boolean,
    baseUrl: String,
    modifier: Modifier = Modifier,
) {
    if (isConfigured) return
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("backend_setup_banner"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Cloudflare setup notice",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Connect Your Cloudflare Worker Backend",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Deploy cloudflare-backend/ with Wrangler and add CHAH_API_BASE_URL in AI Studio Secrets. Currently pointing to: $baseUrl",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
fun DualVerificationBanner(
    session: UserSessionProfile,
    onVerifyNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (session.isDualVerified) return
    val missing = buildList {
        if (!session.phoneVerified) add("Mobile SMS OTP")
        if (!session.emailVerified) add("Email OTP")
    }.joinToString(" & ")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dual_verification_banner"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = "Verification required",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Verify $missing to Unlock Services",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        text = "Both Mobile and Email OTP verification are mandatory before placing orders or running a Tapri counter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onVerifyNow,
                modifier = Modifier.testTag("verify_now_banner_button"),
            ) {
                Text("Verify")
            }
        }
    }
}

@Composable
fun ProblemErrorCard(
    error: ApiResult.Error,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("problem_error_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (error.code == "NETWORK_UNREACHABLE") Icons.Rounded.CloudOff else Icons.Rounded.ErrorOutline,
                    contentDescription = "Error",
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Text(
                text = error.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildString {
                        append(error.code)
                        if (!error.correlationId.isNullOrBlank()) {
                            append(" • ")
                            append(error.correlationId.take(8))
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                )
                if (onRetry != null) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("error_retry_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun WorkspaceSwitcherChip(
    activeRole: AppRole,
    availableRoles: List<AppRole>,
    onSelectRole: (AppRole) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (availableRoles.size <= 1) return
    val nextRole = availableRoles[(availableRoles.indexOf(activeRole) + 1) % availableRoles.size]
    Surface(
        onClick = { onSelectRole(nextRole) },
        modifier = modifier.testTag("workspace_switcher_chip"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = "Switch workspace",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = activeRole.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/**
 * Displays a vendor's uploaded food banner photo via Coil with automatic fallback
 * to the bundled warm Tapri illustration when no custom photo has been uploaded yet.
 */
@Composable
fun VendorBannerImage(
    bannerUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    if (bannerUrl.isNullOrBlank()) {
        Image(
            painter = painterResource(id = R.drawable.img_tapri_counter_1797090946039),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        val context = LocalContext.current
        AsyncImage(
            model = remember(bannerUrl) {
                ImageRequest.Builder(context)
                    .data(bannerUrl)
                    .crossfade(true)
                    .error(R.drawable.img_tapri_counter_1797090946039)
                    .placeholder(R.drawable.img_tapri_counter_1797090946039)
                    .build()
            },
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

/**
 * Real ISO/IEC 18004 QR code generated using ZXing QRCodeWriter (scannable by ML Kit & any phone camera).
 * Tapping enlarges the QR in a crisp fullscreen overlay; tapping outside the QR or pressing Back closes it.
 */
@Composable
fun TokenQrMatrix(
    payload: String,
    size: Dp = 148.dp,
    modifier: Modifier = Modifier,
    enableTapToZoom: Boolean = true,
    zoomTitle: String = "Scan QR Code",
    zoomSubtitle: String? = null,
) {
    var showZoomDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .then(
                if (enableTapToZoom) {
                    Modifier
                        .clickable { showZoomDialog = true }
                        .testTag("qr_zoom_trigger")
                } else {
                    Modifier
                },
            )
            .padding(10.dp),
    ) {
        QrMatrixCanvas(payload = payload, modifier = Modifier.matchParentSize())
        if (enableTapToZoom) {
            Surface(
                shape = CircleShape,
                color = Color(0xCC1F120C),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Tap QR to enlarge",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }

    if (showZoomDialog) {
        Dialog(
            onDismissRequest = { showZoomDialog = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xDD000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { showZoomDialog = false }
                    .testTag("qr_zoom_backdrop"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .padding(24.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { /* Keep open when tapping inside the QR card */ }
                        .testTag("qr_zoom_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = zoomTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F120C),
                            textAlign = TextAlign.Center,
                        )
                        if (!zoomSubtitle.isNullOrBlank()) {
                            Text(
                                text = zoomSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF5A453B),
                                textAlign = TextAlign.Center,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(272.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(8.dp),
                        ) {
                            QrMatrixCanvas(payload = payload, modifier = Modifier.matchParentSize())
                        }
                        Text(
                            text = "Tap outside QR or press Back to close",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6B5A50),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QrMatrixCanvas(
    payload: String,
    modifier: Modifier = Modifier,
) {
    val moduleColor = Color(0xFF1F120C)
    val matrix = remember(payload) {
        runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1,
            )
            QRCodeWriter().encode(payload.ifBlank { "CHAH_TAPRI" }, BarcodeFormat.QR_CODE, 0, 0, hints)
        }.getOrNull()
    }
    Canvas(modifier = modifier) {
        if (matrix == null) return@Canvas
        val cols = matrix.width
        val rows = matrix.height
        if (cols <= 0 || rows <= 0) return@Canvas
        val cellW = this.size.width / cols
        val cellH = this.size.height / rows
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                if (matrix.get(x, y)) {
                    drawRect(
                        color = moduleColor,
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f),
                    )
                }
            }
        }
    }
}

fun openTapriInGoogleMaps(
    context: Context,
    lat: Double,
    lng: Double,
    label: String,
) {
    if (lat == 0.0 && lng == 0.0) {
        Toast.makeText(context, "Map location is not set for this Tapri yet.", Toast.LENGTH_SHORT).show()
        return
    }
    val encodedLabel = Uri.encode(label.ifBlank { "ChahSamosa Tapri" })
    val geoUri = "geo:$lat,$lng?q=$lat,$lng($encodedLabel)".toUri()
    val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    val fallbackGeoIntent = Intent(Intent.ACTION_VIEW, geoUri)
    val webIntent = Intent(
        Intent.ACTION_VIEW,
        "https://www.google.com/maps/search/?api=1&query=$lat,$lng".toUri(),
    )
    runCatching { context.startActivity(mapsIntent) }
        .recoverCatching { context.startActivity(fallbackGeoIntent) }
        .recoverCatching { context.startActivity(webIntent) }
        .onFailure {
            Toast.makeText(context, "No maps app or browser found.", Toast.LENGTH_SHORT).show()
        }
}

/**
 * Extracts latitude and longitude from either a raw "28.6139, 77.2090" string
 * or a Google Maps URL (@lat,lng or q=lat,lng).
 */
fun parseGoogleMapsCoordinates(raw: String): Pair<Double, Double>? {
    val text = raw.trim()
    val patterns = listOf(
        Regex("@(-?\\d{1,2}\\.\\d+),(-?\\d{1,3}\\.\\d+)"),
        Regex("[?&](?:q|query|ll)=(-?\\d{1,2}\\.\\d+),(-?\\d{1,3}\\.\\d+)"),
        Regex("(-?\\d{1,2}\\.\\d+)\\s*,\\s*(-?\\d{1,3}\\.\\d+)"),
    )
    for (regex in patterns) {
        val match = regex.find(text) ?: continue
        val lat = match.groupValues[1].toDoubleOrNull() ?: continue
        val lng = match.groupValues[2].toDoubleOrNull() ?: continue
        if (lat in -90.0..90.0 && lng in -180.0..180.0) {
            return lat to lng
        }
    }
    return null
}

fun isValidDelhiNcrCoordinate(lat: Double, lng: Double): Boolean =
    lat in 28.10..29.05 && lng in 76.70..77.80

fun calculateDistanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Int {
    val r = 6371000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return (2 * r * atan2(sqrt(a), sqrt(1 - a))).roundToInt()
}

fun formatDistanceLabel(meters: Int): String = when {
    meters < 1000 -> "${meters}m"
    else -> "${"%.1f".format(meters / 1000.0)} km"
}

/**
 * Drop-in Material 3 PullToRefreshBox wrapper that immediately hides and dissolves the spinner
 * when a pull gesture triggers a cooldown/offline early-return (without toggling `isRefreshing`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChahPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val pullState = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()
    val latestIsRefreshing by rememberUpdatedState(isRefreshing)
    val latestOnRefresh by rememberUpdatedState(onRefresh)

    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) {
            pullState.animateToHidden()
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            latestOnRefresh()
            scope.launch {
                delay(60L)
                if (!latestIsRefreshing) {
                    pullState.animateToHidden()
                }
            }
        },
        state = pullState,
        modifier = modifier,
        contentAlignment = contentAlignment,
        content = content,
    )
}

@Composable
fun PushNotificationStatusCard(
    roleLabel: String,
    diagnostics: PushDiagnosticsStatus?,
    diagnosticsLoading: Boolean,
    testPushBusy: Boolean,
    onRequestPermission: () -> Unit,
    onReSyncToken: () -> Unit,
    onSendTestPush: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val permissionGranted = ChahNotificationManager.hasNotificationPermission(context)
    val firebaseSdkBundled = ChahNotificationManager.isFirebaseMessagingConfigured(context)
    val serverReady = diagnostics?.serverFcmConfigured == true
    val registeredCount = diagnostics?.registeredTokenCountForRole ?: 0
    val allReady = permissionGranted && firebaseSdkBundled && serverReady && registeredCount > 0

    Card(
        modifier = modifier.fillMaxWidth().testTag("push_diagnostics_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (allReady) Color(0xFF1B7A3E).copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (allReady) Color(0xFF1B7A3E) else MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Background Push & Heads-Up Alerts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (allReady) Color(0xFFE8F5E9) else Color(0xFFFFF3E0),
                ) {
                    Text(
                        text = if (allReady) "ACTIVE" else "CHECK SETUP",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allReady) Color(0xFF1B7A3E) else Color(0xFFE65100),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            PushCheckLine(
                label = "Android Notification Permission",
                ok = permissionGranted,
                detail = if (permissionGranted) "Allowed (Heads-up + Sound)" else "Blocked — allow permission",
            )
            PushCheckLine(
                label = "App Firebase Config (google-services.json)",
                ok = firebaseSdkBundled,
                detail = if (firebaseSdkBundled) "Bundled in APK" else "Missing in build — add app/google-services.json",
            )
            PushCheckLine(
                label = "Server FCM Delivery",
                ok = serverReady,
                detail = when {
                    diagnosticsLoading && diagnostics == null -> "Checking Cloudflare Worker..."
                    diagnostics == null -> "Tap Sync to check server"
                    serverReady -> "Ready (${registeredCount} $roleLabel device token)"
                    else -> diagnostics.serverFcmReason.ifBlank { "FIREBASE_SERVICE_ACCOUNT_JSON missing" }
                },
            )

            if (!permissionGranted) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("push_grant_permission_button"),
                ) {
                    Text("Allow Notifications", maxLines = 1, softWrap = false)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onReSyncToken,
                    enabled = !diagnosticsLoading && !testPushBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("push_sync_status_button"),
                ) {
                    if (diagnosticsLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Sync Status", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onSendTestPush,
                    enabled = !testPushBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("push_send_test_button"),
                ) {
                    if (testPushBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Send Test Push", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PushCheckLine(
    label: String,
    ok: Boolean,
    detail: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall,
            color = if (ok) Color(0xFF1B7A3E) else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
