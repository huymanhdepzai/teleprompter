package com.teleppapp.teleprompter.util

import java.text.Normalizer
import kotlin.math.max
import kotlin.math.roundToInt

object TextUtils {
    const val MAX_SCRIPT_CHARS = 50_000

    /** Thẻ là ý để liếc rồi nói triển khai, nên mỗi thẻ được tính thời gian gấp ~4 lần số chữ. */
    private const val CARD_EXPANSION = 4.0
    private const val MIN_CARD_SECONDS = 6

    private val whitespace = Regex("\\s+")

    /** Số từ = số cụm phân cách bởi khoảng trắng (tiếng Việt: mỗi âm tiết một từ). */
    fun wordCount(text: String): Int {
        val t = text.trim()
        if (t.isEmpty()) return 0
        return t.split(whitespace).count { it.isNotEmpty() }
    }

    fun wordCount(cards: List<String>): Int = cards.sumOf { wordCount(it) }

    /** Thời lượng ước tính (giây) = số từ ÷ wpm × 60. */
    fun textSeconds(words: Int, wpm: Int): Int =
        if (words == 0) 0 else max(1, (words.toDouble() / wpm * 60).roundToInt())

    /** Thời gian hiển thị một thẻ trên cửa sổ nổi (giây). */
    fun cardSeconds(card: String, wpm: Int): Int =
        max(MIN_CARD_SECONDS, (wordCount(card).toDouble() / wpm * 60 * CARD_EXPANSION).roundToInt())

    fun cardsSeconds(cards: List<String>, wpm: Int): Int =
        cards.filter { it.isNotBlank() }.sumOf { cardSeconds(it, wpm) }

    /** "1:20" cho trang web và cửa sổ nổi. */
    fun formatClock(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

    /** Bỏ dấu tiếng Việt, chữ thường: "Kem Đánh Răng" → "kem danh rang". */
    fun normalize(text: String): String {
        val lower = text.lowercase().replace('đ', 'd')
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    }

    /** Chuẩn hóa văn bản dán vào: bỏ ký tự vô hình, gộp dòng trống thừa, giữ xuống dòng. */
    fun cleanPasted(text: String): String = text
        .replace("\r\n", "\n").replace('\r', '\n')
        .replace(' ', ' ')
        .replace(Regex("[\\u200B-\\u200D\\uFEFF]"), "")
        .lines().joinToString("\n") { it.trimEnd() }
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
        .take(MAX_SCRIPT_CHARS)

    /**
     * "Tách thành thẻ": mỗi đoạn một thẻ; nếu chỉ có một đoạn thì tách theo câu.
     * Đoạn quá dài (trên 25 từ) được tách tiếp theo câu.
     */
    fun splitIntoCards(body: String): List<String> {
        val paragraphs = body.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }
        val base = if (paragraphs.size <= 1) splitSentences(body) else paragraphs
        return base.flatMap { p -> if (wordCount(p) > 25) splitSentences(p) else listOf(p) }
            .map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun splitSentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?…])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }

    /** Ghép thẻ thành văn bản. */
    fun joinCards(cards: List<String>): String = cards.filter { it.isNotBlank() }.joinToString("\n\n")

    /** Chỗ AI để trống cho người dùng điền, ví dụ [GIÁ], [TÊN SẢN PHẨM]. */
    val PLACEHOLDER = Regex("\\[[^\\[\\]\\n]{1,40}]")

    fun placeholders(text: String): List<String> =
        PLACEHOLDER.findAll(text).map { it.value }.distinct().toList()

    /** Các con số trong văn bản (giá, phần trăm…) để kiểm tra AI không bịa số. */
    fun numbers(text: String): Set<String> =
        Regex("\\d+(?:[.,]\\d+)*").findAll(text)
            .map { it.value.replace(".", "").replace(",", "") }.toSet()
}
