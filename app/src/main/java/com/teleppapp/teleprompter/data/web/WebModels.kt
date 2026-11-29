package com.teleppapp.teleprompter.data.web

import com.teleppapp.teleprompter.data.model.ScriptMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Tin mã hóa giữa điện thoại và trình duyệt (bên trong `data`), xem server/PROTOCOL.md:
 * hello, state, edit, saved, done, moved.
 */
@Serializable
data class WireMsg(
    val type: String,
    val title: String? = null,
    val body: String? = null,
    val cards: List<String>? = null,
    val mode: String? = null,
    val rev: Long? = null,
    val baseRev: Long? = null,
    /** Trang web cũ: câu mô tả đã ghép sẵn (bằng tiếng Việt). Trang mới gửi [browser] + [os]. */
    val client: String? = null,
    /** Tên trình duyệt, không dịch (Chrome, Edge, Safari…); rỗng = không nhận ra. */
    val browser: String? = null,
    /** Tên hệ điều hành, không dịch (Windows, macOS…); rỗng = không nhận ra. */
    val os: String? = null,
    val url: String? = null,
    val linked: Boolean? = null,
) {
    /**
     * Thông tin trình duyệt để lưu và hiển thị sau: "trình duyệt\thệ điều hành" (ghép thành câu theo ngôn ngữ
     * của máy bằng [browserLabel]); trang web cũ chỉ có [client] thì giữ nguyên câu đó.
     */
    fun browserKey(): String = when {
        browser != null || os != null -> "${browser.orEmpty().take(40)}\t${os.orEmpty().take(40)}"
        else -> client.orEmpty().take(80)
    }

    companion object {
        const val HELLO = "hello"
        const val STATE = "state"
        const val EDIT = "edit"
        const val SAVED = "saved"
        const val DONE = "done"
        const val MOVED = "moved"

        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        fun seal(keys: LinkKeys, msg: WireMsg): String = seal(keys.key, keys.linkId, msg)
        fun seal(key: String, room: String, msg: WireMsg): String =
            WebCrypto.seal(key, room, json.encodeToString(serializer(), msg))

        /** Giải mã + đọc JSON; sai khóa hoặc JSON hỏng trả null. */
        fun open(key: String, room: String, data: String): WireMsg? =
            WebCrypto.open(key, room, data)?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() }

        fun state(title: String, body: String, cards: List<String>, mode: ScriptMode, rev: Long, linked: Boolean) =
            WireMsg(STATE, title = title, body = body, cards = cards, mode = mode.name, rev = rev, linked = linked)
    }

    /** Nội dung của tin edit, đã cắt theo giới hạn (50.000 ký tự, 500 thẻ, tiêu đề 120). */
    val cleanTitle get() = title.orEmpty().take(MAX_TITLE)
    val cleanBody get() = body.orEmpty().take(MAX_CHARS)
    val cleanCards get() = cards.orEmpty().take(MAX_CARDS).map { it.take(MAX_CARD_CHARS) }
    val cleanMode get() = if (mode == "CARDS") ScriptMode.CARDS else ScriptMode.TEXT
}

private const val MAX_TITLE = 120
private const val MAX_CHARS = 50_000
private const val MAX_CARDS = 500
private const val MAX_CARD_CHARS = 2_000

/** Kịch bản đang nhận ở màn S18 (ghép QR / gửi link), trước khi lưu vào Room. */
data class WebSession(
    val title: String = "",
    val body: String = "",
    val cards: List<String> = emptyList(),
    val mode: ScriptMode = ScriptMode.TEXT,
    /** Ví dụ "Chrome trên Windows". */
    val clientInfo: String = "",
    /** "paired" = đang soạn; "done" = máy tính đã bấm Xong. */
    val status: String = "paired",
)
