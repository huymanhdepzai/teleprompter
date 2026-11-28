package com.teleppapp.teleprompter.data.ai

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.util.TextUtils
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bản mô phỏng ngoại tuyến, dùng khi chưa có google-services.json.
 * Chỉ sắp xếp lại các ý người dùng đã nhập theo cấu trúc livestream, không thêm dữ kiện mới,
 * thiếu giá thì để chỗ trống [GIÁ]. Mục đích: chạy thử trọn luồng S10 → S11 → S12 khi chưa cấu hình Firebase.
 * Câu mẫu lấy từ resources theo ngôn ngữ hiện tại của app (lấy mới mỗi lần tạo).
 */
@Singleton
class DemoAiEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) : AiEngine {

    override suspend fun generate(request: AiRequest): AiResult {
        delay(1_200)
        val res = context.resources
        val ideas = TextUtils.splitSentences(request.input.replace("\n", ". "))
            .flatMap { it.split(Regex(",\\s+")) }
            .map { it.trim().trimEnd('.', ',', ';') }
            .filter { it.isNotEmpty() }

        val cards = when (request.action) {
            AiAction.OPTIMIZE -> TextUtils.splitIntoCards(request.input).map { shorten(it) }
            AiAction.CREATE -> buildList {
                if (request.kind == ContentKind.LIVE) {
                    add(res.getString(R.string.demo_live_open))
                    ideas.forEach { add(shorten(it)) }
                    if (TextUtils.numbers(request.input).isEmpty()) add(res.getString(R.string.demo_live_price))
                    add(res.getString(R.string.demo_live_order))
                    add(res.getString(R.string.demo_live_recap))
                } else {
                    add(res.getString(R.string.demo_short_hook))
                    ideas.forEach { add(shorten(it)) }
                    add(res.getString(R.string.demo_short_follow))
                }
            }
        }
        val body = when (request.action) {
            AiAction.OPTIMIZE -> TextUtils.splitSentences(request.input).joinToString("\n\n")
            AiAction.CREATE -> cards.joinToString("\n\n") { it.trimEnd('.') + "." }
        }
        return AiResult(
            title = AiRepository.guessTitle(request.input, res.getString(R.string.ai_default_title)),
            format = request.format,
            body = body,
            cards = cards,
            estimatedSeconds = 0,
            isDemo = true,
        )
    }

    private fun shorten(s: String): String {
        val words = s.trim().split(Regex("\\s+"))
        val text = if (words.size <= 14) s.trim() else words.take(14).joinToString(" ") + "…"
        return text.replaceFirstChar { it.uppercase() }
    }
}
