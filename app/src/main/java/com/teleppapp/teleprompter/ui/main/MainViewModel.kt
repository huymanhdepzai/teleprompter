package com.teleppapp.teleprompter.ui.main

import com.teleppapp.teleprompter.ui.components.NoticeTone
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.ScriptRepository
import com.teleppapp.teleprompter.data.importer.FileImporter
import com.teleppapp.teleprompter.data.model.Script
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.model.ScriptSource
import com.teleppapp.teleprompter.data.model.ScriptSummary
import com.teleppapp.teleprompter.overlay.OverlayController
import com.teleppapp.teleprompter.overlay.OverlayStatus
import com.teleppapp.teleprompter.util.TextUtils
import javax.inject.Inject
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.util.UiText
import com.teleppapp.teleprompter.util.toUiText

sealed interface MainEvent {
    data class OpenEditor(val id: String) : MainEvent
    data class Message(val text: UiText, val tone: NoticeTone = NoticeTone.INFO) : MainEvent
    data class Deleted(val title: String) : MainEvent
}

data class MainUiState(
    val loaded: Boolean = false,
    val all: List<ScriptSummary> = emptyList(),
    val visible: List<ScriptSummary> = emptyList(),
    val query: String = "",
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repo: ScriptRepository,
    private val importer: FileImporter,
    overlay: OverlayController,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val state: StateFlow<MainUiState> = combine(repo.observeSummaries(), query) { list, q ->
        val key = TextUtils.normalize(q.trim())
        MainUiState(
            loaded = true,
            all = list,
            visible = if (key.isEmpty()) list else list.filter { it.searchKey.contains(key) },
            query = q,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    val overlayStatus: StateFlow<OverlayStatus> = overlay.status

    private val _events = Channel<MainEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var lastDeleted: Script? = null

    fun setQuery(q: String) { query.value = q }

    fun createBlank() = viewModelScope.launch {
        _events.send(MainEvent.OpenEditor(repo.create()))
    }

    /** Dán từ khay nhớ tạm: tạo kịch bản và mở S12; trống thì báo lỗi. */
    fun createFromClipboard(text: String?) = viewModelScope.launch {
        val clean = TextUtils.cleanPasted(text.orEmpty())
        if (clean.isBlank()) {
            _events.send(MainEvent.Message(UiText.Res(R.string.main_clipboard_empty)))
            return@launch
        }
        val title = clean.lineSequence().first().take(60).trim().trimEnd('.', ',', ':')
        _events.send(MainEvent.OpenEditor(repo.create(title = title, body = clean, source = ScriptSource.CLIPBOARD)))
    }

    fun importFile(uri: Uri) = viewModelScope.launch {
        runCatching { importer.import(uri) }
            .onSuccess { f ->
                val mode = if (f.cards.isNotEmpty()) ScriptMode.CARDS else ScriptMode.TEXT
                _events.send(MainEvent.OpenEditor(repo.create(f.title, f.body, f.cards, mode, ScriptSource.FILE)))
            }
            .onFailure { _events.send(MainEvent.Message(it.toUiText(R.string.import_error_generic), NoticeTone.ERROR)) }
    }

    fun delete(id: String) = viewModelScope.launch {
        val s = repo.get(id) ?: return@launch
        lastDeleted = s
        repo.delete(id)
        _events.send(MainEvent.Deleted(s.title))
    }

    fun undoDelete() = viewModelScope.launch {
        lastDeleted?.let { repo.save(it, touch = false) }
        lastDeleted = null
    }

    fun duplicate(id: String) = viewModelScope.launch {
        repo.duplicate(id)
        _events.send(MainEvent.Message(UiText.Res(R.string.main_duplicated), NoticeTone.SUCCESS))
    }

    fun rename(id: String, title: String) = viewModelScope.launch { repo.rename(id, title) }

    fun togglePin(item: ScriptSummary) = viewModelScope.launch { repo.setPinned(item.id, !item.pinned) }
}
