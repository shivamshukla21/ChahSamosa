package com.chahsamosa.domain.model

enum class AppRole(val wireValue: String, val label: String) {
    CUSTOMER("CUSTOMER", "Customer"),
    VENDOR("VENDOR", "Vendor Counter"),
    OPS_ADMIN("OPS_ADMIN", "Ops Console");

    companion object {
        fun fromWire(value: String): AppRole =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: CUSTOMER
    }
}

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val fromCache: Boolean = false) : ApiResult<T>
    data class Error(
        val code: String,
        val title: String,
        val detail: String,
        val httpStatus: Int? = null,
        val correlationId: String? = null,
    ) : ApiResult<Nothing>
}

data class UserSessionProfile(
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String = "",
    val emailVerified: Boolean = false,
    val phoneVerified: Boolean = false,
    val roles: List<AppRole>,
    val sessionId: String,
    val activeWorkspace: AppRole,
) {
    val isDualVerified: Boolean
        get() = (emailVerified && phoneVerified) || AppRole.OPS_ADMIN in roles
}

data class PendingGoogleSignup(
    val idToken: String,
    val role: AppRole,
    val suggestedName: String,
    val email: String,
)

sealed interface GoogleSignInOutcome {
    data class SignedIn(val profile: UserSessionProfile) : GoogleSignInOutcome
    data class NeedsSignupConfirmation(val pending: PendingGoogleSignup) : GoogleSignInOutcome
}

data class MicroZone(
    val id: String,
    val name: String,
    val city: String,
    val centerLat: Double,
    val centerLng: Double,
    val radiusMeters: Int,
    val isServiceable: Boolean,
    val tagline: String,
)

data class PromoBanner(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
)

data class CommissionSlab(
    val maxOrders: Int,
    val bps: Int,
) {
    val percentLabel: String get() = "${bps / 100}%"
}

data class BootstrapConfig(
    val version: Int,
    val zones: List<MicroZone>,
    val categories: List<String>,
    val banners: List<PromoBanner>,
    val commissionSlabs: List<CommissionSlab>,
    val walkinGeoRadiusMeters: Int,
    val instantWalletBps: Int,
    val instantRazorpayBps: Int,
    val chahCoinsBps: Int,
    val minOrderPaiseForPoints: Int,
    val groupDeliveryEnabled: Boolean,
    val groupDeliveryMinPaise: Int,
    val chahPassDiscountBps: Int = 300,
    val chahPassMaxDiscountPaise: Int = 1000,
    val chahPassBonusCoins: Int = 5,
    val nonPassInstantDiscountBps: Int = 100,
    val nonPassInstantMaxPaise: Int = 1000,
    val nonPassComboMinPaise: Int = 7500,
    val chahCoinValuePaise: Int = 100,
    val chahCoinMinOrderPaise: Int = 5000,
    val chahCoinsRedeemBalancePct: Int = 20,
    val chahCoinsRedeemMaxOrderPct: Int = 15,
)

data class PincodeMicroDivision(
    val pincode: String,
    val zoneId: String,
    val localityName: String,
    val tapriCount: Int,
)

data class PincodeValidationInfo(
    val pincode: String,
    val zoneId: String,
    val zoneName: String,
    val localityName: String,
    val district: String,
    val source: String,
    val existingTapriCount: Int,
)

data class TapriVendor(
    val id: String,
    val zoneId: String,
    val pincode: String = "",
    val localityName: String = "",
    val name: String,
    val specialty: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val isOpen: Boolean,
    val rating: Double,
    val hygieneScore: Int,
    val tapriProTier: String,
    val isSponsored: Boolean,
    val totalLiveStock: Int,
    val autoStockCount: Int = 0,
    val comboCount: Int,
    val dailyOrderCount: Int,
    val freeCupCredits: Int,
    val monthlyCupTarget: Int,
    val bypassFlagStatus: String,
    val payoutVpa: String = "",
    val kycStatus: String = "NOT_SUBMITTED",
    val razorpayAccountId: String? = null,
    val walkMinutesEstimate: Int = 3,
    val bannerUpdatedAt: Long = 0L,
    val ratingCount: Int = 0,
    val isPureVeg: Boolean? = null,
    val acceptsPreorders: Boolean = true,
    val avgFreshnessScore: Int = 85,
) {
    fun bannerUrl(baseUrl: String): String? =
        if (bannerUpdatedAt > 0L && baseUrl.isNotBlank()) {
            "${baseUrl.trimEnd('/')}/api/v1/vendors/$id/banner?v=$bannerUpdatedAt"
        } else {
            null
        }
}

