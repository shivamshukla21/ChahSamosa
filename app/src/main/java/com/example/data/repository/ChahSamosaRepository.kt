package com.example.data.repository

import android.os.Build
import com.example.BuildConfig
import com.example.data.local.CachedOrderEntity
import com.example.data.local.CachedVendorEntity
import com.example.data.local.CachedWalletEntity
import com.example.data.local.ChahCacheDao
import com.example.data.local.SessionDataStore
import com.example.data.remote.BootstrapResponseDto
import com.example.data.remote.ChahApiService
import com.example.data.remote.CreateMenuItemRequestDto
import com.example.data.remote.CreateVendorProfileRequestDto
import com.example.data.remote.EngagementRequestDto
import com.example.data.remote.GoogleAuthRequestDto
import com.example.data.remote.LoginRequestDto
import com.example.data.remote.MenuItemDto
import com.example.data.remote.OrderDto
import com.example.data.remote.OpsRulesPatchRequestDto
import com.example.data.remote.OtpSendRequestDto
import com.example.data.remote.OtpVerifyRequestDto
import com.example.data.remote.PipelinePatchRequestDto
import com.example.data.remote.PipelineStepPatchItemDto
import com.example.data.remote.ProblemDetailDto
import com.example.data.remote.RazorpayOrderRequestDto
import com.example.data.remote.RazorpayOrderResponseDto
import com.example.data.remote.RegisterRequestDto
import com.example.data.remote.RulePatchItemDto
import com.example.data.remote.StepTraceDto
import com.example.data.remote.SupportChatRequestDto
import com.example.data.remote.TriggerExecuteRequestDto
import com.example.data.remote.TriggerExecuteResponseDto
import com.example.data.remote.UpdateOrderStatusRequestDto
import com.example.data.remote.UpdateStockRequestDto
import com.example.data.remote.VendorBoardWebSocketClient
import com.example.data.remote.VendorDto
import com.example.domain.model.ActiveSession
import com.example.domain.model.ApiResult
import com.example.domain.model.AppRole
import com.example.domain.model.BootstrapConfig
import com.example.domain.model.CommissionSlab
import com.example.domain.model.FreshBatchAlert
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.MenuItem
import com.example.domain.model.MicroZone
import com.example.domain.model.OrderToken
import com.example.domain.model.PipelineStep
import com.example.domain.model.PipelineTrigger
import com.example.domain.model.PlatformRuleItem
import com.example.domain.model.PromoBanner
import com.example.domain.model.TapriVendor
import com.example.domain.model.TodayVendorSettlement
import com.example.domain.model.TriggerExecutionTrace
import com.example.domain.model.TriggerStepTraceItem
import com.example.domain.model.UserSessionProfile
import com.example.domain.model.VendorBypassAlert
import com.example.domain.model.VendorDashboardData
import com.example.domain.model.VendorLeaderboardEntry
import com.example.domain.model.VendorPayoutBatch
import com.example.domain.model.WalletLedgerItem
import com.example.domain.model.WalletSummary
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.Response

