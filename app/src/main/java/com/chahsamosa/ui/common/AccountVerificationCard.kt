package com.chahsamosa.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.ui.theme.JetBrainsMonoFontFamily

private val UnverifiedAmberText = Color(0xFFE65100)
private val UnverifiedAmberBg = Color(0xFFFFF3E0)
private val VerifiedGreen = Color(0xFF1B7A3E)

@Composable
fun AccountVerificationCard(
    session: UserSessionProfile,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onSendContactOtp: (channel: String, target: String) -> Unit,
    onVerifyAndLinkContact: (channel: String, target: String, otpCode: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingChannel by remember { mutableStateOf<String?>(null) }
    var targetInput by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var otpRequested by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("account_verification_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (session.isDualVerified) VerifiedGreen.copy(alpha = 0.45f)
            else UnverifiedAmberText.copy(alpha = 0.55f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Account Identity & Verification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "ID: ${session.userId} • ${session.activeWorkspace.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (session.isDualVerified) VerifiedGreen.copy(alpha = 0.14f)
                    else UnverifiedAmberBg,
                ) {
                    Text(
                        text = if (session.isDualVerified) "VERIFIED" else "PENDING",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (session.isDualVerified) VerifiedGreen else UnverifiedAmberText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            HorizontalDivider()

            // Mobile Number Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = if (session.phoneVerified) VerifiedGreen else UnverifiedAmberText,
                    )
                    Column {
                        Text(
                            text = if (session.phone.isNotBlank()) "+91-${session.phone}" else "Mobile not linked yet",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (session.phoneVerified) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (session.phoneVerified) VerifiedGreen else UnverifiedAmberText,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (session.phoneVerified) "Mobile OTP Verified" else "Unverified • Verify via OTP",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (session.phoneVerified) VerifiedGreen else UnverifiedAmberText,
                            )
                        }
                    }
                }
                if (!session.phoneVerified) {
                    OutlinedButton(
                        onClick = {
                            editingChannel = "PHONE"
                            targetInput = session.phone
                            otpCode = ""
                            otpRequested = false
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("verify_mobile_profile_button"),
                    ) {
                        Text("Verify", maxLines = 1, softWrap = false)
                    }
                }
            }

            // Email Row (Users can verify OR change email anytime with OTP)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        tint = if (session.emailVerified) VerifiedGreen else UnverifiedAmberText,
                    )
                    Column {
                        Text(
                            text = session.email.ifBlank { "Email not linked yet" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (session.emailVerified) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (session.emailVerified) VerifiedGreen else UnverifiedAmberText,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (session.emailVerified) "Email OTP Verified" else "Unverified • Verify via OTP",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (session.emailVerified) VerifiedGreen else UnverifiedAmberText,
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        editingChannel = "EMAIL"
                        targetInput = session.email
                        otpCode = ""
                        otpRequested = false
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("verify_or_change_email_button"),
                ) {
                    if (session.emailVerified) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Change", maxLines = 1, softWrap = false)
                    } else {
                        Text("Verify", maxLines = 1, softWrap = false)
                    }
                }
            }

            // Inline OTP Verification Editor
            editingChannel?.let { channel ->
                HorizontalDivider()
                val isPhone = channel == "PHONE"
                val validGreen = MaterialTheme.colorScheme.tertiary
                val validColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = validGreen,
                    unfocusedBorderColor = validGreen,
                    focusedLabelColor = validGreen,
                    unfocusedLabelColor = validGreen,
                )
                val defaultColors = OutlinedTextFieldDefaults.colors()
                val isTargetValid = if (isPhone) {
                    targetInput.length == 10 && targetInput.first() in '6'..'9'
                } else {
                    targetInput.contains("@") && targetInput.substringAfter("@").contains(".")
                }
                val isTargetError = isPhone && targetInput.isNotEmpty() && targetInput.first() !in '6'..'9'
                val isOtpComplete = otpCode.length == 6

                Text(
                    text = if (isPhone) "Verify 10-Digit Mobile via SMS OTP" else "Verify / Change Email via Email OTP",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = {
                        targetInput = if (isPhone) it.filter(Char::isDigit).take(10) else it.trim()
                        otpRequested = false
                    },
                    label = { Text(if (isPhone) "10-digit Mobile Number" else "Email Address", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    prefix = if (isPhone) ({ Text("+91 ") }) else null,
                    trailingIcon = if (isTargetValid) {
                        { Icon(Icons.Rounded.CheckCircle, contentDescription = "Valid input", tint = validGreen) }
                    } else null,
                    isError = isTargetError,
                    colors = if (isTargetValid) validColors else defaultColors,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPhone) KeyboardType.Phone else KeyboardType.Email,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_contact_target_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            onSendContactOtp(channel, targetInput)
                            otpRequested = true
                        },
                        enabled = !isBusy && isTargetValid,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("profile_send_otp_button"),
                    ) {
                        Text(if (otpRequested) "Resend OTP" else "Send OTP", maxLines = 1, softWrap = false)
                    }
                    TextButton(
                        onClick = {
                            editingChannel = null
                            otpRequested = false
                            otpCode = ""
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                }

                if (otpRequested) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("6-digit OTP", maxLines = 1) },
                            trailingIcon = if (isOtpComplete) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = "6 digits entered", tint = validGreen) }
                            } else null,
                            colors = if (isOtpComplete) validColors else defaultColors,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_otp_code_input"),
                        )
                        Button(
                            onClick = { onVerifyAndLinkContact(channel, targetInput, otpCode) },
                            enabled = !isBusy && isOtpComplete,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(52.dp).testTag("profile_confirm_otp_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text("Confirm", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium,
                )
            }
            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
