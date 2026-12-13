package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.domain.model.ApiResult
import com.example.domain.model.AppRole
import com.example.ui.common.AuthLegalFooterNotice
import com.example.ui.common.BackendStatusBanner
import com.example.ui.common.ProblemErrorCard
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val INDIAN_PHONE_REGEX = Regex("^[6-9]\\d{9}$")

@Composable
fun AuthScreen(
    isMobileAuthBusy: Boolean,
    isGoogleAuthBusy: Boolean,
    error: ApiResult.Error?,
    bootstrapError: ApiResult.Error? = null,
    otpBusy: Boolean,
    otpSent: Boolean,
    otpMessage: String?,
    otpIsExistingUser: Boolean,
    isBackendConfigured: Boolean,
    configuredBaseUrl: String,
    isGoogleSignInConfigured: Boolean,
    googleWebClientId: String,
    onSendMobileOtp: (phone: String, role: AppRole) -> Unit,
    onVerifyMobileOtpAndSignIn: (phone: String, otpCode: String, fullName: String, role: AppRole) -> Unit,
    onResetOtp: () -> Unit,
    onGoogleSignIn: (idToken: String, role: AppRole) -> Unit,
    onAuthValidationError: (code: String, title: String, detail: String) -> Unit,
    onClearError: () -> Unit,
    onRetryBootstrap: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var otpCode by rememberSaveable { mutableStateOf("") }
    var selectedRole by rememberSaveable { mutableStateOf(AppRole.CUSTOMER) }
    var googlePickerBusy by remember { mutableStateOf(false) }

    LaunchedEffect(error) {
        if (error != null) {
            scrollState.animateScrollTo(0)
        }
    }

    val isPhoneValid = INDIAN_PHONE_REGEX.matches(phone)
    val isPhoneError = phone.isNotEmpty() && (phone.first() !in '6'..'9' || (phone.length == 10 && !isPhoneValid))
    val isNameValid = fullName.trim().length >= 2
    val isOtpComplete = otpCode.length == 6
    val anyAuthBusy = isMobileAuthBusy || isGoogleAuthBusy || googlePickerBusy || otpBusy
    val showGoogleSpinner = googlePickerBusy || isGoogleAuthBusy

    val validGreen = MaterialTheme.colorScheme.tertiary
    val validFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = validGreen,
        unfocusedBorderColor = validGreen,
        focusedLabelColor = validGreen,
        unfocusedLabelColor = validGreen,
        focusedLeadingIconColor = validGreen,
        unfocusedLeadingIconColor = validGreen,
    )
    val defaultFieldColors = OutlinedTextFieldDefaults.colors()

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
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Editorial Chai & Samosa Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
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
                            text = "DELHI NCR PHASE 1 • LOCAL TAPRIS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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

            if (isBackendConfigured && bootstrapError != null) {
                ProblemErrorCard(
                    error = ApiResult.Error(
                        code = bootstrapError.code,
                        title = "Backend URL Error (${bootstrapError.httpStatus ?: "Offline"})",
                        detail = "App is calling $configuredBaseUrl which returned: ${bootstrapError.detail}. Verify CHAH_API_BASE_URL in AI Studio Secrets matches your deployed Wrangler URL.",
                        httpStatus = bootstrapError.httpStatus,
                    ),
                    onRetry = onRetryBootstrap,
                )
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
                        text = "Sign In or Create Account",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Instant passwordless sign-in with Mobile SMS OTP or Google. No passwords to remember.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = "Choose Workspace Role",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilterChip(
                            selected = selectedRole == AppRole.CUSTOMER,
                            onClick = {
                                if (selectedRole != AppRole.CUSTOMER) {
                                    selectedRole = AppRole.CUSTOMER
                                    otpCode = ""
                                    onResetOtp()
                                    onClearError()
                                }
                            },
                            label = {
                                Text(
                                    text = "Customer",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.LocalCafe,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("register_role_customer"),
                        )
                        FilterChip(
                            selected = selectedRole == AppRole.VENDOR,
                            onClick = {
                                if (selectedRole != AppRole.VENDOR) {
                                    selectedRole = AppRole.VENDOR
                                    otpCode = ""
                                    onResetOtp()
                                    onClearError()
                                }
                            },
                            label = {
                                Text(
                                    text = "Tapri Owner",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("register_role_vendor"),
                        )
                    }

                    // Unified Mobile SMS OTP Sign-In / Sign-Up (Green border on valid 10-digit Indian mobile; no red while typing)
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { raw ->
                            val cleaned = raw.filter(Char::isDigit).take(10)
                            if (cleaned != phone) {
                                otpCode = ""
                                onResetOtp()
                                onClearError()
                            }
                            phone = cleaned
                        },
                        label = { Text("10-Digit Mobile Number", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text("e.g. 9876543210") },
                        prefix = { Text("+91 ") },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        trailingIcon = if (isPhoneValid) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Valid 10-digit mobile number",
                                    tint = validGreen,
                                )
                            }
                        } else {
                            null
                        },
                        isError = isPhoneError,
                        colors = if (isPhoneValid) validFieldColors else defaultFieldColors,
                        supportingText = {
                            when {
                                isPhoneError -> Text("Indian mobile numbers must start with 6, 7, 8, or 9")
                                isPhoneValid -> Text("Valid mobile number ready for SMS OTP", color = validGreen)
                                phone.isNotEmpty() -> Text("${phone.length}/10 digits entered")
                                else -> Text("Existing users sign in; new numbers auto-create an account.")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_phone_input"),
                    )

                    if (!otpSent) {
                        Button(
                            onClick = {
                                onClearError()
                                onSendMobileOtp(phone, selectedRole)
                            },
                            enabled = !anyAuthBusy && isPhoneValid,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_send_otp_button"),
                        ) {
                            if (otpBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Sending OTP...", maxLines = 1, softWrap = false)
                            } else {
                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Send SMS OTP", maxLines = 1, softWrap = false)
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = validGreen,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (otpIsExistingUser) {
                                            "Welcome back! Enter SMS OTP"
                                        } else {
                                            "New account — enter name & OTP"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                if (!otpMessage.isNullOrBlank()) {
                                    Text(
                                        text = otpMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = validGreen,
                                    )
                                }

                                if (!otpIsExistingUser) {
                                    OutlinedTextField(
                                        value = fullName,
                                        onValueChange = { fullName = it },
                                        label = { Text("Full Name", maxLines = 1) },
                                        placeholder = { Text("Enter your name") },
                                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                        trailingIcon = if (isNameValid) {
                                            {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = "Valid name",
                                                    tint = validGreen,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        colors = if (isNameValid) validFieldColors else defaultFieldColors,
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("auth_fullname_input"),
                                    )
                                }

                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                                    label = { Text("6-Digit SMS OTP", maxLines = 1) },
                                    placeholder = { Text("123456") },
                                    trailingIcon = if (isOtpComplete) {
                                        {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "6 digits entered",
                                                tint = validGreen,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    colors = if (isOtpComplete) validFieldColors else defaultFieldColors,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_otp_input"),
                                )

                                Button(
                                    onClick = {
                                        onClearError()
                                        onVerifyMobileOtpAndSignIn(phone, otpCode, fullName.trim(), selectedRole)
                                    },
                                    enabled = !anyAuthBusy && isPhoneValid && isOtpComplete &&
                                        (otpIsExistingUser || isNameValid),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_submit_button"),
                                ) {
                                    if (isMobileAuthBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Verifying OTP...", maxLines = 1, softWrap = false)
                                    } else {
                                        Text(
                                            text = if (otpIsExistingUser) "Verify & Sign In" else "Verify & Create Account",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = {
                                            otpCode = ""
                                            onResetOtp()
                                            onClearError()
                                        },
                                        enabled = !anyAuthBusy,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("auth_change_phone_button"),
                                    ) {
                                        Text("Change Number", maxLines = 1, softWrap = false)
                                    }
                                    TextButton(
                                        onClick = {
                                            otpCode = ""
                                            onClearError()
                                            onSendMobileOtp(phone, selectedRole)
                                        },
                                        enabled = !anyAuthBusy && isPhoneValid,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("auth_resend_otp_button"),
                                    ) {
                                        Text(
                                            text = if (otpBusy) "Resending..." else "Resend OTP",
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (error != null) {
                        Text(
                            text = "${error.title}: ${error.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("auth_inline_error_text"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "OR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    // 1-Tap Instant Google OAuth (isolated spinner — never spins during Mobile OTP login!)
                    OutlinedButton(
                        onClick = {
                            onClearError()
                            if (!isGoogleSignInConfigured) {
                                onAuthValidationError(
                                    "GOOGLE_OAUTH_NOT_SET",
                                    "Google Sign-In Setup Needed",
                                    "Set GOOGLE_WEB_CLIENT_ID in .env / AI Studio Secrets and in Cloudflare Worker Secrets.",
                                )
                                return@OutlinedButton
                            }
                            val activity = context.findActivity()
                            if (activity == null) {
                                onAuthValidationError(
                                    "GOOGLE_ACTIVITY_MISSING",
                                    "Google Sign-In Unavailable",
                                    "Could not attach Google Sign-In picker to the current screen.",
                                )
                                return@OutlinedButton
                            }
                            scope.launch {
                                googlePickerBusy = true
                                Log.d("ChahAuth", "Google Sign-In tapped: role=$selectedRole, baseUrl=$configuredBaseUrl, clientIdPrefix=${googleWebClientId.take(18)}...")
                                try {
                                    val credentialManager = CredentialManager.create(activity)
                                    val googleIdOption = GetSignInWithGoogleOption.Builder(googleWebClientId)
                                        .build()
                                    val request = GetCredentialRequest.Builder()
                                        .addCredentialOption(googleIdOption)
                                        .build()
                                    val result = credentialManager.getCredential(
                                        request = request,
                                        context = activity,
                                    )
                                    val credential = result.credential
                                    Log.d("ChahAuth", "Credential received: class=${credential.javaClass.simpleName}, type=${credential.type}")
                                    if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                                        Log.d("ChahAuth", "Parsed Google ID token (len=${googleCred.idToken.length}); sending to backend...")
                                        onGoogleSignIn(googleCred.idToken, selectedRole)
                                    } else {
                                        Log.e("ChahAuth", "Unexpected credential type: ${credential.type}")
                                        onAuthValidationError(
                                            "GOOGLE_UNEXPECTED_CREDENTIAL",
                                            "Unexpected Google Credential",
                                            "Received unsupported credential type: ${credential.type}",
                                        )
                                    }
                                } catch (e: GoogleIdTokenParsingException) {
                                    Log.e("ChahAuth", "Google ID token parse failed", e)
                                    onAuthValidationError(
                                        "GOOGLE_TOKEN_PARSE_ERROR",
                                        "Google Token Parse Error",
                                        e.localizedMessage ?: "Failed to parse Google ID token.",
                                    )
                                } catch (e: GetCredentialCancellationException) {
                                    val reason = e.errorMessage?.toString()?.trim().orEmpty()
                                    Log.w("ChahAuth", "Google Sign-In cancelled/aborted: reason=$reason", e)
                                    onAuthValidationError(
                                        "GOOGLE_SIGNIN_CANCELLED",
                                        "Google Sign-In Did Not Complete",
                                        buildString {
                                            append("Google Sign-In closed")
                                            if (reason.isNotBlank()) append(" ($reason)")
                                            append(". If you selected an account and it closed immediately, verify your local debug keystore SHA-1 is registered in an Android OAuth 2.0 Client ID (package: com.aistudio.chahsamosa.kpxmvr) in the same Google Cloud project as your Web Client ID.")
                                        },
                                    )
                                } catch (e: NoCredentialException) {
                                    Log.e("ChahAuth", "Google Sign-In NoCredentialException: ${e.errorMessage}", e)
                                    onAuthValidationError(
                                        "GOOGLE_NO_ACCOUNT",
                                        "No Google Account Found",
                                        "Add a Google account in device Settings or use Mobile SMS OTP above. Details: ${e.errorMessage ?: e.localizedMessage ?: "No matching credential."}",
                                    )
                                } catch (e: GetCredentialException) {
                                    Log.e("ChahAuth", "Google Sign-In GetCredentialException (${e.type}): ${e.errorMessage}", e)
                                    onAuthValidationError(
                                        "GOOGLE_SIGNIN_FAILED",
                                        "Google Sign-In Error",
                                        "${e.errorMessage ?: e.localizedMessage ?: "Google Credential Manager error"} (${e.type})",
                                    )
                                } catch (e: Exception) {
                                    Log.e("ChahAuth", "Google Sign-In unexpected exception", e)
                                    onAuthValidationError(
                                        "GOOGLE_SIGNIN_FAILED",
                                        "Google Sign-In Error",
                                        e.localizedMessage ?: "Could not complete Google OAuth sign-in on this device.",
                                    )
                                } finally {
                                    googlePickerBusy = false
                                }
                            }
                        },
                        enabled = !anyAuthBusy,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_google_button"),
                    ) {
                        if (showGoogleSpinner) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Connecting with Google...", maxLines = 1, softWrap = false)
                        } else {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Continue with Google",
                                maxLines = 1,
                                softWrap = false,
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
                            modifier = Modifier
                                .size(16.dp)
                                .padding(top = 2.dp),
                        )
                        Text(
                            text = "Both Mobile SMS OTP and Email OTP must be verified in Profile before placing orders or running a Tapri counter. Signing in automatically logs out older device sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            AuthLegalFooterNotice()
        }
    }
}
