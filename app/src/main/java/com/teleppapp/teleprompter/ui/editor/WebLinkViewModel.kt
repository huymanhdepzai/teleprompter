package com.teleppapp.teleprompter.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.data.web.LinkKeys
import com.teleppapp.teleprompter.data.web.WebScriptSync
import com.teleppapp.teleprompter.util.UiText
import com.teleppapp.teleprompter.util.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class WebLinkPhase { CLOSED, NOT_CONFIGURED, LOADING, READY, ERROR }

data class WebLinkState(
    val phase: WebLinkPhase = WebLinkPhase.CLOSED,
    val link: String? = null,
    /** Trình duyệt đang mở link, ví dụ "Chrome trên Windows". */
    val browsers: List<String> = emptyList(),
    /** Điện thoại đang nối với server chuyển tiếp. */
    val online: Boolean = false,
    val busy: Boolean = false,
    val error: UiText? = null,
    val message: UiText? = null,
)

/**
 * Bảng "Chỉnh sửa trên trình duyệt web" ở S12: mỗi kịch bản có một link riêng.
 * Kịch bản chỉ nằm trên điện thoại; trình duyệt sửa được khi app đang mở và có mạng.
 * "Tạo link mới" vô hiệu link cũ (ví dụ khi lỡ chia sẻ link cho người khác).
 */
@HiltViewModel
class WebLinkViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val sync: WebScriptSync,
) : ViewModel() {

    private val scriptId: String = checkNotNull(savedState["id"])

    private val _state = MutableStateFlow(WebLinkState())
    val state: StateFlow<WebLinkState> = _state.asStateFlow()

    private var job: Job? = null
    private var listenJob: Job? = null

    /** Mở bảng: lấy hoặc tạo link riêng của kịch bản. Gọi sau khi S12 đã lưu bản mới nhất. */
    fun open() {
        if (!sync.enabled) {
            _state.value = WebLinkState(phase = WebLinkPhase.NOT_CONFIGURED)
            return
        }
        job?.cancel()
        _state.value = WebLinkState(phase = WebLinkPhase.LOADING)
        job = viewModelScope.launch {
            try {
                show(sync.ensureLink(scriptId))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(phase = WebLinkPhase.ERROR, error = e.toUiText(R.string.web_error_link)) }
            }
        }
    }

    private fun show(link: LinkKeys) {
        _state.update { it.copy(phase = WebLinkPhase.READY, link = sync.urlFor(link)) }
        listenJob?.cancel()
        listenJob = viewModelScope.launch {
            combine(sync.browsers, sync.connected) { b, on -> b[link.linkId].orEmpty().values.toList() to on }
                .collect { (browsers, on) -> _state.update { it.copy(browsers = browsers, online = on) } }
        }
    }

    /** "Tạo link mới": link cũ hết tác dụng ngay, trình duyệt đang mở link cũ bị đẩy ra. */
    fun renew() {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                show(sync.renewLink(scriptId))
                _state.update { it.copy(busy = false, message = UiText.Res(R.string.weblink_renew_done)) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(busy = false, message = e.toUiText(R.string.web_error_link)) }
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun close() {
        job?.cancel()
        listenJob?.cancel()
        _state.value = WebLinkState()
    }
}
