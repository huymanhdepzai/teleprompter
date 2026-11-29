package com.teleppapp.teleprompter.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.ScriptRepository
import com.teleppapp.teleprompter.data.ai.AiAction
import com.teleppapp.teleprompter.data.ai.AiException
import com.teleppapp.teleprompter.data.ai.AiRepository
import com.teleppapp.teleprompter.data.ai.AiRequest
import com.teleppapp.teleprompter.data.ai.AiResult
import com.teleppapp.teleprompter.data.ai.ContentKind
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.model.ScriptSource
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import com.teleppapp.teleprompter.util.UiText
import javax.inject.Inject

data class AiUiState(
    /** Định dạng đầu ra người dùng chọn ở bước 1. */
    val format: ScriptMode = ScriptMode.CARDS,
    /** Loại nội dung (giọng văn cho AI): lấy từ khảo sát lúc cài, không còn hỏi ở màn này. */
    val kind: ContentKind = ContentKind.LIVE,
    val idea: String = "",
    val lengthSec: Int = 60,
    val loading: Boolean = false,
    val error: UiText? = null,
    val result: AiResult? = null,
)

@HiltViewModel
class AiViewModel @Inject constructor(
    private val ai: AiRepository,
    private val scripts: ScriptRepository,
    settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AiUiState())
    val state: StateFlow<AiUiState> = _state.asStateFlow()

    val remaining: StateFlow<Int> = ai.remainingToday.stateIn(viewModelScope, SharingStarted.Eagerly, ai.dailyLimit)
    val dailyLimit = ai.dailyLimit
    val isDemo = ai.isDemo

    private var job: Job? = null
    /** Đã lưu kết quả hiện tại vào DB (tránh lưu trùng khi bấm nhiều nút). */
    private var savedId: String? = null

    init {
        viewModelScope.launch {
            val s = settings.current()
            val kind = if (s.survey.purpose == "short") ContentKind.SHORT else ContentKind.LIVE
            _state.update { it.copy(format = s.preferredMode, kind = kind) }
        }
    }

    fun setFormat(f: ScriptMode) = _state.update { it.copy(format = f) }
    fun setIdea(text: String) = _state.update { it.copy(idea = text.take(MAX_IDEA)) }
    fun setLength(sec: Int) = _state.update { it.copy(lengthSec = sec) }
    fun clearError() = _state.update { it.copy(error = null) }

    fun appendIdea(text: String) = _state.update {
        val sep = if (it.idea.isBlank() || it.idea.endsWith("\n")) "" else "\n"
        it.copy(idea = (it.idea + sep + text).take(MAX_IDEA))
    }

    /** Gửi yêu cầu Tạo; xong thì lưu kịch bản và trả id qua [onSaved] để mở màn Soạn kịch bản (S12). */
    fun generate(onSaved: (String) -> Unit) {
        val s = _state.value
        if (s.idea.isBlank() || s.loading) return
        job?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            try {
                val r = ai.run(AiRequest(AiAction.CREATE, s.format, s.idea, kind = s.kind, targetSeconds = s.lengthSec))
                savedId = null
                _state.update { it.copy(result = r) }
                val id = save()
                _state.update { it.copy(loading = false) }
                if (id != null) onSaved(id)
            } catch (e: AiException) {
                _state.update { it.copy(loading = false, error = e.text) }
            }
        }
    }

    /** Hủy coroutine khi bấm Hủy trong hộp thoại "Đang viết kịch bản…". */
    fun cancel() {
        job?.cancel()
        _state.update { it.copy(loading = false) }
    }

    /** "Dùng kịch bản này": lưu vào DB và trả về id. */
    suspend fun save(): String? {
        savedId?.let { return it }
        val r = _state.value.result ?: return null
        val id = scripts.create(
            title = r.title, body = r.body, cards = r.cards,
            mode = r.format, source = ScriptSource.AI,
        )
        savedId = id
        return id
    }

    companion object {
        const val MAX_IDEA = 2000
    }
}
