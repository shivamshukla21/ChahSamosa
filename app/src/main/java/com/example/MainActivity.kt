package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChahContainer
import com.example.domain.model.AppRole
import com.example.ui.auth.AuthScreen
import com.example.ui.customer.CustomerWorkspaceShell
import com.example.ui.ops.OpsWorkspaceShell
import com.example.ui.theme.ChahSamosaTheme
import com.example.ui.vendor.VendorWorkspaceShell
import com.example.ui.viewmodel.AppSessionViewModel
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.OpsViewModel
import com.example.ui.viewmodel.VendorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = ChahContainer(applicationContext)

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

                val activeSession = session
                if (activeSession == null) {
                    AuthScreen(
                        isLoading = sessionUiState.isAuthBusy,
                        error = sessionUiState.authError,
                        isBackendConfigured = sessionVm.isBackendConfigured,
                        configuredBaseUrl = sessionVm.configuredBaseUrl,
                        onLogin = sessionVm::login,
                        onRegister = sessionVm::register,
                        onClearError = sessionVm::clearAuthError,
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
                            onSwitchWorkspace = sessionVm::switchWorkspace,
                            onLoadSessions = sessionVm::loadActiveSessions,
                            onRevokeSession = sessionVm::revokeSession,
                            onLogout = sessionVm::logout,
                        )
                        AppRole.VENDOR -> VendorWorkspaceShell(
                            session = activeSession,
                            vendorViewModel = vendorVm,
                            onSwitchWorkspace = sessionVm::switchWorkspace,
                            onLogout = sessionVm::logout,
                        )
                        AppRole.OPS_ADMIN -> OpsWorkspaceShell(
                            session = activeSession,
                            opsViewModel = opsVm,
                            onSwitchWorkspace = sessionVm::switchWorkspace,
                            onLogout = sessionVm::logout,
                        )
                    }
                }
            }
        }
    }
}
