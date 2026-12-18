package com.chahsamosa.data.remote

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
    val email: String = "",
    val phone: String = "",
    val roles: List<String> = emptyList(),
    val emailVerified: Boolean = false,
    val phoneVerified: Boolean = false,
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
data class MobileOtpAuthRequestDto(
    val phone: String,
    val role: String,
    val phoneVerificationToken: String,
    val fullName: String? = null,
    val deviceName: String,
    val previousSessionId: String? = null,
)

@JsonClass(generateAdapter = true)
data class GoogleAuthRequestDto(
    val idToken: String,
    val role: String,
    val deviceName: String,
    val previousSessionId: String? = null,
    val confirmCreate: Boolean = false,
    val fullName: String? = null,
)

@JsonClass(generateAdapter = true)
data class GoogleAuthResponseDto(
    val requiresSignupConfirmation: Boolean = false,
    val suggestedName: String? = null,
    val email: String? = null,
    val role: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Int? = null,
    val sessionId: String? = null,
    val user: AuthUserDto? = null,
)

@JsonClass(generateAdapter = true)
data class OtpSendRequestDto(
    val channel: String,
    val target: String,
    val role: String? = null,
    val purpose: String = "AUTH",
)

@JsonClass(generateAdapter = true)
data class OtpSendResponseDto(
    val sent: Boolean = false,
    val channel: String = "PHONE",
    val isExistingUser: Boolean = false,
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
data class VerifyContactRequestDto(
    val channel: String,
    val target: String,
    val verificationToken: String,
)

@JsonClass(generateAdapter = true)
data class VerifyContactResponseDto(
    val updated: Boolean = false,
    val user: AuthUserDto,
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
data class PincodeValidationResponseDto(
    val valid: Boolean = true,
    val pincode: String = "",
    val zoneId: String = "",
    val zoneName: String = "",
    val localityName: String = "",
    val district: String = "",
    val source: String = "",
    val existingTapriCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class PincodeMicroDivisionDto(
    val pincode: String,
    @Json(name = "zone_id") val zoneId: String = "",
    @Json(name = "locality_name") val localityName: String = "",
    @Json(name = "tapri_count") val tapriCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class VendorDto(
    val id: String,
    @Json(name = "zone_id") val zoneId: String = "",
    val pincode: String = "",
    @Json(name = "locality_name") val localityName: String = "",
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
    @Json(name = "auto_stock_count") val autoStockCount: Int = 0,
    @Json(name = "combo_count") val comboCount: Int = 0,
    @Json(name = "daily_order_count") val dailyOrderCount: Int = 0,
    @Json(name = "free_cup_credits") val freeCupCredits: Int = 0,
    @Json(name = "monthly_cup_milestone_target") val monthlyCupTarget: Int = 250,
    @Json(name = "bypass_flag_status") val bypassFlagStatus: String = "CLEAN",
    @Json(name = "payout_vpa") val payoutVpa: String = "",
    @Json(name = "kyc_status") val kycStatus: String = "NOT_SUBMITTED",
    @Json(name = "razorpay_account_id") val razorpayAccountId: String? = null,
    @Json(name = "banner_updated_at") val bannerUpdatedAt: Long = 0L,
    @Json(name = "rating_count") val ratingCount: Int = 0,
    @Json(name = "is_pure_veg") val isPureVeg: Int? = null,
    @Json(name = "accepts_preorders") val acceptsPreorders: Int = 1,
    @Json(name = "avg_freshness_score") val avgFreshnessScore: Double = 85.0,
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
    val pincodes: List<PincodeMicroDivisionDto> = emptyList(),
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
    @Json(name = "default_daily_qty") val defaultDailyQty: Int = 25,
    @Json(name = "is_available_today") val isAvailableToday: Int = 1,
    @Json(name = "is_auto_stock") val isAutoStock: Int = 0,
)

@JsonClass(generateAdapter = true)
data class FoodSearchItemDto(
    @Json(name = "item_id") val itemId: String,
    @Json(name = "vendor_id") val vendorId: String,
    @Json(name = "item_name") val itemName: String,
    val category: String = "",
    @Json(name = "price_paise") val pricePaise: Int = 0,
    @Json(name = "stock_qty") val stockQty: Int = 0,
    @Json(name = "is_auto_stock") val isAutoStock: Int = 0,
    @Json(name = "is_combo") val isCombo: Int = 0,
    @Json(name = "vendor_name") val vendorName: String = "",
    @Json(name = "vendor_address") val vendorAddress: String = "",
    val pincode: String = "",
    @Json(name = "locality_name") val localityName: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    @Json(name = "is_open") val isOpen: Int = 1,
    @Json(name = "is_pure_veg") val isPureVeg: Int? = null,
    @Json(name = "accepts_preorders") val acceptsPreorders: Int = 1,
    val rating: Double = 4.5,
    @Json(name = "hygiene_score") val hygieneScore: Int = 90,
)

@JsonClass(generateAdapter = true)
data class FoodSearchResponseDto(
    val query: String = "",
    val results: List<FoodSearchItemDto> = emptyList(),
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
    val purpose: String = "ORDER",
    val vendorId: String? = null,
    val checkoutPayload: Map<String, Any>? = null,
)

@JsonClass(generateAdapter = true)
data class RazorpayOrderResponseDto(
    val razorpayOrderId: String,
    val amountPaise: Int,
    val currency: String,
    val keyId: String,
    val routeSplitAttached: Boolean = false,
    val paymentProvider: String = "RAZORPAY_UPI_INTENT",
    val upiIntentUri: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpiVerifyStatusRequestDto(
    val gatewayOrderId: String,
)

@JsonClass(generateAdapter = true)
data class UpiVerifyStatusResponseDto(
    val paid: Boolean = false,
    val status: String = "PENDING",
    val paymentId: String? = null,
    val orderId: String? = null,
)

@JsonClass(generateAdapter = true)
data class EmailReceiptResponseDto(
    val emailed: Boolean = false,
    val provider: String = "NONE",
    val email: String = "",
)

@JsonClass(generateAdapter = true)
data class ReferralRewardDto(
    val id: String = "",
    @Json(name = "referrer_role") val referrerRole: String = "CUSTOMER",
    @Json(name = "referee_name") val refereeName: String = "ChahSamosa User",
    @Json(name = "order_gross_paise") val orderGrossPaise: Int = 0,
    @Json(name = "commission_rebated_paise") val commissionRebatedPaise: Int = 0,
    @Json(name = "gst_rebated_paise") val gstRebatedPaise: Int = 0,
    @Json(name = "cashback_paise") val cashbackPaise: Int = 0,
    @Json(name = "coins_awarded") val coinsAwarded: Int = 0,
    val status: String = "CREDITED",
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class ReferralOverviewResponseDto(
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
    val recentRewards: List<ReferralRewardDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ApplyReferralRequestDto(
    val code: String,
)

@JsonClass(generateAdapter = true)
data class ApplyReferralResponseDto(
    val appliedCode: String = "",
    val referrerName: String = "",
    val referrerRole: String = "CUSTOMER",
    val minOrderPaise: Int = 10000,
    val expiresAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class ChahPassActivateRequestDto(
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String,
)

@JsonClass(generateAdapter = true)
data class ChahPassActivateResponseDto(
    val activated: Boolean = false,
    val chahPassExpiresAt: Long = 0L,
    val bonusChahCoins: Int = 25,
)

@JsonClass(generateAdapter = true)
data class OrderCancelResponseDto(
    val cancelled: Boolean = false,
    val orderId: String = "",
    val refundId: String? = null,
    val restoredChahCoins: Int = 0,
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class OrderRateRequestDto(
    val foodRating: Int,
    val hygieneScore: Int,
    val freshnessScore: Int = 90,
    val reviewNote: String? = null,
)

@JsonClass(generateAdapter = true)
data class OrderRateResponseDto(
    val rated: Boolean = true,
    val orderId: String = "",
    val vendorId: String = "",
    val foodRating: Int = 5,
    val hygieneScore: Int = 90,
    val freshnessScore: Int = 90,
    val vendorAvgRating: Double = 5.0,
    val vendorAvgHygiene: Int = 90,
    val vendorAvgFreshness: Int = 90,
    val vendorRatingCount: Int = 1,
)

@JsonClass(generateAdapter = true)
data class DeleteAccountResponseDto(
    val deleted: Boolean = false,
    val message: String = "",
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
data class OrderItemLineDto(
    @Json(name = "menu_item_id") val menuItemId: String = "",
    @Json(name = "item_name") val itemName: String = "",
    val qty: Int = 1,
    @Json(name = "unit_price_paise") val unitPricePaise: Int = 0,
    @Json(name = "line_total_paise") val lineTotalPaise: Int = 0,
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
    @Json(name = "vendor_lat") val vendorLat: Double = 0.0,
    @Json(name = "vendor_lng") val vendorLng: Double = 0.0,
    @Json(name = "chahcoins_redeemed") val chahCoinsRedeemed: Int = 0,
    @Json(name = "refund_id") val refundId: String? = null,
    @Json(name = "food_rating") val foodRating: Int? = null,
    @Json(name = "hygiene_rating") val hygieneRating: Int? = null,
    @Json(name = "freshness_rating") val freshnessRating: Int? = null,
    @Json(name = "rated_at") val ratedAt: Long? = null,
    @Json(name = "pickup_slot_minutes") val pickupSlotMinutes: Int = 0,
    @Json(name = "cancel_reason") val cancelReason: String? = null,
    @Json(name = "vendor_prep_minutes") val vendorPrepMinutes: Int? = null,
    @Json(name = "vendor_note") val vendorNote: String? = null,
    val items: List<OrderItemLineDto> = emptyList(),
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
    @Json(name = "chahpass_expires_at") val chahPassExpiresAt: Long = 0L,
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
data class VendorKycDto(
    @Json(name = "vendor_id") val vendorId: String = "",
    @Json(name = "legal_name") val legalName: String = "",
    @Json(name = "pan_masked") val panMasked: String? = null,
    @Json(name = "pan_verified") val panVerified: Int = 0,
    @Json(name = "pan_holder_name") val panHolderName: String? = null,
    @Json(name = "aadhaar_masked") val aadhaarMasked: String? = null,
    @Json(name = "aadhaar_verified") val aadhaarVerified: Int = 0,
    @Json(name = "bank_account_last4") val bankAccountLast4: String? = null,
    @Json(name = "bank_ifsc") val bankIfsc: String? = null,
    @Json(name = "payout_vpa") val payoutVpa: String = "",
    @Json(name = "fssai_number") val fssaiNumber: String? = null,
    @Json(name = "kyc_status") val kycStatus: String = "NOT_SUBMITTED",
)

@JsonClass(generateAdapter = true)
data class VendorMonthlyCupProgressDto(
    val monthKey: String = "",
    val servedOrders: Int = 0,
    val ordersTarget: Int = 500,
    val highValueOrders: Int = 0,
    val highValueTarget: Int = 100,
    val highValueMinPaise: Int = 10000,
    val milestoneAwarded: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class VendorDashboardResponseDto(
    val vendor: VendorDto,
    val queue: List<OrderDto> = emptyList(),
    val menuItems: List<MenuItemDto> = emptyList(),
    val todaySettlement: TodaySettlementDto? = null,
    val pendingHoldPaise: Int = 0,
    val payoutBatches: List<PayoutBatchDto> = emptyList(),
    val monthlyCupProgress: VendorMonthlyCupProgressDto? = null,
    val referralCode: String = "",
    val kyc: VendorKycDto? = null,
    val activeFreshBatches: List<FreshBatchDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UpdateOrderStatusRequestDto(
    val status: String? = null,
    val tokenCode: String? = null,
    val vendorPrepMinutes: Int? = null,
    val vendorNote: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateStockRequestDto(
    val delta: Int? = null,
    val setQty: Int? = null,
    val isAutoStock: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class CreateVendorProfileRequestDto(
    val name: String,
    val specialty: String,
    val address: String,
    val zoneId: String,
    val pincode: String,
    val lat: Double,
    val lng: Double,
    val payoutVpa: String,
    val isPureVeg: Boolean,
    val acceptsPreorders: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class UpdateVendorProfileRequestDto(
    val name: String,
    val specialty: String,
    val address: String,
    val zoneId: String,
    val pincode: String,
    val lat: Double,
    val lng: Double,
    val payoutVpa: String,
    val isOpen: Boolean,
    val isPureVeg: Boolean? = null,
    val acceptsPreorders: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class CreateVendorProfileResponseDto(
    val vendorId: String,
    val zoneId: String,
    val pincode: String = "",
    val localityName: String = "",
    val name: String,
)

@JsonClass(generateAdapter = true)
data class CreateMenuItemRequestDto(
    val name: String,
    val category: String,
    val description: String,
    val pricePaise: Int,
    val stockQty: Int,
    val defaultDailyQty: Int? = null,
    val isAvailableToday: Boolean = true,
    val isAutoStock: Boolean = false,
    val isCombo: Boolean = false,
    val comboSavingsPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class UpdateMenuItemRequestDto(
    val name: String,
    val category: String,
    val description: String,
    val pricePaise: Int,
    val stockQty: Int,
    val defaultDailyQty: Int? = null,
    val isAvailableToday: Boolean = true,
    val isAutoStock: Boolean = false,
    val isCombo: Boolean = false,
    val comboSavingsPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class VendorStatusPatchRequestDto(
    val isOpen: Boolean? = null,
    val acceptsPreorders: Boolean? = null,
    val isPureVeg: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class VendorStatusPatchResponseDto(
    val updated: Boolean = true,
    val vendorId: String = "",
    val isOpen: Boolean = true,
    val acceptsPreorders: Boolean = true,
    val isPureVeg: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class VendorBannerUploadRequestDto(
    val mimeType: String,
    val imageBase64: String,
)

@JsonClass(generateAdapter = true)
data class VendorBannerUploadResponseDto(
    val uploaded: Boolean = true,
    val vendorId: String = "",
    val bannerUpdatedAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DailyMenuToggleRequestDto(
    val mode: String, // OPEN_ALL, CLOSE_ALL, TOGGLE_ITEM
    val itemId: String? = null,
    val isAvailableToday: Boolean? = null,
    val resetStockToDefault: Boolean = false,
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
data class VendorKycResponseDto(
    val kyc: VendorKycDto,
)

@JsonClass(generateAdapter = true)
data class KycPanVerifyRequestDto(
    val pan: String,
    val legalName: String,
)

@JsonClass(generateAdapter = true)
data class KycPanVerifyResponseDto(
    val panVerified: Boolean = false,
    val panMasked: String = "",
    val panHolderName: String = "",
    val kycStatus: String = "PARTIAL",
)

@JsonClass(generateAdapter = true)
data class KycAadhaarOtpRequestDto(
    val aadhaarNumber: String,
)

@JsonClass(generateAdapter = true)
data class KycAadhaarOtpResponseDto(
    val otpSent: Boolean = false,
    val aadhaarMasked: String = "",
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class KycAadhaarVerifyRequestDto(
    val otp: String,
)

@JsonClass(generateAdapter = true)
data class KycAadhaarVerifyResponseDto(
    val aadhaarVerified: Boolean = false,
    val aadhaarMasked: String = "",
    val verifiedName: String = "",
    val kycStatus: String = "PARTIAL",
)

@JsonClass(generateAdapter = true)
data class KycPayoutPatchRequestDto(
    val payoutVpa: String,
    val bankIfsc: String? = null,
    val bankAccountNumber: String? = null,
    val fssaiNumber: String? = null,
    val razorpayAccountId: String? = null,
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
    @Json(name = "execution_state") val executionState: String? = null,
    val severity: String? = null,
    @Json(name = "entity_lock_key") val entityLockKey: String? = null,
    @Json(name = "retry_count") val retryCount: Int = 0,
    @Json(name = "max_retries") val maxRetries: Int = 3,
    @Json(name = "can_replay") val canReplay: Int = 0,
    @Json(name = "step_traces_json") val stepTracesJson: String = "[]",
    @Json(name = "total_ms") val totalMs: Int = 0,
    @Json(name = "error_message") val errorMessage: String? = null,
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OpsTracesSummary24hDto(
    val criticalCount: Int = 0,
    val warningCount: Int = 0,
    val infoCount: Int = 0,
    val queuedCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class OpsTracesResponseDto(
    val filter: String = "PROBLEMS",
    val summary24h: OpsTracesSummary24hDto? = null,
    val traces: List<ExecutionLogRowDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class TriggerStatusPatchRequestDto(
    val isActive: Boolean,
)

@JsonClass(generateAdapter = true)
data class OpsManualTriggerRunRequestDto(
    val payload: Map<String, Any?> = emptyMap(),
    val allowDeferredRetry: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class OpsManualTriggerRunResponseDto(
    val execId: String = "",
    val status: String = "",
    val executionState: String = "",
    val severity: String = "INFO",
    val totalMs: Int = 0,
)

@JsonClass(generateAdapter = true)
data class OpsEodRunLogDto(
    @Json(name = "run_id") val runId: String,
    @Json(name = "settlement_date") val settlementDate: String = "",
    @Json(name = "trigger_mode") val triggerMode: String = "CRON",
    @Json(name = "triggered_by") val triggeredBy: String = "",
    val status: String = "SUCCESS",
    @Json(name = "settled_count") val settledCount: Int = 0,
    @Json(name = "skipped_kyc_count") val skippedKycCount: Int = 0,
    @Json(name = "skipped_no_route_count") val skippedNoRouteCount: Int = 0,
    @Json(name = "failed_api_count") val failedApiCount: Int = 0,
    @Json(name = "total_settled_paise") val totalSettledPaise: Int = 0,
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OpsEodBatchDto(
    @Json(name = "batch_id") val batchId: String,
    @Json(name = "vendor_id") val vendorId: String = "",
    @Json(name = "vendor_name") val vendorName: String? = null,
    @Json(name = "settlement_date") val settlementDate: String = "",
    @Json(name = "order_count") val orderCount: Int = 0,
    @Json(name = "net_payout_paise") val netPayoutPaise: Int = 0,
    @Json(name = "payout_vpa") val payoutVpa: String = "",
    @Json(name = "utr_number") val utrNumber: String? = null,
    @Json(name = "route_transfer_id") val routeTransferId: String? = null,
    val status: String = "SETTLED",
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OpsPendingEodVendorDto(
    @Json(name = "vendor_id") val vendorId: String,
    @Json(name = "vendor_name") val vendorName: String = "",
    @Json(name = "kyc_status") val kycStatus: String = "NOT_SUBMITTED",
    @Json(name = "payout_vpa") val payoutVpa: String = "",
    @Json(name = "razorpay_account_id") val razorpayAccountId: String? = null,
    @Json(name = "order_count") val orderCount: Int = 0,
    @Json(name = "pending_net_paise") val pendingNetPaise: Int = 0,
    @Json(name = "oldest_date") val oldestDate: String = "",
    @Json(name = "latest_date") val latestDate: String = "",
    val blocker: String = "",
)

@JsonClass(generateAdapter = true)
data class OpsVendorDirectoryDto(
    val id: String,
    val name: String = "",
    val pincode: String = "",
    @Json(name = "kyc_status") val kycStatus: String = "NOT_SUBMITTED",
    @Json(name = "payout_vpa") val payoutVpa: String = "",
    @Json(name = "razorpay_account_id") val razorpayAccountId: String? = null,
    @Json(name = "is_open") val isOpen: Int = 1,
    @Json(name = "daily_order_count") val dailyOrderCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class OpsAuditLogDto(
    val id: String,
    @Json(name = "admin_name") val adminName: String = "Ops Admin",
    @Json(name = "action_type") val actionType: String = "",
    @Json(name = "target_id") val targetId: String = "",
    val severity: String = "INFO",
    val summary: String = "",
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OpsProfitLossSummaryDto(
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

@JsonClass(generateAdapter = true)
data class OpsOrderProfitRowDto(
    val id: String = "",
    @Json(name = "order_id") val orderId: String = "",
    @Json(name = "token_code") val tokenCode: String = "",
    @Json(name = "vendor_name") val vendorName: String = "",
    val status: String = "",
    @Json(name = "payment_status") val paymentStatus: String = "PAID",
    @Json(name = "customer_paid_paise") val customerPaidPaise: Int = 0,
    @Json(name = "gross_paise") val grossPaise: Int = 0,
    @Json(name = "instant_promo_paise") val instantPromoPaise: Int = 0,
    @Json(name = "chahcoins_discount_paise") val chahCoinsDiscountPaise: Int = 0,
    @Json(name = "commission_slab_bps") val commissionSlabBps: Int = 0,
    @Json(name = "commission_paise") val commissionPaise: Int = 0,
    @Json(name = "gst_on_commission_paise") val gstOnCommissionPaise: Int = 0,
    @Json(name = "vendor_net_payable_paise") val vendorNetPayablePaise: Int = 0,
    @Json(name = "reward_pool_paise") val rewardPoolPaise: Int = 0,
    @Json(name = "gateway_fee_paise") val gatewayFeePaise: Int = 0,
    @Json(name = "referral_cost_paise") val referralCostPaise: Int = 0,
    @Json(name = "platform_net_profit_paise") val platformNetProfitPaise: Int = 0,
    @Json(name = "cancel_reason") val cancelReason: String? = null,
    @Json(name = "created_at") val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OpsEodDashboardResponseDto(
    val todayIst: String = "",
    val runs: List<OpsEodRunLogDto> = emptyList(),
    val batches: List<OpsEodBatchDto> = emptyList(),
    val pendingVendors: List<OpsPendingEodVendorDto> = emptyList(),
    val vendors: List<OpsVendorDirectoryDto> = emptyList(),
    val auditLogs: List<OpsAuditLogDto> = emptyList(),
    val profitLossSummary: OpsProfitLossSummaryDto? = null,
    val orderProfitLedger: List<OpsOrderProfitRowDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OpsEodRunRequestDto(
    val vendorId: String? = null,
)

@JsonClass(generateAdapter = true)
data class OpsEodRunSummaryDto(
    val runId: String = "",
    val status: String = "",
    val settledCount: Int = 0,
    val skippedKycCount: Int = 0,
    val skippedNoRouteCount: Int = 0,
    val failedApiCount: Int = 0,
    val totalSettledPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class OpsEodRunResponseDto(
    val execId: String = "",
    val summary: OpsEodRunSummaryDto? = null,
)

@JsonClass(generateAdapter = true)
data class OpsManualSettleRequestDto(
    val vendorId: String,
    val utrNumber: String,
    val paymentMode: String = "UPI",
)

@JsonClass(generateAdapter = true)
data class OpsManualSettleResponseDto(
    val settled: Boolean = false,
    val batchId: String = "",
    val vendorName: String = "",
    val netPayoutPaise: Int = 0,
    val utrNumber: String = "",
)

@JsonClass(generateAdapter = true)
data class OpsVendorRoutePatchRequestDto(
    val razorpayAccountId: String? = null,
    val kycStatus: String? = null,
)

@JsonClass(generateAdapter = true)
data class VendorHistoryItemLineDto(
    val itemName: String = "",
    val qty: Int = 1,
    val unitPricePaise: Int = 0,
    val lineTotalPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class VendorHistoryOrderDto(
    val id: String,
    @Json(name = "token_code") val tokenCode: String = "",
    val status: String = "NEW",
    @Json(name = "payment_status") val paymentStatus: String = "PAID",
    @Json(name = "order_mode") val orderMode: String = "PREORDER",
    @Json(name = "customer_name") val customerName: String = "",
    @Json(name = "gross_paise") val grossPaise: Int = 0,
    @Json(name = "instant_discount_paise") val instantDiscountPaise: Int = 0,
    @Json(name = "commission_paise") val commissionPaise: Int = 0,
    @Json(name = "gst_on_commission_paise") val gstPaise: Int = 0,
    @Json(name = "vendor_net_payable_paise") val vendorNetPayablePaise: Int = 0,
    @Json(name = "settlement_date") val settlementDate: String = "",
    @Json(name = "created_at") val createdAt: Long = 0L,
    val items: List<VendorHistoryItemLineDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class VendorDaySummaryDto(
    val orderCount: Int = 0,
    val servedCount: Int = 0,
    val cancelledCount: Int = 0,
    val grossPaise: Int = 0,
    val netPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class VendorDailyIncomeRowDto(
    @Json(name = "settlement_date") val settlementDate: String = "",
    @Json(name = "order_count") val orderCount: Int = 0,
    @Json(name = "gross_paise") val grossPaise: Int = 0,
    @Json(name = "fees_paise") val feesPaise: Int = 0,
    @Json(name = "net_paise") val netPaise: Int = 0,
    @Json(name = "settled_paise") val settledPaise: Int = 0,
    @Json(name = "pending_paise") val pendingPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class VendorLifetimeIncomeDto(
    val totalOrders: Int = 0,
    val totalGrossPaise: Int = 0,
    val totalNetPaise: Int = 0,
    val totalSettledPaise: Int = 0,
    val totalPendingPaise: Int = 0,
)

@JsonClass(generateAdapter = true)
data class VendorHistoryResponseDto(
    val selectedDate: String = "",
    val todayIst: String = "",
    val daySummary: VendorDaySummaryDto? = null,
    val orders: List<VendorHistoryOrderDto> = emptyList(),
    val monthlyDailyIncome: List<VendorDailyIncomeRowDto> = emptyList(),
    val lifetimeIncome: VendorLifetimeIncomeDto? = null,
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
    val zoneId: String? = null,
)

@JsonClass(generateAdapter = true)
data class SupportChatResponseDto(
    val reply: String,
    val model: String = "",
    val timestamp: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class PushTokenRegisterRequestDto(
    val fcmToken: String,
    val role: String,
    val platform: String = "ANDROID",
    val zoneId: String? = null,
)

@JsonClass(generateAdapter = true)
data class PushStatusRoleDto(
    val role: String = "",
    val cnt: Int = 0,
    @Json(name = "last_updated_at") val lastUpdatedAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class PushStatusResponseDto(
    val serverFcmConfigured: Boolean = false,
    val serverFcmProjectId: String? = null,
    val serverFcmReason: String = "",
    val registeredTokensByRole: List<PushStatusRoleDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class TestPushRequestDto(
    val role: String,
)

@JsonClass(generateAdapter = true)
data class TestPushResponseDto(
    val delivered: Boolean = false,
    val sent: Int = 0,
    val tokenCount: Int = 0,
)
