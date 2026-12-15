package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChahContainer
import com.example.data.remote.RazorpayCheckoutBridge
import com.example.domain.model.AppRole
import com.example.ui.auth.AuthScreen
import com.example.ui.common.AppToastHost
import com.example.ui.common.ChahSamosaAnimatedSplash
import com.example.ui.customer.CustomerWorkspaceShell
import com.example.ui.ops.OpsWorkspaceShell
import com.example.ui.theme.ChahSamosaTheme
import com.example.ui.vendor.VendorWorkspaceShell
import com.example.ui.viewmodel.AppSessionViewModel
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.OpsViewModel
import com.example.ui.viewmodel.VendorViewModel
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

                var showSplash by remember { mutableStateOf(true) }

                val activeSession = session
                LaunchedEffect(activeSession?.userId) {
                    Log.d("ChahAuth", "Session state changed: userId=${activeSession?.userId}, workspace=${activeSession?.activeWorkspace}")
                    if (activeSession != null) {
                        sessionVm.refreshAccountProfile(forceRefresh = false)
                    } else {
                        customerVm.clearSessionState()
                        vendorVm.clearSessionState()
                        opsVm.clearSessionState()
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
                                onLogout = sessionVm::logout,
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
                                onLogout = sessionVm::logout,
                                onDeleteAccount = sessionVm::deleteAccount,
                            )
                            AppRole.OPS_ADMIN -> OpsWorkspaceShell(
                                session = activeSession,
                                opsViewModel = opsVm,
                                onSwitchWorkspace = sessionVm::switchWorkspace,
                                onLogout = sessionVm::logout,
                            )
                        }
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
                        onFinished = { showSplash = false },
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
