package com.chahsamosa.data.remote

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.razorpay.Checkout
import com.razorpay.PaymentData
import org.json.JSONArray
import org.json.JSONObject

data class RazorpayPaymentProof(
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String,
)

/**
 * Coordinates Swiggy-style UPI-Intent-first checkout back to the active Compose/ViewModel flow:
 * 1) When backend returns a direct 0% MDR UPI Intent URI (PhonePe Business PG / Cashfree UPI),
 *    launches Android's native UPI app picker (Google Pay, PhonePe, Paytm, BHIM) directly.
 * 2) When using Razorpay (RAZORPAY_UPI_INTENT), configures Razorpay Checkout with UPI Intent
 *    prioritized at the top so customers pick PhonePe/GPay/Paytm in one tap.
 */
object RazorpayCheckoutBridge {
    private var activeOrderId: String = ""
    private var onSuccessCallback: ((RazorpayPaymentProof) -> Unit)? = null
    private var onErrorCallback: ((Int, String) -> Unit)? = null

    fun launchDirectUpiIntent(
        activity: Activity,
        upiIntentUri: String,
        onError: (String) -> Unit,
    ): Boolean {
        return runCatching {
            val uri = Uri.parse(upiIntentUri)
            val intent = Intent(Intent.ACTION_VIEW, uri)
            val chooser = Intent.createChooser(intent, "Pay with UPI App (0% Fee)")
            activity.startActivity(chooser)
            true
        }.getOrElse { err ->
            onError(err.localizedMessage ?: "No UPI app (GPay, PhonePe, Paytm) found on this device.")
            false
        }
    }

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

            val upiInstrument = JSONObject().apply {
                put("method", "upi")
                put("flows", JSONArray().apply { put("intent") })
            }
            val configObj = JSONObject().apply {
                put(
                    "display",
                    JSONObject().apply {
                        put(
                            "blocks",
                            JSONObject().apply {
                                put(
                                    "upi_intent",
                                    JSONObject().apply {
                                        put("name", "Pay via UPI Apps (PhonePe / GPay / Paytm)")
                                        put("instruments", JSONArray().apply { put(upiInstrument) })
                                    },
                                )
                            },
                        )
                        put("sequence", JSONArray().apply { put("block.upi_intent") })
                        put(
                            "preferences",
                            JSONObject().apply {
                                put("show_default_blocks", true)
                            },
                        )
                    },
                )
            }

            val options = JSONObject().apply {
                put("name", "ChahSamosa")
                put("description", description)
                put("currency", "INR")
                put("amount", amountPaise)
                put("order_id", razorpayOrderId)
                put("config", configObj)
                put(
                    "theme",
                    JSONObject().apply {
                        put("color", "#C84B11")
                    },
                )
                put(
                    "prefill",
                    JSONObject().apply {
                        put("method", "upi")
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
            errCb?.invoke(-1, e.localizedMessage ?: "Failed to launch UPI Checkout.")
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
            errCb?.invoke(-2, "Payment proof incomplete. Please retry.")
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
