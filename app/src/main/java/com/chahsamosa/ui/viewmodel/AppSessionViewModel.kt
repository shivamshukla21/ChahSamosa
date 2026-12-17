package com.chahsamosa.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chahsamosa.data.repository.ChahSamosaRepository
import com.chahsamosa.domain.model.ActiveSession
import com.chahsamosa.domain.model.ApiResult
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.BootstrapConfig
import com.chahsamosa.domain.model.GoogleSignInOutcome
import com.chahsamosa.domain.model.PendingGoogleSignup
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.ui.common.AppToastBus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppSessionUiState(
    val isMobileAuthBusy: Boolean = false,
    val isGoogleAuthBusy: Boolean = false,
    val isAccountDeleteBusy: Boolean = false,
    val authError: ApiResult.Error? = null,
    val otpBusy: Boolean = false,
    val otpSent: Boolean = false,
    val otpMessage: String? = null,
    val otpIsExistingUser: Boolean = true,
    val pendingGoogleSignup: PendingGoogleSignup? = null,
    val profileVerifyBusy: Boolean = false,
    val profileVerifyStatus: String? = null,
    val profileVerifyError: String? = null,
    val bootstrap: BootstrapConfig? = null,
    val bootstrapFromCache: Boolean = false,
    val bootstrapError: ApiResult.Error? = null,
    val sessions: List<ActiveSession> = emptyList(),
    val sessionsLoading: Boolean = false,
    val sessionError: ApiResult.Error? = null,
) {
    val isAuthBusy: Boolean
        get() = isMobileAuthBusy || isGoogleAuthBusy || isAccountDeleteBusy
}

class AppSessionViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    val session: StateFlow<UserSessionProfile?> = repository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedZoneId: StateFlow<String> = repository.selectedZoneIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "zone_delhi")

    val isBackendConfigured: Boolean get() = repository.isBackendConfigured
    val configuredBaseUrl: String get() = repository.configuredBaseUrl
    val isGoogleSignInConfigured: Boolean get() = repository.isGoogleSignInConfigured
    val googleWebClientId: String get() = repository.googleWebClientId
    val isOnline: StateFlow<Boolean> = repository.isOnlineFlow
    val reconnectEvents = repository.reconnectEvents

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    fun dismissSplash() {
        _showSplash.value = false
    }

    private val _uiState = MutableStateFlow(AppSessionUiState())
    val uiState: StateFlow<AppSessionUiState> = _uiState.asStateFlow()

    // TTL-based in-memory cache timestamps + in-flight Job deduplication
    private var bootstrapJob: Job? = null
    private var bootstrapFetchedAtMs: Long = 0L

    private var profileJob: Job? = null
    private var profileFetchedUserId: String = ""
    private var profileFetchedAtMs: Long = 0L

    private var sessionsJob: Job? = null
    private var sessionsFetchedUserId: String = ""
    private var sessionsFetchedAtMs: Long = 0L

    init {
        refreshBootstrap(forceRefresh = false)
    }

    fun refreshBootstrap(forceRefresh: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && _uiState.value.bootstrap != null && (now - bootstrapFetchedAtMs) < BOOTSTRAP_TTL_MS) {
            return
        }
        if (bootstrapJob?.isActive == true && !forceRefresh) return
        bootstrapJob?.cancel()
        bootstrapJob = viewModelScope.launch {
            when (val res = repository.fetchBootstrap()) {
                is ApiResult.Success -> {
                    bootstrapFetchedAtMs = System.currentTimeMillis()
                    Log.d("ChahAuth", "Bootstrap OK (fromCache=${res.fromCache}, zones=${res.data.zones.size})")
                    _uiState.update {
                        it.copy(bootstrap = res.data, bootstrapFromCache = res.fromCache, bootstrapError = null)
                    }
                }
                is ApiResult.Error -> {
                    Log.e("ChahAuth", "Bootstrap failed: status=${res.httpStatus}, code=${res.code}, detail=${res.detail}")
                    _uiState.update { it.copy(bootstrapError = res) }
                }
            }
        }
    }

    fun refreshAccountProfile(forceRefresh: Boolean = false) {
        val userId = session.value?.userId ?: return
        if (!repository.isOnlineNow()) return
        val now = System.currentTimeMillis()
        if (!forceRefresh && profileFetchedUserId == userId && (now - profileFetchedAtMs) < PROFILE_TTL_MS) {
            return
        }
        if (profileJob?.isActive == true && !forceRefresh) return
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            if (repository.refreshAccountProfile() is ApiResult.Success) {
                profileFetchedUserId = userId
                profileFetchedAtMs = System.currentTimeMillis()
            }
        }
    }

    fun sendAuthMobileOtp(phone: String, role: AppRole) {
        viewModelScope.launch {
            Log.d("ChahAuth", "sendAuthMobileOtp started: role=$role")
            _uiState.update { it.copy(otpBusy = true, authError = null, otpMessage = null) }
            when (val res = repository.sendAuthMobileOtp(phone = phone, role = role)) {
                is ApiResult.Success -> {
                    val (message, isExisting) = res.data
                    Log.d("ChahAuth", "sendAuthMobileOtp SUCCESS: isExistingUser=$isExisting")
                    _uiState.update {
                        it.copy(
                            otpBusy = false,
                            otpSent = true,
                            otpMessage = message,
                            otpIsExistingUser = isExisting,
                        )
                    }
                }
                is ApiResult.Error -> {
                    Log.e("ChahAuth", "sendAuthMobileOtp ERROR: status=${res.httpStatus}, code=${res.code}, detail=${res.detail}")
                    AppToastBus.showError(res.detail)
                    _uiState.update {
                        it.copy(otpBusy = false, authError = null)
                    }
                }
            }
        }
    }

    fun verifyMobileOtpAndSignIn(
        phone: String,
        otpCode: String,
        fullName: String,
        role: AppRole,
    ) {
        viewModelScope.launch {
            val isExisting = _uiState.value.otpIsExistingUser
            val trimmedName = fullName.trim()
            if (!isExisting && trimmedName.length < 2) {
                _uiState.update {
                    it.copy(
                        authError = ApiResult.Error(
                            code = "FULL_NAME_REQUIRED",
                            title = "Full Name Required",
                            detail = "Enter your full name (at least 2 characters) to create your account.",
                        ),
                    )
                }
                return@launch
            }
            Log.d("ChahAuth", "verifyMobileOtpAndSignIn started: role=$role, isExistingUser=$isExisting")
            _uiState.update { it.copy(isMobileAuthBusy = true, authError = null) }
            when (
                val res = repository.signInWithMobileOtp(
                    phone = phone,
                    role = role,
                    otpCode = otpCode,
                    fullName = if (isExisting) null else trimmedName,
                )
            ) {
                is ApiResult.Success -> {
                    Log.d("ChahAuth", "verifyMobileOtpAndSignIn SUCCESS: userId=${res.data.userId}, workspace=${res.data.activeWorkspace}")
                    AppToastBus.showSuccess("Signed in as ${res.data.fullName}")
                    sessionsFetchedAtMs = 0L
                    profileFetchedAtMs = 0L
                    _uiState.update {
                        it.copy(
                            isMobileAuthBusy = false,
                            authError = null,
                            otpSent = false,
                            otpMessage = null,
                            otpIsExistingUser = true,
                        )
                    }
                    refreshBootstrap(forceRefresh = false)
                }
                is ApiResult.Error -> {
                    Log.e("ChahAuth", "verifyMobileOtpAndSignIn ERROR: status=${res.httpStatus}, code=${res.code}, detail=${res.detail}")
                    AppToastBus.showError(res.detail)
                    _uiState.update { it.copy(isMobileAuthBusy = false, authError = null) }
                }
            }
        }
    }

    fun resetOtpState() {
        _uiState.update {
            it.copy(otpBusy = false, otpSent = false, otpMessage = null, otpIsExistingUser = true)
        }
    }

    fun sendProfileContactOtp(channel: String, target: String) {
        viewModelScope.launch {
            val activeRole = session.value?.activeWorkspace
            _uiState.update { it.copy(profileVerifyBusy = true, profileVerifyError = null, profileVerifyStatus = null) }
            when (val res = repository.sendOtp(channel = channel, target = target, role = activeRole, purpose = "VERIFY_CONTACT")) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(profileVerifyBusy = false, profileVerifyStatus = res.data)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(profileVerifyBusy = false, profileVerifyError = res.detail)
                }
            }
        }
    }

    fun verifyAndLinkProfileContact(channel: String, target: String, otpCode: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(profileVerifyBusy = true, profileVerifyError = null, profileVerifyStatus = null) }
            when (val otpRes = repository.verifyOtp(channel, target, otpCode)) {
                is ApiResult.Error -> _uiState.update {
                    it.copy(profileVerifyBusy = false, profileVerifyError = otpRes.detail)
                }
                is ApiResult.Success -> {
                    when (val linkRes = repository.verifyAccountContact(channel, target, otpRes.data)) {
                        is ApiResult.Success -> {
                            profileFetchedAtMs = 0L
                            _uiState.update {
                                it.copy(
                                    profileVerifyBusy = false,
                                    profileVerifyStatus = if (channel == "PHONE") {
                                        "Mobile number verified and linked to your account!"
                                    } else {
                                        "Email address verified and updated!"
                                    },
                                    profileVerifyError = null,
                                )
                            }
                        }
                        is ApiResult.Error -> _uiState.update {
                            it.copy(profileVerifyBusy = false, profileVerifyError = linkRes.detail)
                        }
                    }
                }
            }
        }
    }

    fun signInWithGoogle(idToken: String, role: AppRole) {
        viewModelScope.launch {
            Log.d("ChahAuth", "ViewModel.signInWithGoogle started: role=$role")
            _uiState.update { it.copy(isGoogleAuthBusy = true, authError = null, pendingGoogleSignup = null) }
            when (val res = repository.signInWithGoogle(idToken, role, confirmCreate = false)) {
                is ApiResult.Success -> {
                    when (val outcome = res.data) {
                        is GoogleSignInOutcome.SignedIn -> {
                            Log.d("ChahAuth", "ViewModel.signInWithGoogle SUCCESS: userId=${outcome.profile.userId}, workspace=${outcome.profile.activeWorkspace}")
                            AppToastBus.showSuccess("Welcome back, ${outcome.profile.fullName}!")
                            sessionsFetchedAtMs = 0L
                            profileFetchedAtMs = 0L
                            _uiState.update { it.copy(isGoogleAuthBusy = false, authError = null, pendingGoogleSignup = null) }
                            refreshBootstrap(forceRefresh = false)
                        }
                        is GoogleSignInOutcome.NeedsSignupConfirmation -> {
                            Log.d("ChahAuth", "Google sign-in requires new-account name confirmation for ${outcome.pending.email}")
                            _uiState.update {
                                it.copy(
                                    isGoogleAuthBusy = false,
                                    authError = null,
                                    pendingGoogleSignup = outcome.pending,
                                )
                            }
                        }
                    }
                }
                is ApiResult.Error -> {
                    Log.e("ChahAuth", "ViewModel.signInWithGoogle ERROR: status=${res.httpStatus}, code=${res.code}, detail=${res.detail}")
                    AppToastBus.showError(res.detail)
                    _uiState.update { it.copy(isGoogleAuthBusy = false, authError = null) }
                }
            }
        }
    }

    fun confirmGoogleAccountCreation(fullName: String) {
        val pending = _uiState.value.pendingGoogleSignup ?: return
        val trimmed = fullName.trim()
        if (trimmed.length < 2) {
            AppToastBus.showError("Please enter your full name (at least 2 characters).")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGoogleAuthBusy = true, authError = null) }
            when (
                val res = repository.signInWithGoogle(
                    idToken = pending.idToken,
                    role = pending.role,
                    confirmCreate = true,
                    fullName = trimmed,
                )
            ) {
                is ApiResult.Success -> {
                    when (val outcome = res.data) {
                        is GoogleSignInOutcome.SignedIn -> {
                            AppToastBus.showSuccess("Account created! Welcome, ${outcome.profile.fullName}.")
                            sessionsFetchedAtMs = 0L
                            profileFetchedAtMs = 0L
                            _uiState.update { it.copy(isGoogleAuthBusy = false, pendingGoogleSignup = null, authError = null) }
                            refreshBootstrap(forceRefresh = false)
                        }
                        is GoogleSignInOutcome.NeedsSignupConfirmation -> {
                            _uiState.update { it.copy(isGoogleAuthBusy = false, pendingGoogleSignup = outcome.pending) }
                        }
                    }
                }
                is ApiResult.Error -> {
                    Log.e("ChahAuth", "confirmGoogleAccountCreation ERROR: ${res.code} ${res.detail}")
                    AppToastBus.showError(res.detail)
                    _uiState.update { it.copy(isGoogleAuthBusy = false) }
                }
            }
        }
    }

    fun dismissPendingGoogleSignup() {
        _uiState.update { it.copy(pendingGoogleSignup = null) }
    }

    fun reportAuthError(code: String, title: String, detail: String) {
        Log.w("ChahAuth", "Auth validation/error: code=$code title=$title detail=$detail")
        AppToastBus.showError(detail)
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

    fun loadActiveSessions(forceRefresh: Boolean = false) {
        val userId = session.value?.userId ?: return
        val now = System.currentTimeMillis()
        if (
            !forceRefresh &&
            sessionsFetchedUserId == userId &&
            _uiState.value.sessions.isNotEmpty() &&
            (now - sessionsFetchedAtMs) < SESSIONS_TTL_MS
        ) {
            return
        }
        if (sessionsJob?.isActive == true && !forceRefresh) return
        sessionsJob?.cancel()
        sessionsJob = viewModelScope.launch {
            _uiState.update { it.copy(sessionsLoading = true, sessionError = null) }
            when (val res = repository.fetchActiveSessions()) {
                is ApiResult.Success -> {
                    sessionsFetchedUserId = userId
                    sessionsFetchedAtMs = System.currentTimeMillis()
                    _uiState.update { it.copy(sessionsLoading = false, sessions = res.data) }
                }
                is ApiResult.Error -> _uiState.update { it.copy(sessionsLoading = false, sessionError = res) }
            }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            when (val res = repository.revokeDeviceSession(sessionId)) {
                is ApiResult.Success -> loadActiveSessions(forceRefresh = true)
                is ApiResult.Error -> _uiState.update { it.copy(sessionError = res) }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            sessionsJob?.cancel()
            profileJob?.cancel()
            sessionsFetchedUserId = ""
            sessionsFetchedAtMs = 0L
            profileFetchedUserId = ""
            profileFetchedAtMs = 0L
            _uiState.update {
                it.copy(
                    profileVerifyStatus = null,
                    profileVerifyError = null,
                    otpSent = false,
                    otpMessage = null,
                    otpIsExistingUser = true,
                    sessions = emptyList(),
                    sessionError = null,
                )
            }
            repository.logout()
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAccountDeleteBusy = true, sessionError = null) }
            when (val res = repository.deleteMyAccount()) {
                is ApiResult.Success -> {
                    sessionsJob?.cancel()
                    profileJob?.cancel()
                    sessionsFetchedUserId = ""
                    sessionsFetchedAtMs = 0L
                    profileFetchedUserId = ""
                    profileFetchedAtMs = 0L
                    _uiState.update {
                        it.copy(
                            isAccountDeleteBusy = false,
                            profileVerifyStatus = null,
                            profileVerifyError = null,
                            otpSent = false,
                            otpMessage = null,
                            otpIsExistingUser = true,
                            sessions = emptyList(),
                            sessionError = null,
                        )
                    }
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isAccountDeleteBusy = false, sessionError = res)
                }
            }
        }
    }

    companion object {
        private const val BOOTSTRAP_TTL_MS = 120_000L
        private const val PROFILE_TTL_MS = 60_000L
        private const val SESSIONS_TTL_MS = 60_000L
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AppSessionViewModel(repository) as T
    }
}
