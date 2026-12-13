package com.example.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.domain.model.ApiResult
import com.example.domain.model.AppRole
import com.example.ui.common.BackendStatusBanner
import com.example.ui.common.ProblemErrorCard
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val INDIAN_PHONE_REGEX = Regex("^[6-9]\\d{9}$")

@Composable
fun AuthScreen(
    isLoading: Boolean,
    error: ApiResult.Error?,
    otpBusy: Boolean,
    otpSent: Boolean,
    otpMessage: String?,
    verifiedToken: String?,
    verifiedTarget: String?,
    isBackendConfigured: Boolean,
    configuredBaseUrl: String,
    isGoogleSignInConfigured: Boolean,
    googleWebClientId: String,
    onLogin: (email: String, password: String) -> Unit,
    onRegister: (fullName: String, email: String, phone: String, password: String, role: AppRole) -> Unit,
    onSendOtp: (channel: String, target: String) -> Unit,
    onVerifyOtp: (channel: String, target: String, code: String) -> Unit,
    onResetOtp: () -> Unit,
    onGoogleSignIn: (idToken: String, role: AppRole) -> Unit,
    onAuthValidationError: (code: String, title: String, detail: String) -> Unit,
    onClearError: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var selectedRole by rememberSaveable { mutableStateOf(AppRole.CUSTOMER) }
    var otpChannel by rememberSaveable { mutableStateOf("EMAIL") }
    var otpCode by rememberSaveable { mutableStateOf("") }

    val trimmedEmail = email.trim()
    val isEmailValid = EMAIL_REGEX.matches(trimmedEmail)
    val isPhoneValid = INDIAN_PHONE_REGEX.matches(phone)
    val isNameValid = fullName.trim().length >= 2
    val isPasswordValid = password.length >= 8

    val currentOtpTarget = if (otpChannel == "EMAIL") trimmedEmail.lowercase() else phone
    val isCurrentOtpTargetValid = if (otpChannel == "EMAIL") isEmailValid else isPhoneValid
    val isTargetVerified = !verifiedToken.isNullOrBlank() && verifiedTarget == currentOtpTarget

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Editorial Chai & Samosa Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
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
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xCC2B1810)),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "ZERO DELIVERY LOSS • COUNTER TOKENS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFDF7F0),
                    )
                }
            }

            BackendStatusBanner(
                isConfigured = isBackendConfigured,
                baseUrl = configuredBaseUrl,
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !isRegisterMode,
                    onClick = {
                        isRegisterMode = false
                        onClearError()
                    },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("auth_tab_signin"),
                ) {
                    Text("Sign In")
                }
                SegmentedButton(
                    selected = isRegisterMode,
                    onClick = {
                        isRegisterMode = true
                        onClearError()
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("auth_tab_signup"),
                ) {
                    Text("Create Account")
                }
            }

            if (error != null) {
                ProblemErrorCard(error = error)
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (isRegisterMode) "Choose Account Type (Strictly Separate)" else "Account Workspace",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilterChip(
                            selected = selectedRole == AppRole.CUSTOMER,
                            onClick = { selectedRole = AppRole.CUSTOMER },
                            label = { Text("Customer") },
                            leadingIcon = { Icon(Icons.Rounded.LocalCafe, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("register_role_customer"),
                        )
                        FilterChip(
                            selected = selectedRole == AppRole.VENDOR,
                            onClick = { selectedRole = AppRole.VENDOR },
                            label = { Text("Tapri Owner") },
                            leadingIcon = { Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("register_role_vendor"),
                        )
                    }

                    // Google OAuth Sign-In via Jetpack Credential Manager
                    OutlinedButton(
                        onClick = {
                            onClearError()
                            if (!isGoogleSignInConfigured) {
                                onAuthValidationError(
                                    "GOOGLE_OAUTH_NOT_SET",
                                    "Google Sign-In Setup Needed",
                                    "Set GOOGLE_WEB_CLIENT_ID in .env / AI Studio Secrets and in Cloudflare Worker Secrets (npx wrangler secret put GOOGLE_WEB_CLIENT_ID).",
                                )
                                return@OutlinedButton
                            }
                            scope.launch {
                                try {
                                    val credentialManager = CredentialManager.create(context)
                                    val googleIdOption = GetSignInWithGoogleOption.Builder(googleWebClientId)
                                        .build()
                                    val request = GetCredentialRequest.Builder()
                                        .addCredentialOption(googleIdOption)
                                        .build()
                                    val result = credentialManager.getCredential(
                                        request = request,
                                        context = context,
                                    )
                                    val googleCred = GoogleIdTokenCredential.createFrom(result.credential.data)
                                    onGoogleSignIn(googleCred.idToken, selectedRole)
                                } catch (_: GetCredentialCancellationException) {
                                    // User cancelled Google Sign-In picker
                                } catch (e: Exception) {
                                    onAuthValidationError(
                                        "GOOGLE_SIGNIN_FAILED",
                                        "Google Sign-In Error",
                                        e.localizedMessage ?: "Could not complete Google OAuth sign-in on this device.",
                                    )
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_google_button"),
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRegisterMode) {
                                "Continue with Google (${if (selectedRole == AppRole.VENDOR) "Vendor" else "Customer"})"
                            } else {
                                "Continue with Google"
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "OR EMAIL / MOBILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    if (isRegisterMode) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            isError = fullName.isNotEmpty() && !isNameValid,
                            supportingText = if (fullName.isNotEmpty() && !isNameValid) {
                                { Text("Enter at least 2 characters") }
                            } else {
                                null
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_fullname_input"),
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = {
                                val cleaned = it.filter { ch -> ch.isDigit() }.take(10)
                                if (cleaned != phone && otpChannel == "PHONE") onResetOtp()
                                phone = cleaned
                            },
                            label = { Text("10-Digit Indian Mobile Number") },
                            placeholder = { Text("e.g. 9876543210") },
                            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                            isError = phone.isNotEmpty() && !isPhoneValid,
                            supportingText = if (phone.isNotEmpty() && !isPhoneValid) {
                                { Text("Must be a valid 10-digit Indian mobile starting with 6, 7, 8, or 9") }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_phone_input"),
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            if (it.trim().lowercase() != trimmedEmail.lowercase() && otpChannel == "EMAIL") {
                                onResetOtp()
                            }
                            email = it
                        },
                        label = { Text("Email Address") },
                        placeholder = { Text("name@example.com") },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        isError = email.isNotEmpty() && !isEmailValid,
                        supportingText = if (email.isNotEmpty() && !isEmailValid) {
                            { Text("Enter a valid email address (e.g. rahul@gmail.com)") }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input"),
                    )

                    // Real OTP Verification Panel (Email or Mobile SMS via Cloudflare Worker)
                    if (isRegisterMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isTargetVerified) Icons.Rounded.CheckCircle else Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = if (isTargetVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = if (isTargetVerified) "Verified via OTP" else "Verify Contact via OTP",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isTargetVerified) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = otpChannel == "EMAIL",
                                            onClick = {
                                                otpChannel = "EMAIL"
                                                otpCode = ""
                                                onResetOtp()
                                            },
                                            label = { Text("Email") },
                                        )
                                        FilterChip(
                                            selected = otpChannel == "PHONE",
                                            onClick = {
                                                otpChannel = "PHONE"
                                                otpCode = ""
                                                onResetOtp()
                                            },
                                            label = { Text("Mobile") },
                                        )
                                    }
                                }

                                if (!isTargetVerified) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedButton(
                                            onClick = { onSendOtp(otpChannel, currentOtpTarget) },
                                            enabled = !otpBusy && isCurrentOtpTargetValid,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("auth_send_otp_button"),
                                        ) {
                                            if (otpBusy && !otpSent) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Text(if (otpSent) "Resend OTP" else "Send ${if (otpChannel == "EMAIL") "Email" else "SMS"} OTP")
                                            }
                                        }
                                    }
                                }

                                if (!otpMessage.isNullOrBlank()) {
                                    Text(
                                        text = otpMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }

                                if (otpSent && !isTargetVerified) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedTextField(
                                            value = otpCode,
                                            onValueChange = { otpCode = it.filter { ch -> ch.isDigit() }.take(6) },
                                            label = { Text("6-Digit OTP") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("auth_otp_input"),
                                        )
                                        Button(
                                            onClick = { onVerifyOtp(otpChannel, currentOtpTarget, otpCode) },
                                            enabled = !otpBusy && otpCode.length == 6,
                                            modifier = Modifier
                                                .height(52.dp)
                                                .testTag("auth_verify_otp_button"),
                                        ) {
                                            Text("Verify")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (min 8 chars)") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                )
                            }
                        },
                        isError = password.isNotEmpty() && !isPasswordValid,
                        supportingText = if (password.isNotEmpty() && !isPasswordValid) {
                            { Text("Password must be at least 8 characters") }
                        } else {
                            null
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input"),
                    )

                    Spacer(Modifier.height(2.dp))

                    Button(
                        onClick = {
                            if (isRegisterMode) {
                                onRegister(fullName.trim(), trimmedEmail, phone, password, selectedRole)
                            } else {
                                onLogin(trimmedEmail, password)
                            }
                        },
                        enabled = !isLoading && isEmailValid && isPasswordValid &&
                            (!isRegisterMode || (isNameValid && isPhoneValid)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("auth_submit_button"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(
                                if (isRegisterMode) {
                                    "Create ${if (selectedRole == AppRole.VENDOR) "Vendor" else "Customer"} Account"
                                } else {
                                    "Sign In Securely"
                                },
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp).padding(top = 2.dp),
                        )
                        Text(
                            text = "Strict single-role accounts & single active session: signing in automatically revokes older sessions on this device and other devices via Cloudflare D1 + KV.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
