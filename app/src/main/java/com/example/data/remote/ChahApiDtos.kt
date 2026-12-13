package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ProblemDetailDto(
    val type: String? = null,
    val title: String? = null,
    val status: Int? = null,
    val detail: String? = null,
    val instance: String? = null,
    val correlationId: String? = null,
    val code: String? = null,
)

@JsonClass(generateAdapter = true)
data class MicroZoneDto(
    val id: String,
    val name: String,
    val city: String,
    @Json(name = "center_lat") val centerLat: Double = 0.0,
    @Json(name = "center_lng") val centerLng: Double = 0.0,
    @Json(name = "radius_meters") val radiusMeters: Int = 2000,
    @Json(name = "is_serviceable") val isServiceable: Int = 1,
    val tagline: String = "",
)

@JsonClass(generateAdapter = true)
data class PromoBannerDto(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
)

@JsonClass(generateAdapter = true)
data class CommissionSlabDto(
    val maxOrders: Int,
    val bps: Int,
)

@JsonClass(generateAdapter = true)
data class FeatureFlagsDto(
    val groupDeliveryEnabled: Boolean = false,
    val groupDeliveryMinPaise: Int = 25000,
)

@JsonClass(generateAdapter = true)
data class BootstrapResponseDto(
    val version: Int = 1,
    val serverTime: Long = 0L,
    val zones: List<MicroZoneDto> = emptyList(),
    val categories: List<String> = emptyList(),
    val rules: Map<String, String> = emptyMap(),
    val banners: List<PromoBannerDto> = emptyList(),
    val commissionSlabs: List<CommissionSlabDto> = emptyList(),
    val featureFlags: FeatureFlagsDto = FeatureFlagsDto(),
)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    val id: String,
    val fullName: String,
    val email: String,
    val roles: List<String>,
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponseDto(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Int,
    val sessionId: String,
    val user: AuthUserDto,
)

@JsonClass(generateAdapter = true)
data class LoginRequestDto(
    val email: String,
    val password: String,
    val deviceName: String,
    val previousSessionId: String? = null,
)

@JsonClass(generateAdapter = true)
data class RegisterRequestDto(
    val fullName: String,
    val email: String,
    val phone: String,
    val password: String,
    val role: String,
    val deviceName: String,
    val verificationToken: String? = null,
    val previousSessionId: String? = null,
)

@JsonClass(generateAdapter = true)
data class GoogleAuthRequestDto(
    val idToken: String,
    val role: String,
    val deviceName: String,
    val previousSessionId: String? = null,
)

@JsonClass(generateAdapter = true)
data class OtpSendRequestDto(
    val channel: String,
    val target: String,
)

