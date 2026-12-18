package com.chahsamosa.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.res.stringResource
import com.chahsamosa.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chahsamosa.domain.model.ReferralOverview
import com.chahsamosa.domain.model.formatRupees
import com.chahsamosa.ui.theme.CurrencyMonoStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Google Material 3 Expressive Shared-Axis Transition (horizontal glide + crisp fade + subtle scale).
 * Pure Compose GPU graphicsLayer — zero extra APK dependencies, 60fps performance.
 */
@Composable
fun <T> ChahExpressiveScreenTransition(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "chah_expressive_transition",
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 16 } +
                scaleIn(initialScale = 0.985f, animationSpec = tween(220, easing = FastOutSlowInEasing))) togetherWith
                (fadeOut(tween(140, easing = LinearEasing)) +
                    slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 20 })
        },
        label = label,
    ) { state ->
        content(state)
    }
}

/**
 * Tactile Google-style spring press feedback modifier for cards and CTAs.
 */
fun Modifier.chahSpringClickable(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.972f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "spring_press_scale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Google Material 3 Expressive Wavy Scalloped Loading Ring (pure GPU Canvas, 0 KB bloat).
 * Inspired by Google's M3 Expressive scalloped rotating progress indicator.
 */
@Composable
fun ChahExpressiveWavyLoader(
    size: Dp = 44.dp,
    primaryColor: Color = Color(0xFF1A73E8),
    trackColor: Color = Color(0x331A73E8),
    strokeWidth: Dp = 3.2.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "m3_expressive_wavy_loader")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy_rotation",
    )
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy_phase",
    )

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val strokePx = strokeWidth.toPx()
        val baseR = (this.size.minDimension / 2f) - strokePx * 1.9f
        val waveAmp = strokePx * 0.65f
        val lobes = 10

        // Soft background circular track arc
        drawCircle(
            color = trackColor,
            radius = baseR,
            center = Offset(cx, cy),
            style = Stroke(width = strokePx * 0.85f),
        )

        // Rotating 250-degree sinusoidal scalloped wave arc
        rotate(degrees = rotation, pivot = Offset(cx, cy)) {
            val arcPath = Path()
            val totalSteps = 84
            val maxAngle = (255f * PI / 180f).toFloat()
            for (i in 0..totalSteps) {
                val theta = (i.toFloat() / totalSteps) * maxAngle
                val r = baseR + waveAmp * sin(lobes * theta + phase)
                val x = cx + r * cos(theta)
                val y = cy + r * sin(theta)
                if (i == 0) arcPath.moveTo(x, y) else arcPath.lineTo(x, y)
            }
            drawPath(
                path = arcPath,
                color = primaryColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Animated 4-Color Google/Gemini Sparkle Emblem (Blue, Red, Yellow, Green) with smooth breathing + sweep rotation.
 * Pure Compose Canvas — zero Lottie/SVG dependency overhead, 60fps GPU rendering.
 */
@Composable
fun GoogleGeminiAnimatedStar(
    size: Dp = 28.dp,
    isThinking: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "gemini_star_motion")
    val colorSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isThinking) 1300 else 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "gemini_spin",
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = if (isThinking) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isThinking) 650 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gemini_breathe",
    )

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = breathe
                scaleY = breathe
            },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.48f

        // Soft Google blue-lavender ambient glow behind star
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x444285F4), Color(0x18EA4335), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.15f,
            ),
            radius = r * 1.15f,
            center = Offset(cx, cy),
        )

        // Classic 4-point curved Gemini star path
        val starPath = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx, cy, cx + r, cy)
            quadraticTo(cx, cy, cx, cy + r)
            quadraticTo(cx, cy, cx - r, cy)
            quadraticTo(cx, cy, cx, cy - r)
            close()
        }

        rotate(degrees = if (isThinking) colorSpin else 0f, pivot = Offset(cx, cy)) {
            drawPath(
                path = starPath,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF4285F4), // Google Blue
                        Color(0xFF34A853), // Google Green
                        Color(0xFFFBBC05), // Google Yellow
                        Color(0xFFEA4335), // Google Red
                        Color(0xFF9B72CB), // Gemini Violet
                        Color(0xFF4285F4),
                    ),
                    center = Offset(cx, cy),
                ),
            )
        }
    }
}

