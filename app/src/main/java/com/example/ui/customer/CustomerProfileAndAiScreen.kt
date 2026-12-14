package com.example.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppRole
import com.example.domain.model.UserSessionProfile
import com.example.ui.common.AccountVerificationCard
import com.example.ui.common.LegalComplianceCard
import com.example.ui.common.ProblemErrorCard
import com.example.ui.common.WorkspaceSwitcherChip
import com.example.ui.viewmodel.AppSessionUiState
import com.example.ui.viewmodel.CustomerUiState

@Composable
fun CustomerProfileAndAiScreen(
    session: UserSessionProfile,
    customerState: CustomerUiState,
    sessionUiState: AppSessionUiState,
    onLoadSessions: (Boolean) -> Unit,
    onRevokeSession: (String) -> Unit,
    onSendChat: (String) -> Unit,
    onDeleteChatMessage: (String) -> Unit,
    onClearAllChat: () -> Unit,
    onSendContactOtp: (channel: String, target: String) -> Unit,
    onVerifyAndLinkContact: (channel: String, target: String, otpCode: String) -> Unit,
    onSwitchWorkspace: (AppRole) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    var chatInput by rememberSaveable { mutableStateOf("") }
    var showClearChatDialog by remember { mutableStateOf(false) }
    val quickPrompts = listOf(
        "Where is my active token?",
        "How do I cancel an order and get a Razorpay UPI refund?",
        "How does ChahPass 5% off & ChahCoins work?",
        "Recommend a high-hygiene tapri nearby",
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

        // Cloudflare Workers AI Help & Support Assistant
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("AI Help & Support (Cloudflare Workers AI)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Context-aware on your live order, ChahPass, refunds & tapris",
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
                                label = { Text(prompt) },
                            )
                        }
                    }

                    if (customerState.chatError != null) {
                        ProblemErrorCard(error = customerState.chatError)
                    }

                    customerState.chatMessages.forEach { msg ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 10.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(top = 4.dp)) {
                                    Text(
                                        text = if (msg.isUser) "You" else "ChahSamosa Assistant",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(
                                    onClick = { onDeleteChatMessage(msg.id) },
                                    modifier = Modifier.testTag("delete_chat_msg_${msg.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete chat message",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = { Text("Ask about order, refund, ChahPass...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("support_chat_input"),
                        )
                        Button(
                            onClick = {
                                if (chatInput.isNotBlank()) {
                                    onSendChat(chatInput)
                                    chatInput = ""
                                }
                            },
                            enabled = !customerState.chatSending && chatInput.isNotBlank(),
                            modifier = Modifier.height(52.dp).testTag("support_chat_send"),
                        ) {
                            if (customerState.chatSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send support message")
                            }
                        }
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
                IconButton(
                    onClick = { onLoadSessions(true) },
                    modifier = Modifier.testTag("sessions_refresh_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh active sessions")
                }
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
