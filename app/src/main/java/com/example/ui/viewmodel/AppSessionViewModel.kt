package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ChahSamosaRepository
import com.example.domain.model.ActiveSession
import com.example.domain.model.ApiResult
import com.example.domain.model.AppRole
import com.example.domain.model.BootstrapConfig
import com.example.domain.model.UserSessionProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppSessionUiState(
    val isAuthBusy: Boolean = false,
    val authError: ApiResult.Error? = null,
    val otpBusy: Boolean = false,
    val otpSent: Boolean = false,
    val otpMessage: String? = null,
    val verifiedToken: String? = null,
    val verifiedTarget: String? = null,
    val bootstrap: BootstrapConfig? = null,
    val bootstrapFromCache: Boolean = false,
    val bootstrapError: ApiResult.Error? = null,
    val sessions: List<ActiveSession> = emptyList(),
    val sessionsLoading: Boolean = false,
    val sessionError: ApiResult.Error? = null,
)

class AppSessionViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    val session: StateFlow<UserSessionProfile?> = repository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedZoneId: StateFlow<String> = repository.selectedZoneIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "zone_blr_hsr")

    val isBackendConfigured: Boolean get() = repository.isBackendConfigured
    val configuredBaseUrl: String get() = repository.configuredBaseUrl
    val isGoogleSignInConfigured: Boolean get() = repository.isGoogleSignInConfigured
    val googleWebClientId: String get() = repository.googleWebClientId

    private val _uiState = MutableStateFlow(AppSessionUiState())
    val uiState: StateFlow<AppSessionUiState> = _uiState.asStateFlow()

    init {
        refreshBootstrap()
    }

    fun refreshBootstrap() {
        viewModelScope.launch {
            when (val res = repository.fetchBootstrap()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(bootstrap = res.data, bootstrapFromCache = res.fromCache, bootstrapError = null)
                }
                is ApiResult.Error -> _uiState.update { it.copy(bootstrapError = res) }
            }
        }
    }

    fun sendOtp(channel: String, target: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(otpBusy = true, authError = null, otpMessage = null) }
            when (val res = repository.sendOtp(channel, target)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(otpBusy = false, otpSent = true, otpMessage = res.data)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(otpBusy = false, authError = res)
                }
            }
        }
    }

    fun verifyOtp(channel: String, target: String, code: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(otpBusy = true, authError = null) }
            when (val res = repository.verifyOtp(channel, target, code)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        otpBusy = false,
                        otpSent = false,
                        verifiedToken = res.data,
                        verifiedTarget = target.trim().lowercase(),
                        otpMessage = "Verified successfully!",
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(otpBusy = false, authError = res)
                }
            }
        }
    }

    fun resetOtpState() {
        _uiState.update {
            it.copy(otpBusy = false, otpSent = false, otpMessage = null, verifiedToken = null, verifiedTarget = null)
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authError = null) }
            when (val res = repository.login(email, password)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isAuthBusy = false, authError = null) }
                    refreshBootstrap()
                }
                is ApiResult.Error -> _uiState.update { it.copy(isAuthBusy = false, authError = res) }
            }
        }
    }

    fun register(fullName: String, email: String, phone: String, password: String, role: AppRole) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authError = null) }
            val token = _uiState.value.verifiedToken
            when (val res = repository.register(fullName, email, phone, password, role, token)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isAuthBusy = false,
                            authError = null,
                            otpSent = false,
                            otpMessage = null,
                            verifiedToken = null,
                            verifiedTarget = null,
                        )
                    }
                    refreshBootstrap()
                }
                is ApiResult.Error -> _uiState.update { it.copy(isAuthBusy = false, authError = res) }
            }
        }
    }

    fun signInWithGoogle(idToken: String, role: AppRole) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authError = null) }
            when (val res = repository.signInWithGoogle(idToken, role)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isAuthBusy = false, authError = null) }
                    refreshBootstrap()
                }
                is ApiResult.Error -> _uiState.update { it.copy(isAuthBusy = false, authError = res) }
            }
        }
    }

    fun reportAuthError(code: String, title: String, detail: String) {
        _uiState.update { it.copy(authError = ApiResult.Error(code = code, title = title, detail = detail)) }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun switchWorkspace(role: AppRole) {
        viewModelScope.launch { repository.setActiveWorkspace(role) }
    }

    fun selectZone(zoneId: String) {
        viewModelScope.launch { repository.setSelectedZone(zoneId) }
    }

    fun loadActiveSessions() {
        viewModelScope.launch {
            _uiState.update { it.copy(sessionsLoading = true, sessionError = null) }
            when (val res = repository.fetchActiveSessions()) {
                is ApiResult.Success -> _uiState.update { it.copy(sessionsLoading = false, sessions = res.data) }
                is ApiResult.Error -> _uiState.update { it.copy(sessionsLoading = false, sessionError = res) }
            }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            when (val res = repository.revokeDeviceSession(sessionId)) {
                is ApiResult.Success -> loadActiveSessions()
                is ApiResult.Error -> _uiState.update { it.copy(sessionError = res) }
            }
        }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AppSessionViewModel(repository) as T
    }
}
