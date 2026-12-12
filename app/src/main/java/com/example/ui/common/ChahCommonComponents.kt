package com.example.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.ApiResult
import com.example.domain.model.AppRole
import com.example.ui.theme.JetBrainsMonoFontFamily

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
 * Deterministic high-contrast vector QR matrix drawn on Canvas for Pickup Tokens & Vendor Referral QRs.
 */
@Composable
fun TokenQrMatrix(
    payload: String,
    size: Dp = 132.dp,
    modifier: Modifier = Modifier,
) {
    val moduleColor = Color(0xFF2B1810)
    val bgColor = Color.White
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .padding(10.dp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val grid = 15
            val cell = this.size.width / grid
            var seed = payload.hashCode().toLong() and 0xFFFFFFFFL

            fun isFinder(r: Int, c: Int): Boolean {
                val topLeft = r < 5 && c < 5
                val topRight = r < 5 && c >= grid - 5
                val bottomLeft = r >= grid - 5 && c < 5
                return topLeft || topRight || bottomLeft
            }

            fun drawFinder(startR: Int, startC: Int) {
                for (dr in 0 until 5) {
                    for (dc in 0 until 5) {
                        val border = dr == 0 || dr == 4 || dc == 0 || dc == 4
                        val center = dr == 2 && dc == 2
                        if (border || center) {
                            drawRect(
                                color = moduleColor,
                                topLeft = Offset((startC + dc) * cell, (startR + dr) * cell),
                                size = Size(cell, cell),
                            )
                        }
                    }
                }
            }

            drawFinder(0, 0)
            drawFinder(0, grid - 5)
            drawFinder(grid - 5, 0)

            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    if (isFinder(r, c)) continue
                    seed = (seed * 1103515245L + 12345L) and 0x7FFFFFFFL
                    if (((seed shr 16) + r * 7 + c * 13) % 3L != 0L) {
                        drawRect(
                            color = moduleColor,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell * 0.96f, cell * 0.96f),
                        )
                    }
                }
            }
        }
    }
}
