package com.teleppapp.teleprompter.ui.editor

import com.teleppapp.teleprompter.ui.components.NoticeTone
import com.teleppapp.teleprompter.util.toUiText
import com.teleppapp.teleprompter.util.UiText
import com.teleppapp.teleprompter.R
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.ScriptRepository
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.net.Uri
import com.teleppapp.teleprompter.data.ai.AiAction
import com.teleppapp.teleprompter.data.ai.AiAttachment
import com.teleppapp.teleprompter.data.importer.AttachmentReader
import com.teleppapp.teleprompter.data.ai.AiException
import com.teleppapp.teleprompter.data.ai.AiRepository
import com.teleppapp.teleprompter.data.ai.AiRequest
import com.teleppapp.teleprompter.data.ai.AiResult
import com.teleppapp.teleprompter.data.model.Script
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import com.teleppapp.teleprompter.data.web.WebScriptSync
import com.teleppapp.teleprompter.util.TextUtils
import javax.inject.Inject

/** Thẻ đang soạn: key ổn định để Compose giữ đúng ô nhập khi sắp xếp lại. */
data class CardItem(val key: Long, val text: String)

data class EditorSnapshot(val title: String, val body: String, val cards: List<CardItem>, val mode: ScriptMode)

data class OptimizeState(
    val loading: Boolean = false,
    val error: UiText? = null,
    val result: AiResult? = null,
    /** Tệp đính kèm cho yêu cầu thêm; mất khi đóng bảng. */
    val attachments: List<AttachmentItem> = emptyList(),
    /** Đang đọc tệp vừa chọn. */
    val attaching: Boolean = false,
)

/** Chip tệp đính kèm trên bảng "Sửa cho dễ nói". */
data class AttachmentItem(val id: Long, val name: String, val mimeType: String, val thumbnail: ImageBitmap?, val payload: AiAttachment)

data class EditorUiState(
    val loaded: Boolean = false,
    val title: String = "",
    val body: String = "",
    val cards: List<CardItem> = emptyList(),
    val mode: ScriptMode = ScriptMode.TEXT,
    val saved: Boolean = true,
    val wpm: Int = 140,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val optimize: OptimizeState = OptimizeState(),
    /** > 0: đang báo "trình duyệt vừa sửa"; tăng theo mỗi bản mới trong cùng một đợt. */
    val webNotice: Int = 0,
) {
    val words get() = if (mode == ScriptMode.CARDS) TextUtils.wordCount(cards.map { it.text }) else TextUtils.wordCount(body)
    val seconds get() = if (mode == ScriptMode.CARDS) TextUtils.cardsSeconds(cards.map { it.text }, wpm)
    else TextUtils.textSeconds(words, wpm)
}

sealed interface EditorEvent {
    data class Message(val text: UiText, val undoable: Boolean = false, val tone: NoticeTone? = null) : EditorEvent
    data object Deleted : EditorEvent
}

