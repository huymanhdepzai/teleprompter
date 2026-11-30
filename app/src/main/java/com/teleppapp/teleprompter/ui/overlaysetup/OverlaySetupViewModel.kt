package com.teleppapp.teleprompter.ui.overlaysetup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.ScriptRepository
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import javax.inject.Inject

data class OverlaySetupState(
    val loaded: Boolean = false,
    val config: OverlayConfig = OverlayConfig(),
    /** null: đang sửa thiết lập mặc định (từ Cài đặt). */
    val scriptId: String? = null,
    val mode: ScriptMode = ScriptMode.TEXT,
    /** Chữ chạy trong khung xem trước; null thì dùng đoạn mẫu theo ngôn ngữ app. */
    val previewText: String? = null,
    val rememberForScript: Boolean = false,
)

@HiltViewModel
class OverlaySetupViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val settings: SettingsRepository,
    private val scripts: ScriptRepository,
) : ViewModel() {

    private val scriptId: String? = savedState["scriptId"]

    private val _state = MutableStateFlow(OverlaySetupState(scriptId = scriptId))
    val state: StateFlow<OverlaySetupState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val script = scriptId?.let { scripts.get(it) }
            val config = if (scriptId == null) settings.current().defaultOverlay else settings.effectiveOverlay(script)
            val preview = script?.let { s ->
                // Đủ dài để chữ chạy demo trong khung xem trước.
                (if (s.mode == ScriptMode.CARDS) s.cards.joinToString("\n") else s.body)
                    .trim().take(600).ifBlank { null }
            }
            _state.value = OverlaySetupState(
                loaded = true, config = config.clamped(), scriptId = scriptId,
                mode = script?.mode ?: ScriptMode.TEXT,
                previewText = preview,
                rememberForScript = script?.overlayConfig != null,
            )
        }
    }

    fun update(transform: (OverlayConfig) -> OverlayConfig) =
        _state.update { it.copy(config = transform(it.config).clamped()) }

    fun setRememberForScript(on: Boolean) = _state.update { it.copy(rememberForScript = on) }

    /** "Đặt lại": về giá trị mặc định, kể cả kích thước cửa sổ (vừa 3 dòng); chỉ giữ vị trí cửa sổ. */
    fun reset() = _state.update {
        val c = it.config
        it.copy(config = OverlayConfig(x = c.x, y = c.y))
    }

    /** Lưu thiết lập: theo kịch bản (nếu bật "Nhớ thiết lập này") và làm thiết lập gần nhất. */
    suspend fun commit() {
        val st = _state.value
        val c = st.config
        if (st.scriptId == null) {
            settings.setDefaultOverlay(c)
            settings.setLastOverlay(c)
        } else {
            settings.setLastOverlay(c)
            scripts.setOverlayConfig(st.scriptId, if (st.rememberForScript) c else null)
        }
    }
}
