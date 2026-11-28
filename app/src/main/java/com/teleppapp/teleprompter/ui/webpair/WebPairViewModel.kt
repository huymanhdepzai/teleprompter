package com.teleppapp.teleprompter.ui.webpair

import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.teleppapp.teleprompter.BuildConfig
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.data.ScriptRepository
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.model.ScriptSource
import com.teleppapp.teleprompter.data.web.LinkKeys
import com.teleppapp.teleprompter.data.web.RelayClient
import com.teleppapp.teleprompter.data.web.WebCrypto
import com.teleppapp.teleprompter.data.web.WebScriptSync
import com.teleppapp.teleprompter.data.web.WebSession
import com.teleppapp.teleprompter.data.web.WireMsg
import com.teleppapp.teleprompter.util.TextUtils
import com.teleppapp.teleprompter.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PairPhase { NOT_CONFIGURED, IDLE, CONNECTING, WAITING_LINK, PAIRED, EXPIRED }

data class WebPairState(
    val phase: PairPhase = PairPhase.IDLE,
    /** Link vừa tạo bằng "Gửi link cho chính mình". */
    val link: String? = null,
    val session: WebSession? = null,
    /** Mất kết nối với server, hoặc máy tính tạm rời trang: giữ nội dung đã nhận. */
    val reconnecting: Boolean = false,
    val error: UiText? = null,
    val busy: Boolean = false,
    /** Mở từ link riêng của một kịch bản: điều hướng tới kịch bản đó. */
    val openScriptId: String? = null,
) {
    val hasContent get() = session?.let { it.body.isNotBlank() || it.cards.any { c -> c.isNotBlank() } } == true
}

/**
 * S18 – Soạn trên máy tính (cách C). Máy tính và điện thoại nói chuyện qua server chuyển tiếp,
 * nội dung mã hóa đầu cuối; kịch bản chỉ được lưu vào Room khi bấm "Dùng kịch bản này".
 *
 * - Quét QR: QR chứa linkId + khóa nội dung + hostKey của một phòng tạm do trang web tạo; điện thoại làm host phòng đó.
 * - Gửi link: điện thoại tạo phòng tạm, trình duyệt mở link sẽ vào phòng.
 * - "Dùng kịch bản này": lưu vào Room, tạo link riêng cho kịch bản và báo trình duyệt chuyển sang link đó ("moved").
 */
