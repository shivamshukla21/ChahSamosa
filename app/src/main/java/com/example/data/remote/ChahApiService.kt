package com.example.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ChahApiService {

    @GET("api/v1/bootstrap")
    suspend fun getBootstrap(
        @Header("If-None-Match") ifNoneMatch: String? = null,
    ): Response<ResponseBody>

    @POST("api/v1/auth/otp/send")
    suspend fun sendOtp(@Body body: OtpSendRequestDto): Response<OtpSendResponseDto>

    @POST("api/v1/auth/otp/verify")
    suspend fun verifyOtp(@Body body: OtpVerifyRequestDto): Response<OtpVerifyResponseDto>

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: RegisterRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/google")
    suspend fun signInWithGoogle(@Body body: GoogleAuthRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/logout")
    suspend fun logout(): Response<ResponseBody>

    @GET("api/v1/auth/sessions")
    suspend fun getSessions(): Response<SessionsResponseDto>

    @DELETE("api/v1/auth/sessions/{sid}")
    suspend fun revokeSession(@Path("sid") sid: String): Response<ResponseBody>

    @GET("api/v1/zones/{zoneId}/vendors")
    suspend fun getZoneVendors(@Path("zoneId") zoneId: String): Response<ZoneVendorsResponseDto>

    @GET("api/v1/vendors/{vendorId}/menu")
    suspend fun getVendorMenu(@Path("vendorId") vendorId: String): Response<VendorMenuResponseDto>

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

    @POST("api/v1/triggers/execute")
    suspend fun executeTrigger(
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: TriggerExecuteRequestDto,
    ): Response<TriggerExecuteResponseDto>

    @GET("api/v1/orders/me")
    suspend fun getMyOrders(): Response<OrdersMeResponseDto>

    @GET("api/v1/wallet/me")
    suspend fun getMyWallet(): Response<WalletMeResponseDto>

    @GET("api/v1/leaderboard/{zoneId}")
    suspend fun getLeaderboard(@Path("zoneId") zoneId: String): Response<LeaderboardResponseDto>

    // Vendor Counter Portal
    @GET("api/v1/vendor/dashboard")
    suspend fun getVendorDashboard(): Response<VendorDashboardResponseDto>

    @POST("api/v1/vendor/profile")
    suspend fun createVendorProfile(@Body body: CreateVendorProfileRequestDto): Response<CreateVendorProfileResponseDto>

    @POST("api/v1/vendor/menu")
    suspend fun createVendorMenuItem(@Body body: CreateMenuItemRequestDto): Response<CreateMenuItemResponseDto>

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

    // Ops & Trigger Pipeline Console
    @GET("api/v1/ops/pipelines")
    suspend fun getOpsPipelines(): Response<OpsPipelinesResponseDto>

    @PATCH("api/v1/ops/pipelines/{triggerCode}")
    suspend fun updateOpsPipeline(
        @Path("triggerCode") triggerCode: String,
        @Body body: PipelinePatchRequestDto,
    ): Response<ResponseBody>

    @GET("api/v1/ops/rules")
    suspend fun getOpsRules(): Response<OpsRulesResponseDto>

    @PATCH("api/v1/ops/rules")
    suspend fun updateOpsRules(@Body body: OpsRulesPatchRequestDto): Response<ResponseBody>

    @GET("api/v1/ops/traces")
    suspend fun getOpsTraces(): Response<OpsTracesResponseDto>

    @GET("api/v1/ops/bypass-alerts")
    suspend fun getOpsBypassAlerts(): Response<OpsBypassResponseDto>

    // Cloudflare Workers AI Support Chatbot
    @POST("api/v1/support/chat")
    suspend fun sendSupportMessage(@Body body: SupportChatRequestDto): Response<SupportChatResponseDto>
}
