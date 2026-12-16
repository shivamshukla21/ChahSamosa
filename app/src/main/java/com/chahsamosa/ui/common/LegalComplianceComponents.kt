package com.chahsamosa.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private enum class LegalDocType(val title: String, val body: String) {
    PRIVACY(
        title = "Privacy Policy (DPDP Act 2023)",
        body = """
ChahSamosa respects your privacy under India's Digital Personal Data Protection (DPDP) Act, 2023.

1. Data We Collect:
• Account identity: Full name, 10-digit mobile number, and email address verified via OTP.
• Location: Approximate/precise GPS solely when you tap "Near Me", capture your Tapri counter map pin, or place a Walk-In counter order.
• Vendor e-KYC: PAN and Aadhaar OTP verification are processed via authorized verification gateways (Cashfree). Per UIDAI guidelines, your full 12-digit Aadhaar number is NEVER stored in our database — only the masked last 4 digits and verification status are retained.

2. Payments & Financial Security:
• All UPI payments are processed directly by RBI-licensed Payment Aggregator Razorpay. ChahSamosa does not store card numbers, UPI PINs, or hold prepaid cash balances.

3. Your Rights & Account Deletion:
• You may request immediate account deletion anytime directly inside Profile → Legal & Compliance → "Delete My Account". Personal identifiers are anonymized and active sessions are revoked immediately, while statutory GST/tax invoices are retained strictly as required by Indian law.

Grievance Officer:
ChahSamosa Support Desk (Delhi NCR, India)
Email: shivamshukla.ps.21@gmail.com
Response SLA: Within 48 hours (resolution within 15 days).
        """.trimIndent(),
    ),
    TERMS(
        title = "Terms of Service",
        body = """
1. Marketplace Intermediary Role:
ChahSamosa operates strictly as an online discovery, digital pickup token, and technology marketplace connecting customers with independent local food counters (Tapris) in Delhi NCR. Food preparation, ingredient sourcing, hygiene, and FSSAI compliance are the sole responsibility of each registered vendor.

2. Account Integrity:
• Customers and Tapri owners must maintain verified Mobile and Email contacts before placing orders or accepting settlements.
• Vendors must maintain accurate GPS counter pins, live stock counts, and valid PAN + Aadhaar e-KYC before EOD payouts release.

3. Pricing & Loyalty:
• Orders are paid directly via Razorpay UPI (0% MDR).
• ChahPass (₹99/30 days) grants ₹5 instant discount on qualifying orders ≥ ₹25 plus bonus ChahCoins.
• ChahCoins are closed loyalty points (1 coin = ₹1 discount, up to 20% of order value) with no cash redemption value.

4. Governing Law:
These terms are governed by the laws of India, with exclusive jurisdiction of courts in New Delhi, India.
        """.trimIndent(),
    ),
    REFUND(
        title = "Cancellation & Refund Policy",
        body = """
1. Order Cancellation:
• Customers may cancel any paid order directly from the Tokens tab before the vendor starts preparing it (while order status is NEW).
• Upon cancellation, an automatic Razorpay UPI refund is initiated to the original payment source and any redeemed ChahCoins are restored immediately.

2. Refund Timelines:
• UPI refunds typically reflect in the customer's bank account within 3–5 business days, depending on the customer's bank and NPCI settlement cycle.

3. Spills, Wrong Items & Disputes:
• If a counter is closed or an order is rejected by the vendor, a 100% refund is initiated automatically.
• For quality or spill issues, contact AI Help & Support or email our Grievance Officer within 24 hours with your Token Code and Razorpay Payment ID.

4. ChahPass Membership:
• ChahPass monthly membership fees (₹99) are non-refundable once activated and bonus ChahCoins are credited, except in cases of duplicate/erroneous technical charges.
        """.trimIndent(),
    ),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LegalComplianceCard(
    isDeletingAccount: Boolean,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeDoc by remember { mutableStateOf<LegalDocType?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("legal_compliance_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Legal, Refunds & Data Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "DPDP Act 2023 • Razorpay Refund Policy • Play Store Compliance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { activeDoc = LegalDocType.PRIVACY },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("open_privacy_policy_button"),
                ) {
                    Text("Privacy", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = { activeDoc = LegalDocType.TERMS },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("open_terms_button"),
                ) {
                    Text("Terms", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = { activeDoc = LegalDocType.REFUND },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("open_refund_policy_button"),
                ) {
                    Text("Refund Policy", maxLines = 1, softWrap = false)
                }
            }

            Text(
                text = "Grievance Officer: shivamshukla.ps.21@gmail.com • Delhi NCR, India",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                enabled = !isDeletingAccount,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_my_account_button"),
            ) {
                if (isDeletingAccount) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.error)
                } else {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Delete My Account",
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    activeDoc?.let { doc ->
        LegalDocumentDialog(doc = doc, onDismiss = { activeDoc = null })
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = {
                Text(
                    "Your personal details (name, mobile, email) and active sessions will be permanently anonymized and deleted. Any active tapri listing will be closed. Statutory tax records are retained only as required by Indian law. This cannot be undone.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_account_button"),
                ) {
                    Text("Yes, Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun AuthLegalFooterNotice(modifier: Modifier = Modifier) {
    var activeDoc by remember { mutableStateOf<LegalDocType?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                Icons.Rounded.Gavel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "By continuing, you agree to ChahSamosa policies:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { activeDoc = LegalDocType.TERMS }) { Text("Terms") }
            TextButton(onClick = { activeDoc = LegalDocType.PRIVACY }) { Text("Privacy") }
            TextButton(onClick = { activeDoc = LegalDocType.REFUND }) { Text("Refunds") }
        }
    }

    activeDoc?.let { doc ->
        LegalDocumentDialog(doc = doc, onDismiss = { activeDoc = null })
    }
}

@Composable
private fun LegalDocumentDialog(
    doc: LegalDocType,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(doc.title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(doc.body, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Got It") }
        },
    )
}
