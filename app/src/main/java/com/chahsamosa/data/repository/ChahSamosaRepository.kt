package com.chahsamosa.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import com.chahsamosa.BuildConfig
import com.chahsamosa.data.NetworkStatusMonitor
import com.chahsamosa.data.local.CachedOrderEntity
import com.chahsamosa.data.local.CachedSnapshotEntity
import com.chahsamosa.data.local.CachedVendorEntity
import com.chahsamosa.data.local.CachedWalletEntity
import com.chahsamosa.data.local.ChahCacheDao
import com.chahsamosa.data.local.SessionDataStore
import com.chahsamosa.data.remote.BootstrapResponseDto
import com.chahsamosa.data.remote.ChahApiService
import com.chahsamosa.data.remote.ChahPassActivateRequestDto
import com.chahsamosa.data.remote.CreateMenuItemRequestDto
import com.chahsamosa.data.remote.CreateVendorProfileRequestDto
import com.chahsamosa.data.remote.EngagementRequestDto
import com.chahsamosa.data.remote.GoogleAuthRequestDto
import com.chahsamosa.data.remote.KycAadhaarOtpRequestDto
import com.chahsamosa.data.remote.KycAadhaarVerifyRequestDto
import com.chahsamosa.data.remote.KycPanVerifyRequestDto
import com.chahsamosa.data.remote.KycPayoutPatchRequestDto
import com.chahsamosa.data.remote.MenuItemDto
import com.chahsamosa.data.remote.MobileOtpAuthRequestDto
import com.chahsamosa.data.remote.OrderDto
import com.chahsamosa.data.remote.OpsRulesPatchRequestDto
import com.chahsamosa.data.remote.OtpSendRequestDto
import com.chahsamosa.data.remote.OtpVerifyRequestDto
import com.chahsamosa.data.remote.PipelinePatchRequestDto
import com.chahsamosa.data.remote.PipelineStepPatchItemDto
import com.chahsamosa.data.remote.ProblemDetailDto
import com.chahsamosa.data.remote.RazorpayOrderRequestDto
import com.chahsamosa.data.remote.RazorpayOrderResponseDto
import com.chahsamosa.data.remote.RulePatchItemDto
import com.chahsamosa.data.remote.StepTraceDto
import com.chahsamosa.data.remote.SupportChatRequestDto
import com.chahsamosa.data.remote.TestPushRequestDto
import com.chahsamosa.data.remote.TriggerExecuteRequestDto
import com.chahsamosa.data.remote.TriggerExecuteResponseDto
import com.chahsamosa.data.remote.UpdateMenuItemRequestDto
import com.chahsamosa.data.remote.UpdateOrderStatusRequestDto
import com.chahsamosa.data.remote.UpdateStockRequestDto
import com.chahsamosa.data.remote.UpdateVendorProfileRequestDto
import com.chahsamosa.data.remote.VendorBoardWebSocketClient
import com.chahsamosa.data.remote.VendorDto
import com.chahsamosa.data.remote.VendorKycDto
import com.chahsamosa.data.remote.VerifyContactRequestDto
import com.chahsamosa.domain.model.ActiveSession
import com.chahsamosa.domain.model.ApiResult
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.BootstrapConfig
import com.chahsamosa.domain.model.ChahPassActivationSummary
import com.chahsamosa.domain.model.CommissionSlab
import com.chahsamosa.domain.model.FoodSearchResult
import com.chahsamosa.domain.model.FreshBatchAlert
import com.chahsamosa.domain.model.GoogleSignInOutcome
import com.chahsamosa.domain.model.LeaderboardEntry
import com.chahsamosa.domain.model.MenuItem
import com.chahsamosa.domain.model.MicroZone
import com.chahsamosa.data.remote.PushTokenRegisterRequestDto
import com.chahsamosa.data.remote.DailyMenuToggleRequestDto
import com.chahsamosa.data.remote.OpsEodRunRequestDto
import com.chahsamosa.data.remote.OpsManualSettleRequestDto
import com.chahsamosa.data.remote.OpsManualTriggerRunRequestDto
import com.chahsamosa.data.remote.OpsVendorRoutePatchRequestDto
import com.chahsamosa.data.remote.OrderRateRequestDto
import com.chahsamosa.data.remote.TriggerStatusPatchRequestDto
import com.chahsamosa.data.remote.VendorBannerUploadRequestDto
import com.chahsamosa.data.remote.VendorStatusPatchRequestDto
import com.chahsamosa.domain.model.OpsAuditLogItem
import com.chahsamosa.domain.model.OpsEodBatchItem
import com.chahsamosa.domain.model.OpsEodDashboardData
import com.chahsamosa.domain.model.OpsEodRunLog
import com.chahsamosa.domain.model.OpsOrderProfitRow
import com.chahsamosa.domain.model.OpsPendingEodVendor
import com.chahsamosa.domain.model.OpsProfitLossSummary
import com.chahsamosa.domain.model.OpsTracesBundle
import com.chahsamosa.domain.model.OpsTracesSummary24h
import com.chahsamosa.domain.model.OpsVendorDirectoryItem
import com.chahsamosa.domain.model.OrderCancelSummary
import com.chahsamosa.domain.model.OrderItemLine
import com.chahsamosa.domain.model.OrderRatingSummary
import com.chahsamosa.domain.model.OrderToken
import com.chahsamosa.domain.model.PendingGoogleSignup
import com.chahsamosa.domain.model.PincodeMicroDivision
import com.chahsamosa.domain.model.PincodeValidationInfo
import com.chahsamosa.domain.model.PipelineStep
import com.chahsamosa.domain.model.PushDiagnosticsStatus
import com.chahsamosa.domain.model.PushTestResult
import com.chahsamosa.domain.model.SupportChatMessage
import com.chahsamosa.domain.model.VendorDailyIncomeRow
import com.chahsamosa.domain.model.VendorDaySummary
import com.chahsamosa.domain.model.VendorHistoryData
import com.chahsamosa.domain.model.VendorHistoryItemLine
import com.chahsamosa.domain.model.VendorHistoryOrder
import com.chahsamosa.domain.model.VendorLifetimeIncome
import com.chahsamosa.domain.model.PipelineTrigger
import com.chahsamosa.domain.model.PlatformRuleItem
import com.chahsamosa.domain.model.PromoBanner
import com.chahsamosa.domain.model.TapriVendor
import com.chahsamosa.domain.model.TodayVendorSettlement
import com.chahsamosa.domain.model.TriggerExecutionTrace
import com.chahsamosa.domain.model.TriggerStepTraceItem
import com.chahsamosa.domain.model.UserSessionProfile
import com.chahsamosa.domain.model.VendorBypassAlert
import com.chahsamosa.data.remote.ApplyReferralRequestDto
import com.chahsamosa.data.remote.ApplyReferralResponseDto
import com.chahsamosa.data.remote.EmailReceiptResponseDto
import com.chahsamosa.data.remote.UpiVerifyStatusRequestDto
import com.chahsamosa.data.remote.UpiVerifyStatusResponseDto
import com.chahsamosa.domain.model.ReferralOverview
import com.chahsamosa.domain.model.ReferralRewardRecord
import com.chahsamosa.domain.model.VendorDashboardData
import com.chahsamosa.domain.model.VendorMonthlyCupProgress
import com.chahsamosa.domain.model.formatRupees
import com.chahsamosa.domain.model.VendorKycInfo
import com.chahsamosa.domain.model.VendorLeaderboardEntry
import com.chahsamosa.domain.model.VendorPayoutBatch
import com.chahsamosa.domain.model.WalletLedgerItem
import com.chahsamosa.domain.model.WalletSummary
import com.chahsamosa.domain.model.ZoneVendorsBundle
import com.chahsamosa.notifications.ChahNotificationManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response

private data class CachedZoneVendorsExtra(
    val freshBatches: List<FreshBatchAlert> = emptyList(),
    val pincodes: List<PincodeMicroDivision> = emptyList(),
)

private data class CachedVendorMenuSnapshot(
    val vendor: TapriVendor,
    val items: List<MenuItem>,
)

private data class CachedWalletBundleSnapshot(
    val summary: WalletSummary,
    val ledger: List<WalletLedgerItem>,
)

private data class CachedLeaderboardSnapshot(
    val monthKey: String,
    val topCustomers: List<LeaderboardEntry>,
    val topVendors: List<VendorLeaderboardEntry>,
)

private data class CachedOpsPipelinesSnapshot(
    val triggers: List<PipelineTrigger>,
    val steps: List<PipelineStep>,
)

private data class CachedOpsRulesSnapshot(
    val rules: List<PlatformRuleItem>,
)

private data class CachedOpsBypassSnapshot(
    val alerts: List<VendorBypassAlert>,
)