@JsonClass(generateAdapter = true)
data class OtpSendResponseDto(
    val sent: Boolean = false,
    val channel: String = "EMAIL",
    val expiresInSeconds: Int = 300,
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class OtpVerifyRequestDto(
    val channel: String,
    val target: String,
    val code: String,
)

@JsonClass(generateAdapter = true)
data class OtpVerifyResponseDto(
    val verified: Boolean = false,
    val verificationToken: String = "",
    val expiresInSeconds: Int = 600,
)

@JsonClass(generateAdapter = true)
data class RefreshRequestDto(
    val refreshToken: String,
)

@JsonClass(generateAdapter = true)
data class SessionItemDto(
    @Json(name = "session_id") val sessionId: String,
    @Json(name = "device_name") val deviceName: String,
    @Json(name = "ip_address") val ipAddress: String,
    @Json(name = "last_seen_at") val lastSeenAt: Long,
    @Json(name = "created_at") val createdAt: Long,
)

@JsonClass(generateAdapter = true)
data class SessionsResponseDto(
    val currentSessionId: String,
    val sessions: List<SessionItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class VendorDto(
    val id: String,
    @Json(name = "zone_id") val zoneId: String = "",
    val name: String,
    val specialty: String = "",
    val address: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    @Json(name = "is_open") val isOpen: Int = 1,
    val rating: Double = 4.5,
    @Json(name = "hygiene_score") val hygieneScore: Int = 92,
    @Json(name = "tapri_pro_tier") val tapriProTier: String = "STANDARD",
    @Json(name = "sponsored_until") val sponsoredUntil: Long = 0L,
    @Json(name = "total_live_stock") val totalLiveStock: Int = 0,
    @Json(name = "combo_count") val comboCount: Int = 0,
    @Json(name = "daily_order_count") val dailyOrderCount: Int = 0,
    @Json(name = "free_cup_credits") val freeCupCredits: Int = 0,
    @Json(name = "monthly_cup_milestone_target") val monthlyCupTarget: Int = 250,
    @Json(name = "bypass_flag_status") val bypassFlagStatus: String = "CLEAN",
)

@JsonClass(generateAdapter = true)
data class FreshBatchDto(
    val id: String,
    @Json(name = "vendor_id") val vendorId: String,
    @Json(name = "vendor_name") val vendorName: String = "",
    @Json(name = "item_name") val itemName: String,
    @Json(name = "batch_qty") val batchQty: Int,
    val message: String,
    @Json(name = "created_at") val createdAt: Long,
)

@JsonClass(generateAdapter = true)
data class ZoneVendorsResponseDto(
    val zoneId: String,
    val vendors: List<VendorDto> = emptyList(),
    val freshBatches: List<FreshBatchDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class MenuItemDto(
    val id: String,
    @Json(name = "vendor_id") val vendorId: String,
    val name: String,
    val category: String,
    val description: String = "",
    @Json(name = "price_paise") val pricePaise: Int,
    @Json(name = "stock_qty") val stockQty: Int,
    @Json(name = "is_combo") val isCombo: Int = 0,
    @Json(name = "combo_savings_paise") val comboSavingsPaise: Int = 0,
    @Json(name = "is_available") val isAvailable: Int = 1,
)

@JsonClass(generateAdapter = true)
data class VendorMenuResponseDto(
    val vendor: VendorDto,
    val items: List<MenuItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class EngagementRequestDto(
    val eventType: String,
    val distanceMeters: Int,
)

@JsonClass(generateAdapter = true)
data class RazorpayOrderRequestDto(
    val amountPaise: Int,
)

@JsonClass(generateAdapter = true)
data class RazorpayOrderResponseDto(
    val razorpayOrderId: String,
    val amountPaise: Int,
    val currency: String,
    val keyId: String,
)

@JsonClass(generateAdapter = true)
data class TriggerExecuteRequestDto(
    val triggerCode: String,
    val payload: Map<String, Any?>,
)

@JsonClass(generateAdapter = true)
data class StepTraceDto(
    val serviceCode: String,
    val handlerKey: String,
    val stepOrder: Int,
    val status: String,
    val durationMs: Int,
    val attempts: Int,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class TriggerResultPayloadDto(
    val orderId: String? = null,
    val tokenCode: String? = null,
    val topupAmountPaise: Int? = null,
    val vendorReferralBonusAwardedPaise: Int? = null,
    val alertId: String? = null,
    val alertMessage: String? = null,
)

@JsonClass(generateAdapter = true)
data class TriggerExecuteResponseDto(
    val execId: String? = null,
    val status: String? = null,
    val totalMs: Int? = null,
    val traces: List<StepTraceDto> = emptyList(),
    val result: TriggerResultPayloadDto? = null,
    val idempotentReplay: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class OrderDto(
    val id: String,
    @Json(name = "vendor_id") val vendorId: String,
    @Json(name = "vendor_name") val vendorName: String = "",
    @Json(name = "vendor_address") val vendorAddress: String = "",
    @Json(name = "token_code") val tokenCode: String,
    val status: String,
    @Json(name = "order_mode") val orderMode: String = "PREORDER",
    @Json(name = "payment_method") val paymentMethod: String = "CHAH_WALLET",
    @Json(name = "gross_paise") val grossPaise: Int = 0,
    @Json(name = "instant_discount_paise") val instantDiscountPaise: Int = 0,
    @Json(name = "chahcoins_earned") val chahCoinsEarned: Int = 0,
    @Json(name = "commission_slab_bps") val commissionSlabBps: Int = 800,
    @Json(name = "vendor_net_payable_paise") val vendorNetPayablePaise: Int = 0,
    @Json(name = "receipt_emailed") val receiptEmailed: Int = 0,
    @Json(name = "customer_name") val customerName: String = "",
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OrdersMeResponseDto(
    val orders: List<OrderDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class WalletDto(
    @Json(name = "balance_paise") val balancePaise: Int = 0,
    @Json(name = "chahcoins_balance") val chahCoinsBalance: Int = 0,
    @Json(name = "streak_count") val streakCount: Int = 0,
    @Json(name = "corporate_allowance_paise") val corporateAllowancePaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class WalletLedgerDto(
    val id: String,
    @Json(name = "entry_type") val entryType: String,
    @Json(name = "delta_paise") val deltaPaise: Int,
    @Json(name = "delta_chahcoins") val deltaChahCoins: Int = 0,
    val description: String = "",
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class WalletMeResponseDto(
    val wallet: WalletDto = WalletDto(),
    val ledger: List<WalletLedgerDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class LeaderboardCustomerDto(
    @Json(name = "user_id") val userId: String,
    @Json(name = "display_name") val displayName: String,
    @Json(name = "verified_orders") val verifiedOrders: Int = 0,
    @Json(name = "streak_days") val streakDays: Int = 0,
    val points: Int = 0,
)

@JsonClass(generateAdapter = true)
data class LeaderboardVendorDto(
    @Json(name = "vendor_id") val vendorId: String,
    @Json(name = "vendor_name") val vendorName: String,
    @Json(name = "verified_orders") val verifiedOrders: Int = 0,
    @Json(name = "hygiene_score") val hygieneScore: Int = 90,
    @Json(name = "freshness_sla_pct") val freshnessSlaPct: Int = 96,
    val score: Int = 0,
)

@JsonClass(generateAdapter = true)
data class LeaderboardResponseDto(
    val monthKey: String = "",
    val zoneId: String = "",
    val topCustomers: List<LeaderboardCustomerDto> = emptyList(),
    val topVendors: List<LeaderboardVendorDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class TodaySettlementDto(
    @Json(name = "gross_paise") val grossPaise: Int = 0,
    @Json(name = "commission_paise") val commissionPaise: Int = 0,
    @Json(name = "gst_paise") val gstPaise: Int = 0,
    @Json(name = "bonus_paise") val bonusPaise: Int = 0,
    @Json(name = "net_payable_paise") val netPayablePaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class PayoutBatchDto(
    @Json(name = "batch_id") val batchId: String,
    @Json(name = "settlement_date") val settlementDate: String,
    @Json(name = "order_count") val orderCount: Int = 0,
    @Json(name = "total_gross_paise") val totalGrossPaise: Int = 0,
    @Json(name = "total_commission_paise") val totalCommissionPaise: Int = 0,
    @Json(name = "total_gst_paise") val totalGstPaise: Int = 0,
    @Json(name = "total_bonus_paise") val totalBonusPaise: Int = 0,
    @Json(name = "net_payout_paise") val netPayoutPaise: Int = 0,
    @Json(name = "payout_vpa") val payoutVpa: String = "",
    @Json(name = "utr_number") val utrNumber: String? = null,
    val status: String = "SETTLED",
)

@JsonClass(generateAdapter = true)
data class VendorDashboardResponseDto(
    val vendor: VendorDto,
    val queue: List<OrderDto> = emptyList(),
    val menuItems: List<MenuItemDto> = emptyList(),
    val todaySettlement: TodaySettlementDto? = null,
    val payoutBatches: List<PayoutBatchDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UpdateOrderStatusRequestDto(
    val status: String,
    val tokenCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateStockRequestDto(
    val delta: Int? = null,
    val setQty: Int? = null,
)

@JsonClass(generateAdapter = true)
data class CreateVendorProfileRequestDto(
    val name: String,
    val specialty: String,
    val address: String,
    val zoneId: String,
    val payoutVpa: String,
)

@JsonClass(generateAdapter = true)
data class CreateVendorProfileResponseDto(
    val vendorId: String,
    val zoneId: String,
    val name: String,
)

@JsonClass(generateAdapter = true)
data class CreateMenuItemRequestDto(
    val name: String,
    val category: String,
    val description: String,
    val pricePaise: Int,
    val stockQty: Int,
    val isCombo: Boolean = false,
    val comboSavingsPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class CreateMenuItemResponseDto(
    val itemId: String,
    val vendorId: String,
    val name: String,
    val pricePaise: Int,
    val stockQty: Int,
)

@JsonClass(generateAdapter = true)
data class TriggerMasterDto(
    @Json(name = "trigger_code") val triggerCode: String,
    val name: String,
    val description: String = "",
    @Json(name = "is_active") val isActive: Int = 1,
    @Json(name = "rollback_strategy") val rollbackStrategy: String = "SAGA_REVERSE",
)

@JsonClass(generateAdapter = true)
data class PipelineStepDto(
    val id: String,
    @Json(name = "trigger_code") val triggerCode: String,
    @Json(name = "service_code") val serviceCode: String,
    @Json(name = "handler_key") val handlerKey: String,
    val description: String = "",
    @Json(name = "step_order") val stepOrder: Int,
    @Json(name = "is_enabled") val isEnabled: Int = 1,
    @Json(name = "timeout_ms") val timeoutMs: Int = 4000,
    @Json(name = "max_retries") val maxRetries: Int = 1,
    @Json(name = "is_critical") val isCritical: Int = 1,
    @Json(name = "supports_rollback") val supportsRollback: Int = 0,
    @Json(name = "config_json") val configJson: String = "{}",
)

@JsonClass(generateAdapter = true)
data class OpsPipelinesResponseDto(
    val triggers: List<TriggerMasterDto> = emptyList(),
    val steps: List<PipelineStepDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class PipelineStepPatchItemDto(
    val id: String,
    val stepOrder: Int,
    val isEnabled: Boolean,
    val configJson: String? = null,
)

@JsonClass(generateAdapter = true)
data class PipelinePatchRequestDto(
    val steps: List<PipelineStepPatchItemDto>,
)

@JsonClass(generateAdapter = true)
data class PlatformRuleDto(
    @Json(name = "rule_key") val ruleKey: String,
    @Json(name = "rule_value_json") val ruleValueJson: String,
    val description: String = "",
)

@JsonClass(generateAdapter = true)
data class OpsRulesResponseDto(
    val rules: List<PlatformRuleDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RulePatchItemDto(
    val ruleKey: String,
    val ruleValueJson: String,
)

@JsonClass(generateAdapter = true)
data class OpsRulesPatchRequestDto(
    val updates: List<RulePatchItemDto>,
)

@JsonClass(generateAdapter = true)
data class ExecutionLogRowDto(
    @Json(name = "exec_id") val execId: String,
    @Json(name = "trigger_code") val triggerCode: String,
    val status: String,
    @Json(name = "step_traces_json") val stepTracesJson: String = "[]",
    @Json(name = "total_ms") val totalMs: Int = 0,
    @Json(name = "error_message") val errorMessage: String? = null,
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OpsTracesResponseDto(
    val traces: List<ExecutionLogRowDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BypassAlertDto(
    val id: String,
    val name: String,
    @Json(name = "zone_id") val zoneId: String = "",
    @Json(name = "bypass_risk_score") val bypassRiskScore: Int = 0,
    @Json(name = "bypass_flag_status") val bypassFlagStatus: String = "CLEAN",
    @Json(name = "daily_order_count") val dailyOrderCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class OpsBypassResponseDto(
    val vendors: List<BypassAlertDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SupportChatRequestDto(
    val message: String,
    val activeOrderId: String? = null,
)

@JsonClass(generateAdapter = true)
data class SupportChatResponseDto(
    val reply: String,
    val model: String = "",
    val timestamp: Long = 0L,
)
