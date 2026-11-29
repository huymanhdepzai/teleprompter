package com.teleppapp.teleprompter.data.web

import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Link và mã hóa đầu cuối cho chức năng soạn trên trình duyệt (cách C), khớp với web/public/link.js.
 * Giao thức: server/PROTOCOL.md.
 *
 * - linkId = 22 ký tự đầu của base64url(SHA-256("tele-link-v1:" + hostKey)).
 * - data = base64url(iv[12] ‖ AES-256-GCM(JSON, AAD = linkId)).
 *
 * Chỉ dùng java.* (không android.*) để kiểm thử được trên JVM.
 */
object WebCrypto {
    private val random = SecureRandom()
    private val b64 = Base64.getUrlEncoder().withoutPadding()
    private val unb64 = Base64.getUrlDecoder()

    val KEY_RE = Regex("[A-Za-z0-9_-]{43}")
    val LINK_RE = Regex("[A-Za-z0-9_-]{22}")

    /** 32 byte ngẫu nhiên, base64url (43 ký tự). */
    fun randomKey(): String = b64.encodeToString(ByteArray(32).also(random::nextBytes))

    fun linkIdFor(hostKey: String): String =
        b64.encodeToString(MessageDigest.getInstance("SHA-256").digest("tele-link-v1:$hostKey".toByteArray())).take(22)

    fun seal(key: String, room: String, plain: String, iv: ByteArray = ByteArray(12).also(random::nextBytes)): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unb64.decode(key), "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(room.toByteArray())
        val ct = cipher.doFinal(plain.toByteArray())
        return b64.encodeToString(iv + ct)
    }

    /** Giải mã; sai khóa, sai phòng hoặc bị sửa thì trả null. */
    fun open(key: String, room: String, data: String): String? = runCatching {
        val bytes = unb64.decode(data)
        require(bytes.size >= 12 + 16)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(unb64.decode(key), "AES"), GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(room.toByteArray())
        String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }.getOrNull()

    /**
     * Đọc link https://<host>/p/<linkId>#k=…[&h=…] (từ QR hoặc App Link).
     * `h` (hostKey) chỉ có trong mã QR trang web tạo cho app; khi có thì phải khớp linkId.
     */
    fun parseLink(raw: String): ParsedLink? {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        if (segments.size != 2 || segments[0] != "p" || !LINK_RE.matches(segments[1])) return null
        val params = uri.rawFragment.orEmpty().split('&').mapNotNull {
            val i = it.indexOf('=')
            if (i > 0) it.substring(0, i) to it.substring(i + 1) else null
        }.toMap()
        val k = params["k"]?.takeIf { KEY_RE.matches(it) } ?: return null
        val h = params["h"]?.takeIf { KEY_RE.matches(it) }
        if (h != null && linkIdFor(h) != segments[1]) return null
        return ParsedLink(segments[1], k, h)
    }
}

data class ParsedLink(val linkId: String, val key: String, val hostKey: String?)

/** Khóa của một link: hostKey (chỉ điện thoại biết, để làm host) + key (khóa nội dung, nằm sau # của link). */
data class LinkKeys(val hostKey: String, val key: String) {
    val linkId: String = WebCrypto.linkIdFor(hostKey)

    /** Lưu trong cột scripts.webSessionId. */
    fun encode() = "$PREFIX$linkId|$hostKey|$key"

    /**
     * Link riêng gửi cho trình duyệt. [lang] = mã ngôn ngữ trang web (vi, en, zh-TW…) để trang mở đúng ngôn ngữ
     * của app; nằm sau dấu # nên không gửi lên server, trang web cũ bỏ qua tham số này.
     */
    fun url(host: String, lang: String? = null) =
        "https://$host/p/$linkId#k=$key" + (lang?.takeIf { it.isNotBlank() }?.let { "&lang=$it" } ?: "")

    companion object {
        private const val PREFIX = "v2|"

        fun generate() = LinkKeys(WebCrypto.randomKey(), WebCrypto.randomKey())

        /** Giá trị cũ (phiên Firestore) hoặc hỏng trả null. */
        fun decode(s: String?): LinkKeys? {
            val parts = s?.split('|') ?: return null
            if (parts.size != 4 || parts[0] != "v2") return null
            if (!WebCrypto.KEY_RE.matches(parts[2]) || !WebCrypto.KEY_RE.matches(parts[3])) return null
            return LinkKeys(parts[2], parts[3]).takeIf { it.linkId == parts[1] }
        }

        /** Tiền tố của giá trị lưu, để tìm kịch bản theo linkId. */
        fun storedPrefix(linkId: String) = "$PREFIX$linkId|"
    }
}