data class ZoneVendorsBundle(
    val vendors: List<TapriVendor>,
    val freshBatches: List<FreshBatchAlert>,
    val pincodes: List<PincodeMicroDivision>,
)

data class MenuItem(
    val id: String,
    val vendorId: String,
    val name: String,
    val category: String,
    val description: String,
    val pricePaise: Int,
    val stockQty: Int,
    val isCombo: Boolean,
    val comboSavingsPaise: Int,
    val isAvailable: Boolean,
    val defaultDailyQty: Int = 25,
    val isAvailableToday: Boolean = true,
    val isAutoStock: Boolean = false,
)

data class FoodSearchResult(
    val itemId: String,
    val vendorId: String,
    val itemName: String,
    val category: String,
    val pricePaise: Int,
    val stockQty: Int,
    val isAutoStock: Boolean,
    val isCombo: Boolean,
    val vendorName: String,
    val vendorAddress: String,
    val pincode: String,
    val localityName: String,
    val lat: Double,
    val lng: Double,
    val isOpen: Boolean,
    val isPureVeg: Boolean?,
    val acceptsPreorders: Boolean,
    val rating: Double,
    val hygieneScore: Int,
)

data class OrderItemLine(
    val menuItemId: String,
    val itemName: String,
    val qty: Int,
    val unitPricePaise: Int,
    val lineTotalPaise: Int,
)

data class FreshBatchAlert(
    val id: String,
    val vendorId: String,
    val vendorName: String,
    val itemName: String,
    val batchQty: Int,
    val message: String,
    val createdAt: Long,
)

data class CartLine(
    val item: MenuItem,
    val quantity: Int,
) {
    val lineTotalPaise: Int get() = item.pricePaise * quantity
}

data class OrderToken(
    val id: String,
    val vendorId: String,
    val vendorName: String,
    val vendorAddress: String,
    val tokenCode: String,
    val status: String, // NEW, FRYING, READY, SERVED, CANCELLED
    val orderMode: String,
    val paymentMethod: String,
    val grossPaise: Int,
    val instantDiscountPaise: Int,
    val chahCoinsEarned: Int,
    val commissionSlabBps: Int,
    val vendorNetPayablePaise: Int,
    val receiptEmailed: Boolean,
    val customerName: String = "",
    val vendorLat: Double = 0.0,
    val vendorLng: Double = 0.0,
    val chahCoinsRedeemed: Int = 0,
    val refundId: String? = null,
    val foodRating: Int? = null,
    val hygieneRating: Int? = null,
    val freshnessRating: Int? = null,
    val ratedAt: Long? = null,
    val pickupSlotMinutes: Int = 0,
    val cancelReason: String? = null,
    val vendorPrepMinutes: Int? = null,
    val vendorNote: String? = null,
    val items: List<OrderItemLine> = emptyList(),
    val createdAt: Long,
) {
    val paidPaise: Int get() = (grossPaise - instantDiscountPaise).coerceAtLeast(0)
    val isRated: Boolean get() = ratedAt != null && ratedAt > 0L
}

data class PushDiagnosticsStatus(
    val serverFcmConfigured: Boolean,
    val serverFcmReason: String,
    val registeredTokenCountForRole: Int,
    val registeredRoles: List<String>,
)

data class PushTestResult(
    val delivered: Boolean,
    val sent: Int,
    val tokenCount: Int,
)

data class OrderRatingSummary(
    val orderId: String,
    val vendorId: String,
    val foodRating: Int,
    val hygieneScore: Int,
    val freshnessScore: Int = 90,
    val vendorAvgRating: Double,
    val vendorAvgHygiene: Int,
    val vendorAvgFreshness: Int = 90,
    val vendorRatingCount: Int,
)

