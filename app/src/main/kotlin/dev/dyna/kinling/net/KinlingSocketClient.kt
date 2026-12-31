package dev.dyna.kinling.net

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import okhttp3.*
import org.json.JSONObject

enum class Connection {
    Paused,
    Connecting,
    Live,
    Retrying,
    Unauthorized,
}

class KinlingSocketClient(server: String, token: String, http: OkHttpClient = transport) {
    private val socketHttp = http.newBuilder().pingInterval(25, TimeUnit.SECONDS).build()
    private val request =
        Request.Builder()
            .url(normalizeUrl(server) + "/api/v1/ws")
            .header("Authorization", "Bearer $token")
            .build()
    private val status = MutableStateFlow(Connection.Paused)
    private val updates = MutableSharedFlow<Event>()
    val state = status.asStateFlow()
    val events = updates.asSharedFlow()

    /** Nobody is looking, so a server that is away gets knocked on far less often. */
    @Volatile var resting = false

    // The lifecycle owns this job. Cancellation closes the active socket or cancels its retry
    // delay.
    suspend fun run() {
        var backoff = 1000L
        try {
            while (currentCoroutineContext().isActive) {
                status.value = Connection.Connecting
                try {
                    frames().collect {
                        if (it is Event.Connected) {
                            status.value = Connection.Live
                            backoff = 1000L
                        }
                        updates.emit(it)
                    }
                } catch (_: Rejected) {
                    status.value = Connection.Unauthorized
                    return
                }
                status.value = Connection.Retrying
                delay(backoff)
                backoff = minOf(if (resting) 300_000L else 30_000L, backoff * 2)
            }
        } finally {
            if (status.value != Connection.Unauthorized) status.value = Connection.Paused
        }
    }

    private class Rejected : Exception()

    private fun frames() =
        callbackFlow<Event> {
            val socket =
                socketHttp.newWebSocket(
                    request,
                    object : WebSocketListener() {
                        override fun onMessage(webSocket: WebSocket, text: String) {
                            val event =
                                runCatching { Wire.event(JSONObject(text)) }.getOrNull() ?: return
                            if (event is Event.Ping) webSocket.send("""{"type":"pong"}""")
                            if (!trySend(event).isSuccess)
                                close() // Reconnect to refresh a saturated stream.
                        }

                        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                            webSocket.close(1000, null)
                            close(if (code == 4401 || code == 4403) Rejected() else null)
                        }

                        override fun onFailure(
                            webSocket: WebSocket,
                            t: Throwable,
                            response: Response?,
                        ) {
                            val rejected = response?.code == 401 || response?.code == 403
                            close(if (rejected) Rejected() else null)
                        }
                    },
                )
            awaitClose { socket.cancel() }
        }
}
