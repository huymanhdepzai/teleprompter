package com.teleppapp.teleprompter.data.ai

import com.teleppapp.teleprompter.data.model.ScriptMode
import java.util.Locale

/**
 * Prompt gửi cho mô hình (không hiển thị cho người dùng nên không nằm trong strings.xml).
 * Viết bằng tiếng Anh cho ổn định; ngôn ngữ đầu ra lấy theo [AiRequest.locale] (ngôn ngữ hiện tại của app).
 * Nằm trong app, chấp nhận có thể bị đọc ra.
 */
object AiPrompts {
    const val SYSTEM = """You write spoken scripts that people read on a teleprompter while live selling or recording short videos.
Rules:
- Always write in the output language given in the request, with natural, native phrasing for that market.
- Write for SPEAKING, not reading: short sentences under 20 words, a friendly tone that addresses the viewers directly (follow the user's requested tone if given).
- Use only facts the user provided. NEVER invent prices, statistics, certifications or medical claims. If something is missing, leave a bracketed placeholder in the output language, e.g. [PRICE].
- For live selling, follow this structure: hook to keep viewers → the problem customers face → the product and its benefits → price, offer, deadline → call to order → recap for newcomers.
- For short videos: the first 3 seconds must contain a hook.
- Cards: each card has at most 12 words; it is a cue to glance at, not a full sentence.
- Length as requested; default 60–90 seconds at 140 words per minute.
Return only JSON that matches the schema."""

    private const val OPTIMIZE_RULE =
        "Keep every fact, name, price and number unchanged. Only rephrase so it is easy to say and split into ideas."

    /** "Vietnamese (vi-VN)" – tên tiếng Anh của ngôn ngữ kèm mã, để mô hình hiểu chắc chắn. */
    fun languageLabel(tag: String): String {
        val locale = Locale.forLanguageTag(tag.ifBlank { Locale.getDefault().toLanguageTag() })
        return "${locale.getDisplayName(Locale.ENGLISH)} (${locale.toLanguageTag()})"
    }

    fun userPrompt(r: AiRequest): String = buildString {
        val format = if (r.format == ScriptMode.CARDS) "CARDS (key-point cards)" else "TEXT (scrolling text)"
        appendLine("Output language: ${languageLabel(r.locale)}. Write the title, body and cards in this language.")
        when (r.action) {
            AiAction.CREATE -> {
                val kind = if (r.kind == ContentKind.LIVE) "Live selling" else "Short video (Reels, TikTok, Shorts)"
                appendLine("Task: write a new script.")
                appendLine("Content type: $kind")
                appendLine("Main format: $format")
                appendLine("Target length: about ${r.targetSeconds} seconds at 140 words per minute (≈ ${r.targetSeconds * 140 / 60} words).")
                appendLine("User's ideas:")
                appendLine(r.input.trim())
            }
            AiAction.OPTIMIZE -> {
                appendLine("Task: optimize an existing script so it is easy to say. $OPTIMIZE_RULE")
                appendLine("Main format: $format")
                r.instruction?.takeIf { it.isNotBlank() }?.let { appendLine("Extra request from the user: $it") }
                if (r.attachments.isNotEmpty()) {
                    appendLine(
                        "The user attached ${r.attachments.size} file(s) (${r.attachments.joinToString { it.name }}). " +
                            "Treat them as facts provided by the user: you may use their information as the extra request asks, " +
                            "but do not invent anything beyond the files' content."
                    )
                    r.attachments.filter { it.text != null }.forEach { a ->
                        appendLine("--- Content of file \"${a.name}\" ---")
                        appendLine(a.text!!.trim())
                        appendLine("--- End of file ---")
                    }
                }
                appendLine("Original script:")
                appendLine(r.input.trim())
            }
        }
        appendLine()
        append("Return JSON with title, format, body (paragraphs separated by a blank line), cards (array of strings), estimatedSeconds. Always fill in both body and cards.")
    }
}
