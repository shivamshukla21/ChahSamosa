package com.chahsamosa.ui.customer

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.ui.common.AccountVerificationCard
import com.chahsamosa.ui.common.GeminiGlowPillInput
import com.chahsamosa.ui.common.GoogleGeminiAnimatedStar
import com.chahsamosa.ui.common.LegalComplianceCard
import com.chahsamosa.ui.common.ProblemErrorCard
import com.chahsamosa.ui.common.PushNotificationStatusCard
import com.chahsamosa.ui.common.RotatingRefreshIconButton
import com.chahsamosa.ui.common.WorkspaceSwitcherChip
import com.chahsamosa.ui.viewmodel.AppSessionUiState
import com.chahsamosa.ui.viewmodel.CustomerUiState

@Composable
fun CustomerProfileAndAiScreen(
    session: UserSessionProfile,
    customerState: CustomerUiState,
    sessionUiState: AppSessionUiState,
    onLoadSessions: (Boolean) -> Unit,
    onRevokeSession: (String) -> Unit,
    onSendChat: (String) -> Unit,
    onClearAllChat: () -> Unit,
    onSendContactOtp: (channel: String, target: String) -> Unit,
    onVerifyAndLinkContact: (channel: String, target: String, otpCode: String) -> Unit,
    onRequestPushPermission: () -> Unit,
    onReSyncPush: () -> Unit,
    onSendTestPush: () -> Unit,
    onSwitchWorkspace: (AppRole) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    var chatInput by rememberSaveable { mutableStateOf("") }
    var showClearChatDialog by remember { mutableStateOf(false) }
    val quickPrompts = listOf(
        "How do ChahPass & ChahCoins work?",
        "Recommend a high-hygiene tapri nearby",
        "Where is my refund?",
    )

    LaunchedEffect(session.userId) { onLoadSessions(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.fullName, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = session.email.ifBlank {
                                    if (session.phone.isNotBlank()) "+91-${session.phone}" else "No email linked yet"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        WorkspaceSwitcherChip(
                            activeRole = session.activeWorkspace,
                            availableRoles = session.roles,
                            onSelectRole = onSwitchWorkspace,
                        )
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Account ID + Dual Verification (Mobile SMS OTP + Editable Email OTP)
        item {
            AccountVerificationCard(
                session = session,
                isBusy = sessionUiState.profileVerifyBusy,
                statusMessage = sessionUiState.profileVerifyStatus,
                errorMessage = sessionUiState.profileVerifyError,
                onSendContactOtp = onSendContactOtp,
                onVerifyAndLinkContact = onVerifyAndLinkContact,
            )
        }

        // Background Push Notifications Status & 1-Tap Test Push
        item {
            PushNotificationStatusCard(
                roleLabel = "Customer",
                diagnostics = customerState.pushDiagnostics,
                diagnosticsLoading = customerState.pushDiagnosticsLoading,
                testPushBusy = customerState.testPushBusy,
                onRequestPermission = onRequestPushPermission,
                onReSyncToken = onReSyncPush,
                onSendTestPush = onSendTestPush,
            )
        }

        // Google-Gemini-Inspired AI Help & Support Assistant
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFF4285F4).copy(alpha = 0.28f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0x1E4285F4),
                                    Color(0x109B72CB),
                                    Color.Transparent,
                                ),
                                radius = 520f,
                            ),
                        ),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                GoogleGeminiAnimatedStar(
                                    size = 32.dp,
                                    isThinking = customerState.chatSending,
                                )
                                Column {
                                    Text(
                                        text = "Your Chahita AI Assistant",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "What can I help you with? Ask about orders, refunds & tapris",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (customerState.chatMessages.isNotEmpty()) {
                                IconButton(
                                    onClick = { showClearChatDialog = true },
                                    modifier = Modifier.testTag("support_chat_clear_all"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Clear all support chat messages",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickPrompts) { prompt ->
                                AssistChip(
                                    onClick = { onSendChat(prompt) },
                                    shape = CircleShape,
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                    ),
                                    border = BorderStroke(1.dp, Color(0xFF4285F4).copy(alpha = 0.25f)),
                                    label = {
                                        Text(
                                            text = prompt,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                )
                            }
                        }

                        if (customerState.chatError != null) {
                            ProblemErrorCard(error = customerState.chatError)
                        }

                        customerState.chatMessages.forEach { msg ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                },
                                border = if (!msg.isUser) {
                                    BorderStroke(1.dp, Color(0xFF4285F4).copy(alpha = 0.18f))
                                } else null,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (!msg.isUser) {
                                            GoogleGeminiAnimatedStar(size = 14.dp)
                                        }
                                        Text(
                                            text = if (msg.isUser) "You" else "Chahita AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (msg.isUser) MaterialTheme.colorScheme.primary else Color(0xFF1A73E8),
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        if (customerState.chatSending) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                GoogleGeminiAnimatedStar(size = 18.dp, isThinking = true)
                                Text(
                                    text = "Checking your live order context...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF1A73E8),
                                )
                            }
                        }

                        GeminiGlowPillInput(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = "Ask AI about order, refund, ChahPass...",
                            isSending = customerState.chatSending,
                            onSend = {
                                if (chatInput.isNotBlank()) {
                                    onSendChat(chatInput)
                                    chatInput = ""
                                }
                            },
                        )
                    }
                }
            }
        }

        // Active Device Sessions & Remote Revocation
        item {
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
                    Icon(Icons.Rounded.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        "Active Device Sessions",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RotatingRefreshIconButton(
                    isRefreshing = sessionUiState.sessionsLoading,
                    onClick = { onLoadSessions(true) },
                    contentDescription = "Refresh active sessions",
                    modifier = Modifier.testTag("sessions_refresh_button"),
                )
            }
        }

        if (sessionUiState.sessionError != null) {
            item { ProblemErrorCard(error = sessionUiState.sessionError, onRetry = { onLoadSessions(true) }) }
        }

        items(sessionUiState.sessions, key = { it.sessionId }) { dev ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${dev.deviceName}${if (dev.isCurrent) " (This Device)" else ""}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "IP: ${dev.ipAddress} • Session ${dev.sessionId.take(10)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!dev.isCurrent) {
                        IconButton(
                            onClick = { onRevokeSession(dev.sessionId) },
                            modifier = Modifier.testTag("revoke_session_${dev.sessionId}"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Revoke device session",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        // Play Store & Razorpay Mandatory Legal Policies + Delete My Account
        item {
            LegalComplianceCard(
                isDeletingAccount = sessionUiState.isAuthBusy,
                onDeleteAccount = onDeleteAccount,
            )
        }
    }

    if (showClearChatDialog) {
        AlertDialog(
            onDismissRequest = { showClearChatDialog = false },
            title = { Text("Clear Support Chat?") },
            text = { Text("Delete all saved messages in your ChahSamosa AI Support chat history on this device?") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatDialog = false
                        onClearAllChat()
                    },
                    modifier = Modifier.testTag("support_chat_clear_confirm"),
                ) {
                    Text("Clear All", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatDialog = false }) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            },
        )
    }
}
