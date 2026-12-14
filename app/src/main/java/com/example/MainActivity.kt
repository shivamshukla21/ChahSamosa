package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChahContainer
import com.example.data.remote.RazorpayCheckoutBridge
import com.example.domain.model.AppRole
import com.example.ui.auth.AuthScreen
import com.example.ui.common.AppToastHost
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
import kotlinx.coroutines.delay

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
                val splashScale = remember { Animatable(0.86f) }
                LaunchedEffect(Unit) {
                    splashScale.animateTo(
                        targetValue = 1.0f,
                        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                    )
                    delay(220L)
                    showSplash = false
                }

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

                    // Lightweight pure-Compose Warm Chai Splash Reveal (<600ms, 0 extra APK bloat)
                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(240)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF3E1F0F), Color(0xFF6B3116), Color(0xFF2B140A)),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.scale(splashScale.value),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFFE0B2).copy(alpha = 0.16f),
                                    modifier = Modifier.size(84.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalCafe,
                                            contentDescription = "ChahSamosa",
                                            tint = Color(0xFFFFCC80),
                                            modifier = Modifier.size(44.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "ChahSamosa",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFFF8F0),
                                )
                                Text(
                                    text = "Hot Tapri Chai & Samosa, Zero Queue",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFFCC80),
                                )
                            }
                        }
                    }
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