class ChahSamosaRepository(
    private val appContext: Context,
    private val api: ChahApiService,
    private val cacheDao: ChahCacheDao,
    private val sessionStore: SessionDataStore,
    private val moshi: Moshi,
    val webSocketClient: VendorBoardWebSocketClient,
    private val networkMonitor: NetworkStatusMonitor,
) {
    val sessionFlow: Flow<UserSessionProfile?> = sessionStore.sessionFlow
    val selectedZoneIdFlow: Flow<String> = sessionStore.selectedZoneIdFlow
    val isOnlineFlow: StateFlow<Boolean> = networkMonitor.isOnline
    val reconnectEvents: SharedFlow<Unit> = networkMonitor.reconnectEvents

    private val _activeWorkspaceRole = MutableStateFlow<AppRole?>(null)

    fun setActiveWorkspaceRole(role: AppRole?) {
        val prev = _activeWorkspaceRole.value
        if (prev != null && prev != role) {
            webSocketClient.disconnect()
        }
        _activeWorkspaceRole.value = role
    }

    fun activeWorkspaceRoleNow(): AppRole? = _activeWorkspaceRole.value

    fun notifySystem(
        channelId: String,
        title: String,
        body: String,
        seedKey: String,
        highPriority: Boolean = true,
    ) {
        val notificationId = (seedKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1001)
        ChahNotificationManager.showPushNotification(
            context = appContext,
            channelId = channelId,
            title = title,
            body = body,
            notificationId = notificationId,
            highPriorityWithSound = highPriority,
        )
    }

    fun isOnlineNow(): Boolean = networkMonitor.refreshNow()

    suspend fun hasPendingPaymentRecovery(): Boolean =
        !sessionStore.getPendingPaymentRecoveryJson().isNullOrBlank()

    val isBackendConfigured: Boolean
        get() {
            val url = BuildConfig.CHAH_API_BASE_URL.trim()
            return url.startsWith("https://") && !url.contains("example.workers.dev")
        }

    val configuredBaseUrl: String get() = BuildConfig.CHAH_API_BASE_URL.trim()

    val googleWebClientId: String get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()

    val isGoogleSignInConfigured: Boolean
        get() {
            val id = googleWebClientId
            return id.isNotBlank() && !id.startsWith("REPLACE_WITH") && id.endsWith(".apps.googleusercontent.com")
        }

    fun observeCachedVendors(zoneId: String): Flow<List<TapriVendor>> =
        cacheDao.observeVendorsForZone(zoneId).map { list -> list.map { it.toDomain() } }

    fun observeCachedOrders(userId: String): Flow<List<OrderToken>> =
        cacheDao.observeOrdersForUser(userId).map { list -> list.map { it.toDomain() } }

    fun observeCachedWallet(userId: String): Flow<WalletSummary?> =
        cacheDao.observeWalletForUser(userId).map { it?.toDomain() }

    suspend fun setActiveWorkspace(role: AppRole) {
        setActiveWorkspaceRole(role)
        sessionStore.setActiveWorkspace(role)
    }

    suspend fun setSelectedZone(zoneId: String) = sessionStore.setSelectedZone(zoneId)

    suspend fun fetchBootstrap(): ApiResult<BootstrapConfig> {
        val adapter = moshi.adapter(BootstrapResponseDto::class.java)
        val cachedJson = sessionStore.getCachedBootstrapJson()
        val cachedEtag = sessionStore.getBootstrapEtag()

        if (!isOnlineNow() && !cachedJson.isNullOrBlank()) {
            val parsed = runCatching { adapter.fromJson(cachedJson) }.getOrNull()
            if (parsed != null) return ApiResult.Success(parsed.toDomain(), fromCache = true)
        }

        return try {
            val resp = api.getBootstrap(ifNoneMatch = cachedEtag)
            when {
                resp.code() == 304 && !cachedJson.isNullOrBlank() -> {
                    val parsed = adapter.fromJson(cachedJson)
                    if (parsed != null) ApiResult.Success(parsed.toDomain(), fromCache = true)
                    else ApiResult.Error("CACHE_PARSE", "Cache Error", "Failed to read cached bootstrap config.")
                }
                resp.isSuccessful -> {
                    val raw = resp.body()?.string().orEmpty()
                    val parsed = adapter.fromJson(raw)
                    if (parsed != null) {
                        sessionStore.saveBootstrapCache(resp.headers()["ETag"], raw)
                        ApiResult.Success(parsed.toDomain(), fromCache = false)
                    } else {
                        ApiResult.Error("PARSE_ERROR", "Invalid Response", "Bootstrap payload was empty.")
                    }
                }
                else -> parseError(resp)
            }
        } catch (e: Exception) {
            if (!cachedJson.isNullOrBlank()) {
                val parsed = runCatching { adapter.fromJson(cachedJson) }.getOrNull()
                if (parsed != null) return ApiResult.Success(parsed.toDomain(), fromCache = true)
            }
            mapException(e)
        }
    }

    suspend fun sendAuthMobileOtp(
        phone: String,
        role: AppRole,
    ): ApiResult<Pair<String, Boolean>> = executeCall(
        call = {
            api.sendOtp(
                OtpSendRequestDto(
                    channel = "PHONE",
                    target = phone.trim(),
                    role = role.wireValue,
                    purpose = "AUTH",
                ),
            )
        },
        mapper = { (it.message.ifBlank { "6-digit SMS OTP sent." }) to it.isExistingUser },
    )

    suspend fun sendOtp(
        channel: String,
        target: String,
        role: AppRole? = null,
        purpose: String = "VERIFY_CONTACT",
    ): ApiResult<String> = executeCall(
        call = {
            api.sendOtp(
                OtpSendRequestDto(
                    channel = channel,
                    target = target.trim(),
                    role = role?.wireValue,
                    purpose = purpose,
                ),
            )
        },
        mapper = { it.message.ifBlank { "6-digit OTP sent." } },
    )

    suspend fun verifyOtp(channel: String, target: String, code: String): ApiResult<String> = executeCall(
        call = { api.verifyOtp(OtpVerifyRequestDto(channel = channel, target = target.trim(), code = code.trim())) },
        mapper = { it.verificationToken },
    )

    suspend fun signInWithMobileOtp(
        phone: String,
        role: AppRole,
        otpCode: String,
        fullName: String? = null,
    ): ApiResult<UserSessionProfile> {
        val verifyRes = verifyOtp(channel = "PHONE", target = phone, code = otpCode)
        if (verifyRes is ApiResult.Error) return verifyRes
        val verificationToken = (verifyRes as ApiResult.Success).data
        val prevSid = sessionStore.getSessionId()
        return executeCall(
            call = {
                api.signInWithMobileOtp(
                    MobileOtpAuthRequestDto(
                        phone = phone.trim(),
                        role = role.wireValue,
                        phoneVerificationToken = verificationToken,
                        fullName = fullName?.trim()?.takeIf { it.isNotBlank() },
                        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".take(60),
                        previousSessionId = prevSid,
                    ),
                )
            },
            mapper = { dto -> persistSingleRoleSession(dto) },
        )
    }

    suspend fun signInWithGoogle(
        idToken: String,
        role: AppRole,
        confirmCreate: Boolean = false,
        fullName: String? = null,
    ): ApiResult<GoogleSignInOutcome> {
        val prevSid = sessionStore.getSessionId()
        return executeCall(
            call = {
                api.signInWithGoogle(
                    GoogleAuthRequestDto(
                        idToken = idToken,
                        role = role.wireValue,
                        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".take(60),
                        previousSessionId = prevSid,
                        confirmCreate = confirmCreate,
                        fullName = fullName?.trim()?.takeIf { it.isNotBlank() },
                    ),
                )
            },
            mapper = { dto ->
                if (dto.requiresSignupConfirmation) {
                    GoogleSignInOutcome.NeedsSignupConfirmation(
                        PendingGoogleSignup(
                            idToken = idToken,
                            role = role,
                            suggestedName = dto.suggestedName.orEmpty(),
                            email = dto.email.orEmpty(),
                        ),
                    )
                } else {
                    val sessionDto = com.chahsamosa.data.remote.AuthSessionResponseDto(
                        accessToken = dto.accessToken.orEmpty(),
                        refreshToken = dto.refreshToken.orEmpty(),
                        expiresInSeconds = dto.expiresInSeconds ?: 3600,
                        sessionId = dto.sessionId.orEmpty(),
                        user = dto.user ?: throw IllegalStateException("Missing user payload"),
                    )
                    GoogleSignInOutcome.SignedIn(persistSingleRoleSession(sessionDto))
                }
            },
        )
    }

    suspend fun refreshAccountProfile(): ApiResult<Unit> = executeCall(
        call = { api.getMe() },
        mapper = { dto ->
            sessionStore.updateAccountProfile(
                fullName = dto.fullName,
                email = dto.email,
                phone = dto.phone,
                emailVerified = dto.emailVerified,
                phoneVerified = dto.phoneVerified,
            )
        },
    )

    suspend fun verifyAccountContact(
        channel: String,
        target: String,
        verificationToken: String,
    ): ApiResult<Unit> = executeCall(
        call = {
            api.verifyAccountContact(
                VerifyContactRequestDto(
                    channel = channel,
                    target = target.trim(),
                    verificationToken = verificationToken,
                ),
            )
        },
        mapper = { dto ->
            sessionStore.updateAccountProfile(
                fullName = dto.user.fullName,
                email = dto.user.email,
                phone = dto.user.phone,
                emailVerified = dto.user.emailVerified,
                phoneVerified = dto.user.phoneVerified,
            )
        },
    )

    private suspend fun persistSingleRoleSession(dto: com.chahsamosa.data.remote.AuthSessionResponseDto): UserSessionProfile {
        val rawRoles = dto.user.roles.map { AppRole.fromWire(it) }.ifEmpty { listOf(AppRole.CUSTOMER) }
        val strictRole = when {
            AppRole.OPS_ADMIN in rawRoles -> AppRole.OPS_ADMIN
            AppRole.VENDOR in rawRoles -> AppRole.VENDOR
            else -> AppRole.CUSTOMER
        }
        val roles = listOf(strictRole)
        webSocketClient.disconnect()
        cacheDao.clearAllCachedOrders()
        cacheDao.clearAllCachedWallets()
        cacheDao.clearAllSnapshots()
        sessionStore.saveAuthSession(
            accessToken = dto.accessToken,
            refreshToken = dto.refreshToken,
            sessionId = dto.sessionId,
            userId = dto.user.id,
            fullName = dto.user.fullName,
            email = dto.user.email,
            phone = dto.user.phone,
            emailVerified = dto.user.emailVerified,
            phoneVerified = dto.user.phoneVerified,
            roles = roles,
        )
        _activeWorkspaceRole.value = strictRole
        Log.d("ChahAuth", "Session persisted to DataStore: userId=${dto.user.id}, role=$strictRole, emailVerified=${dto.user.emailVerified}, phoneVerified=${dto.user.phoneVerified}")
        return UserSessionProfile(
            userId = dto.user.id,
            fullName = dto.user.fullName,
            email = dto.user.email,
            phone = dto.user.phone,
            emailVerified = dto.user.emailVerified,
            phoneVerified = dto.user.phoneVerified,
            roles = roles,
            sessionId = dto.sessionId,
            activeWorkspace = strictRole,
        )
    }

    suspend fun registerDevicePushToken(fcmToken: String, role: String, zoneId: String? = null) {
        val clean = fcmToken.trim()
        if (clean.isBlank()) return
        sessionStore.saveFcmToken(clean)
        if (!isOnlineNow()) return
        val resolvedZoneId = zoneId?.takeIf { it.isNotBlank() } ?: runCatching {
            sessionStore.selectedZoneIdFlow.first()
        }.getOrNull()
        runCatching {
            api.registerPushToken(
                PushTokenRegisterRequestDto(
                    fcmToken = clean,
                    role = role,
                    zoneId = resolvedZoneId,
                ),
            )
        }.onFailure { err ->
            Log.w("ChahPush", "Failed to register push token: ${err.message}")
        }
    }

    suspend fun syncSavedPushTokenIfLoggedIn(newToken: String) {
        val clean = newToken.trim()
        if (clean.isBlank()) return
        sessionStore.saveFcmToken(clean)
        val access = sessionStore.getAccessToken()
        if (access.isNullOrBlank()) return
        val localSession = runCatching { sessionStore.sessionFlow.first() }.getOrNull()
        val role = localSession?.activeWorkspace?.wireValue ?: run {
            val remote = runCatching { api.getMe() }.getOrNull()?.body() ?: return
            when {
                "OPS_ADMIN" in remote.roles -> "OPS_ADMIN"
                "VENDOR" in remote.roles -> "VENDOR"
                else -> "CUSTOMER"
            }
        }
        val zoneId = runCatching { sessionStore.selectedZoneIdFlow.first() }.getOrNull()
        runCatching {
            api.registerPushToken(
                PushTokenRegisterRequestDto(
                    fcmToken = clean,
                    role = role,
                    zoneId = zoneId,
                ),
            )
        }
    }

    suspend fun fetchPushDiagnostics(role: String): ApiResult<PushDiagnosticsStatus> = executeCall(
        call = { api.getPushStatus() },
        mapper = { dto ->
            val roleCount = dto.registeredTokensByRole
                .firstOrNull { it.role.equals(role, ignoreCase = true) }
                ?.cnt ?: 0
            PushDiagnosticsStatus(
                serverFcmConfigured = dto.serverFcmConfigured,
                serverFcmReason = dto.serverFcmReason,
                registeredTokenCountForRole = roleCount,
                registeredRoles = dto.registeredTokensByRole.map { "${it.role} (${it.cnt})" },
            )
        },
    )

    suspend fun sendTestPush(role: String): ApiResult<PushTestResult> = executeCall(
        call = { api.sendTestPush(TestPushRequestDto(role = role)) },
        mapper = { dto ->
            PushTestResult(
                delivered = dto.delivered,
                sent = dto.sent,
                tokenCount = dto.tokenCount,
            )
        },
    )

    suspend fun unregisterDevicePushToken() {
        val savedToken = sessionStore.getFcmToken()
        runCatching { api.unregisterPushToken(savedToken) }
        sessionStore.clearFcmToken()
    }

    suspend fun logout() {
        unregisterDevicePushToken()
        runCatching { api.logout() }
        _activeWorkspaceRole.value = null
        webSocketClient.disconnect()
        sessionStore.clearSession()
        cacheDao.clearAllCachedOrders()
        cacheDao.clearAllCachedWallets()
        cacheDao.clearAllSnapshots()
    }

    suspend fun deleteMyAccount(): ApiResult<String> {
        unregisterDevicePushToken()
        val result = executeCall(
            call = { api.deleteMyAccount() },
            mapper = { it.message.ifBlank { "Account deleted." } },
        )
        if (result is ApiResult.Success) {
            _activeWorkspaceRole.value = null
            webSocketClient.disconnect()
            sessionStore.clearSession()
            cacheDao.clearAllCachedOrders()
            cacheDao.clearAllCachedWallets()
            cacheDao.clearAllSnapshots()
        }
        return result
    }

    suspend fun validateNcrPincode(pincode: String, zoneId: String): ApiResult<PincodeValidationInfo> = executeCall(
        call = { api.validatePincode(pincode = pincode.trim(), zoneId = zoneId) },
        mapper = { dto ->
            PincodeValidationInfo(
                pincode = dto.pincode,
                zoneId = dto.zoneId,
                zoneName = dto.zoneName,
                localityName = dto.localityName,
                district = dto.district,
                source = dto.source,
                existingTapriCount = dto.existingTapriCount,
            )
        },
    )

    suspend fun fetchZoneVendors(
        zoneId: String,
        pincode: String? = null,
        forceFresh: Boolean = false,
    ): ApiResult<ZoneVendorsBundle> = executeCall(
        call = {
            api.getZoneVendors(
                zoneId = zoneId,
                pincode = pincode?.takeIf { it.length == 6 },
                fresh = if (forceFresh) 1 else null,
            )
        },
        mapper = { dto ->
            val now = System.currentTimeMillis()
            val vendors = dto.vendors.map { it.toDomain(now) }
            if (pincode.isNullOrBlank()) {
                cacheDao.clearVendorsForZone(zoneId)
                cacheDao.upsertVendors(vendors.map { it.toEntity(now) })
            }
            val alerts = dto.freshBatches.map {
                FreshBatchAlert(
                    id = it.id,
                    vendorId = it.vendorId,
                    vendorName = it.vendorName,
                    itemName = it.itemName,
                    batchQty = it.batchQty,
                    message = it.message,
                    createdAt = it.createdAt,
                )
            }
            val pincodes = dto.pincodes.map {
                PincodeMicroDivision(
                    pincode = it.pincode,
                    zoneId = it.zoneId,
                    localityName = it.localityName,
                    tapriCount = it.tapriCount,
                )
            }
            if (pincode.isNullOrBlank()) {
                writeSnapshot("zone_extras:$zoneId", "public", CachedZoneVendorsExtra(alerts, pincodes), CachedZoneVendorsExtra::class.java)
            }
            ZoneVendorsBundle(vendors = vendors, freshBatches = alerts, pincodes = pincodes)
        },
    )

    suspend fun loadCachedZoneExtras(zoneId: String): Pair<List<FreshBatchAlert>, List<PincodeMicroDivision>>? {
        val snap = readSnapshot("zone_extras:$zoneId", CachedZoneVendorsExtra::class.java) ?: return null
        return snap.freshBatches to snap.pincodes
    }

    suspend fun searchZoneItems(
        zoneId: String,
        query: String,
        pureVegOnly: Boolean = false,
    ): ApiResult<List<FoodSearchResult>> = executeCall(
        call = {
            api.searchZoneItems(
                zoneId = zoneId,
                query = query.trim(),
                pureVeg = if (pureVegOnly) "1" else null,
            )
        },
        mapper = { dto ->
            dto.results.map { r ->
                FoodSearchResult(
                    itemId = r.itemId,
                    vendorId = r.vendorId,
                    itemName = r.itemName,
                    category = r.category,
                    pricePaise = r.pricePaise,
                    stockQty = r.stockQty,
                    isAutoStock = r.isAutoStock == 1,
                    isCombo = r.isCombo == 1,
                    vendorName = r.vendorName,
                    vendorAddress = r.vendorAddress,
                    pincode = r.pincode,
                    localityName = r.localityName,
                    lat = r.lat,
                    lng = r.lng,
                    isOpen = r.isOpen == 1,
                    isPureVeg = r.isPureVeg?.let { it == 1 },
                    acceptsPreorders = r.acceptsPreorders == 1,
                    rating = r.rating,
                    hygieneScore = r.hygieneScore,
                )
            }
        },
    )

    suspend fun fetchVendorMenu(
        vendorId: String,
        forceFresh: Boolean = false,
    ): ApiResult<Pair<TapriVendor, List<MenuItem>>> = executeCall(
        call = { api.getVendorMenu(vendorId = vendorId, fresh = if (forceFresh) 1 else null) },
        mapper = { dto ->
            val vendor = dto.vendor.toDomain(System.currentTimeMillis())
            val items = dto.items.map { it.toDomain() }
            writeSnapshot("vendor_menu:$vendorId", "public", CachedVendorMenuSnapshot(vendor, items), CachedVendorMenuSnapshot::class.java)
            vendor to items
        },
    )

    suspend fun loadCachedVendorMenu(vendorId: String): Pair<TapriVendor, List<MenuItem>>? {
        val snap = readSnapshot("vendor_menu:$vendorId", CachedVendorMenuSnapshot::class.java) ?: return null
        return snap.vendor to snap.items
    }

    suspend fun recordEngagement(vendorId: String, eventType: String, distanceMeters: Int) {
        runCatching { api.recordEngagement(vendorId, EngagementRequestDto(eventType, distanceMeters)) }
    }

    suspend fun createRazorpayOrder(
        amountPaise: Int,
        purpose: String = "ORDER",
        vendorId: String? = null,
        checkoutPayload: Map<String, Any>? = null,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): ApiResult<RazorpayOrderResponseDto> = executeCall(
        call = {
            api.createRazorpayOrder(
                idempotencyKey,
                RazorpayOrderRequestDto(
                    amountPaise = amountPaise,
                    purpose = purpose,
                    vendorId = vendorId,
                    checkoutPayload = checkoutPayload,
                ),
            )
        },
        mapper = { it },
    )

    suspend fun verifyUpiPaymentStatus(gatewayOrderId: String): ApiResult<UpiVerifyStatusResponseDto> = executeCall(
        call = { api.verifyUpiPaymentStatus(UpiVerifyStatusRequestDto(gatewayOrderId = gatewayOrderId)) },
        mapper = { it },
    )

    suspend fun emailOrderReceipt(orderId: String): ApiResult<EmailReceiptResponseDto> = executeCall(
        call = { api.emailOrderReceipt(orderId) },
        mapper = { it },
    )

    suspend fun fetchMyReferrals(userId: String = "me"): ApiResult<ReferralOverview> = executeCall(
        call = { api.getMyReferrals() },
        mapper = { dto ->
            val overview = ReferralOverview(
                myReferralCode = dto.myReferralCode,
                myReferralCodeExpiresAt = dto.myReferralCodeExpiresAt,
                codeValidityDays = dto.codeValidityDays,
                role = dto.role,
                appliedReferralCode = dto.appliedReferralCode,
                appliedReferralRole = dto.appliedReferralRole,
                referralRewardSettled = dto.referralRewardSettled,
                canApplyCode = dto.canApplyCode,
                applyWindowExpiresAt = dto.applyWindowExpiresAt,
                minOrderPaise = dto.minOrderPaise,
                windowDays = dto.windowDays,
                vendorCashbackBps = dto.vendorCashbackBps,
                vendorMaxCashbackPaise = dto.vendorMaxCashbackPaise,
                customerCoinsBps = dto.customerCoinsBps,
                customerMaxCoins = dto.customerMaxCoins,
                totalReferredUsers = dto.totalReferredUsers,
                qualifiedReferralsCount = dto.qualifiedReferralsCount,
                totalCashbackPaise = dto.totalCashbackPaise,
                totalCommissionRebatedPaise = dto.totalCommissionRebatedPaise,
                totalCoinsEarned = dto.totalCoinsEarned,
                recentRewards = dto.recentRewards.map {
                    ReferralRewardRecord(
                        id = it.id,
                        referrerRole = it.referrerRole,
                        refereeName = it.refereeName,
                        orderGrossPaise = it.orderGrossPaise,
                        commissionRebatedPaise = it.commissionRebatedPaise,
                        gstRebatedPaise = it.gstRebatedPaise,
                        cashbackPaise = it.cashbackPaise,
                        coinsAwarded = it.coinsAwarded,
                        status = it.status,
                        createdAt = it.createdAt,
                    )
                },
            )
            writeSnapshot("referrals:${dto.role}:$userId", userId, overview, ReferralOverview::class.java)
            overview
        },
    )

    suspend fun loadCachedReferrals(role: String, userId: String): ReferralOverview? =
        readSnapshot("referrals:$role:$userId", ReferralOverview::class.java)

    suspend fun applyReferralCode(code: String): ApiResult<ApplyReferralResponseDto> = executeCall(
        call = { api.applyReferralCode(ApplyReferralRequestDto(code = code.trim().uppercase())) },
        mapper = { it },
    )

    suspend fun getPendingPaymentRecoveryJson(): String? = sessionStore.getPendingPaymentRecoveryJson()

    suspend fun savePendingPaymentRecoveryJson(json: String) = sessionStore.savePendingPaymentRecoveryJson(json)

    suspend fun clearPendingPaymentRecoveryJson() = sessionStore.clearPendingPaymentRecoveryJson()

    suspend fun activateChahPass(
        razorpayOrderId: String,
        razorpayPaymentId: String,
        razorpaySignature: String,
    ): ApiResult<ChahPassActivationSummary> = executeCall(
        call = {
            api.activateChahPass(
                idempotencyKey = UUID.randomUUID().toString(),
                body = ChahPassActivateRequestDto(
                    razorpayOrderId = razorpayOrderId,
                    razorpayPaymentId = razorpayPaymentId,
                    razorpaySignature = razorpaySignature,
                ),
            )
        },
        mapper = {
            ChahPassActivationSummary(
                activated = it.activated,
                chahPassExpiresAt = it.chahPassExpiresAt,
                bonusChahCoins = it.bonusChahCoins,
            )
        },
    )

    suspend fun cancelOrder(orderId: String): ApiResult<OrderCancelSummary> = executeCall(
        call = { api.cancelOrder(orderId) },
        mapper = {
            OrderCancelSummary(
                cancelled = it.cancelled,
                orderId = it.orderId.ifBlank { orderId },
                refundId = it.refundId,
                restoredChahCoins = it.restoredChahCoins,
                message = it.message.ifBlank { "Order cancelled." },
            )
        },
    )

    suspend fun rateServedOrder(
        orderId: String,
        foodRating: Int,
        hygieneScore: Int,
        freshnessScore: Int = 90,
        reviewNote: String? = null,
    ): ApiResult<OrderRatingSummary> = executeCall(
        call = {
            api.rateOrder(
                orderId = orderId,
                body = OrderRateRequestDto(
                    foodRating = foodRating,
                    hygieneScore = hygieneScore,
                    freshnessScore = freshnessScore,
                    reviewNote = reviewNote?.trim()?.takeIf { it.isNotBlank() },
                ),
            )
        },
        mapper = {
            OrderRatingSummary(
                orderId = it.orderId.ifBlank { orderId },
                vendorId = it.vendorId,
                foodRating = it.foodRating,
                hygieneScore = it.hygieneScore,
                freshnessScore = it.freshnessScore,
                vendorAvgRating = it.vendorAvgRating,
                vendorAvgHygiene = it.vendorAvgHygiene,
                vendorAvgFreshness = it.vendorAvgFreshness,
                vendorRatingCount = it.vendorRatingCount,
            )
        },
    )

    suspend fun executeCheckoutTrigger(
        vendorId: String,
        orderMode: String,
        paymentMethod: String,
        items: List<Pair<String, Int>>,
        userLat: Double?,
        userLng: Double?,
        redeemChahCoins: Boolean = false,
        pickupSlotMinutes: Int = 0,
        razorpayOrderId: String? = null,
        razorpayPaymentId: String? = null,
        razorpaySignature: String? = null,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): ApiResult<TriggerExecuteResponseDto> = executeCall(
        call = {
            api.executeTrigger(
                idempotencyKey = idempotencyKey,
                body = TriggerExecuteRequestDto(
                    triggerCode = "TRG_WALKIN_ORDER_PAY",
                    payload = buildMap {
                        put("vendorId", vendorId)
                        put("orderMode", orderMode)
                        put("paymentMethod", paymentMethod)
                        put("redeemChahCoins", redeemChahCoins)
                        put("pickupSlotMinutes", pickupSlotMinutes)
                        put("items", items.map { mapOf("menuItemId" to it.first, "qty" to it.second) })
                        if (userLat != null) put("userLat", userLat)
                        if (userLng != null) put("userLng", userLng)
                        if (!razorpayOrderId.isNullOrBlank()) put("razorpayOrderId", razorpayOrderId)
                        if (!razorpayPaymentId.isNullOrBlank()) put("razorpayPaymentId", razorpayPaymentId)
                        if (!razorpaySignature.isNullOrBlank()) put("razorpaySignature", razorpaySignature)
                    },
                ),
            )
        },
        mapper = { it },
    )

    suspend fun executeWalletTopup(
        amountPaise: Int,
        referringVendorId: String? = null,
        razorpayOrderId: String? = null,
        razorpayPaymentId: String? = null,
        razorpaySignature: String? = null,
    ): ApiResult<TriggerExecuteResponseDto> = executeCall(
        call = {
            api.executeTrigger(
                idempotencyKey = UUID.randomUUID().toString(),
                body = TriggerExecuteRequestDto(
                    triggerCode = "TRG_WALLET_TOPUP",
                    payload = buildMap {
                        put("amountPaise", amountPaise)
                        if (!referringVendorId.isNullOrBlank()) put("referringVendorId", referringVendorId)
                        if (!razorpayOrderId.isNullOrBlank()) put("razorpayOrderId", razorpayOrderId)
                        if (!razorpayPaymentId.isNullOrBlank()) put("razorpayPaymentId", razorpayPaymentId)
                        if (!razorpaySignature.isNullOrBlank()) put("razorpaySignature", razorpaySignature)
                    },
                ),
            )
        },
        mapper = { it },
    )

    suspend fun fetchMyOrders(userId: String): ApiResult<List<OrderToken>> = executeCall(
        call = { api.getMyOrders() },
        mapper = { dto ->
            val domain = dto.orders.map { it.toDomain() }
            cacheDao.upsertOrders(domain.map { it.toEntity(userId) })
            domain
        },
    )

    suspend fun fetchMyWallet(userId: String): ApiResult<Pair<WalletSummary, List<WalletLedgerItem>>> = executeCall(
        call = { api.getMyWallet() },
        mapper = { dto ->
            val summary = WalletSummary(
                balancePaise = dto.wallet.balancePaise,
                chahCoinsBalance = dto.wallet.chahCoinsBalance,
                streakCount = dto.wallet.streakCount,
                corporateAllowancePaise = dto.wallet.corporateAllowancePaise,
                chahPassExpiresAt = dto.wallet.chahPassExpiresAt,
            )
            cacheDao.upsertWallet(
                CachedWalletEntity(
                    userId = userId,
                    balancePaise = summary.balancePaise,
                    chahCoinsBalance = summary.chahCoinsBalance,
                    streakCount = summary.streakCount,
                    corporateAllowancePaise = summary.corporateAllowancePaise,
                    chahPassExpiresAt = summary.chahPassExpiresAt,
                    cachedAt = System.currentTimeMillis(),
                ),
            )
            val ledger = dto.ledger.map {
                WalletLedgerItem(
                    id = it.id,
                    entryType = it.entryType,
                    deltaPaise = it.deltaPaise,
                    deltaChahCoins = it.deltaChahCoins,
                    description = it.description,
                    createdAt = it.createdAt,
                )
            }
            writeSnapshot("wallet_bundle:$userId", userId, CachedWalletBundleSnapshot(summary, ledger), CachedWalletBundleSnapshot::class.java)
            summary to ledger
        },
    )

    suspend fun loadCachedWalletBundle(userId: String): Pair<WalletSummary, List<WalletLedgerItem>>? {
        val snap = readSnapshot("wallet_bundle:$userId", CachedWalletBundleSnapshot::class.java) ?: return null
        return snap.summary to snap.ledger
    }

    suspend fun fetchLeaderboard(
        zoneId: String,
        forceFresh: Boolean = false,
    ): ApiResult<Triple<String, List<LeaderboardEntry>, List<VendorLeaderboardEntry>>> =
        executeCall(
            call = { api.getLeaderboard(zoneId = zoneId, fresh = if (forceFresh) 1 else null) },
            mapper = { dto ->
                val customers = dto.topCustomers.map {
                    LeaderboardEntry(it.userId, it.displayName, it.verifiedOrders, it.streakDays, it.points)
                }
                val vendors = dto.topVendors.map {
                    VendorLeaderboardEntry(it.vendorId, it.vendorName, it.verifiedOrders, it.hygieneScore, it.freshnessSlaPct, it.score)
                }
                writeSnapshot("leaderboard:$zoneId", "public", CachedLeaderboardSnapshot(dto.monthKey, customers, vendors), CachedLeaderboardSnapshot::class.java)
                Triple(dto.monthKey, customers, vendors)
            },
        )

    suspend fun loadCachedLeaderboard(zoneId: String): Triple<String, List<LeaderboardEntry>, List<VendorLeaderboardEntry>>? {
        val snap = readSnapshot("leaderboard:$zoneId", CachedLeaderboardSnapshot::class.java) ?: return null
        return Triple(snap.monthKey, snap.topCustomers, snap.topVendors)
    }

    suspend fun fetchActiveSessions(): ApiResult<List<ActiveSession>> = executeCall(
        call = { api.getSessions() },
        mapper = { dto ->
            dto.sessions.map {
                ActiveSession(
                    sessionId = it.sessionId,
                    deviceName = it.deviceName,
                    ipAddress = it.ipAddress,
                    lastSeenAt = it.lastSeenAt,
                    isCurrent = it.sessionId == dto.currentSessionId,
                )
            }
        },
    )

    suspend fun revokeDeviceSession(sessionId: String): ApiResult<Unit> = executeCall(
        call = { api.revokeSession(sessionId) },
        mapper = {},
    )

    suspend fun sendAiSupportMessage(
        message: String,
        activeOrderId: String?,
        zoneId: String? = null,
    ): ApiResult<String> = executeCall(
        call = { api.sendSupportMessage(SupportChatRequestDto(message = message, activeOrderId = activeOrderId, zoneId = zoneId)) },
        mapper = { it.reply },
    )

    suspend fun loadSavedSupportChat(): List<SupportChatMessage> {
        val raw = sessionStore.getSupportChatJson() ?: return emptyList()
        val listType = Types.newParameterizedType(List::class.java, Map::class.java)
        val adapter = moshi.adapter<List<Map<String, Any?>>>(listType)
        return runCatching {
            adapter.fromJson(raw).orEmpty().mapNotNull { m ->
                val id = m["id"]?.toString() ?: return@mapNotNull null
                val text = m["text"]?.toString() ?: return@mapNotNull null
                val isUser = m["isUser"] as? Boolean ?: false
                val ts = (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
                SupportChatMessage(id = id, isUser = isUser, text = text, timestamp = ts)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveSupportChat(messages: List<SupportChatMessage>) {
        if (messages.isEmpty()) {
            sessionStore.clearSupportChatJson()
            return
        }
        val listType = Types.newParameterizedType(List::class.java, Map::class.java)
        val adapter = moshi.adapter<List<Map<String, Any?>>>(listType)
        val serialized = adapter.toJson(
            messages.takeLast(60).map {
                mapOf("id" to it.id, "isUser" to it.isUser, "text" to it.text, "timestamp" to it.timestamp)
            },
        )
        sessionStore.saveSupportChatJson(serialized)
    }

    suspend fun clearSupportChat() {
        sessionStore.clearSupportChatJson()
    }

    // --- Vendor Counter Operations ---
    suspend fun fetchVendorDashboard(userId: String = "vendor"): ApiResult<VendorDashboardData> = executeCall(
        call = { api.getVendorDashboard() },
        mapper = { dto ->
            val now = System.currentTimeMillis()
            val vendor = dto.vendor.toDomain(now)
            val data = VendorDashboardData(
                vendor = vendor,
                queue = dto.queue.map { it.toDomain() },
                menuItems = dto.menuItems.map { it.toDomain() },
                todaySettlement = TodayVendorSettlement(
                    grossPaise = dto.todaySettlement?.grossPaise ?: 0,
                    commissionPaise = dto.todaySettlement?.commissionPaise ?: 0,
                    gstPaise = dto.todaySettlement?.gstPaise ?: 0,
                    bonusPaise = dto.todaySettlement?.bonusPaise ?: 0,
                    netPayablePaise = dto.todaySettlement?.netPayablePaise ?: 0,
                ),
                pendingHoldPaise = dto.pendingHoldPaise,
                payoutBatches = dto.payoutBatches.map {
                    VendorPayoutBatch(
                        batchId = it.batchId,
                        settlementDate = it.settlementDate,
                        orderCount = it.orderCount,
                        totalGrossPaise = it.totalGrossPaise,
                        totalCommissionPaise = it.totalCommissionPaise,
                        totalGstPaise = it.totalGstPaise,
                        totalBonusPaise = it.totalBonusPaise,
                        netPayoutPaise = it.netPayoutPaise,
                        payoutVpa = it.payoutVpa,
                        utrNumber = it.utrNumber,
                        status = it.status,
                    )
                },
                monthlyCupProgress = dto.monthlyCupProgress?.let { cp ->
                    VendorMonthlyCupProgress(
                        monthKey = cp.monthKey,
                        servedOrders = cp.servedOrders,
                        ordersTarget = cp.ordersTarget,
                        highValueOrders = cp.highValueOrders,
                        highValueTarget = cp.highValueTarget,
                        highValueMinPaise = cp.highValueMinPaise,
                        milestoneAwarded = cp.milestoneAwarded,
                    )
                } ?: VendorMonthlyCupProgress(),
                referralCode = dto.referralCode,
                kyc = dto.kyc?.toDomain() ?: VendorKycInfo(
                    vendorId = vendor.id,
                    payoutVpa = vendor.payoutVpa,
                    kycStatus = vendor.kycStatus,
                ),
                activeFreshBatches = dto.activeFreshBatches.map { fb ->
                    FreshBatchAlert(
                        id = fb.id,
                        vendorId = fb.vendorId,
                        vendorName = fb.vendorName.ifBlank { vendor.name },
                        itemName = fb.itemName,
                        batchQty = fb.batchQty,
                        message = fb.message,
                        createdAt = fb.createdAt,
                    )
                },
            )
            writeSnapshot("vendor_dashboard:$userId", userId, data, VendorDashboardData::class.java)
            data
        },
    )

    suspend fun loadCachedVendorDashboard(userId: String): VendorDashboardData? =
        readSnapshot("vendor_dashboard:$userId", VendorDashboardData::class.java)

    suspend fun fetchVendorHistory(date: String? = null, userId: String = "vendor"): ApiResult<VendorHistoryData> = executeCall(
        call = { api.getVendorHistory(date = date) },
        mapper = { dto ->
            val data = VendorHistoryData(
                selectedDate = dto.selectedDate,
                todayIst = dto.todayIst,
                daySummary = VendorDaySummary(
                    orderCount = dto.daySummary?.orderCount ?: 0,
                    servedCount = dto.daySummary?.servedCount ?: 0,
                    cancelledCount = dto.daySummary?.cancelledCount ?: 0,
                    grossPaise = dto.daySummary?.grossPaise ?: 0,
                    netPaise = dto.daySummary?.netPaise ?: 0,
                ),
                orders = dto.orders.map { o ->
                    VendorHistoryOrder(
                        id = o.id,
                        tokenCode = o.tokenCode,
                        status = o.status,
                        paymentStatus = o.paymentStatus,
                        orderMode = o.orderMode,
                        customerName = o.customerName,
                        grossPaise = o.grossPaise,
                        instantDiscountPaise = o.instantDiscountPaise,
                        commissionPaise = o.commissionPaise,
                        gstPaise = o.gstPaise,
                        vendorNetPayablePaise = o.vendorNetPayablePaise,
                        settlementDate = o.settlementDate,
                        createdAt = o.createdAt,
                        items = o.items.map { i ->
                            VendorHistoryItemLine(
                                itemName = i.itemName,
                                qty = i.qty,
                                unitPricePaise = i.unitPricePaise,
                                lineTotalPaise = i.lineTotalPaise,
                            )
                        },
                    )
                },
                monthlyDailyIncome = dto.monthlyDailyIncome.map { d ->
                    VendorDailyIncomeRow(
                        settlementDate = d.settlementDate,
                        orderCount = d.orderCount,
                        grossPaise = d.grossPaise,
                        feesPaise = d.feesPaise,
                        netPaise = d.netPaise,
                        settledPaise = d.settledPaise,
                        pendingPaise = d.pendingPaise,
                    )
                },
                lifetimeIncome = VendorLifetimeIncome(
                    totalOrders = dto.lifetimeIncome?.totalOrders ?: 0,
                    totalGrossPaise = dto.lifetimeIncome?.totalGrossPaise ?: 0,
                    totalNetPaise = dto.lifetimeIncome?.totalNetPaise ?: 0,
                    totalSettledPaise = dto.lifetimeIncome?.totalSettledPaise ?: 0,
                    totalPendingPaise = dto.lifetimeIncome?.totalPendingPaise ?: 0,
                ),
            )
            val dateKey = date ?: "today"
            writeSnapshot("vendor_history:$userId:$dateKey", userId, data, VendorHistoryData::class.java)
            data
        },
    )

    suspend fun loadCachedVendorHistory(userId: String, date: String? = null): VendorHistoryData? =
        readSnapshot("vendor_history:$userId:${date ?: "today"}", VendorHistoryData::class.java)

    suspend fun updateVendorOrderStatus(
        orderId: String,
        nextStatus: String? = null,
        tokenCode: String? = null,
        vendorPrepMinutes: Int? = null,
        vendorNote: String? = null,
    ): ApiResult<Unit> =
        executeCall(
            call = {
                api.updateVendorOrderStatus(
                    orderId,
                    UpdateOrderStatusRequestDto(
                        status = nextStatus,
                        tokenCode = tokenCode,
                        vendorPrepMinutes = vendorPrepMinutes,
                        vendorNote = vendorNote,
                    ),
                )
            },
            mapper = {},
        )

    suspend fun createVendorProfile(
        name: String,
        specialty: String,
        address: String,
        zoneId: String,
        pincode: String,
        lat: Double,
        lng: Double,
        payoutVpa: String,
        isPureVeg: Boolean,
        acceptsPreorders: Boolean = true,
    ): ApiResult<String> = executeCall(
        call = {
            api.createVendorProfile(
                CreateVendorProfileRequestDto(
                    name = name.trim(),
                    specialty = specialty.trim(),
                    address = address.trim(),
                    zoneId = zoneId,
                    pincode = pincode.trim(),
                    lat = lat,
                    lng = lng,
                    payoutVpa = payoutVpa.trim(),
                    isPureVeg = isPureVeg,
                    acceptsPreorders = acceptsPreorders,
                ),
            )
        },
        mapper = { it.vendorId },
    )

    suspend fun updateVendorProfile(
        name: String,
        specialty: String,
        address: String,
        zoneId: String,
        pincode: String,
        lat: Double,
        lng: Double,
        payoutVpa: String,
        isOpen: Boolean,
        isPureVeg: Boolean? = null,
        acceptsPreorders: Boolean? = null,
    ): ApiResult<Unit> = executeCall(
        call = {
            api.updateVendorProfile(
                UpdateVendorProfileRequestDto(
                    name = name.trim(),
                    specialty = specialty.trim(),
                    address = address.trim(),
                    zoneId = zoneId,
                    pincode = pincode.trim(),
                    lat = lat,
                    lng = lng,
                    payoutVpa = payoutVpa.trim(),
                    isOpen = isOpen,
                    isPureVeg = isPureVeg,
                    acceptsPreorders = acceptsPreorders,
                ),
            )
        },
        mapper = {},
    )

    suspend fun toggleVendorOpenStatus(isOpen: Boolean): ApiResult<Boolean> = executeCall(
        call = { api.updateVendorStatus(VendorStatusPatchRequestDto(isOpen = isOpen)) },
        mapper = { it.isOpen },
    )

    suspend fun updateVendorPreferences(
        acceptsPreorders: Boolean? = null,
        isPureVeg: Boolean? = null,
    ): ApiResult<Pair<Boolean, Boolean?>> = executeCall(
        call = {
            api.updateVendorStatus(
                VendorStatusPatchRequestDto(
                    acceptsPreorders = acceptsPreorders,
                    isPureVeg = isPureVeg,
                ),
            )
        },
        mapper = { it.acceptsPreorders to it.isPureVeg },
    )

    suspend fun uploadVendorBanner(mimeType: String, imageBase64: String): ApiResult<Long> = executeCall(
        call = { api.uploadVendorBanner(VendorBannerUploadRequestDto(mimeType = mimeType, imageBase64 = imageBase64)) },
        mapper = { it.bannerUpdatedAt },
    )

    suspend fun dailyToggleVendorMenu(
        mode: String,
        itemId: String? = null,
        isAvailableToday: Boolean? = null,
        resetStockToDefault: Boolean = false,
    ): ApiResult<Unit> = executeCall(
        call = {
            api.dailyToggleVendorMenu(
                DailyMenuToggleRequestDto(
                    mode = mode,
                    itemId = itemId,
                    isAvailableToday = isAvailableToday,
                    resetStockToDefault = resetStockToDefault,
                ),
            )
        },
        mapper = {},
    )

    suspend fun createVendorMenuItem(
        name: String,
        category: String,
        description: String,
        pricePaise: Int,
        stockQty: Int,
        isCombo: Boolean,
        comboSavingsPaise: Int = 0,
        defaultDailyQty: Int = stockQty.coerceAtLeast(1),
        isAvailableToday: Boolean = true,
        isAutoStock: Boolean = false,
    ): ApiResult<String> = executeCall(
        call = {
            api.createVendorMenuItem(
                CreateMenuItemRequestDto(
                    name = name.trim(),
                    category = category,
                    description = description.trim(),
                    pricePaise = pricePaise,
                    stockQty = stockQty,
                    defaultDailyQty = defaultDailyQty.coerceAtLeast(1),
                    isAvailableToday = isAvailableToday,
                    isAutoStock = isAutoStock,
                    isCombo = isCombo,
                    comboSavingsPaise = comboSavingsPaise,
                ),
            )
        },
        mapper = { it.itemId },
    )

    suspend fun updateVendorMenuItem(
        itemId: String,
        name: String,
        category: String,
        description: String,
        pricePaise: Int,
        stockQty: Int,
        isCombo: Boolean,
        comboSavingsPaise: Int = 0,
        defaultDailyQty: Int = stockQty.coerceAtLeast(1),
        isAvailableToday: Boolean = true,
        isAutoStock: Boolean = false,
    ): ApiResult<Unit> = executeCall(
        call = {
            api.updateVendorMenuItem(
                itemId = itemId,
                body = UpdateMenuItemRequestDto(
                    name = name.trim(),
                    category = category,
                    description = description.trim(),
                    pricePaise = pricePaise,
                    stockQty = stockQty,
                    defaultDailyQty = defaultDailyQty.coerceAtLeast(1),
                    isAvailableToday = isAvailableToday,
                    isAutoStock = isAutoStock,
                    isCombo = isCombo,
                    comboSavingsPaise = comboSavingsPaise,
                ),
            )
        },
        mapper = {},
    )

    suspend fun deleteVendorMenuItem(itemId: String): ApiResult<Unit> = executeCall(
        call = { api.deleteVendorMenuItem(itemId) },
        mapper = {},
    )

    suspend fun updateVendorStock(
        itemId: String,
        delta: Int? = null,
        setQty: Int? = null,
        isAutoStock: Boolean? = null,
    ): ApiResult<Unit> =
        executeCall(
            call = {
                api.updateVendorItemStock(
                    itemId,
                    UpdateStockRequestDto(delta = delta, setQty = setQty, isAutoStock = isAutoStock),
                )
            },
            mapper = {},
        )

    // Automated System e-KYC (PAN + Aadhaar OTP)
    suspend fun verifyVendorPan(pan: String, legalName: String): ApiResult<Pair<String, String>> = executeCall(
        call = { api.verifyVendorPan(KycPanVerifyRequestDto(pan = pan.trim(), legalName = legalName.trim())) },
        mapper = { it.panMasked to it.kycStatus },
    )

    suspend fun sendVendorAadhaarOtp(aadhaarNumber: String): ApiResult<String> = executeCall(
        call = { api.sendVendorAadhaarOtp(KycAadhaarOtpRequestDto(aadhaarNumber = aadhaarNumber.trim())) },
        mapper = { it.message.ifBlank { "Aadhaar OTP sent to your UIDAI-linked mobile." } },
    )

    suspend fun verifyVendorAadhaarOtp(otp: String): ApiResult<String> = executeCall(
        call = { api.verifyVendorAadhaarOtp(KycAadhaarVerifyRequestDto(otp = otp.trim())) },
        mapper = { it.kycStatus },
    )

    suspend fun updateVendorKycPayout(
        payoutVpa: String,
        bankIfsc: String?,
        bankAccountNumber: String?,
        fssaiNumber: String?,
        razorpayAccountId: String? = null,
    ): ApiResult<Unit> = executeCall(
        call = {
            api.updateVendorKycPayout(
                KycPayoutPatchRequestDto(
                    payoutVpa = payoutVpa.trim(),
                    bankIfsc = bankIfsc?.trim()?.takeIf { it.isNotBlank() },
                    bankAccountNumber = bankAccountNumber?.trim()?.takeIf { it.isNotBlank() },
                    fssaiNumber = fssaiNumber?.trim()?.takeIf { it.isNotBlank() },
                    razorpayAccountId = razorpayAccountId?.trim()?.takeIf { it.isNotBlank() },
                ),
            )
        },
        mapper = {},
    )

    suspend fun broadcastFreshBatch(vendorId: String, itemName: String, batchQty: Int?): ApiResult<String> = executeCall(
        call = {
            api.executeTrigger(
                idempotencyKey = UUID.randomUUID().toString(),
                body = TriggerExecuteRequestDto(
                    triggerCode = "TRG_FRESH_BATCH_ALERT",
                    payload = mapOf(
                        "vendorId" to vendorId,
                        "itemName" to itemName,
                        "batchQty" to (batchQty?.takeIf { it > 0 } ?: 0),
                    ),
                ),
            )
        },
        mapper = { it.result?.alertMessage ?: "Fresh batch alert broadcasted!" },
    )

    suspend fun closeVendorFreshBatch(alertId: String): ApiResult<Unit> = executeCall(
        call = { api.closeFreshBatch(alertId) },
        mapper = {},
    )

    // --- Ops Pipeline & Anti-Bypass Console ---
    suspend fun fetchOpsPipelines(): ApiResult<Pair<List<PipelineTrigger>, List<PipelineStep>>> = executeCall(
        call = { api.getOpsPipelines() },
        mapper = { dto ->
            val triggers = dto.triggers.map {
                PipelineTrigger(it.triggerCode, it.name, it.description, it.isActive == 1, it.rollbackStrategy)
            }
            val steps = dto.steps.map {
                PipelineStep(
                    id = it.id,
                    triggerCode = it.triggerCode,
                    serviceCode = it.serviceCode,
                    handlerKey = it.handlerKey,
                    description = it.description,
                    stepOrder = it.stepOrder,
                    isEnabled = it.isEnabled == 1,
                    timeoutMs = it.timeoutMs,
                    maxRetries = it.maxRetries,
                    isCritical = it.isCritical == 1,
                    supportsRollback = it.supportsRollback == 1,
                    configJson = it.configJson,
                )
            }
            val resultPair = triggers to steps
            writeSnapshot("ops_pipelines", "ops", CachedOpsPipelinesSnapshot(triggers, steps), CachedOpsPipelinesSnapshot::class.java)
            resultPair
        },
    )

    suspend fun loadCachedOpsPipelines(): Pair<List<PipelineTrigger>, List<PipelineStep>>? {
        val snap = readSnapshot("ops_pipelines", CachedOpsPipelinesSnapshot::class.java) ?: return null
        return snap.triggers to snap.steps
    }

    suspend fun saveOpsPipelineSteps(triggerCode: String, steps: List<PipelineStep>): ApiResult<Unit> = executeCall(
        call = {
            api.updateOpsPipeline(
                triggerCode,
                PipelinePatchRequestDto(
                    steps = steps.mapIndexed { idx, s ->
                        PipelineStepPatchItemDto(
                            id = s.id,
                            stepOrder = idx + 1,
                            isEnabled = s.isEnabled,
                            configJson = s.configJson,
                        )
                    },
                ),
            )
        },
        mapper = {},
    )

    suspend fun toggleOpsTriggerActive(triggerCode: String, isActive: Boolean): ApiResult<Unit> = executeCall(
        call = { api.updateOpsTriggerStatus(triggerCode, TriggerStatusPatchRequestDto(isActive = isActive)) },
        mapper = {},
    )

    suspend fun runOpsTriggerManually(triggerCode: String, rawJsonPayload: String): ApiResult<String> {
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val payloadMap: Map<String, Any?> = if (rawJsonPayload.isBlank()) {
            emptyMap()
        } else {
            runCatching {
                moshi.adapter<Map<String, Any?>>(mapType).fromJson(rawJsonPayload) ?: emptyMap()
            }.getOrElse {
                return ApiResult.Error("INVALID_JSON", "Invalid JSON Payload", "Fix JSON syntax before running trigger.")
            }
        }
        return executeCall(
            call = {
                api.runOpsTriggerManually(
                    triggerCode = triggerCode,
                    body = OpsManualTriggerRunRequestDto(payload = payloadMap, allowDeferredRetry = true),
                )
            },
            mapper = { res ->
                "${res.execId} • ${res.executionState.ifBlank { res.status }} (${res.severity}, ${res.totalMs}ms)"
            },
        )
    }

    suspend fun replayOpsTrace(execId: String): ApiResult<String> = executeCall(
        call = { api.replayOpsTrace(execId) },
        mapper = { res -> "Replayed ${res.execId} -> ${res.executionState.ifBlank { res.status }} (${res.totalMs}ms)" },
    )

    suspend fun fetchOpsRules(): ApiResult<List<PlatformRuleItem>> = executeCall(
        call = { api.getOpsRules() },
        mapper = { dto ->
            val rules = dto.rules.map { PlatformRuleItem(it.ruleKey, it.ruleValueJson, it.description) }
            writeSnapshot("ops_rules", "ops", CachedOpsRulesSnapshot(rules), CachedOpsRulesSnapshot::class.java)
            rules
        },
    )

    suspend fun loadCachedOpsRules(): List<PlatformRuleItem>? =
        readSnapshot("ops_rules", CachedOpsRulesSnapshot::class.java)?.rules

    suspend fun saveOpsRule(ruleKey: String, valueJson: String): ApiResult<Unit> = executeCall(
        call = { api.updateOpsRules(OpsRulesPatchRequestDto(listOf(RulePatchItemDto(ruleKey, valueJson)))) },
        mapper = {},
    )

    suspend fun fetchOpsTraces(severity: String = "PROBLEMS"): ApiResult<OpsTracesBundle> = executeCall(
        call = { api.getOpsTraces(severity = severity) },
        mapper = { dto ->
            val listType = Types.newParameterizedType(List::class.java, StepTraceDto::class.java)
            val traceAdapter = moshi.adapter<List<StepTraceDto>>(listType)
            val bundle = OpsTracesBundle(
                filter = dto.filter,
                summary24h = OpsTracesSummary24h(
                    criticalCount = dto.summary24h?.criticalCount ?: 0,
                    warningCount = dto.summary24h?.warningCount ?: 0,
                    infoCount = dto.summary24h?.infoCount ?: 0,
                    queuedCount = dto.summary24h?.queuedCount ?: 0,
                ),
                traces = dto.traces.map { row ->
                    val parsedSteps = runCatching { traceAdapter.fromJson(row.stepTracesJson).orEmpty() }.getOrDefault(emptyList())
                    TriggerExecutionTrace(
                        execId = row.execId,
                        triggerCode = row.triggerCode,
                        status = row.status,
                        executionState = row.executionState ?: row.status,
                        severity = row.severity ?: "INFO",
                        entityLockKey = row.entityLockKey,
                        retryCount = row.retryCount,
                        maxRetries = row.maxRetries,
                        canReplay = row.canReplay == 1,
                        totalMs = row.totalMs,
                        errorMessage = row.errorMessage,
                        steps = parsedSteps.map {
                            TriggerStepTraceItem(it.serviceCode, it.handlerKey, it.stepOrder, it.status, it.durationMs, it.attempts, it.message)
                        },
                        createdAt = row.createdAt,
                    )
                },
            )
            writeSnapshot("ops_traces:$severity", "ops", bundle, OpsTracesBundle::class.java)
            bundle
        },
    )

    suspend fun loadCachedOpsTraces(severity: String = "PROBLEMS"): OpsTracesBundle? =
        readSnapshot("ops_traces:$severity", OpsTracesBundle::class.java)

    suspend fun dismissOpsTrace(execId: String): ApiResult<Unit> = executeCall(
        call = { api.dismissOpsTrace(execId) },
        mapper = {},
    )

    suspend fun fetchOpsEodDashboard(): ApiResult<OpsEodDashboardData> = executeCall(
        call = { api.getOpsEodDashboard() },
        mapper = { dto ->
            val data = OpsEodDashboardData(
                todayIst = dto.todayIst,
                runs = dto.runs.map {
                    OpsEodRunLog(
                        runId = it.runId,
                        settlementDate = it.settlementDate,
                        triggerMode = it.triggerMode,
                        triggeredBy = it.triggeredBy,
                        status = it.status,
                        settledCount = it.settledCount,
                        skippedKycCount = it.skippedKycCount,
                        skippedNoRouteCount = it.skippedNoRouteCount,
                        failedApiCount = it.failedApiCount,
                        totalSettledPaise = it.totalSettledPaise,
                        createdAt = it.createdAt,
                    )
                },
                batches = dto.batches.map {
                    OpsEodBatchItem(
                        batchId = it.batchId,
                        vendorId = it.vendorId,
                        vendorName = it.vendorName ?: it.vendorId,
                        settlementDate = it.settlementDate,
                        orderCount = it.orderCount,
                        netPayoutPaise = it.netPayoutPaise,
                        payoutVpa = it.payoutVpa,
                        utrNumber = it.utrNumber,
                        routeTransferId = it.routeTransferId,
                        status = it.status,
                        createdAt = it.createdAt,
                    )
                },
                pendingVendors = dto.pendingVendors.map {
                    OpsPendingEodVendor(
                        vendorId = it.vendorId,
                        vendorName = it.vendorName,
                        kycStatus = it.kycStatus,
                        payoutVpa = it.payoutVpa,
                        razorpayAccountId = it.razorpayAccountId,
                        orderCount = it.orderCount,
                        pendingNetPaise = it.pendingNetPaise,
                        oldestDate = it.oldestDate,
                        latestDate = it.latestDate,
                        blocker = it.blocker,
                    )
                },
                vendors = dto.vendors.map {
                    OpsVendorDirectoryItem(
                        id = it.id,
                        name = it.name,
                        pincode = it.pincode,
                        kycStatus = it.kycStatus,
                        payoutVpa = it.payoutVpa,
                        razorpayAccountId = it.razorpayAccountId,
                        isOpen = it.isOpen == 1,
                        dailyOrderCount = it.dailyOrderCount,
                    )
                },
                auditLogs = dto.auditLogs.map {
                    OpsAuditLogItem(
                        id = it.id,
                        adminName = it.adminName,
                        actionType = it.actionType,
                        targetId = it.targetId,
                        severity = it.severity,
                        summary = it.summary,
                        createdAt = it.createdAt,
                    )
                },
                profitLossSummary = dto.profitLossSummary?.let { pl ->
                    OpsProfitLossSummary(
                        totalOrders = pl.totalOrders,
                        servedOrders = pl.servedOrders,
                        cancelledOrders = pl.cancelledOrders,
                        customerPaidPaise = pl.customerPaidPaise,
                        vendorGrossPaise = pl.vendorGrossPaise,
                        vendorNetPayablePaise = pl.vendorNetPayablePaise,
                        platformFeesPaise = pl.platformFeesPaise,
                        commissionPaise = pl.commissionPaise,
                        gstOnCommissionPaise = pl.gstOnCommissionPaise,
                        promoCostPaise = pl.promoCostPaise,
                        coinsCostPaise = pl.coinsCostPaise,
                        rewardPoolPaise = pl.rewardPoolPaise,
                        gatewayFeePaise = pl.gatewayFeePaise,
                        referralCostPaise = pl.referralCostPaise,
                        netProfitPaise = pl.netProfitPaise,
                    )
                } ?: OpsProfitLossSummary(),
                orderProfitLedger = dto.orderProfitLedger.mapIndexed { idx, row ->
                    val resolvedId = row.id.ifBlank { row.orderId }.ifBlank { "${row.tokenCode}_${row.createdAt}_$idx" }
                    OpsOrderProfitRow(
                        id = resolvedId,
                        tokenCode = row.tokenCode,
                        vendorName = row.vendorName,
                        status = row.status,
                        paymentStatus = row.paymentStatus,
                        customerPaidPaise = row.customerPaidPaise,
                        grossPaise = row.grossPaise,
                        instantPromoPaise = row.instantPromoPaise,
                        chahCoinsDiscountPaise = row.chahCoinsDiscountPaise,
                        commissionSlabBps = row.commissionSlabBps,
                        commissionPaise = row.commissionPaise,
                        gstOnCommissionPaise = row.gstOnCommissionPaise,
                        vendorNetPayablePaise = row.vendorNetPayablePaise,
                        rewardPoolPaise = row.rewardPoolPaise,
                        gatewayFeePaise = row.gatewayFeePaise,
                        referralCostPaise = row.referralCostPaise,
                        platformNetProfitPaise = row.platformNetProfitPaise,
                        cancelReason = row.cancelReason,
                        createdAt = row.createdAt,
                    )
                },
            )
            writeSnapshot("ops_eod", "ops", data, OpsEodDashboardData::class.java)
            data
        },
    )

    suspend fun loadCachedOpsEod(): OpsEodDashboardData? =
        readSnapshot("ops_eod", OpsEodDashboardData::class.java)

    suspend fun runOpsEodNow(vendorId: String? = null): ApiResult<String> = executeCall(
        call = { api.runOpsEod(OpsEodRunRequestDto(vendorId = vendorId)) },
        mapper = { res ->
            val s = res.summary
            if (s == null) "EOD executed (${res.execId})"
            else "EOD ${s.status}: Settled ${s.settledCount} (${formatRupees(s.totalSettledPaise)}) • KYC skip: ${s.skippedKycCount} • Route skip: ${s.skippedNoRouteCount} • API fail: ${s.failedApiCount}"
        },
    )

    suspend fun manualSettleOpsEod(vendorId: String, utrNumber: String, paymentMode: String): ApiResult<String> =
        executeCall(
            call = {
                api.manualSettleOpsEod(
                    OpsManualSettleRequestDto(
                        vendorId = vendorId,
                        utrNumber = utrNumber.trim(),
                        paymentMode = paymentMode.trim(),
                    ),
                )
            },
            mapper = { res ->
                "Settled ${formatRupees(res.netPayoutPaise)} for ${res.vendorName} (UTR: ${res.utrNumber})"
            },
        )

    suspend fun updateOpsVendorRouteAccount(
        vendorId: String,
        razorpayAccountId: String?,
        kycStatus: String?,
    ): ApiResult<Unit> = executeCall(
        call = {
            api.updateOpsVendorRouteAccount(
                vendorId = vendorId,
                body = OpsVendorRoutePatchRequestDto(
                    razorpayAccountId = razorpayAccountId?.trim()?.takeIf { it.isNotBlank() },
                    kycStatus = kycStatus?.trim()?.takeIf { it.isNotBlank() },
                ),
            )
        },
        mapper = {},
    )

    suspend fun fetchOpsBypassAlerts(): ApiResult<List<VendorBypassAlert>> = executeCall(
        call = { api.getOpsBypassAlerts() },
        mapper = { dto ->
            val alerts = dto.vendors.map {
                VendorBypassAlert(it.id, it.name, it.zoneId, it.bypassRiskScore, it.bypassFlagStatus, it.dailyOrderCount)
            }
            writeSnapshot("ops_bypass", "ops", CachedOpsBypassSnapshot(alerts), CachedOpsBypassSnapshot::class.java)
            alerts
        },
    )

    suspend fun loadCachedOpsBypassAlerts(): List<VendorBypassAlert>? =
        readSnapshot("ops_bypass", CachedOpsBypassSnapshot::class.java)?.alerts

    private suspend fun <T> writeSnapshot(
        cacheKey: String,
        userId: String,
        value: T,
        clazz: Class<T>,
    ) {
        val versionedKey = "v2:$cacheKey"
        runCatching {
            val json = moshi.adapter(clazz).toJson(value)
            cacheDao.upsertSnapshot(
                CachedSnapshotEntity(
                    cacheKey = versionedKey,
                    userId = userId,
                    jsonPayload = json,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }.onFailure { e ->
            Log.w("ChahCache", "Snapshot write failed for $versionedKey: ${e.message}")
        }
    }

    private suspend fun <T> readSnapshot(cacheKey: String, clazz: Class<T>): T? = runCatching {
        val row = cacheDao.getSnapshot("v2:$cacheKey") ?: return@runCatching null
        moshi.adapter(clazz).fromJson(row.jsonPayload)
    }.getOrNull()

    // --- Shared HTTP & RFC 7807 Error Mapper ---
    private suspend fun <DTO, T> executeCall(
        call: suspend () -> Response<DTO>,
        mapper: suspend (DTO) -> T,
    ): ApiResult<T> = try {
        val resp = call()
        if (resp.isSuccessful) {
            val body = resp.body()
            if (body != null) ApiResult.Success(mapper(body))
            else ApiResult.Error("EMPTY_BODY", "Empty Response", "Server returned an empty response body.")
        } else {
            parseError(resp)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        mapException(e)
    }

    private fun parseError(resp: Response<*>): ApiResult.Error {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull()
        val problem = raw?.let { runCatching { moshi.adapter(ProblemDetailDto::class.java).fromJson(it) }.getOrNull() }
        val rawDetail = problem?.detail ?: ""
        val sanitizedDetail = when {
            rawDetail.contains("D1_ERROR", ignoreCase = true) ||
                    rawDetail.contains("SQLITE", ignoreCase = true) ||
                    resp.code() >= 500 -> "Something went wrong on our side. Please try again in a moment."
            rawDetail.isNotBlank() -> rawDetail
            resp.code() == 401 -> "Your session expired. Please sign in again."
            resp.code() == 403 -> "You don't have permission for this action."
            resp.code() == 404 -> "Requested item was not found."
            else -> "Could not complete request. Please try again."
        }
        val err = ApiResult.Error(
            code = problem?.code ?: "HTTP_${resp.code()}",
            title = problem?.title ?: "Request Failed",
            detail = sanitizedDetail,
            httpStatus = resp.code(),
            correlationId = problem?.correlationId ?: resp.headers()["X-Correlation-Id"],
        )
        Log.e("ChahApi", "HTTP error status=${err.httpStatus} code=${err.code} detail=$rawDetail raw=${raw?.take(280)}")
        return err
    }

    private fun mapException(e: Exception): ApiResult.Error {
        Log.e("ChahApi", "Network/client exception: ${e.javaClass.simpleName}: ${e.message}", e)
        return when (e) {
            is IOException -> ApiResult.Error(
                code = "NETWORK_UNREACHABLE",
                title = if (!isBackendConfigured) "Service Not Configured" else "No Internet Connection",
                detail = if (!isBackendConfigured) {
                    "App backend URL is not configured."
                } else {
                    "Unable to connect. Please check your internet and try again."
                },
            )
            else -> ApiResult.Error(
                code = "CLIENT_ERROR",
                title = "Something Went Wrong",
                detail = "Could not complete your request. Please try again.",
            )
        }
    }

    // --- Mappers ---
    private fun BootstrapResponseDto.toDomain() = BootstrapConfig(
        version = version,
        zones = zones.map { MicroZone(it.id, it.name, it.city, it.centerLat, it.centerLng, it.radiusMeters, it.isServiceable == 1, it.tagline) },
        categories = categories.ifEmpty { listOf("All", "Combos", "Kulhad Chai", "Hot Samosa", "Snacks", "Other") },
        banners = banners.map { PromoBanner(it.id, it.title, it.subtitle, it.badge) },
        commissionSlabs = commissionSlabs.map { CommissionSlab(it.maxOrders, it.bps) },
        walkinGeoRadiusMeters = rules["walkin_geo_radius_meters"]?.toIntOrNull() ?: 150,
        instantWalletBps = rules["instant_cashback_wallet_bps"]?.toIntOrNull() ?: 0,
        instantRazorpayBps = rules["non_pass_instant_discount_bps"]?.toIntOrNull() ?: 100,
        chahCoinsBps = rules["chahcoins_reward_bps"]?.toIntOrNull() ?: 100,
        minOrderPaiseForPoints = rules["min_order_paise_for_points"]?.toIntOrNull() ?: 2500,
        groupDeliveryEnabled = featureFlags.groupDeliveryEnabled,
        groupDeliveryMinPaise = featureFlags.groupDeliveryMinPaise,
        chahPassDiscountBps = rules["chahpass_discount_bps"]?.toIntOrNull() ?: 300,
        chahPassMaxDiscountPaise = rules["chahpass_max_discount_paise"]?.toIntOrNull() ?: 1000,
        chahPassBonusCoins = rules["chahpass_bonus_coins"]?.toIntOrNull() ?: 5,
        nonPassInstantDiscountBps = (rules["non_pass_instant_discount_bps"]?.toIntOrNull() ?: 100).coerceIn(0, 300),
        nonPassInstantMaxPaise = (rules["non_pass_instant_max_paise"]?.toIntOrNull() ?: 1000).coerceAtLeast(0),
        nonPassComboMinPaise = (rules["non_pass_combo_min_paise"]?.toIntOrNull() ?: 7500).coerceAtLeast(5000),
        chahCoinValuePaise = (rules["chahcoin_value_paise"]?.toIntOrNull() ?: 100).coerceAtLeast(10),
        chahCoinMinOrderPaise = (rules["chahcoin_min_order_paise"]?.toIntOrNull() ?: 5000).coerceAtLeast(1000),
        chahCoinsRedeemBalancePct = (rules["chahcoins_redeem_balance_pct"]?.toIntOrNull() ?: 20).coerceIn(1, 50),
        chahCoinsRedeemMaxOrderPct = (rules["chahcoins_redeem_max_order_pct"]?.toIntOrNull() ?: 15).coerceIn(5, 30),
    )

    private fun VendorDto.toDomain(now: Long) = TapriVendor(
        id = id,
        zoneId = zoneId,
        pincode = pincode,
        localityName = localityName,
        name = name,
        specialty = specialty,
        address = address,
        lat = lat,
        lng = lng,
        isOpen = isOpen == 1,
        rating = rating,
        hygieneScore = hygieneScore,
        tapriProTier = tapriProTier,
        isSponsored = sponsoredUntil > now,
        totalLiveStock = totalLiveStock,
        autoStockCount = autoStockCount,
        comboCount = comboCount,
        dailyOrderCount = dailyOrderCount,
        freeCupCredits = freeCupCredits,
        monthlyCupTarget = monthlyCupTarget,
        bypassFlagStatus = bypassFlagStatus,
        payoutVpa = payoutVpa,
        kycStatus = kycStatus,
        razorpayAccountId = razorpayAccountId,
        bannerUpdatedAt = bannerUpdatedAt,
        ratingCount = ratingCount,
        isPureVeg = isPureVeg?.let { it == 1 },
        acceptsPreorders = acceptsPreorders == 1,
        avgFreshnessScore = avgFreshnessScore.toInt().coerceIn(0, 100),
    )

    private fun VendorKycDto.toDomain() = VendorKycInfo(
        vendorId = vendorId,
        legalName = legalName,
        panMasked = panMasked,
        panVerified = panVerified == 1,
        panHolderName = panHolderName,
        aadhaarMasked = aadhaarMasked,
        aadhaarVerified = aadhaarVerified == 1,
        bankAccountLast4 = bankAccountLast4,
        bankIfsc = bankIfsc,
        payoutVpa = payoutVpa,
        fssaiNumber = fssaiNumber,
        kycStatus = kycStatus,
    )

    private fun TapriVendor.toEntity(now: Long) = CachedVendorEntity(
        id = id,
        zoneId = zoneId,
        pincode = pincode,
        localityName = localityName,
        name = name,
        specialty = specialty,
        address = address,
        lat = lat,
        lng = lng,
        isOpen = isOpen,
        rating = rating,
        hygieneScore = hygieneScore,
        tapriProTier = tapriProTier,
        isSponsored = isSponsored,
        totalLiveStock = totalLiveStock,
        autoStockCount = autoStockCount,
        comboCount = comboCount,
        dailyOrderCount = dailyOrderCount,
        freeCupCredits = freeCupCredits,
        monthlyCupTarget = monthlyCupTarget,
        bypassFlagStatus = bypassFlagStatus,
        payoutVpa = payoutVpa,
        kycStatus = kycStatus,
        bannerUpdatedAt = bannerUpdatedAt,
        ratingCount = ratingCount,
        isPureVeg = isPureVeg,
        acceptsPreorders = acceptsPreorders,
        avgFreshnessScore = avgFreshnessScore,
        cachedAt = now,
    )

    private fun CachedVendorEntity.toDomain() = TapriVendor(
        id = id,
        zoneId = zoneId,
        pincode = pincode,
        localityName = localityName,
        name = name,
        specialty = specialty,
        address = address,
        lat = lat,
        lng = lng,
        isOpen = isOpen,
        rating = rating,
        hygieneScore = hygieneScore,
        tapriProTier = tapriProTier,
        isSponsored = isSponsored,
        totalLiveStock = totalLiveStock,
        autoStockCount = autoStockCount,
        comboCount = comboCount,
        dailyOrderCount = dailyOrderCount,
        freeCupCredits = freeCupCredits,
        monthlyCupTarget = monthlyCupTarget,
        bypassFlagStatus = bypassFlagStatus,
        payoutVpa = payoutVpa,
        kycStatus = kycStatus,
        bannerUpdatedAt = bannerUpdatedAt,
        ratingCount = ratingCount,
        isPureVeg = isPureVeg,
        acceptsPreorders = acceptsPreorders,
        avgFreshnessScore = avgFreshnessScore,
    )

    private fun MenuItemDto.toDomain() = MenuItem(
        id = id,
        vendorId = vendorId,
        name = name,
        category = category,
        description = description,
        pricePaise = pricePaise,
        stockQty = stockQty,
        isCombo = isCombo == 1,
        comboSavingsPaise = comboSavingsPaise,
        isAvailable = isAvailable == 1,
        defaultDailyQty = defaultDailyQty.coerceAtLeast(1),
        isAvailableToday = isAvailableToday == 1,
        isAutoStock = isAutoStock == 1,
    )

    private fun OrderDto.toDomain() = OrderToken(
        id = id,
        vendorId = vendorId,
        vendorName = vendorName,
        vendorAddress = vendorAddress,
        tokenCode = tokenCode,
        status = status,
        orderMode = orderMode,
        paymentMethod = paymentMethod,
        grossPaise = grossPaise,
        instantDiscountPaise = instantDiscountPaise,
        chahCoinsEarned = chahCoinsEarned,
        commissionSlabBps = commissionSlabBps,
        vendorNetPayablePaise = vendorNetPayablePaise,
        receiptEmailed = receiptEmailed == 1,
        customerName = customerName,
        vendorLat = vendorLat,
        vendorLng = vendorLng,
        chahCoinsRedeemed = chahCoinsRedeemed,
        refundId = refundId,
        foodRating = foodRating,
        hygieneRating = hygieneRating,
        freshnessRating = freshnessRating,
        ratedAt = ratedAt,
        pickupSlotMinutes = pickupSlotMinutes,
        cancelReason = cancelReason,
        vendorPrepMinutes = vendorPrepMinutes,
        vendorNote = vendorNote,
        items = items.map {
            OrderItemLine(
                menuItemId = it.menuItemId,
                itemName = it.itemName,
                qty = it.qty,
                unitPricePaise = it.unitPricePaise,
                lineTotalPaise = it.lineTotalPaise,
            )
        },
        createdAt = createdAt,
    )

    private fun serializeOrderItems(items: List<OrderItemLine>): String {
        val arr = JSONArray()
        for (line in items) {
            arr.put(
                JSONObject().apply {
                    put("menuItemId", line.menuItemId)
                    put("itemName", line.itemName)
                    put("qty", line.qty)
                    put("unitPricePaise", line.unitPricePaise)
                    put("lineTotalPaise", line.lineTotalPaise)
                },
            )
        }
        return arr.toString()
    }

    private fun deserializeOrderItems(raw: String): List<OrderItemLine> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        OrderItemLine(
                            menuItemId = obj.optString("menuItemId", ""),
                            itemName = obj.optString("itemName", ""),
                            qty = obj.optInt("qty", 1),
                            unitPricePaise = obj.optInt("unitPricePaise", 0),
                            lineTotalPaise = obj.optInt("lineTotalPaise", 0),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun OrderToken.toEntity(userId: String) = CachedOrderEntity(
        id = id,
        userId = userId,
        vendorId = vendorId,
        vendorName = vendorName,
        vendorAddress = vendorAddress,
        tokenCode = tokenCode,
        status = status,
        orderMode = orderMode,
        paymentMethod = paymentMethod,
        grossPaise = grossPaise,
        instantDiscountPaise = instantDiscountPaise,
        chahCoinsEarned = chahCoinsEarned,
        chahCoinsRedeemed = chahCoinsRedeemed,
        commissionSlabBps = commissionSlabBps,
        vendorNetPayablePaise = vendorNetPayablePaise,
        receiptEmailed = receiptEmailed,
        vendorLat = vendorLat,
        vendorLng = vendorLng,
        refundId = refundId,
        foodRating = foodRating,
        hygieneRating = hygieneRating,
        freshnessRating = freshnessRating,
        ratedAt = ratedAt,
        pickupSlotMinutes = pickupSlotMinutes,
        vendorPrepMinutes = vendorPrepMinutes,
        vendorNote = vendorNote,
        itemsJson = serializeOrderItems(items),
        createdAt = createdAt,
    )

    private fun CachedOrderEntity.toDomain() = OrderToken(
        id = id,
        vendorId = vendorId,
        vendorName = vendorName,
        vendorAddress = vendorAddress,
        tokenCode = tokenCode,
        status = status,
        orderMode = orderMode,
        paymentMethod = paymentMethod,
        grossPaise = grossPaise,
        instantDiscountPaise = instantDiscountPaise,
        chahCoinsEarned = chahCoinsEarned,
        chahCoinsRedeemed = chahCoinsRedeemed,
        commissionSlabBps = commissionSlabBps,
        vendorNetPayablePaise = vendorNetPayablePaise,
        receiptEmailed = receiptEmailed,
        vendorLat = vendorLat,
        vendorLng = vendorLng,
        refundId = refundId,
        foodRating = foodRating,
        hygieneRating = hygieneRating,
        freshnessRating = freshnessRating,
        ratedAt = ratedAt,
        pickupSlotMinutes = pickupSlotMinutes,
        vendorPrepMinutes = vendorPrepMinutes,
        vendorNote = vendorNote,
        items = deserializeOrderItems(itemsJson),
        createdAt = createdAt,
    )

    private fun CachedWalletEntity.toDomain() = WalletSummary(
        balancePaise = balancePaise,
        chahCoinsBalance = chahCoinsBalance,
        streakCount = streakCount,
        corporateAllowancePaise = corporateAllowancePaise,
        chahPassExpiresAt = chahPassExpiresAt,
    )
}
