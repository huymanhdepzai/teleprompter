package com.teleppapp.teleprompter.data

import com.teleppapp.teleprompter.R
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import com.teleppapp.teleprompter.data.db.CardEntity
import com.teleppapp.teleprompter.data.db.ScriptDao
import com.teleppapp.teleprompter.data.db.ScriptEntity
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.model.Script
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.model.ScriptSource
import com.teleppapp.teleprompter.data.model.ScriptSummary
import com.teleppapp.teleprompter.data.web.LinkKeys
import com.teleppapp.teleprompter.util.TextUtils
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Thay đổi trên kịch bản có link chỉnh trên trình duyệt; WebScriptSync nghe để đẩy sang trình duyệt / đóng link. */
sealed interface WebLinkEvent {
    data class Edited(val scriptId: String) : WebLinkEvent
    data class Deleted(val scriptId: String, val link: LinkKeys) : WebLinkEvent
}

@Singleton
class ScriptRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ScriptDao,
) {
    /** Tên mặc định theo ngôn ngữ hiện tại của app (lấy mới mỗi lần, không lưu vào biến tĩnh). */
    fun defaultTitle(): String = context.getString(R.string.script_untitled)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _webEvents = MutableSharedFlow<WebLinkEvent>(extraBufferCapacity = 64)
    val webEvents: SharedFlow<WebLinkEvent> = _webEvents.asSharedFlow()

    /** Link của kịch bản vừa xóa, để "Hoàn tác" khôi phục đúng link cũ. */
    private val removedLinks = ConcurrentHashMap<String, String>()

    fun observeSummaries(): Flow<List<ScriptSummary>> = dao.observeAll().map { list ->
        list.map {
            ScriptSummary(
                id = it.id, title = it.title,
                mode = ScriptMode.valueOf(it.mode), source = ScriptSource.valueOf(it.source),
                wordCount = it.wordCount, cardCount = it.cardCount,
                estimatedSeconds = it.estimatedSeconds, pinned = it.pinned,
                createdAt = it.createdAt, updatedAt = it.updatedAt, searchKey = it.searchKey,
            )
        }
    }

    suspend fun get(id: String): Script? {
        val e = dao.get(id) ?: return null
        return e.toModel(dao.cards(id).map { it.text })
    }

    /** Tạo kịch bản mới và trả về id. */
    suspend fun create(
        title: String = "",
        body: String = "",
        cards: List<String> = emptyList(),
        mode: ScriptMode = ScriptMode.TEXT,
        source: ScriptSource = ScriptSource.MANUAL,
    ): String {
        val now = System.currentTimeMillis()
        val script = Script(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { defaultTitle() }.take(200),
            body = body.take(TextUtils.MAX_SCRIPT_CHARS),
            cards = cards,
            mode = mode, source = source, wordCount = 0, lastPosition = 0,
            overlayConfig = null, pinned = false, createdAt = now, updatedAt = now,
        )
        save(script, touch = false)
        return script.id
    }

    /**
     * Lưu toàn bộ kịch bản; tính lại số từ, thời lượng và khóa tìm kiếm.
     * Link trình duyệt (webSessionId) giữ nguyên như trong máy; [fromWeb] = bản vừa nhận từ trình duyệt (không đẩy ngược lên).
     */
    suspend fun save(script: Script, touch: Boolean = true, fromWeb: Boolean = false) {
        val existing = dao.get(script.id)
        val restored = if (existing == null) removedLinks.remove(script.id) else null
        val webSessionId = existing?.webSessionId ?: restored
        val webSyncedAt = existing?.webSyncedAt ?: 0L
        val cards = script.cards
        val words = if (script.mode == ScriptMode.CARDS) TextUtils.wordCount(cards) else TextUtils.wordCount(script.body)
        val seconds = if (script.mode == ScriptMode.CARDS) TextUtils.cardsSeconds(cards, DEFAULT_WPM)
        else TextUtils.textSeconds(words, DEFAULT_WPM)
        val entity = ScriptEntity(
            id = script.id,
            title = script.title.ifBlank { defaultTitle() },
            body = script.body,
            mode = script.mode.name,
            source = script.source.name,
            wordCount = words,
            cardCount = cards.count { it.isNotBlank() },
            estimatedSeconds = seconds,
            lastPosition = script.lastPosition,
            overlayConfigJson = script.overlayConfig?.let { json.encodeToString(OverlayConfig.serializer(), it) },
            pinned = script.pinned,
            searchKey = TextUtils.normalize(script.title + "\n" + script.body + "\n" + cards.joinToString("\n")),
            createdAt = script.createdAt,
            updatedAt = if (touch) System.currentTimeMillis() else script.updatedAt,
            webSessionId = webSessionId,
            webSyncedAt = webSyncedAt,
        )
        dao.save(entity, cards.mapIndexed { i, text ->
            CardEntity(id = "${script.id}-$i", scriptId = script.id, position = i, text = text)
        })
        if (webSessionId != null && !fromWeb) _webEvents.tryEmit(WebLinkEvent.Edited(script.id))
    }

    suspend fun delete(id: String) {
        val e = dao.get(id)
        dao.delete(id)
        val stored = e?.webSessionId ?: return
        removedLinks[id] = stored
        LinkKeys.decode(stored)?.let { _webEvents.tryEmit(WebLinkEvent.Deleted(id, it)) }
    }

    // ---------------- Link chỉnh trên trình duyệt ----------------

    /** Khóa link riêng của kịch bản; null = chưa có (hoặc là giá trị cũ thời Firestore). */
    suspend fun webLink(id: String): LinkKeys? = LinkKeys.decode(dao.get(id)?.webSessionId)

    suspend fun findByLinkId(linkId: String): String? = dao.getByWebLinkPrefix(LinkKeys.storedPrefix(linkId))?.id

    suspend fun setWebLink(id: String, link: LinkKeys?) = dao.setWebLink(id, link?.encode(), 0)

    /** Mọi kịch bản đang có link riêng hợp lệ; giá trị cũ thời Firestore bị xóa đi. */
    suspend fun webLinked(): List<Pair<String, LinkKeys>> = dao.webLinked().mapNotNull { e ->
        val link = LinkKeys.decode(e.webSessionId)
        if (link == null) dao.setWebLink(e.id, null, 0)
        link?.let { e.id to it }
    }

    /**
     * Áp bản trình duyệt vừa sửa vào kịch bản [scriptId]. Trả về true nếu nội dung thay đổi.
     * Hai bên cùng sửa: bản đến sau thắng.
     */
    suspend fun applyFromWeb(scriptId: String, title: String, body: String, cards: List<String>, mode: ScriptMode): Boolean {
        val s = get(scriptId) ?: return false
        val cleanCards = cards.map { it.trim() }.filter { it.isNotEmpty() }
        val updated = s.copy(
            title = title.trim().ifBlank { s.title },
            body = body.take(TextUtils.MAX_SCRIPT_CHARS),
            cards = cleanCards,
            mode = if (mode == ScriptMode.CARDS && cleanCards.isEmpty()) ScriptMode.TEXT else mode,
        )
        val changed = updated.title != s.title || updated.body != s.body || updated.cards != s.cards || updated.mode != s.mode
        if (changed) save(updated, fromWeb = true)
        return changed
    }

    suspend fun duplicate(id: String): String? {
        val s = get(id) ?: return null
        return create(context.getString(R.string.script_copy_title, s.title), s.body, s.cards, s.mode, s.source)
    }

    suspend fun rename(id: String, title: String) {
        val s = get(id) ?: return
        save(s.copy(title = title.trim().ifBlank { defaultTitle() }))
    }

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun updatePosition(id: String, position: Int) = dao.updatePosition(id, position)

    suspend fun setOverlayConfig(id: String, config: OverlayConfig?) =
        dao.setOverlayConfig(id, config?.let { json.encodeToString(OverlayConfig.serializer(), it) })

    private fun ScriptEntity.toModel(cards: List<String>) = Script(
        id = id, title = title, body = body, cards = cards,
        mode = ScriptMode.valueOf(mode), source = ScriptSource.valueOf(source),
        wordCount = wordCount, lastPosition = lastPosition,
        overlayConfig = overlayConfigJson?.let {
            runCatching { json.decodeFromString(OverlayConfig.serializer(), it) }.getOrNull()
        },
        pinned = pinned, createdAt = createdAt, updatedAt = updatedAt,
    )

    companion object {
        const val DEFAULT_WPM = 140
    }
}
