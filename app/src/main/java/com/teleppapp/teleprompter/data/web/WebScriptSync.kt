package com.teleppapp.teleprompter.data.web

import android.content.Context
import android.util.Log
import com.teleppapp.teleprompter.BuildConfig
import com.teleppapp.teleprompter.R
import dagger.hilt.android.qualifiers.ApplicationContext
import com.teleppapp.teleprompter.data.ScriptRepository
import com.teleppapp.teleprompter.data.WebLinkEvent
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Link riêng của từng kịch bản để chỉnh trên trình duyệt (cách C: server chỉ chuyển tiếp, không lưu).
 *
 * - Kịch bản chỉ nằm trong Room. Điện thoại làm host phòng `linkId` của mỗi kịch bản có link
 *   khi kết nối đang mở (app đang hiện, hoặc cửa sổ nổi đang chạy).
 * - Trình duyệt mở link → gửi "hello" → điện thoại trả toàn bộ kịch bản ("state").
 * - Trình duyệt sửa ("edit") → áp vào Room, xác nhận "saved", gửi bản mới cho các trình duyệt khác.
 *   Kịch bản đang mở ở S12 tự cập nhật qua [applied].
 * - Sửa trên máy → gửi "state" cho mọi trình duyệt đang mở link (gộp các lần lưu trong 400 ms).
 * - Xóa kịch bản → chờ một lúc (để "Hoàn tác" kịp khôi phục) rồi đóng link, trình duyệt bị đẩy ra.
 * - Tạo link mới → link cũ bị đóng ngay.
 *
 * Hai bên cùng sửa: bản đến sau thắng.
 */
