package com.chahsamosa.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ChahApiService {

    @GET("api/v1/bootstrap")
    suspend fun getBootstrap(
        @Header("If-None-Match") ifNoneMatch: String? = null,
    ): Response<ResponseBody>

    @POST("api/v1/auth/otp/send")
    suspend fun sendOtp(@Body body: OtpSendRequestDto): Response<OtpSendResponseDto>

    @POST("api/v1/auth/otp/verify")
    suspend fun verifyOtp(@Body body: OtpVerifyRequestDto): Response<OtpVerifyResponseDto>

    @POST("api/v1/auth/otp/login")
    suspend fun signInWithMobileOtp(@Body body: MobileOtpAuthRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/google")
    suspend fun signInWithGoogle(@Body body: GoogleAuthRequestDto): Response<GoogleAuthResponseDto>

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/logout")
    suspend fun logout(): Response<ResponseBody>

    @GET("api/v1/auth/me")
    suspend fun getMe(): Response<AuthUserDto>

    @DELETE("api/v1/auth/me")
    suspend fun deleteMyAccount(): Response<DeleteAccountResponseDto>

    @POST("api/v1/auth/me/verify-contact")
    suspend fun verifyAccountContact(@Body body: VerifyContactRequestDto): Response<VerifyContactResponseDto>

    @GET("api/v1/auth/sessions")
    suspend fun getSessions(): Response<SessionsResponseDto>

    @DELETE("api/v1/auth/sessions/{sid}")
    suspend fun revokeSession(@Path("sid") sid: String): Response<ResponseBody>

    @GET("api/v1/pincodes/validate")
    suspend fun validatePincode(
        @Query("pincode") pincode: String,
        @Query("zoneId") zoneId: String,
    ): Response<PincodeValidationResponseDto>

    @GET("api/v1/zones/{zoneId}/vendors")
    suspend fun getZoneVendors(
        @Path("zoneId") zoneId: String,
        @Query("pincode") pincode: String? = null,
        @Query("fresh") fresh: Int? = null,
    ): Response<ZoneVendorsResponseDto>

    @GET("api/v1/zones/{zoneId}/search-items")
    suspend fun searchZoneItems(
        @Path("zoneId") zoneId: String,
        @Query("q") query: String,
        @Query("pureVeg") pureVeg: String? = null,
    ): Response<FoodSearchResponseDto>

    @GET("api/v1/vendors/{vendorId}/menu")
    suspend fun getVendorMenu(
        @Path("vendorId") vendorId: String,
        @Query("fresh") fresh: Int? = null,
    ): Response<VendorMenuResponseDto>

    @POST("api/v1/vendors/{vendorId}/engagement")
    suspend fun recordEngagement(
        @Path("vendorId") vendorId: String,
        @Body body: EngagementRequestDto,
    ): Response<ResponseBody>

    @POST("api/v1/payments/razorpay/order")
    suspend fun createRazorpayOrder(
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: RazorpayOrderRequestDto,
    ): Response<RazorpayOrderResponseDto>

    @POST("api/v1/payments/upi/verify-status")
    suspend fun verifyUpiPaymentStatus(
        @Body body: UpiVerifyStatusRequestDto,
    ): Response<UpiVerifyStatusResponseDto>

    @POST("api/v1/chahpass/activate")
    suspend fun activateChahPass(
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: ChahPassActivateRequestDto,
    ): Response<ChahPassActivateResponseDto>

    @POST("api/v1/orders/{orderId}/cancel")
    suspend fun cancelOrder(@Path("orderId") orderId: String): Response<OrderCancelResponseDto>

    @POST("api/v1/orders/{orderId}/email-receipt")
    suspend fun emailOrderReceipt(@Path("orderId") orderId: String): Response<EmailReceiptResponseDto>

    @POST("api/v1/orders/{orderId}/rate")
    suspend fun rateOrder(
        @Path("orderId") orderId: String,
        @Body body: OrderRateRequestDto,
    ): Response<OrderRateResponseDto>

    @POST("api/v1/triggers/execute")
    suspend fun executeTrigger(
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: TriggerExecuteRequestDto,
    ): Response<TriggerExecuteResponseDto>

    @GET("api/v1/orders/me")
    suspend fun getMyOrders(): Response<OrdersMeResponseDto>

    @GET("api/v1/wallet/me")
    suspend fun getMyWallet(): Response<WalletMeResponseDto>

    @GET("api/v1/referrals/me")
    suspend fun getMyReferrals(): Response<ReferralOverviewResponseDto>

    @POST("api/v1/referrals/apply")
    suspend fun applyReferralCode(@Body body: ApplyReferralRequestDto): Response<ApplyReferralResponseDto>

    @GET("api/v1/leaderboard/{zoneId}")
    suspend fun getLeaderboard(
        @Path("zoneId") zoneId: String,
        @Query("fresh") fresh: Int? = null,
    ): Response<LeaderboardResponseDto>

    @POST("api/v1/devices/push-token")
    suspend fun registerPushToken(@Body body: PushTokenRegisterRequestDto): Response<ResponseBody>

    @DELETE("api/v1/devices/push-token")
    suspend fun unregisterPushToken(@Query("fcmToken") fcmToken: String? = null): Response<ResponseBody>

    @GET("api/v1/devices/push-status")
    suspend fun getPushStatus(): Response<PushStatusResponseDto>

    @POST("api/v1/devices/test-push")
    suspend fun sendTestPush(@Body body: TestPushRequestDto): Response<TestPushResponseDto>

    // Vendor Counter Portal
    @GET("api/v1/vendor/dashboard")
    suspend fun getVendorDashboard(): Response<VendorDashboardResponseDto>

    @GET("api/v1/vendor/history")
    suspend fun getVendorHistory(
        @Query("date") date: String? = null,
    ): Response<VendorHistoryResponseDto>

    @POST("api/v1/vendor/profile")
    suspend fun createVendorProfile(@Body body: CreateVendorProfileRequestDto): Response<CreateVendorProfileResponseDto>

    @PATCH("api/v1/vendor/profile")
    suspend fun updateVendorProfile(@Body body: UpdateVendorProfileRequestDto): Response<ResponseBody>

    @PATCH("api/v1/vendor/status")
    suspend fun updateVendorStatus(@Body body: VendorStatusPatchRequestDto): Response<VendorStatusPatchResponseDto>

    @POST("api/v1/vendor/banner")
    suspend fun uploadVendorBanner(@Body body: VendorBannerUploadRequestDto): Response<VendorBannerUploadResponseDto>

    @POST("api/v1/vendor/menu")
    suspend fun createVendorMenuItem(@Body body: CreateMenuItemRequestDto): Response<CreateMenuItemResponseDto>

    @POST("api/v1/vendor/menu/daily-toggle")
    suspend fun dailyToggleVendorMenu(@Body body: DailyMenuToggleRequestDto): Response<ResponseBody>

    @PATCH("api/v1/vendor/menu/{itemId}")
    suspend fun updateVendorMenuItem(
        @Path("itemId") itemId: String,
        @Body body: UpdateMenuItemRequestDto,
    ): Response<ResponseBody>

    @DELETE("api/v1/vendor/menu/{itemId}")
    suspend fun deleteVendorMenuItem(@Path("itemId") itemId: String): Response<ResponseBody>

    @PATCH("api/v1/vendor/orders/{orderId}/status")
    suspend fun updateVendorOrderStatus(
        @Path("orderId") orderId: String,
        @Body body: UpdateOrderStatusRequestDto,
    ): Response<ResponseBody>

    @PATCH("api/v1/vendor/menu/{itemId}/stock")
    suspend fun updateVendorItemStock(
        @Path("itemId") itemId: String,
        @Body body: UpdateStockRequestDto,
    ): Response<ResponseBody>

    @POST("api/v1/vendor/fresh-batch/{alertId}/close")
    suspend fun closeFreshBatch(@Path("alertId") alertId: String): Response<ResponseBody>

    // Automated Vendor e-KYC (PAN + Aadhaar OTP)
    @GET("api/v1/vendor/kyc")
    suspend fun getVendorKyc(): Response<VendorKycResponseDto>

    @POST("api/v1/vendor/kyc/pan")
    suspend fun verifyVendorPan(@Body body: KycPanVerifyRequestDto): Response<KycPanVerifyResponseDto>

    @POST("api/v1/vendor/kyc/aadhaar/otp")
    suspend fun sendVendorAadhaarOtp(@Body body: KycAadhaarOtpRequestDto): Response<KycAadhaarOtpResponseDto>

    @POST("api/v1/vendor/kyc/aadhaar/verify")
    suspend fun verifyVendorAadhaarOtp(@Body body: KycAadhaarVerifyRequestDto): Response<KycAadhaarVerifyResponseDto>

    @PATCH("api/v1/vendor/kyc/payout")
    suspend fun updateVendorKycPayout(@Body body: KycPayoutPatchRequestDto): Response<ResponseBody>

    // Ops & Trigger Pipeline Console
    @GET("api/v1/ops/pipelines")
    suspend fun getOpsPipelines(): Response<OpsPipelinesResponseDto>

    @PATCH("api/v1/ops/pipelines/{triggerCode}")
    suspend fun updateOpsPipeline(
        @Path("triggerCode") triggerCode: String,
        @Body body: PipelinePatchRequestDto,
    ): Response<ResponseBody>

    @PATCH("api/v1/ops/triggers/{triggerCode}/status")
    suspend fun updateOpsTriggerStatus(
        @Path("triggerCode") triggerCode: String,
        @Body body: TriggerStatusPatchRequestDto,
    ): Response<ResponseBody>

    @POST("api/v1/ops/triggers/{triggerCode}/run")
    suspend fun runOpsTriggerManually(
        @Path("triggerCode") triggerCode: String,
        @Body body: OpsManualTriggerRunRequestDto,
    ): Response<OpsManualTriggerRunResponseDto>

    @POST("api/v1/ops/traces/{execId}/replay")
    suspend fun replayOpsTrace(@Path("execId") execId: String): Response<OpsManualTriggerRunResponseDto>

    @GET("api/v1/ops/rules")
    suspend fun getOpsRules(): Response<OpsRulesResponseDto>

    @PATCH("api/v1/ops/rules")
    suspend fun updateOpsRules(@Body body: OpsRulesPatchRequestDto): Response<ResponseBody>

    @GET("api/v1/ops/traces")
    suspend fun getOpsTraces(
        @Query("severity") severity: String = "PROBLEMS",
    ): Response<OpsTracesResponseDto>

    @DELETE("api/v1/ops/traces/{execId}")
    suspend fun dismissOpsTrace(@Path("execId") execId: String): Response<ResponseBody>

    @GET("api/v1/ops/bypass-alerts")
    suspend fun getOpsBypassAlerts(): Response<OpsBypassResponseDto>

    @GET("api/v1/ops/eod")
    suspend fun getOpsEodDashboard(): Response<OpsEodDashboardResponseDto>

    @POST("api/v1/ops/eod/run")
    suspend fun runOpsEod(@Body body: OpsEodRunRequestDto): Response<OpsEodRunResponseDto>

    @POST("api/v1/ops/eod/manual-settle")
    suspend fun manualSettleOpsEod(@Body body: OpsManualSettleRequestDto): Response<OpsManualSettleResponseDto>

    @PATCH("api/v1/ops/vendors/{vendorId}/route-account")
    suspend fun updateOpsVendorRouteAccount(
        @Path("vendorId") vendorId: String,
        @Body body: OpsVendorRoutePatchRequestDto,
    ): Response<ResponseBody>

    // Cloudflare Workers AI Support Chatbot
    @POST("api/v1/support/chat")
    suspend fun sendSupportMessage(@Body body: SupportChatRequestDto): Response<SupportChatResponseDto>
}
