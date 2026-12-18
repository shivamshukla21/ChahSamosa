package com.chahsamosa

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chahsamosa.data.ChahContainer
import com.chahsamosa.data.remote.RazorpayCheckoutBridge
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.ui.auth.AuthScreen
import com.chahsamosa.ui.common.AppToastHost
import com.chahsamosa.ui.common.ChahSamosaAnimatedSplash
import com.chahsamosa.ui.customer.CustomerWorkspaceShell
import com.chahsamosa.ui.ops.OpsWorkspaceShell
import com.chahsamosa.ui.theme.ChahSamosaTheme
import com.chahsamosa.ui.vendor.VendorWorkspaceShell
import com.chahsamosa.ui.viewmodel.AppSessionViewModel
import com.chahsamosa.ui.viewmodel.CustomerViewModel
import com.chahsamosa.ui.viewmodel.OpsViewModel
import com.chahsamosa.ui.viewmodel.VendorViewModel
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = ChahContainer.getInstance(applicationContext)

        setContent {
            ChahSamosaTheme {
                val sessionVm: AppSessionViewModel = viewModel(
                    factory = AppSessionViewModel.Factory(container.repository),
                )
                val customerVm: CustomerViewModel = viewModel(
                    factory = CustomerViewModel.Factory(container.repository),
                )
                val vendorVm: VendorViewModel = viewModel(
                    factory = VendorViewModel.Factory(container.repository),
                )
                val opsVm: OpsViewModel = viewModel(
                    factory = OpsViewModel.Factory(container.repository),
                )

                val session by sessionVm.session.collectAsStateWithLifecycle()
                val sessionUiState by sessionVm.uiState.collectAsStateWithLifecycle()
                val selectedZoneId by sessionVm.selectedZoneId.collectAsStateWithLifecycle()
                val showSplash by sessionVm.showSplash.collectAsStateWithLifecycle()

                var showSignOutConfirm by rememberSaveable { mutableStateOf(false) }

                val activeSession = session
                LaunchedEffect(activeSession?.userId, activeSession?.activeWorkspace) {
                    container.repository.setActiveWorkspaceRole(activeSession?.activeWorkspace)
                    Log.d("ChahAuth", "Session state changed: userId=${activeSession?.userId}, workspace=${activeSession?.activeWorkspace}")
                    if (activeSession != null) {
                        sessionVm.refreshAccountProfile(forceRefresh = false)
                    } else {
                        customerVm.clearSessionState()
                        vendorVm.clearSessionState()
                        opsVm.clearSessionState()
                    }
                }

                LaunchedEffect(Unit) {
                    sessionVm.reconnectEvents.collect {
                        sessionVm.refreshBootstrap(forceRefresh = true)
                        if (sessionVm.session.value != null) {
                            sessionVm.refreshAccountProfile(forceRefresh = true)
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (activeSession == null) {
                        AuthScreen(
                            isMobileAuthBusy = sessionUiState.isMobileAuthBusy,
                            isGoogleAuthBusy = sessionUiState.isGoogleAuthBusy,
                            error = sessionUiState.authError,
                            bootstrapError = sessionUiState.bootstrapError,
                            otpBusy = sessionUiState.otpBusy,
                            otpSent = sessionUiState.otpSent,
                            otpMessage = sessionUiState.otpMessage,
                            otpIsExistingUser = sessionUiState.otpIsExistingUser,
                            pendingGoogleSignup = sessionUiState.pendingGoogleSignup,
                            isBackendConfigured = sessionVm.isBackendConfigured,
                            configuredBaseUrl = sessionVm.configuredBaseUrl,
                            isGoogleSignInConfigured = sessionVm.isGoogleSignInConfigured,
                            googleWebClientId = sessionVm.googleWebClientId,
                            onSendMobileOtp = sessionVm::sendAuthMobileOtp,
                            onVerifyMobileOtpAndSignIn = sessionVm::verifyMobileOtpAndSignIn,
                            onResetOtp = sessionVm::resetOtpState,
                            onGoogleSignIn = sessionVm::signInWithGoogle,
                            onConfirmGoogleSignup = sessionVm::confirmGoogleAccountCreation,
                            onDismissGoogleSignup = sessionVm::dismissPendingGoogleSignup,
                            onAuthValidationError = sessionVm::reportAuthError,
                            onClearError = sessionVm::clearAuthError,
                            onRetryBootstrap = { sessionVm.refreshBootstrap(forceRefresh = true) },
                        )
                    } else {
                        // Strictly separate role workspaces — dedicated shells, nav bars, screens, and ViewModels
                        when (activeSession.activeWorkspace) {
                            AppRole.CUSTOMER -> CustomerWorkspaceShell(
                                session = activeSession,
                                selectedZoneId = selectedZoneId,
                                bootstrap = sessionUiState.bootstrap,
                                sessionUiState = sessionUiState,
                                isBackendConfigured = sessionVm.isBackendConfigured,
                                configuredBaseUrl = sessionVm.configuredBaseUrl,
                                customerViewModel = customerVm,
                                onSelectZone = sessionVm::selectZone,
                                onSendContactOtp = sessionVm::sendProfileContactOtp,
                                onVerifyAndLinkContact = sessionVm::verifyAndLinkProfileContact,
                                onSwitchWorkspace = sessionVm::switchWorkspace,
                                onLoadSessions = sessionVm::loadActiveSessions,
                                onRevokeSession = sessionVm::revokeSession,
                                onLogout = { showSignOutConfirm = true },
                                onDeleteAccount = sessionVm::deleteAccount,
                            )
                            AppRole.VENDOR -> VendorWorkspaceShell(
                                session = activeSession,
                                sessionUiState = sessionUiState,
                                zones = sessionUiState.bootstrap?.zones.orEmpty(),
                                vendorViewModel = vendorVm,
                                onSendContactOtp = sessionVm::sendProfileContactOtp,
                                onVerifyAndLinkContact = sessionVm::verifyAndLinkProfileContact,
                                onSwitchWorkspace = sessionVm::switchWorkspace,
                                onLogout = { showSignOutConfirm = true },
                                onDeleteAccount = sessionVm::deleteAccount,
                            )
                            AppRole.OPS_ADMIN -> OpsWorkspaceShell(
                                session = activeSession,
                                opsViewModel = opsVm,
                                onSwitchWorkspace = sessionVm::switchWorkspace,
                                onLogout = { showSignOutConfirm = true },
                            )
                        }
                    }

                    if (showSignOutConfirm && activeSession != null) {
                        AlertDialog(
                            onDismissRequest = { showSignOutConfirm = false },
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            title = { Text("Sign Out of ChahSamosa?") },
                            text = {
                                Text(
                                    "You are signed in as ${activeSession.fullName} (${activeSession.activeWorkspace.label}). " +
                                        "Are you sure you want to sign out on this device?",
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showSignOutConfirm = false
                                        sessionVm.logout()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                    modifier = Modifier.testTag("confirm_sign_out_button"),
                                ) {
                                    Text("Sign Out", maxLines = 1, softWrap = false)
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { showSignOutConfirm = false },
                                    modifier = Modifier.testTag("cancel_sign_out_button"),
                                ) {
                                    Text("Cancel", maxLines = 1, softWrap = false)
                                }
                            },
                        )
                    }

                    // Global Red/Green Dismissible Toast Host
                    AppToastHost(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding(),
                    )

                    // Interactive, GPU-accelerated pure-Compose Kulhad Chai Splash Reveal (0 KB extra bloat)
                    ChahSamosaAnimatedSplash(
                        visible = showSplash,
                        onFinished = sessionVm::dismissSplash,
                    )
                }
            }
        }
    }

    override fun onPaymentSuccess(razorpayPaymentID: String?, paymentData: PaymentData?) {
        RazorpayCheckoutBridge.dispatchSuccess(razorpayPaymentID, paymentData)
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        RazorpayCheckoutBridge.dispatchError(code, response)
    }
}