@Singleton
class WebScriptSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val relay: RelayClient,
    private val repo: ScriptRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()

    private val _applied = MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** id kịch bản vừa nhận bản sửa từ trình duyệt. */
    val applied: SharedFlow<String> = _applied.asSharedFlow()

    /** linkId → (id trình duyệt → "Chrome trên Windows"): trình duyệt đang mở link riêng. */
    private val _browsers = MutableStateFlow<Map<String, Map<String, String>>>(emptyMap())
    val browsers: StateFlow<Map<String, Map<String, String>>> = _browsers.asStateFlow()

    val connected: StateFlow<Boolean> get() = relay.connected
    val enabled: Boolean get() = relay.enabled

    /** linkId → (id kịch bản, khóa) của các link riêng đang làm host. */
    private val links = ConcurrentHashMap<String, Pair<String, LinkKeys>>()
    private val pushJobs = ConcurrentHashMap<String, Job>()

    init {
        if (relay.enabled) {
            scope.launch {
                runCatching { repo.webLinked().forEach { (id, link) -> register(id, link) } }
                    .onFailure { Log.w(TAG, "load links", it) }
            }
            scope.launch { relay.events.collect { e -> runCatching { onRelay(e) }.onFailure { Log.w(TAG, "relay event", it) } } }
            scope.launch {
                repo.webEvents.collect { e ->
                    when (e) {
                        is WebLinkEvent.Edited -> schedulePush(e.scriptId)
                        is WebLinkEvent.Deleted -> scope.launch {
                            delay(DELETE_GRACE_MS)
                            // Đã hoàn tác xóa: kịch bản lấy lại đúng link này thì giữ.
                            if (repo.webLink(e.scriptId) != e.link) unregister(e.link.linkId, kick = true)
                        }
                    }
                }
            }
        }
    }

    /** Gọi theo vòng đời Activity: chỉ giữ kết nối khi app đang hiện. */
    fun setForeground(on: Boolean) = if (on) relay.acquire(TAG_UI) else relay.release(TAG_UI)

    /** Cửa sổ nổi đang chạy: giữ kết nối để trình duyệt vẫn sửa được kịch bản khi đang live. */
    fun setLive(on: Boolean) = if (on) relay.acquire(TAG_LIVE) else relay.release(TAG_LIVE)

    /** Link cho trình duyệt, kèm ngôn ngữ app đang hiển thị để trang web mở cùng ngôn ngữ. */
    fun urlFor(link: LinkKeys) = link.url(BuildConfig.WEB_HOST, context.getString(R.string.web_lang))

    /** Link riêng của kịch bản; chưa có thì tạo. */
    suspend fun ensureLink(scriptId: String): LinkKeys = mutex.withLock {
        repo.webLink(scriptId)?.also { register(scriptId, it) } ?: newLinkLocked(scriptId)
    }

    /** Tạo link mới; link cũ hết tác dụng, trình duyệt đang mở link cũ bị đẩy ra. */
    suspend fun renewLink(scriptId: String): LinkKeys = mutex.withLock {
        repo.webLink(scriptId)?.let { unregister(it.linkId, kick = true) }
        newLinkLocked(scriptId)
    }

    private suspend fun newLinkLocked(scriptId: String): LinkKeys {
        val link = LinkKeys.generate()
        repo.setWebLink(scriptId, link)
        register(scriptId, link)
        return link
    }

    private fun register(scriptId: String, link: LinkKeys) {
        links[link.linkId] = scriptId to link
        relay.host(link.linkId, link.hostKey)
    }

    private fun unregister(linkId: String, kick: Boolean) {
        links.remove(linkId)
        relay.unhost(linkId, kick)
        _browsers.update { it - linkId }
    }

    // ---------------- Tin từ server ----------------

    private suspend fun onRelay(e: RelayClient.Event) {
        when (e) {
            is RelayClient.Event.Message -> {
                val (scriptId, link) = links[e.room] ?: return
                val msg = WireMsg.open(link.key, link.linkId, e.data) ?: return
                when (msg.type) {
                    WireMsg.HELLO -> {
                        setBrowser(e.room, e.from, msg.browserKey())
                        sendState(scriptId, link, to = e.from)
                    }
                    WireMsg.EDIT -> onEdit(scriptId, link, e.from, msg)
                }
            }
            is RelayClient.Event.GuestLeft -> _browsers.update { m ->
                val inRoom = m[e.room] ?: return@update m
                val rest = inRoom - e.guest
                if (rest.isEmpty()) m - e.room else m + (e.room to rest)
            }
            is RelayClient.Event.Hosted -> if (links.containsKey(e.room)) {
                // Trình duyệt đang chờ sẽ gửi "hello" khi thấy điện thoại online.
                _browsers.update { m ->
                    val still = m[e.room].orEmpty().filterKeys { it in e.guests }
                    if (still.isEmpty()) m - e.room else m + (e.room to still)
                }
            }
            RelayClient.Event.Disconnected -> _browsers.value = emptyMap()
            else -> Unit
        }
    }

    private fun setBrowser(room: String, guest: String, client: String) =
        _browsers.update { m -> m + (room to (m[room].orEmpty() + (guest to client))) }

    private suspend fun onEdit(scriptId: String, link: LinkKeys, from: String, msg: WireMsg) {
        // Đang có bản sửa trên máy chưa gửi: vẫn áp bản trình duyệt (đến sau thắng) và hủy lần đẩy cũ.
        pushJobs.remove(scriptId)?.cancel()
        val changed = repo.applyFromWeb(scriptId, msg.cleanTitle, msg.cleanBody, msg.cleanCards, msg.cleanMode)
        val s = repo.get(scriptId) ?: return
        relay.send(link.linkId, WireMsg.seal(link, WireMsg(WireMsg.SAVED, rev = s.updatedAt)), to = from)
        if (changed) {
            _applied.emit(scriptId)
            // Các trình duyệt khác đang mở cùng link nhận bản mới.
            _browsers.value[link.linkId].orEmpty().keys.filter { it != from }.forEach { sendState(scriptId, link, it) }
        }
    }

    private suspend fun sendState(scriptId: String, link: LinkKeys, to: String? = null) {
        val s = repo.get(scriptId) ?: return
        relay.send(link.linkId, WireMsg.seal(link, WireMsg.state(s.title, s.body, s.cards, s.mode, s.updatedAt, linked = true)), to)
    }

    private fun schedulePush(scriptId: String) {
        val entry = links.entries.firstOrNull { it.value.first == scriptId } ?: return
        if (_browsers.value[entry.key].isNullOrEmpty()) return
        pushJobs[scriptId]?.cancel()
        pushJobs[scriptId] = scope.launch {
            delay(PUSH_DEBOUNCE_MS)
            sendState(scriptId, entry.value.second)
        }
    }

    private companion object {
        const val TAG = "WebScriptSync"
        const val TAG_UI = "ui"
        const val TAG_LIVE = "overlay"
        const val PUSH_DEBOUNCE_MS = 400L
        const val DELETE_GRACE_MS = 15_000L
    }
}
