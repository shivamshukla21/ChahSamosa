package com.example.data.remote

import android.app.Activity
import com.razorpay.Checkout
import com.razorpay.PaymentData
import org.json.JSONObject

data class RazorpayPaymentProof(
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String,
)

/**
 * Coordinates the native Razorpay Checkout Activity result (delivered to MainActivity via
 * PaymentResultWithDataListener) back to the active Compose/ViewModel checkout flow.
 */
object RazorpayCheckoutBridge {
    private var activeOrderId: String = ""
    private var onSuccessCallback: ((RazorpayPaymentProof) -> Unit)? = null
    private var onErrorCallback: ((Int, String) -> Unit)? = null

    fun launchCheckout(
        activity: Activity,
        keyId: String,
        razorpayOrderId: String,
        amountPaise: Int,
        description: String,
        customerEmail: String,
        customerPhone: String,
        onSuccess: (RazorpayPaymentProof) -> Unit,
        onError: (Int, String) -> Unit,
    ) {
        activeOrderId = razorpayOrderId
        onSuccessCallback = onSuccess
        onErrorCallback = onError

        try {
            val checkout = Checkout()
            checkout.setKeyID(keyId)

            val options = JSONObject().apply {
                put("name", "ChahSamosa")
                put("description", description)
                put("currency", "INR")
                put("amount", amountPaise)
                put("order_id", razorpayOrderId)
                put(
                    "theme",
                    JSONObject().apply {
                        put("color", "#C84B11")
                    },
                )
                put(
                    "prefill",
                    JSONObject().apply {
                        if (customerEmail.isNotBlank()) put("email", customerEmail)
                        if (customerPhone.isNotBlank()) put("contact", customerPhone)
                    },
                )
                put(
                    "retry",
                    JSONObject().apply {
                        put("enabled", true)
                        put("max_count", 2)
                    },
                )
            }
            checkout.open(activity, options)
        } catch (e: Exception) {
            val errCb = onErrorCallback
            clearCallbacks()
            errCb?.invoke(-1, e.localizedMessage ?: "Failed to launch Razorpay Checkout.")
        }
    }

    fun dispatchSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val cb = onSuccessCallback
        val errCb = onErrorCallback
        val orderId = paymentData?.orderId?.takeIf { it.isNotBlank() } ?: activeOrderId
        val paymentId = paymentData?.paymentId?.takeIf { it.isNotBlank() } ?: razorpayPaymentId.orEmpty()
        val signature = paymentData?.signature.orEmpty()
        clearCallbacks()

        if (orderId.isNotBlank() && paymentId.isNotBlank() && signature.isNotBlank()) {
            cb?.invoke(
                RazorpayPaymentProof(
                    razorpayOrderId = orderId,
                    razorpayPaymentId = paymentId,
                    razorpaySignature = signature,
                ),
            )
        } else {
            errCb?.invoke(-2, "Razorpay payment proof incomplete. Please retry.")
        }
    }

    fun dispatchError(code: Int, response: String?) {
        val cb = onErrorCallback
        clearCallbacks()
        val cleanMsg = extractReadableRazorpayError(response)
        cb?.invoke(code, cleanMsg)
    }

    private fun clearCallbacks() {
        activeOrderId = ""
        onSuccessCallback = null
        onErrorCallback = null
    }

    private fun extractReadableRazorpayError(raw: String?): String {
        if (raw.isNullOrBlank()) return "Payment cancelled or failed."
        return runCatching {
            val json = JSONObject(raw)
            val err = json.optJSONObject("error")
            err?.optString("description")?.takeIf { it.isNotBlank() }
                ?: err?.optString("reason")?.takeIf { it.isNotBlank() }
                ?: raw
        }.getOrDefault(raw)
    }
}