class ChahSamosaRepository(
    private val api: ChahApiService,
    private val cacheDao: ChahCacheDao,
    private val sessionStore: SessionDataStore,
    private val moshi: Moshi,
    val webSocketClient: VendorBoardWebSocketClient,
) {
    val sessionFlow: Flow<UserSessionProfile?> = sessionStore.sessionFlow
    val selectedZoneIdFlow: Flow<String> = sessionStore.selectedZoneIdFlow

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

    suspend fun setActiveWorkspace(role: AppRole) = sessionStore.setActiveWorkspace(role)

    suspend fun setSelectedZone(zoneId: String) = sessionStore.setSelectedZone(zoneId)

    suspend fun fetchBootstrap(): ApiResult<BootstrapConfig> {
        val adapter = moshi.adapter(BootstrapResponseDto::class.java)
        val cachedJson = sessionStore.getCachedBootstrapJson()
        val cachedEtag = sessionStore.getBootstrapEtag()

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

    suspend fun sendOtp(channel: String, target: String): ApiResult<String> = executeCall(
        call = { api.sendOtp(OtpSendRequestDto(channel = channel, target = target.trim())) },
        mapper = { it.message.ifBlank { "6-digit OTP sent." } },
    )

    suspend fun verifyOtp(channel: String, target: String, code: String): ApiResult<String> = executeCall(
        call = { api.verifyOtp(OtpVerifyRequestDto(channel = channel, target = target.trim(), code = code.trim())) },
        mapper = { it.verificationToken },
    )

    suspend fun login(email: String, password: String): ApiResult<UserSessionProfile> {
        val prevSid = sessionStore.getSessionId()
        return executeCall(
            call = {
                api.login(
                    LoginRequestDto(
                        email = email.trim(),
                        password = password,
                        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".take(60),
                        previousSessionId = prevSid,
                    ),
                )
            },
            mapper = { dto -> persistSingleRoleSession(dto) },
        )
    }

    suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        role: AppRole,
        verificationToken: String? = null,
    ): ApiResult<UserSessionProfile> {
        val prevSid = sessionStore.getSessionId()
        return executeCall(
            call = {
                api.register(
                    RegisterRequestDto(
                        fullName = fullName.trim(),
                        email = email.trim(),
                        phone = phone.trim(),
                        password = password,
                        role = role.wireValue,
                        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".take(60),
                        verificationToken = verificationToken?.takeIf { it.isNotBlank() },
                        previousSessionId = prevSid,
                    ),
                )
            },
            mapper = { dto -> persistSingleRoleSession(dto) },
        )
    }

    suspend fun signInWithGoogle(idToken: String, role: AppRole): ApiResult<UserSessionProfile> {
        val prevSid = sessionStore.getSessionId()
        return executeCall(
            call = {
                api.signInWithGoogle(
                    GoogleAuthRequestDto(
                        idToken = idToken,
                        role = role.wireValue,
                        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".take(60),
                        previousSessionId = prevSid,
                    ),
                )
            },
            mapper = { dto -> persistSingleRoleSession(dto) },
        )
    }

    private suspend fun persistSingleRoleSession(dto: com.example.data.remote.AuthSessionResponseDto): UserSessionProfile {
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
        sessionStore.saveAuthSession(
            accessToken = dto.accessToken,
            refreshToken = dto.refreshToken,
            sessionId = dto.sessionId,
            userId = dto.user.id,
            fullName = dto.user.fullName,
            email = dto.user.email,
            roles = roles,
        )
        return UserSessionProfile(
            userId = dto.user.id,
            fullName = dto.user.fullName,
            email = dto.user.email,
            roles = roles,
            sessionId = dto.sessionId,
            activeWorkspace = strictRole,
        )
    }

    suspend fun logout() {
        runCatching { api.logout() }
        webSocketClient.disconnect()
        sessionStore.clearSession()
        cacheDao.clearAllCachedOrders()
        cacheDao.clearAllCachedWallets()
    }

    suspend fun fetchZoneVendors(zoneId: String): ApiResult<Pair<List<TapriVendor>, List<FreshBatchAlert>>> = executeCall(
        call = { api.getZoneVendors(zoneId) },
        mapper = { dto ->
            val now = System.currentTimeMillis()
            val vendors = dto.vendors.map { it.toDomain(now) }
            cacheDao.clearVendorsForZone(zoneId)
            cacheDao.upsertVendors(vendors.map { it.toEntity(now) })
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
            vendors to alerts
        },
    )

    suspend fun fetchVendorMenu(vendorId: String): ApiResult<Pair<TapriVendor, List<MenuItem>>> = executeCall(
        call = { api.getVendorMenu(vendorId) },
        mapper = { dto ->
            dto.vendor.toDomain(System.currentTimeMillis()) to dto.items.map { it.toDomain() }
        },
    )

    suspend fun recordEngagement(vendorId: String, eventType: String, distanceMeters: Int) {
        runCatching { api.recordEngagement(vendorId, EngagementRequestDto(eventType, distanceMeters)) }
    }

    suspend fun createRazorpayOrder(amountPaise: Int): ApiResult<RazorpayOrderResponseDto> = executeCall(
        call = { api.createRazorpayOrder(UUID.randomUUID().toString(), RazorpayOrderRequestDto(amountPaise)) },
        mapper = { it },
    )

    suspend fun executeCheckoutTrigger(
        vendorId: String,
        orderMode: String,
        paymentMethod: String,
        items: List<Pair<String, Int>>,
        userLat: Double?,
        userLng: Double?,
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
            )
            cacheDao.upsertWallet(
                CachedWalletEntity(
                    userId = userId,
                    balancePaise = summary.balancePaise,
                    chahCoinsBalance = summary.chahCoinsBalance,
                    streakCount = summary.streakCount,
                    corporateAllowancePaise = summary.corporateAllowancePaise,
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
            summary to ledger
        },
    )

    suspend fun fetchLeaderboard(zoneId: String): ApiResult<Triple<String, List<LeaderboardEntry>, List<VendorLeaderboardEntry>>> =
        executeCall(
            call = { api.getLeaderboard(zoneId) },
            mapper = { dto ->
                Triple(
                    dto.monthKey,
                    dto.topCustomers.map {
                        LeaderboardEntry(it.userId, it.displayName, it.verifiedOrders, it.streakDays, it.points)
                    },
                    dto.topVendors.map {
                        VendorLeaderboardEntry(it.vendorId, it.vendorName, it.verifiedOrders, it.hygieneScore, it.freshnessSlaPct, it.score)
                    },
                )
            },
        )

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
        mapper = { Unit },
    )

    suspend fun sendAiSupportMessage(message: String, activeOrderId: String?): ApiResult<String> = executeCall(
        call = { api.sendSupportMessage(SupportChatRequestDto(message = message, activeOrderId = activeOrderId)) },
        mapper = { it.reply },
    )

    // --- Vendor Counter Operations ---
    suspend fun fetchVendorDashboard(): ApiResult<VendorDashboardData> = executeCall(
        call = { api.getVendorDashboard() },
        mapper = { dto ->
            val now = System.currentTimeMillis()
            VendorDashboardData(
                vendor = dto.vendor.toDomain(now),
                queue = dto.queue.map { it.toDomain() },
                menuItems = dto.menuItems.map { it.toDomain() },
                todaySettlement = TodayVendorSettlement(
                    grossPaise = dto.todaySettlement?.grossPaise ?: 0,
                    commissionPaise = dto.todaySettlement?.commissionPaise ?: 0,
                    gstPaise = dto.todaySettlement?.gstPaise ?: 0,
                    bonusPaise = dto.todaySettlement?.bonusPaise ?: 0,
                    netPayablePaise = dto.todaySettlement?.netPayablePaise ?: 0,
                ),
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
            )
        },
    )

    suspend fun updateVendorOrderStatus(orderId: String, nextStatus: String, tokenCode: String? = null): ApiResult<Unit> =
        executeCall(
            call = { api.updateVendorOrderStatus(orderId, UpdateOrderStatusRequestDto(nextStatus, tokenCode)) },
            mapper = { Unit },
        )

    suspend fun createVendorProfile(
        name: String,
        specialty: String,
        address: String,
        zoneId: String,
        payoutVpa: String,
    ): ApiResult<String> = executeCall(
        call = {
            api.createVendorProfile(
                CreateVendorProfileRequestDto(
                    name = name.trim(),
                    specialty = specialty.trim(),
                    address = address.trim(),
                    zoneId = zoneId,
                    payoutVpa = payoutVpa.trim(),
                ),
            )
        },
        mapper = { it.vendorId },
    )

    suspend fun createVendorMenuItem(
        name: String,
        category: String,
        description: String,
        pricePaise: Int,
        stockQty: Int,
        isCombo: Boolean,
        comboSavingsPaise: Int = 0,
    ): ApiResult<String> = executeCall(
        call = {
            api.createVendorMenuItem(
                CreateMenuItemRequestDto(
                    name = name.trim(),
                    category = category,
                    description = description.trim(),
                    pricePaise = pricePaise,
                    stockQty = stockQty,
                    isCombo = isCombo,
                    comboSavingsPaise = comboSavingsPaise,
                ),
            )
        },
        mapper = { it.itemId },
    )

    suspend fun updateVendorStock(itemId: String, delta: Int? = null, setQty: Int? = null): ApiResult<Unit> =
        executeCall(
            call = { api.updateVendorItemStock(itemId, UpdateStockRequestDto(delta = delta, setQty = setQty)) },
            mapper = { Unit },
        )

    suspend fun broadcastFreshBatch(vendorId: String, itemName: String, batchQty: Int): ApiResult<String> = executeCall(
        call = {
            api.executeTrigger(
                idempotencyKey = UUID.randomUUID().toString(),
                body = TriggerExecuteRequestDto(
                    triggerCode = "TRG_FRESH_BATCH_ALERT",
                    payload = mapOf("vendorId" to vendorId, "itemName" to itemName, "batchQty" to batchQty),
                ),
            )
        },
        mapper = { it.result?.alertMessage ?: "Fresh batch alert broadcasted!" },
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
            triggers to steps
        },
    )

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
        mapper = { Unit },
    )

    suspend fun fetchOpsRules(): ApiResult<List<PlatformRuleItem>> = executeCall(
        call = { api.getOpsRules() },
        mapper = { dto -> dto.rules.map { PlatformRuleItem(it.ruleKey, it.ruleValueJson, it.description) } },
    )

    suspend fun saveOpsRule(ruleKey: String, valueJson: String): ApiResult<Unit> = executeCall(
        call = { api.updateOpsRules(OpsRulesPatchRequestDto(listOf(RulePatchItemDto(ruleKey, valueJson)))) },
        mapper = { Unit },
    )

    suspend fun fetchOpsTraces(): ApiResult<List<TriggerExecutionTrace>> = executeCall(
        call = { api.getOpsTraces() },
        mapper = { dto ->
            val listType = Types.newParameterizedType(List::class.java, StepTraceDto::class.java)
            val traceAdapter = moshi.adapter<List<StepTraceDto>>(listType)
            dto.traces.map { row ->
                val parsedSteps = runCatching { traceAdapter.fromJson(row.stepTracesJson).orEmpty() }.getOrDefault(emptyList())
                TriggerExecutionTrace(
                    execId = row.execId,
                    triggerCode = row.triggerCode,
                    status = row.status,
                    totalMs = row.totalMs,
                    errorMessage = row.errorMessage,
                    steps = parsedSteps.map {
                        TriggerStepTraceItem(it.serviceCode, it.handlerKey, it.stepOrder, it.status, it.durationMs, it.attempts, it.message)
                    },
                    createdAt = row.createdAt,
                )
            }
        },
    )

    suspend fun fetchOpsBypassAlerts(): ApiResult<List<VendorBypassAlert>> = executeCall(
        call = { api.getOpsBypassAlerts() },
        mapper = { dto ->
            dto.vendors.map {
                VendorBypassAlert(it.id, it.name, it.zoneId, it.bypassRiskScore, it.bypassFlagStatus, it.dailyOrderCount)
            }
        },
    )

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
    } catch (e: Exception) {
        mapException(e)
    }

    private fun parseError(resp: Response<*>): ApiResult.Error {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull()
        val problem = raw?.let { runCatching { moshi.adapter(ProblemDetailDto::class.java).fromJson(it) }.getOrNull() }
        return ApiResult.Error(
            code = problem?.code ?: "HTTP_${resp.code()}",
            title = problem?.title ?: "Request Failed (${resp.code()})",
            detail = problem?.detail ?: "The server returned status ${resp.code()}. Please try again.",
            httpStatus = resp.code(),
            correlationId = problem?.correlationId ?: resp.headers()["X-Correlation-Id"],
        )
    }

    private fun mapException(e: Exception): ApiResult.Error = when (e) {
        is IOException -> ApiResult.Error(
            code = "NETWORK_UNREACHABLE",
            title = if (!isBackendConfigured) "Cloudflare Worker URL Not Set" else "Connection Unavailable",
            detail = if (!isBackendConfigured) {
                "Deploy cloudflare-backend/ via Wrangler and set CHAH_API_BASE_URL in AI Studio Secrets."
            } else {
                "Could not reach ${configuredBaseUrl}. Check internet connectivity and retry."
            },
        )
        else -> ApiResult.Error(
            code = "CLIENT_ERROR",
            title = "Unexpected Error",
            detail = e.localizedMessage ?: "An unexpected error occurred.",
        )
    }

    // --- Mappers ---
    private fun BootstrapResponseDto.toDomain() = BootstrapConfig(
        version = version,
        zones = zones.map { MicroZone(it.id, it.name, it.city, it.centerLat, it.centerLng, it.radiusMeters, it.isServiceable == 1, it.tagline) },
        categories = categories.ifEmpty { listOf("All", "Combos", "Kulhad Chai", "Hot Samosa", "Snacks") },
        banners = banners.map { PromoBanner(it.id, it.title, it.subtitle, it.badge) },
        commissionSlabs = commissionSlabs.map { CommissionSlab(it.maxOrders, it.bps) },
        walkinGeoRadiusMeters = rules["walkin_geo_radius_meters"]?.toIntOrNull() ?: 150,
        instantWalletBps = rules["instant_cashback_wallet_bps"]?.toIntOrNull() ?: 300,
        instantRazorpayBps = rules["instant_cashback_razorpay_bps"]?.toIntOrNull() ?: 200,
        chahCoinsBps = rules["chahcoins_reward_bps"]?.toIntOrNull() ?: 250,
        minOrderPaiseForPoints = rules["min_order_paise_for_points"]?.toIntOrNull() ?: 3000,
        groupDeliveryEnabled = featureFlags.groupDeliveryEnabled,
        groupDeliveryMinPaise = featureFlags.groupDeliveryMinPaise,
    )

    private fun VendorDto.toDomain(now: Long) = TapriVendor(
        id = id,
        zoneId = zoneId,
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
        comboCount = comboCount,
        dailyOrderCount = dailyOrderCount,
        freeCupCredits = freeCupCredits,
        monthlyCupTarget = monthlyCupTarget,
        bypassFlagStatus = bypassFlagStatus,
    )

    private fun TapriVendor.toEntity(now: Long) = CachedVendorEntity(
        id, zoneId, name, specialty, address, lat, lng, isOpen, rating, hygieneScore,
        tapriProTier, isSponsored, totalLiveStock, comboCount, dailyOrderCount,
        freeCupCredits, monthlyCupTarget, bypassFlagStatus, now,
    )

    private fun CachedVendorEntity.toDomain() = TapriVendor(
        id, zoneId, name, specialty, address, lat, lng, isOpen, rating, hygieneScore,
        tapriProTier, isSponsored, totalLiveStock, comboCount, dailyOrderCount,
        freeCupCredits, monthlyCupTarget, bypassFlagStatus,
    )

    private fun MenuItemDto.toDomain() = MenuItem(
        id, vendorId, name, category, description, pricePaise, stockQty,
        isCombo == 1, comboSavingsPaise, isAvailable == 1,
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
        createdAt = createdAt,
    )

    private fun OrderToken.toEntity(userId: String) = CachedOrderEntity(
        id, userId, vendorId, vendorName, vendorAddress, tokenCode, status, orderMode,
        paymentMethod, grossPaise, instantDiscountPaise, chahCoinsEarned, commissionSlabBps,
        vendorNetPayablePaise, receiptEmailed, createdAt,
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
        commissionSlabBps = commissionSlabBps,
        vendorNetPayablePaise = vendorNetPayablePaise,
        receiptEmailed = receiptEmailed,
        createdAt = createdAt,
    )

    private fun CachedWalletEntity.toDomain() = WalletSummary(
        balancePaise, chahCoinsBalance, streakCount, corporateAllowancePaise,
    )
}