/**
 * Google-Gemini-style animated glowing rainbow-border pill input bar.
 * Smooth rotating Google spectrum border + subtle halo glow, zero external dependencies.
 */
@Composable
fun GeminiGlowPillInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isSending: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "gemini_pill_glow")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSending) 1800 else 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pill_glow_phase",
    )

    val rainbowColors = listOf(
        Color(0xFF4285F4),
        Color(0xFF34A853),
        Color(0xFFFBBC05),
        Color(0xFFEA4335),
        Color(0xFFA142F4),
        Color(0xFF4285F4),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val radiusPx = 27.dp.toPx()
                val shiftX = (phase - 0.5f) * size.width * 0.65f
                val flowBrush = Brush.linearGradient(
                    colors = rainbowColors,
                    start = Offset(shiftX, 0f),
                    end = Offset(size.width + shiftX, size.height),
                )
                val haloBrush = Brush.linearGradient(
                    colors = rainbowColors.map { it.copy(alpha = 0.18f) },
                    start = Offset(shiftX, 0f),
                    end = Offset(size.width + shiftX, size.height),
                )
                // Upright stationary pill border + subtle halo (zero geometric rotation)
                drawRoundRect(
                    brush = haloBrush,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 4.dp.toPx()),
                )
                drawRoundRect(
                    brush = flowBrush,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 1.8.dp.toPx()),
                )
            }
            .padding(2.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GoogleGeminiAnimatedStar(size = 20.dp, isThinking = isSending)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(Color(0xFF4285F4)),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (!isSending && value.isNotBlank()) onSend()
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_chat_input"),
                    )
                }

                IconButton(
                    onClick = onSend,
                    enabled = !isSending && value.isNotBlank(),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (!isSending && value.isNotBlank()) Color(0xFF4285F4)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .testTag("support_chat_send"),
                ) {
                    if (isSending) {
                        ChahExpressiveWavyLoader(
                            size = 24.dp,
                            primaryColor = Color(0xFF4285F4),
                            trackColor = Color(0x334285F4),
                            strokeWidth = 2.2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send support message",
                            tint = if (value.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Smooth Google-Wallet-style rolling counter for live numeric values (ChahCoins, earnings, counts).
 */
@Composable
fun RollingCounterText(
    value: Int,
    formatter: (Int) -> String = { it.toString() },
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = {
            val upward = targetState >= initialState
            ContentTransform(
                targetContentEnter = slideInVertically(tween(220, easing = FastOutSlowInEasing)) { if (upward) it / 2 else -it / 2 } +
                    fadeIn(tween(180)),
                initialContentExit = slideOutVertically(tween(180)) { if (upward) -it / 2 else it / 2 } +
                    fadeOut(tween(140)),
                sizeTransform = SizeTransform(clip = false),
            )
        },
        label = "rolling_counter_text",
    ) { animatedValue ->
        Text(
            text = formatter(animatedValue),
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Warm GPU shimmer skeleton cards displayed during initial Discover/List loads instead of harsh spinners.
 */
@Composable
fun ChahShimmerCardSkeleton(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "chah_shimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -320f,
        targetValue = 980f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_x",
    )
    val brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFF3E7DC),
            Color(0xFFFFF8F2),
            Color(0xFFF3E7DC),
        ),
        start = Offset(shimmerX - 240f, 0f),
        end = Offset(shimmerX, 180f),
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(brush),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(brush),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(brush),
                )
            }
        }
    }
}

/**
 * Role-Based Referral Program Card:
 * - Vendors (RFVNDxxxx): Valid for 1 year (unlimited referrals); 0% commission + 5% cashback up to ₹25 on referred user's first >= ₹100 SERVED order at their tapri.
 * - Customers (RFUSRxxxx): Valid for 1 year (unlimited referrals); 5% up to 20 ChahCoins (₹20) on friend's first >= ₹100 SERVED order within 30 days.
 * - Newly joined customers can apply a referral code strictly ONCE within 30 days & before their first order.
 */
