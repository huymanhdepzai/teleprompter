package com.teleppapp.teleprompter.data.model

import kotlinx.serialization.Serializable

/** Dạng chạy trên cửa sổ nổi. */
enum class ScriptMode { TEXT, CARDS }

/** Nguồn tạo kịch bản. */
enum class ScriptSource { AI, MANUAL, CLIPBOARD, FILE, WEB }

/** Kịch bản đầy đủ: nội dung văn bản và danh sách thẻ lưu riêng (hai tab của S12). */
data class Script(
    val id: String,
    val title: String,
    val body: String,
    val cards: List<String>,
    val mode: ScriptMode,
    val source: ScriptSource,
    val wordCount: Int,
    val lastPosition: Int,
    val overlayConfig: OverlayConfig?,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Dòng trên trang chủ. */
data class ScriptSummary(
    val id: String,
    val title: String,
    val mode: ScriptMode,
    val source: ScriptSource,
    val wordCount: Int,
    val cardCount: Int,
    val estimatedSeconds: Int,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val searchKey: String,
)

@Serializable
enum class OverlayLayout { STANDARD, LANDSCAPE }

@Serializable
enum class OverlayAlign { START, CENTER, END }

@Serializable
enum class OverlayFontWeight { NORMAL, MEDIUM, BOLD }

/**
 * Thiết lập cửa sổ nổi (S14). Lưu JSON trong DataStore hoặc cột overlayConfigJson.
 * Giá trị mặc định chọn để dùng được ngay (cũng là mức "Đặt lại"):
 * 150 từ/phút ≈ tốc độ nói tự nhiên; chữ 28 đọc rõ khi cầm máy ngang tầm tay trong khung 3 dòng;
 * nền 75% để chữ không lẫn vào hình nền/ứng dụng bên dưới; căn giữa để mắt nhìn gần camera;
 * đếm ngược 3 giây để kịp vào tư thế; tắt tự lặp để không tự chạy lại khi đã quay xong.
 */
@Serializable
data class OverlayConfig(
    val layout: OverlayLayout = OverlayLayout.STANDARD,
    val wpm: Int = 150,
    val autoPlay: Boolean = true,
    val countdownSec: Int = 3,
    val fontSizeSp: Int = 28,
    val bgAlpha: Float = 0.75f,
    val align: OverlayAlign = OverlayAlign.CENTER,
    val fontWeight: OverlayFontWeight = OverlayFontWeight.MEDIUM,
    val textColor: Long = 0xFFFFFFFF,
    val autoRotate: Boolean = true,
    /** Thời gian chờ trước khi tự chạy lại khi hết kịch bản (S16); 0 = không tự lặp. */
    val loopDelaySec: Int = 0,
    /** Chế độ gương (lật ngang) cho kính teleprompter. */
    val mirror: Boolean = false,
    /** Vị trí và kích thước cửa sổ lần cuối (px); -1 = mặc định. */
    val x: Int = -1,
    val y: Int = -1,
    val width: Int = -1,
    val height: Int = -1,
) {
    fun clamped() = copy(
        wpm = wpm.coerceIn(MIN_WPM, MAX_WPM),
        fontSizeSp = fontSizeSp.coerceIn(14, 100),
        bgAlpha = bgAlpha.coerceIn(0.30f, 1f),
        countdownSec = if (countdownSec in COUNTDOWNS) countdownSec else 3,
    )

    /** JSON để gửi kèm Intent (màn Tùy chỉnh hiển thị → cửa sổ nổi). */
    fun toJson(): String = IntentJson.encodeToString(serializer(), this)

    companion object {
        private val IntentJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun fromJson(s: String): OverlayConfig? =
            runCatching { IntentJson.decodeFromString(serializer(), s) }.getOrNull()

        const val MIN_WPM = 60
        const val MAX_WPM = 600
        val COUNTDOWNS = listOf(0, 3, 5, 10)
        val LOOP_DELAYS = listOf(0, 5, 8, 15)
        val TEXT_COLORS = listOf(0xFFFFFFFF, 0xFFFFF3C4, 0xFFBDF4DA, 0xFFC9DBFF, 0xFFFFD6C9)
    }
}

/** Câu trả lời khảo sát S02. */
data class SurveyAnswers(
    val purpose: String? = null,   // live | short | talk | meet
    val frequency: String? = null, // daily | weekly | some
    val pain: String? = null,      // forget | eyes | cover | slow
)
