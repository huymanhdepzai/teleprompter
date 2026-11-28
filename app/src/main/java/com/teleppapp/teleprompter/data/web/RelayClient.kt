package com.teleppapp.teleprompter.data.web

import android.util.Log
import com.teleppapp.teleprompter.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kết nối WebSocket tới server chuyển tiếp (wss://<host>/ws), xem server/PROTOCOL.md.
 *
 * - Chỉ mở khi có người cần ([acquire]): app đang hiện, màn ghép S18, cửa sổ nổi đang chạy.
 * - Tự kết nối lại khi rớt mạng (chờ 1 → 30 giây) và tự làm host lại mọi phòng đã đăng ký.
 * - Server không lưu gì, nên khởi động lại server hay mất mạng không làm mất dữ liệu.
 */
@Singleton
class RelayClient @Inject constructor() {

    sealed interface Event {
        data class Hosted(val room: String, val guests: List<String>) : Event
        data class Unhosted(val room: String, val reason: String) : Event
        data class GuestJoined(val room: String, val guest: String) : Event
        data class GuestLeft(val room: String, val guest: String) : Event
        data class Message(val room: String, val from: String, val data: String) : Event
        data class Error(val code: String, val room: String?) : Event
        data object Connected : Event
        data object Disconnected : Event
    }

    val url: String = BuildConfig.RELAY_URL
    val enabled: Boolean get() = url.isNotBlank()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 256)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val lock = Any()
    private val holders = mutableSetOf<String>()
    /** room → hostKey: các phòng điện thoại làm host; gửi lại sau mỗi lần kết nối. */
    private val hosted = linkedMapOf<String, String>()
    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var backoffMs = INITIAL_BACKOFF_MS

    /** Giữ kết nối mở cho [tag] (ví dụ "ui", "pair", "overlay"). */
    fun acquire(tag: String) {
        if (!enabled) return
        synchronized(lock) {
            if (!holders.add(tag)) return
            if (socket == null && reconnectJob?.isActive != true) openLocked()
        }
    }

    fun release(tag: String) {
        synchronized(lock) {
            if (!holders.remove(tag) || holders.isNotEmpty()) return
            reconnectJob?.cancel()
            reconnectJob = null
            socket?.close(1000, null)
            socket = null
        }
        if (_connected.value) {
            _connected.value = false
            _events.tryEmit(Event.Disconnected)
        }
    }

    fun host(room: String, hostKey: String) {
        synchronized(lock) { hosted[room] = hostKey }
        send(buildJsonObject { put("t", "host"); put("room", room); put("key", hostKey) })
    }

    /** Thôi làm host; [kick] = đuổi mọi trình duyệt ra (thu hồi link). */
    fun unhost(room: String, kick: Boolean) {
        synchronized(lock) { hosted.remove(room) }
        send(buildJsonObject { put("t", "unhost"); put("room", room); put("kick", kick) })
    }

    fun isHosting(room: String) = synchronized(lock) { room in hosted }

    /** Gửi `data` (đã mã hóa) cho một trình duyệt [to], hoặc mọi trình duyệt trong phòng khi [to] = null. */
    fun send(room: String, data: String, to: String? = null): Boolean =
        send(buildJsonObject {
            put("t", "msg"); put("room", room); put("data", data)
            if (to != null) put("to", to)
        })

    private fun send(obj: JsonObject): Boolean {
        val ws = synchronized(lock) { socket.takeIf { _connected.value } } ?: return false
        return ws.send(obj.toString())
    }

    // ---------------- Kết nối ----------------

    private fun openLocked() {
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, Listener())
    }

    private inner class Listener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            val rooms = synchronized(lock) {
                if (socket !== webSocket) return
                backoffMs = INITIAL_BACKOFF_MS
                hosted.toList()
            }
            _connected.value = true
            // Làm host lại mọi phòng, mỗi tin tối đa 200 phòng.
            rooms.chunked(200).forEach { chunk ->
                webSocket.send(buildJsonObject {
                    put("t", "host")
                    put("rooms", buildJsonArray {
                        chunk.forEach { (room, key) -> add(buildJsonObject { put("room", room); put("key", key) }) }
                    })
                }.toString())
            }
            _events.tryEmit(Event.Connected)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (synchronized(lock) { socket !== webSocket }) return
            parse(text)?.let { _events.tryEmit(it) }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = dropped(webSocket)

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.w(TAG, "relay: ${t.javaClass.simpleName}")
            dropped(webSocket)
        }
    }

    private fun dropped(webSocket: WebSocket) {
        synchronized(lock) {
            if (socket !== webSocket) return
            socket = null
            if (holders.isNotEmpty()) {
                val wait = backoffMs
                backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                reconnectJob = scope.launch {
                    delay(wait)
                    synchronized(lock) { if (holders.isNotEmpty() && socket == null) openLocked() }
                }
            }
        }
        if (_connected.value) {
            _connected.value = false
            _events.tryEmit(Event.Disconnected)
        }
    }

    private fun parse(text: String): Event? = runCatching {
        val o = Json.parseToJsonElement(text).jsonObject
        fun s(k: String) = o[k]?.jsonPrimitive?.contentOrNull
        val room = s("room")
        when (s("t")) {
            "hosted" -> Event.Hosted(room!!, o["guests"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty())
            "unhosted" -> Event.Unhosted(room!!, s("reason").orEmpty())
            "guest" -> Event.GuestJoined(room!!, s("guest")!!)
            "guest-left" -> Event.GuestLeft(room!!, s("guest")!!)
            "msg" -> Event.Message(room!!, s("from")!!, s("data")!!)
            "error" -> Event.Error(s("code").orEmpty(), room)
            else -> null
        }
    }.getOrNull()

    private companion object {
        const val TAG = "RelayClient"
        const val INITIAL_BACKOFF_MS = 1_000L
        const val MAX_BACKOFF_MS = 30_000L
    }
}