@Composable
fun RoleReferralProgramCard(
    overview: ReferralOverview?,
    fallbackCode: String = "",
    isVendor: Boolean,
    isLoading: Boolean = false,
    isApplying: Boolean = false,
    onApplyCode: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val myCode = overview?.myReferralCode?.takeIf { it.isNotBlank() } ?: fallbackCode
    var inputCode by remember { mutableStateOf("") }
    var showRewardsBreakdown by remember { mutableStateOf(false) }
    val validityFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val validityLabel = remember(overview?.myReferralCodeExpiresAt) {
        val exp = overview?.myReferralCodeExpiresAt ?: 0L
        if (exp > 0L) "Valid till ${validityFormatter.format(Date(exp))}" else "Valid for 1 Year"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isVendor) "vendor_referral_card" else "customer_referral_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = "Referral Rewards",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp).size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = if (isVendor) "Tapri Partner Referral Code" else "Refer & Earn ChahCoins",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isVendor) {
                                "0% fee + 5% cashback (up to ₹25) on each new user's 1st ₹100+ order here"
                            } else {
                                "Earn 5% up to 20 ChahCoins (₹20) on friend's 1st ₹100+ order"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            }

            // Clean 4-Row Referral Block: Label -> Valid till -> Full Code -> Copy & Share Buttons
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "YOUR REFERRAL CODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = validityLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = myCode.ifBlank { "Generating..." },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (myCode.isNotBlank()) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("ChahSamosa Referral", myCode))
                                    AppToastBus.showSuccess("Copied $myCode!")
                                }
                            },
                            enabled = myCode.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("copy_referral_code_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                if (myCode.isNotBlank()) {
                                    val shareMsg = if (isVendor) {
                                        "Order hot chai & samosa from my Tapri on ChahSamosa! Use my partner code $myCode within 30 days on your first ₹100+ order."
                                    } else {
                                        "Skip the tapri rush with ChahSamosa! Use my referral code $myCode within 30 days before your first ₹100+ order."
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareMsg)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share ChahSamosa Referral Code"))
                                }
                            },
                            enabled = myCode.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("share_referral_code_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share code", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // Live Referral Earnings Summary Row
            if (overview != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text("Referred", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${overview.totalReferredUsers} (${overview.qualifiedReferralsCount} paid)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        onClick = { showRewardsBreakdown = true },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("referral_rewards_tile"),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isVendor) stringResource(R.string.referral_rewards_label) else "Coins Earned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "View referral rewards breakdown",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = if (isVendor) {
                                    formatRupees(overview.totalCashbackPaise + overview.totalCommissionRebatedPaise)
                                } else {
                                    "+${overview.totalCoinsEarned} Coins"
                                },
                                style = CurrencyMonoStyle,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = "Tap for breakdown",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Customer-only One-Time Referral Code Application (strictly once within 30 days & before 1st order)
            if (!isVendor && onApplyCode != null && overview != null) {
                HorizontalDivider()
                when {
                    !overview.appliedReferralCode.isNullOrBlank() -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Referral applied",
                                tint = Color(0xFF1B7A3E),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (overview.referralRewardSettled == 1) {
                                    "Referral code ${overview.appliedReferralCode} completed & rewarded (one-time benefit used)."
                                } else if (overview.referralRewardSettled == 2) {
                                    "Referral code ${overview.appliedReferralCode} 30-day window ended."
                                } else {
                                    "Code ${overview.appliedReferralCode} linked! Complete your 1st ₹100+ SERVED order within ${overview.windowDays} days."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    overview.canApplyCode -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Have a friend's (RFUSR) or Tapri's (RFVND) code? Apply once within ${overview.windowDays} days of joining.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = inputCode,
                                    onValueChange = { inputCode = it.uppercase().take(14) },
                                    placeholder = { Text("RFUSR... or RFVND...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("apply_referral_code_input"),
                                )
                                Button(
                                    onClick = { onApplyCode(inputCode) },
                                    enabled = !isApplying && inputCode.trim().length >= 6,
                                    modifier = Modifier.height(52.dp).testTag("apply_referral_code_button"),
                                ) {
                                    if (isApplying) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Text("Apply", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRewardsBreakdown && overview != null) {
        val totalVendorRewards = overview.totalCashbackPaise + overview.totalCommissionRebatedPaise
        val rewardDateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showRewardsBreakdown = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = if (isVendor) "Vendor Referral Rewards" else "Referral Coins Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isVendor) {
                                "How it's calculated: ${overview.vendorCashbackBps / 100}% cashback (max ${formatRupees(overview.vendorMaxCashbackPaise)}) + 0% fee (platform commission & 18% GST rebated) on each referred user's 1st SERVED order ≥ ${formatRupees(overview.minOrderPaise)} within ${overview.windowDays} days."
                            } else {
                                "How it's calculated: ${overview.customerCoinsBps / 100}% in ChahCoins (up to ${overview.customerMaxCoins} coins) on your friend's 1st SERVED order ≥ ${formatRupees(overview.minOrderPaise)} within ${overview.windowDays} days."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    HorizontalDivider()

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Referred Users (Qualified)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${overview.totalReferredUsers} (${overview.qualifiedReferralsCount} paid)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }

                    if (isVendor) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cashback Bonus (Up to 5%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatRupees(overview.totalCashbackPaise), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Commission + GST Rebated", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatRupees(overview.totalCommissionRebatedPaise), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.tertiary)
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Rewards", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(formatRupees(totalVendorRewards), style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total ChahCoins Earned", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("+${overview.totalCoinsEarned} Coins", style = CurrencyMonoStyle, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    HorizontalDivider()
                    Text(
                        text = "Referral Redeemed Orders (${overview.recentRewards.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )

                    if (overview.recentRewards.isEmpty()) {
                        Text(
                            text = "No qualified referral orders yet. Rewards credit automatically as soon as a referred user completes a SERVED order ≥ ${formatRupees(overview.minOrderPaise)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        overview.recentRewards.forEach { rec ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = rec.refereeName.ifBlank { "Referred Customer" },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (isVendor) {
                                                "+${formatRupees(rec.cashbackPaise + rec.commissionRebatedPaise + rec.gstRebatedPaise)}"
                                            } else {
                                                "+${rec.coinsAwarded} Coins"
                                            },
                                            style = CurrencyMonoStyle,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                    Text(
                                        text = if (isVendor) {
                                            "Order ${formatRupees(rec.orderGrossPaise)} • Cashback ${formatRupees(rec.cashbackPaise)} • Fee Rebate ${formatRupees(rec.commissionRebatedPaise)} • GST ${formatRupees(rec.gstRebatedPaise)}"
                                        } else {
                                            "Order ${formatRupees(rec.orderGrossPaise)} • +${rec.coinsAwarded} ChahCoins"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${rec.status} • ${rewardDateFmt.format(Date(rec.createdAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showRewardsBreakdown = false },
                    modifier = Modifier.testTag("close_referral_breakdown_button"),
                ) {
                    Text("Close", maxLines = 1, softWrap = false)
                }
            },
        )
    }
}

data class DiscountCelebrationData(
    val id: Long = System.nanoTime(),
    val headline: String,
    val subtitle: String,
    val badgeSymbol: String = "%",
)

/**
 * Celebratory notched-% coupon + confetti burst overlay when ChahCoins, Referral Code,
 * ChahPass, or combo instant discounts unlock/apply. Original ChahSamosa saffron-terracotta design.
 */
@Composable
fun ChahDiscountCelebrationOverlay(
    celebration: DiscountCelebrationData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(celebration?.id) {
        if (celebration != null) {
            delay(2300L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = celebration != null,
        enter = fadeIn(tween(180)) + scaleIn(
            initialScale = 0.82f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        ),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)),
        modifier = modifier,
    ) {
        val current = celebration ?: return@AnimatedVisibility
        val confettiProgress = remember(current.id) { Animatable(0f) }
        val ticketTilt = remember(current.id) { Animatable(-14f) }

        LaunchedEffect(current.id) {
            confettiProgress.snapTo(0f)
            confettiProgress.animateTo(1f, tween(durationMillis = 1900, easing = FastOutSlowInEasing))
        }
        LaunchedEffect(current.id) {
            ticketTilt.snapTo(-18f)
            ticketTilt.animateTo(
                targetValue = -6f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            )
        }

        val confettiSpecs = remember {
            listOf(
                Triple(0.14f, 0.12f, Color(0xFFFFB74D)),
                Triple(0.26f, 0.08f, Color(0xFFD84315)),
                Triple(0.40f, 0.10f, Color(0xFF43A047)),
                Triple(0.55f, 0.07f, Color(0xFF42A5F5)),
                Triple(0.70f, 0.11f, Color(0xFFAB47BC)),
                Triple(0.84f, 0.09f, Color(0xFFFF7043)),
                Triple(0.20f, 0.24f, Color(0xFF26A69A)),
                Triple(0.35f, 0.20f, Color(0xFFFFCA28)),
                Triple(0.64f, 0.22f, Color(0xFFEC407A)),
                Triple(0.78f, 0.19f, Color(0xFF66BB6A)),
                Triple(0.12f, 0.34f, Color(0xFF5C6BC0)),
                Triple(0.88f, 0.32f, Color(0xFFFFA726)),
                Triple(0.48f, 0.18f, Color(0xFFD84315)),
                Triple(0.30f, 0.38f, Color(0xFF29B6F6)),
                Triple(0.72f, 0.36f, Color(0xFFFFCA28)),
            )
        }

        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onDismiss,
                )
                .testTag("discount_celebration_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            // Falling celebratory confetti ribbons
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = confettiProgress.value
                val fade = if (p < 0.75f) 1f else ((1f - p) / 0.25f).coerceIn(0f, 1f)
                confettiSpecs.forEachIndexed { idx, (rx, startYFrac, col) ->
                    val driftX = sin(p * 7f + idx) * 24.dp.toPx()
                    val yPos = (startYFrac * size.height * 0.45f) + (p * size.height * (0.42f + (idx % 3) * 0.08f))
                    val xPos = (rx * size.width) + driftX
                    rotate(degrees = p * (220f + idx * 32f), pivot = Offset(xPos, yPos)) {
                        drawRoundRect(
                            color = col.copy(alpha = 0.92f * fade),
                            topLeft = Offset(xPos - 5.dp.toPx(), yPos - 3.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(10.dp.toPx(), 6.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 14.dp,
                border = BorderStroke(1.5.dp, Color(0xFFFFB74D).copy(alpha = 0.6f)),
                modifier = Modifier
                    .padding(horizontal = 28.dp)
                    .fillMaxWidth()
                    .clickable(enabled = false) {},
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Tilted scalloped voucher badge drawn cleanly on GPU Canvas
                    Box(
                        modifier = Modifier
                            .size(width = 112.dp, height = 74.dp)
                            .graphicsLayer { rotationZ = ticketTilt.value },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val notchR = h * 0.17f
                            val ticketPath = Path().apply {
                                moveTo(10.dp.toPx(), 0f)
                                lineTo(w - 10.dp.toPx(), 0f)
                                lineTo(w, 10.dp.toPx())
                                lineTo(w, h / 2f - notchR)
                                lineTo(w - notchR * 0.72f, h / 2f)
                                lineTo(w, h / 2f + notchR)
                                lineTo(w, h - 10.dp.toPx())
                                lineTo(w - 10.dp.toPx(), h)
                                lineTo(10.dp.toPx(), h)
                                lineTo(0f, h - 10.dp.toPx())
                                lineTo(0f, h / 2f + notchR)
                                lineTo(notchR * 0.72f, h / 2f)
                                lineTo(0f, h / 2f - notchR)
                                lineTo(0f, 10.dp.toPx())
                                close()
                            }
                            drawPath(
                                path = ticketPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFFE65100), Color(0xFFD84315), Color(0xFFFF8F00)),
                                ),
                            )
                            // Dashed perforated seam line
                            val seamX = w * 0.28f
                            drawLine(
                                color = Color.White.copy(alpha = 0.55f),
                                start = Offset(seamX, 8.dp.toPx()),
                                end = Offset(seamX, h - 8.dp.toPx()),
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                            )
                        }
                        Text(
                            text = current.badgeSymbol,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(start = 18.dp),
                        )
                    }

                    Text(
                        text = current.headline,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = current.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
