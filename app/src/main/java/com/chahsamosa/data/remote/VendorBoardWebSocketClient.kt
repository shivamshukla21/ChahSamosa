package com.chahsamosa.data.remote

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

data class VendorBoardEvent(
    val type: String,
    val orderId: String? = null,
    val tokenCode: String? = null,
    val status: String? = null,
    val message: String? = null,
    val vendorId: String? = null,
    val paidPaise: Int? = null,
    val grossPaise: Int? = null,
    val alertId: String? = null,
    val vendorPrepMinutes: Int? = null,
    val vendorNote: String? = null,
)

class VendorBoardWebSocketClient(
    private val okHttpClient: OkHttpClient,
    private val baseUrl: String,
) {
    private var activeSocket: WebSocket? = null
    private val _events = MutableSharedFlow<VendorBoardEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<VendorBoardEvent> = _events.asSharedFlow()

    fun connect(vendorId: String, role: String) {
        disconnect()
        val wsUrl = baseUrl
            .trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") + "/api/v1/ws/vendor/$vendorId?role=$role"

        val request = Request.Builder().url(wsUrl).build()
        activeSocket = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching {
                        val json = JSONObject(text)
                        val prepMins = if (json.has("vendorPrepMinutes") && !json.isNull("vendorPrepMinutes")) {
                            json.optInt("vendorPrepMinutes").takeIf { it > 0 }
                        } else null
                        val vNote = if (json.has("vendorNote") && !json.isNull("vendorNote")) {
                            json.optString("vendorNote").takeIf { it.isNotBlank() }
                        } else null
                        _events.tryEmit(
                            VendorBoardEvent(
                                type = json.optString("type"),
                                orderId = json.optString("orderId").ifBlank { null },
                                tokenCode = json.optString("tokenCode").ifBlank { null },
                                status = json.optString("status").ifBlank { null },
                                message = json.optString("message").ifBlank { null },
                                vendorId = json.optString("vendorId").ifBlank { vendorId },
                                paidPaise = if (json.has("paidPaise")) json.optInt("paidPaise") else null,
                                grossPaise = if (json.has("grossPaise")) json.optInt("grossPaise") else null,
                                alertId = json.optString("alertId").ifBlank { null },
                                vendorPrepMinutes = prepMins,
                                vendorNote = vNote,
                            ),
                        )
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _events.tryEmit(VendorBoardEvent(type = "DISCONNECTED", message = t.localizedMessage))
                }
            },
        )
    }

    fun disconnect() {
        activeSocket?.close(1000, "Client closing")
        activeSocket = null
    }
}