data class WalletSummary(
    val balancePaise: Int,
    val chahCoinsBalance: Int,
    val streakCount: Int,
    val corporateAllowancePaise: Int,
    val chahPassExpiresAt: Long = 0L,
) {
    val isChahPassActive: Boolean get() = chahPassExpiresAt > System.currentTimeMillis()
}

data class ChahPassActivationSummary(
    val activated: Boolean,
    val chahPassExpiresAt: Long,
    val bonusChahCoins: Int,
)

data class OrderCancelSummary(
    val cancelled: Boolean,
    val orderId: String,
    val refundId: String?,
    val restoredChahCoins: Int,
    val message: String,
)

data class WalletLedgerItem(
    val id: String,
    val entryType: String,
    val deltaPaise: Int,
    val deltaChahCoins: Int,
    val description: String,
    val createdAt: Long,
)

data class LeaderboardEntry(
    val userId: String,
    val displayName: String,
    val verifiedOrders: Int,
    val streakDays: Int,
    val points: Int,
)

data class VendorLeaderboardEntry(
    val vendorId: String,
    val vendorName: String,
    val verifiedOrders: Int,
    val hygieneScore: Int,
    val freshnessSlaPct: Int,
    val score: Int,
)

data class ActiveSession(
    val sessionId: String,
    val deviceName: String,
    val ipAddress: String,
    val lastSeenAt: Long,
    val isCurrent: Boolean,
)

data class TodayVendorSettlement(
    val grossPaise: Int,
    val commissionPaise: Int,
    val gstPaise: Int,
    val bonusPaise: Int,
    val netPayablePaise: Int,
)

data class VendorPayoutBatch(
    val batchId: String,
    val settlementDate: String,
    val orderCount: Int,
    val totalGrossPaise: Int,
    val totalCommissionPaise: Int,
    val totalGstPaise: Int,
    val totalBonusPaise: Int,
    val netPayoutPaise: Int,
    val payoutVpa: String,
    val utrNumber: String?,
    val status: String,
)

data class VendorKycInfo(
    val vendorId: String,
    val legalName: String = "",
    val panMasked: String? = null,
    val panVerified: Boolean = false,
    val panHolderName: String? = null,
    val aadhaarMasked: String? = null,
    val aadhaarVerified: Boolean = false,
    val bankAccountLast4: String? = null,
    val bankIfsc: String? = null,
    val payoutVpa: String = "",
    val fssaiNumber: String? = null,
    val kycStatus: String = "NOT_SUBMITTED",
) {
    val isVerified: Boolean get() = kycStatus.equals("VERIFIED", ignoreCase = true)
}

data class VendorMonthlyCupProgress(
    val monthKey: String = "",
    val servedOrders: Int = 0,
    val ordersTarget: Int = 500,
    val highValueOrders: Int = 0,
    val highValueTarget: Int = 100,
    val highValueMinPaise: Int = 10000,
    val milestoneAwarded: Boolean = false,
)

data class ReferralRewardRecord(
    val id: String,
    val referrerRole: String,
    val refereeName: String,
    val orderGrossPaise: Int,
    val commissionRebatedPaise: Int,
    val gstRebatedPaise: Int,
    val cashbackPaise: Int,
    val coinsAwarded: Int,
    val status: String,
    val createdAt: Long,
)

data class ReferralOverview(
    val myReferralCode: String = "",
    val myReferralCodeExpiresAt: Long = 0L,
    val codeValidityDays: Int = 365,
    val role: String = "CUSTOMER",
    val appliedReferralCode: String? = null,
    val appliedReferralRole: String? = null,
    val referralRewardSettled: Int = 0,
    val canApplyCode: Boolean = false,
    val applyWindowExpiresAt: Long = 0L,
    val minOrderPaise: Int = 10000,
    val windowDays: Int = 30,
    val vendorCashbackBps: Int = 500,
    val vendorMaxCashbackPaise: Int = 2500,
    val customerCoinsBps: Int = 500,
    val customerMaxCoins: Int = 20,
    val totalReferredUsers: Int = 0,
    val qualifiedReferralsCount: Int = 0,
    val totalCashbackPaise: Int = 0,
    val totalCommissionRebatedPaise: Int = 0,
    val totalCoinsEarned: Int = 0,
    val recentRewards: List<ReferralRewardRecord> = emptyList(),
)