@HiltViewModel
class EditorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: ScriptRepository,
    private val settings: SettingsRepository,
    private val ai: AiRepository,
    private val attachmentReader: AttachmentReader,
    webSync: WebScriptSync,
) : ViewModel() {

    val scriptId: String = checkNotNull(savedState["id"])

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var original: Script? = null
    private var saveJob: Job? = null
    private var optimizeJob: Job? = null
    private var nextKey = 0L
    private val undo = ArrayDeque<EditorSnapshot>()
    private val redo = ArrayDeque<EditorSnapshot>()
    /** Bản đã lưu gần nhất – mốc để hoàn tác. */
    private var committed: EditorSnapshot? = null

    init {
        viewModelScope.launch {
            val s = repo.get(scriptId) ?: run { _events.send(EditorEvent.Deleted); return@launch }
            original = s
            val wpm = settings.effectiveOverlay(s).wpm
            val cards = s.cards.map { CardItem(nextKey++, it) }
            _state.value = EditorUiState(true, s.title, s.body, cards, s.mode, true, wpm)
            committed = snapshot()
        }
        // Trình duyệt vừa sửa kịch bản này (link riêng): hiện bản mới, có Hoàn tác.
        // Máy tính gửi sau mỗi giây ngừng gõ, nên cả đợt chỉ báo một lần và chỉ lưu một mốc hoàn tác.
        viewModelScope.launch {
            webSync.applied.collect { id -> if (id == scriptId) onWebEdit() }
        }
    }

    /** Đang có thay đổi chưa lưu trên máy thì giữ bản máy (lần lưu tới sẽ ghi đè lên trình duyệt). */
    private suspend fun onWebEdit() {
        if (!_state.value.loaded || !_state.value.saved || saveJob?.isActive == true) return
        val s = repo.get(scriptId) ?: return
        original = s
        // Mốc hoàn tác là bản trước cả đợt: đang trong đợt thì không thêm mốc giữa chừng.
        if (_state.value.webNotice == 0) committed?.let { undo.addLast(it); if (undo.size > 50) undo.removeFirst() }
        redo.clear()
        _state.update {
            it.copy(
                webNotice = it.webNotice + 1,
                title = s.title, body = s.body, cards = s.cards.map { c -> CardItem(nextKey++, c) }, mode = s.mode,
                saved = true, canUndo = undo.isNotEmpty(), canRedo = false,
            )
        }
        committed = snapshot()
    }

    fun dismissWebNotice() = _state.update { it.copy(webNotice = 0) }

    private fun snapshot() = _state.value.let { EditorSnapshot(it.title, it.body, it.cards, it.mode) }

    private fun edit(transform: (EditorUiState) -> EditorUiState) {
        _state.update { transform(it).copy(saved = false, webNotice = 0) }
        scheduleSave()
    }

    /** Tự lưu sau 500 ms ngừng gõ; mỗi lần lưu là một mốc hoàn tác. */
    private fun scheduleSave(delayMs: Long = 500) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(delayMs)
            persist()
        }
    }

    private suspend fun persist() {
        val base = original ?: return
        val st = _state.value
        val snap = snapshot()
        committed?.let { if (it != snap) { undo.addLast(it); if (undo.size > 50) undo.removeFirst(); redo.clear() } }
        committed = snap
        val updated = base.copy(
            title = st.title.trim().ifBlank { repo.defaultTitle() },
            body = st.body,
            cards = st.cards.map { it.text.trim() }.filter { it.isNotEmpty() },
            mode = st.mode,
        )
        repo.save(updated)
        original = updated
        _state.update { it.copy(saved = true, canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }
    }

    /** Lưu ngay (trước khi phát hoặc rời màn). */
    suspend fun flush() {
        saveJob?.cancel()
        if (!_state.value.saved) persist()
    }

    fun setTitle(t: String) = edit { it.copy(title = t.take(200)) }
    fun setBody(b: String) = edit { it.copy(body = b.take(TextUtils.MAX_SCRIPT_CHARS)) }
    fun setMode(m: ScriptMode) {
        if (_state.value.mode == m) return
        edit {
            // Sang tab Thẻ lần đầu mà chưa có thẻ: tách sẵn từ văn bản để không phải gõ lại.
            if (m == ScriptMode.CARDS && it.cards.isEmpty() && it.body.isNotBlank()) {
                it.copy(mode = m, cards = TextUtils.splitIntoCards(it.body).map { c -> CardItem(nextKey++, c) })
            } else if (m == ScriptMode.TEXT && it.body.isBlank() && it.cards.isNotEmpty()) {
                it.copy(mode = m, body = TextUtils.joinCards(it.cards.map { c -> c.text }))
            } else it.copy(mode = m)
        }
    }

    fun splitIntoCards() {
        val body = _state.value.body
        if (body.isBlank()) {
            viewModelScope.launch { _events.send(EditorEvent.Message(UiText.Res(R.string.editor_nothing_to_split))) }
            return
        }
        edit { it.copy(mode = ScriptMode.CARDS, cards = TextUtils.splitIntoCards(body).map { c -> CardItem(nextKey++, c) }) }
        val n = _state.value.cards.size
        viewModelScope.launch { _events.send(EditorEvent.Message(UiText.Plural(R.plurals.editor_split_done, n), undoable = true)) }
    }

    fun updateCard(key: Long, text: String) = edit { s -> s.copy(cards = s.cards.map { if (it.key == key) it.copy(text = text.take(500)) else it }) }
    fun addCard() = edit { it.copy(cards = it.cards + CardItem(nextKey++, "")) }
    fun deleteCard(key: Long) = edit { s -> s.copy(cards = s.cards.filterNot { it.key == key }) }
    fun duplicateCard(key: Long) = edit { s ->
        val i = s.cards.indexOfFirst { it.key == key }
        if (i < 0) s else s.copy(cards = s.cards.toMutableList().apply { add(i + 1, CardItem(nextKey++, s.cards[i].text)) })
    }
    fun moveCard(from: Int, to: Int) = edit { s ->
        if (from !in s.cards.indices || to !in s.cards.indices) s
        else s.copy(cards = s.cards.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun undo() = viewModelScope.launch {
        dismissWebNotice()
        saveJob?.cancel()
        if (!_state.value.saved) persist()
        val prev = undo.removeLastOrNull() ?: return@launch
        committed?.let { redo.addLast(it) }
        apply(prev)
    }

    fun redo() = viewModelScope.launch {
        dismissWebNotice()
        val next = redo.removeLastOrNull() ?: return@launch
        committed?.let { undo.addLast(it) }
        apply(next)
    }

    private suspend fun apply(s: EditorSnapshot) {
        committed = s
        _state.update { it.copy(title = s.title, body = s.body, cards = s.cards, mode = s.mode) }
        val base = original ?: return
        val updated = base.copy(title = s.title, body = s.body, cards = s.cards.map { it.text }.filter { it.isNotBlank() }, mode = s.mode)
        repo.save(updated)
        original = updated
        _state.update { it.copy(saved = true, canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }
    }

    fun delete() = viewModelScope.launch {
        saveJob?.cancel()
        repo.delete(scriptId)
        _events.send(EditorEvent.Deleted)
    }

    fun duplicate() = viewModelScope.launch {
        flush()
        repo.duplicate(scriptId)
        _events.send(EditorEvent.Message(UiText.Res(R.string.main_duplicated), tone = NoticeTone.SUCCESS))
    }

    // ---------------- S13: Tối ưu để dễ nói ----------------

    fun optimize(format: ScriptMode, instruction: String) {
        val st = _state.value
        val input = if (st.mode == ScriptMode.CARDS) st.cards.joinToString("\n") { it.text } else st.body
        if (input.isBlank()) {
            _state.update { it.copy(optimize = OptimizeState(error = UiText.Res(R.string.editor_script_empty))) }
            return
        }
        optimizeJob?.cancel()
        val files = st.optimize.attachments
        _state.update { it.copy(optimize = it.optimize.copy(loading = true, error = null)) }
        optimizeJob = viewModelScope.launch {
            try {
                val r = ai.run(
                    AiRequest(AiAction.OPTIMIZE, format, input, instruction.trim().ifBlank { null }, attachments = files.map { it.payload })
                )
                _state.update { it.copy(optimize = it.optimize.copy(loading = false, result = r)) }
            } catch (e: AiException) {
                _state.update { it.copy(optimize = it.optimize.copy(loading = false, error = e.text)) }
            }
        }
    }

    fun addAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val room = AttachmentReader.MAX_ATTACHMENTS - _state.value.optimize.attachments.size
        if (room <= 0) {
            setOptimizeError(UiText.Plural(R.plurals.attachment_max, AttachmentReader.MAX_ATTACHMENTS))
            return
        }
        _state.update { it.copy(optimize = it.optimize.copy(attaching = true, error = null)) }
        viewModelScope.launch {
            var error: UiText? = if (uris.size > room) UiText.Plural(R.plurals.attachment_max, AttachmentReader.MAX_ATTACHMENTS) else null
            uris.take(room).forEach { uri ->
                runCatching { attachmentReader.read(uri) }
                    .onSuccess { r ->
                        val item = AttachmentItem(nextKey++, r.attachment.name, r.attachment.mimeType, r.thumbnail?.asImageBitmap(), r.attachment)
                        _state.update { it.copy(optimize = it.optimize.copy(attachments = it.optimize.attachments + item)) }
                    }
                    .onFailure { error = it.toUiText(R.string.attachment_error_generic) }
            }
            _state.update { it.copy(optimize = it.optimize.copy(attaching = false, error = error)) }
        }
    }

    fun removeAttachment(id: Long) {
        _state.update { it.copy(optimize = it.optimize.copy(attachments = it.optimize.attachments.filterNot { a -> a.id == id })) }
    }

    fun setOptimizeError(message: UiText?) {
        _state.update { it.copy(optimize = it.optimize.copy(error = message)) }
    }

    fun cancelOptimize() {
        optimizeJob?.cancel()
        _state.update { it.copy(optimize = OptimizeState()) }
    }

    /** Ghi đè bằng kết quả tối ưu; có Hoàn tác. */
    fun applyOptimized() {
        val r = _state.value.optimize.result ?: return
        viewModelScope.launch {
            flush()
            _state.update {
                it.copy(
                    body = r.body,
                    cards = r.cards.map { c -> CardItem(nextKey++, c) },
                    mode = r.format,
                    optimize = OptimizeState(),
                    saved = false,
                )
            }
            persist()
            _events.send(EditorEvent.Message(UiText.Res(R.string.editor_optimized_applied), undoable = true))
        }
    }
}