@HiltViewModel
class WebPairViewModel @Inject constructor(
    private val relay: RelayClient,
    private val sync: WebScriptSync,
    private val scripts: ScriptRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    val host: String = BuildConfig.WEB_HOST

    private val _state = MutableStateFlow(WebPairState(phase = if (relay.enabled) PairPhase.IDLE else PairPhase.NOT_CONFIGURED))
    val state: StateFlow<WebPairState> = _state.asStateFlow()

    /** Phòng tạm đang ghép. */
    private var temp: LinkKeys? = null
    private val guests = linkedSetOf<String>()
    private var rev = 0L
    private var joinTimeout: Job? = null

    init {
        viewModelScope.launch { relay.events.collect(::onRelay) }
        viewModelScope.launch {
            relay.connected.collect { on ->
                if (temp != null) _state.update { it.copy(reconnecting = !on || (it.phase == PairPhase.PAIRED && guests.isEmpty())) }
            }
        }
        // Mở từ App Link https://<host>/p/<linkId>#k=…[&h=…] (quét QR bằng camera hoặc bấm link).
        val deepLink = savedState.get<Intent>(NavController.KEY_DEEP_LINK_INTENT)?.data
        if (deepLink != null && relay.enabled) onScanned(deepLink.toString())
    }

    fun clearError() = _state.update { it.copy(error = null) }

    /** Kết quả quét QR (Google code scanner hoặc ZXing). */
    fun onScanned(raw: String) {
        val link = WebCrypto.parseLink(raw)
        if (link == null) {
            _state.update { it.copy(error = UiText.Res(R.string.web_error_bad_qr, host)) }
            return
        }
        val hostKey = link.hostKey
        if (hostKey == null) {
            // Link riêng của một kịch bản (hoặc link vừa gửi) mở trên chính điện thoại: vào thẳng kịch bản.
            viewModelScope.launch {
                val id = scripts.findByLinkId(link.linkId)
                _state.update {
                    if (id != null) it.copy(openScriptId = id) else it.copy(error = UiText.Res(R.string.web_error_bad_qr, host))
                }
            }
            return
        }
        start(LinkKeys(hostKey, link.key), PairPhase.CONNECTING)
        // Mã QR cũ (trang đã đổi mã) thì không có trình duyệt nào trong phòng.
        joinTimeout = viewModelScope.launch {
            delay(JOIN_TIMEOUT_MS)
            if (_state.value.phase == PairPhase.CONNECTING) {
                val offline = !relay.connected.value
                stop(kick = false)
                _state.update {
                    it.copy(
                        phase = PairPhase.IDLE,
                        error = UiText.Res(if (offline) R.string.ai_error_network else R.string.web_error_qr_expired),
                    )
                }
            }
        }
    }

    /** "Gửi link cho chính mình": tạo phòng tạm, người dùng mở link trên máy khác. */
    fun createLink() {
        if (_state.value.link != null) return
        val keys = LinkKeys.generate()
        start(keys, PairPhase.WAITING_LINK)
        _state.update { it.copy(link = keys.url(host)) }
    }

    private fun start(keys: LinkKeys, phase: PairPhase) {
        stop(kick = true)
        temp = keys
        rev = 0
        relay.acquire(TAG)
        relay.host(keys.linkId, keys.hostKey)
        _state.update { it.copy(phase = phase, session = null, link = null, error = null, reconnecting = false) }
    }

    private fun onRelay(e: RelayClient.Event) {
        val keys = temp ?: return
        when (e) {
            is RelayClient.Event.Hosted -> if (e.room == keys.linkId) guests.addAll(e.guests)
            is RelayClient.Event.GuestJoined -> if (e.room == keys.linkId) guests.add(e.guest)
            is RelayClient.Event.GuestLeft -> if (e.room == keys.linkId) {
                guests.remove(e.guest)
                if (guests.isEmpty() && _state.value.phase == PairPhase.PAIRED) _state.update { it.copy(reconnecting = true) }
            }
            is RelayClient.Event.Unhosted -> if (e.room == keys.linkId && e.reason == "replaced") {
                // Một điện thoại khác vừa quét cùng mã QR.
                stop(kick = false)
                _state.update { it.copy(phase = PairPhase.IDLE, session = null, error = UiText.Res(R.string.web_error_taken)) }
            }
            is RelayClient.Event.Message -> if (e.room == keys.linkId) {
                val msg = WireMsg.open(keys.key, keys.linkId, e.data) ?: return
                onBrowser(keys, e.from, msg)
            }
            else -> Unit
        }
    }

    private fun onBrowser(keys: LinkKeys, from: String, msg: WireMsg) {
        guests.add(from)
        when (msg.type) {
            WireMsg.HELLO -> {
                joinTimeout?.cancel()
                val s = (_state.value.session ?: WebSession()).copy(clientInfo = msg.client.orEmpty().take(80))
                _state.update { it.copy(phase = PairPhase.PAIRED, session = s, reconnecting = false) }
                // Trình duyệt mới vào (hoặc tải lại trang) nhận lại nội dung đã gửi.
                relay.send(keys.linkId, WireMsg.seal(keys, WireMsg.state(s.title, s.body, s.cards, s.mode, rev, linked = false)), to = from)
            }
            WireMsg.EDIT -> {
                val s = (_state.value.session ?: WebSession()).copy(
                    title = msg.cleanTitle, body = msg.cleanBody, cards = msg.cleanCards, mode = msg.cleanMode, status = "paired",
                )
                rev += 1
                _state.update { it.copy(phase = PairPhase.PAIRED, session = s, reconnecting = false) }
                relay.send(keys.linkId, WireMsg.seal(keys, WireMsg(WireMsg.SAVED, rev = rev)), to = from)
            }
            WireMsg.DONE -> _state.update { st -> st.copy(session = st.session?.copy(status = "done")) }
        }
    }

    fun consumeOpenScript() = _state.update { it.copy(openScriptId = null) }

    /** "Dùng kịch bản này": lưu vào Room, tạo link riêng và đưa trình duyệt sang link đó. */
    fun useScript(onSaved: (String) -> Unit) {
        val s = _state.value.session ?: return
        val keys = temp ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val cards = s.cards.map { it.trim() }.filter { it.isNotEmpty() }
            val body = s.body.ifBlank { TextUtils.joinCards(cards) }
            val id = scripts.create(
                title = s.title.ifBlank { scripts.defaultTitle() },
                body = body.take(TextUtils.MAX_SCRIPT_CHARS),
                cards = cards,
                mode = if (s.mode == ScriptMode.CARDS && cards.isNotEmpty()) ScriptMode.CARDS else ScriptMode.TEXT,
                source = ScriptSource.WEB,
            )
            // Link riêng của kịch bản: quay lại link trên máy tính là chỉnh tiếp được.
            val link = sync.ensureLink(id)
            relay.send(keys.linkId, WireMsg.seal(keys, WireMsg(WireMsg.MOVED, url = sync.urlFor(link))))
            delay(MOVE_GRACE_MS)   // để tin "moved" đi trước khi rời phòng tạm
            stop(kick = false)
            _state.update { it.copy(busy = false) }
            onSaved(id)
        }
    }

    /** "Hủy kết nối": đóng phòng tạm, trình duyệt được báo phiên đã kết thúc. */
    fun cancel() {
        stop(kick = true)
        _state.value = WebPairState(phase = PairPhase.IDLE)
    }

    fun newSession() = cancel()

    private fun stop(kick: Boolean) {
        joinTimeout?.cancel()
        joinTimeout = null
        temp?.let { relay.unhost(it.linkId, kick) }
        if (temp != null) relay.release(TAG)
        temp = null
        guests.clear()
    }

    override fun onCleared() {
        // Rời màn mà chưa dùng: đóng phòng tạm (trình duyệt giữ bản nháp).
        stop(kick = true)
        super.onCleared()
    }

    private companion object {
        const val TAG = "pair"
        const val JOIN_TIMEOUT_MS = 10_000L
        const val MOVE_GRACE_MS = 400L
    }
}