data class VendorDashboardData(
    val vendor: TapriVendor,
    val queue: List<OrderToken>,
    val menuItems: List<MenuItem>,
    val todaySettlement: TodayVendorSettlement,
    val pendingHoldPaise: Int = 0,
    val payoutBatches: List<VendorPayoutBatch>,
    val monthlyCupProgress: VendorMonthlyCupProgress = VendorMonthlyCupProgress(),
    val referralCode: String = "",
    val kyc: VendorKycInfo = VendorKycInfo(vendorId = vendor.id, payoutVpa = vendor.payoutVpa, kycStatus = vendor.kycStatus),
    val activeFreshBatches: List<FreshBatchAlert> = emptyList(),
)

data class PipelineTrigger(
    val triggerCode: String,
    val name: String,
    val description: String,
    val isActive: Boolean,
    val rollbackStrategy: String,
)

data class PipelineStep(
    val id: String,
    val triggerCode: String,
    val serviceCode: String,
    val handlerKey: String,
    val description: String,
    val stepOrder: Int,
    val isEnabled: Boolean,
    val timeoutMs: Int,
    val maxRetries: Int,
    val isCritical: Boolean,
    val supportsRollback: Boolean,
    val configJson: String,
)

data class PlatformRuleItem(
    val ruleKey: String,
    val ruleValueJson: String,
    val description: String,
)

data class TriggerStepTraceItem(
    val serviceCode: String,
    val handlerKey: String,
    val stepOrder: Int,
    val status: String,
    val durationMs: Int,
    val attempts: Int,
    val message: String?,
)

data class TriggerExecutionTrace(
    val execId: String,
    val triggerCode: String,
    val status: String,
    val executionState: String = "PROCESSED",
    val severity: String = "INFO",
    val entityLockKey: String? = null,
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val canReplay: Boolean = false,
    val totalMs: Int,
    val errorMessage: String?,
    val steps: List<TriggerStepTraceItem>,
    val createdAt: Long,
)

data class OpsTracesSummary24h(
    val criticalCount: Int = 0,
    val warningCount: Int = 0,
    val infoCount: Int = 0,
    val queuedCount: Int = 0,
)

data class OpsTracesBundle(
    val filter: String = "PROBLEMS",
    val summary24h: OpsTracesSummary24h = OpsTracesSummary24h(),
    val traces: List<TriggerExecutionTrace> = emptyList(),
)

data class OpsEodRunLog(
    val runId: String,
    val settlementDate: String,
    val triggerMode: String,
    val triggeredBy: String,
    val status: String,
    val settledCount: Int,
    val skippedKycCount: Int,
    val skippedNoRouteCount: Int,
    val failedApiCount: Int,
    val totalSettledPaise: Int,
    val createdAt: Long,
)

data class OpsPendingEodVendor(
    val vendorId: String,
    val vendorName: String,
    val kycStatus: String,
    val payoutVpa: String,
    val razorpayAccountId: String?,
    val orderCount: Int,
    val pendingNetPaise: Int,
    val oldestDate: String,
    val latestDate: String,
    val blocker: String,
)

data class OpsVendorDirectoryItem(
    val id: String,
    val name: String,
    val pincode: String,
    val kycStatus: String,
    val payoutVpa: String,
    val razorpayAccountId: String?,
    val isOpen: Boolean,
    val dailyOrderCount: Int,
)

data class OpsAuditLogItem(
    val id: String,
    val adminName: String,
    val actionType: String,
    val targetId: String,
    val severity: String,
    val summary: String,
    val createdAt: Long,
)

data class OpsEodBatchItem(
    val batchId: String,
    val vendorId: String,
    val vendorName: String,
    val settlementDate: String,
    val orderCount: Int,
    val netPayoutPaise: Int,
    val payoutVpa: String,
    val utrNumber: String?,
    val routeTransferId: String?,
    val status: String,
    val createdAt: Long,
)

