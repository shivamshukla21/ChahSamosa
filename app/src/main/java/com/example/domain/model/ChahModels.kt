package com.example.domain.model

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
    val roles: List<AppRole>,
    val sessionId: String,
    val activeWorkspace: AppRole,
)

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
)

data class TapriVendor(
    val id: String,
    val zoneId: String,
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
    val comboCount: Int,
    val dailyOrderCount: Int,
    val freeCupCredits: Int,
    val monthlyCupTarget: Int,
    val bypassFlagStatus: String,
    val walkMinutesEstimate: Int = 3,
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
    val createdAt: Long,
) {
    val paidPaise: Int get() = (grossPaise - instantDiscountPaise).coerceAtLeast(0)
}

data class WalletSummary(
    val balancePaise: Int,
    val chahCoinsBalance: Int,
    val streakCount: Int,
    val corporateAllowancePaise: Int,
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

data class VendorDashboardData(
    val vendor: TapriVendor,
    val queue: List<OrderToken>,
    val menuItems: List<MenuItem>,
    val todaySettlement: TodayVendorSettlement,
    val payoutBatches: List<VendorPayoutBatch>,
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
    val totalMs: Int,
    val errorMessage: String?,
    val steps: List<TriggerStepTraceItem>,
    val createdAt: Long,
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