data class OpsProfitLossSummary(
    val totalOrders: Int = 0,
    val servedOrders: Int = 0,
    val cancelledOrders: Int = 0,
    val customerPaidPaise: Int = 0,
    val vendorGrossPaise: Int = 0,
    val vendorNetPayablePaise: Int = 0,
    val platformFeesPaise: Int = 0,
    val commissionPaise: Int = 0,
    val gstOnCommissionPaise: Int = 0,
    val promoCostPaise: Int = 0,
    val coinsCostPaise: Int = 0,
    val rewardPoolPaise: Int = 0,
    val gatewayFeePaise: Int = 0,
    val referralCostPaise: Int = 0,
    val netProfitPaise: Int = 0,
)

data class OpsOrderProfitRow(
    val id: String,
    val tokenCode: String,
    val vendorName: String,
    val status: String,
    val paymentStatus: String,
    val customerPaidPaise: Int,
    val grossPaise: Int,
    val instantPromoPaise: Int,
    val chahCoinsDiscountPaise: Int,
    val commissionSlabBps: Int = 0,
    val commissionPaise: Int,
    val gstOnCommissionPaise: Int,
    val vendorNetPayablePaise: Int,
    val rewardPoolPaise: Int = 0,
    val gatewayFeePaise: Int = 0,
    val referralCostPaise: Int,
    val platformNetProfitPaise: Int,
    val cancelReason: String? = null,
    val createdAt: Long = 0L,
)

data class OpsEodDashboardData(
    val todayIst: String = "",
    val runs: List<OpsEodRunLog> = emptyList(),
    val batches: List<OpsEodBatchItem> = emptyList(),
    val pendingVendors: List<OpsPendingEodVendor> = emptyList(),
    val vendors: List<OpsVendorDirectoryItem> = emptyList(),
    val auditLogs: List<OpsAuditLogItem> = emptyList(),
    val profitLossSummary: OpsProfitLossSummary = OpsProfitLossSummary(),
    val orderProfitLedger: List<OpsOrderProfitRow> = emptyList(),
)

data class VendorHistoryItemLine(
    val itemName: String,
    val qty: Int,
    val unitPricePaise: Int,
    val lineTotalPaise: Int,
)

data class VendorHistoryOrder(
    val id: String,
    val tokenCode: String,
    val status: String,
    val paymentStatus: String,
    val orderMode: String,
    val customerName: String,
    val grossPaise: Int,
    val instantDiscountPaise: Int,
    val commissionPaise: Int,
    val gstPaise: Int,
    val vendorNetPayablePaise: Int,
    val settlementDate: String,
    val createdAt: Long,
    val items: List<VendorHistoryItemLine>,
)

data class VendorDaySummary(
    val orderCount: Int = 0,
    val servedCount: Int = 0,
    val cancelledCount: Int = 0,
    val grossPaise: Int = 0,
    val netPaise: Int = 0,
)

data class VendorDailyIncomeRow(
    val settlementDate: String,
    val orderCount: Int,
    val grossPaise: Int,
    val feesPaise: Int,
    val netPaise: Int,
    val settledPaise: Int,
    val pendingPaise: Int,
)

data class VendorLifetimeIncome(
    val totalOrders: Int = 0,
    val totalGrossPaise: Int = 0,
    val totalNetPaise: Int = 0,
    val totalSettledPaise: Int = 0,
    val totalPendingPaise: Int = 0,
)

data class VendorHistoryData(
    val selectedDate: String = "",
    val todayIst: String = "",
    val daySummary: VendorDaySummary = VendorDaySummary(),
    val orders: List<VendorHistoryOrder> = emptyList(),
    val monthlyDailyIncome: List<VendorDailyIncomeRow> = emptyList(),
    val lifetimeIncome: VendorLifetimeIncome = VendorLifetimeIncome(),
)

data class VendorBypassAlert(
    val vendorId: String,
    val vendorName: String,
    val zoneId: String,
    val bypassRiskScore: Int,
    val bypassFlagStatus: String,
    val dailyOrderCount: Int,
)

data class SupportChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long,
)

fun formatRupees(paise: Int): String {
    val sign = if (paise < 0) "-" else ""
    val abs = kotlin.math.abs(paise)
    val rupees = abs / 100
    val rem = abs % 100
    return if (rem == 0) "${sign}₹$rupees" else "${sign}₹$rupees.${rem.toString().padStart(2, '0')}"
}
