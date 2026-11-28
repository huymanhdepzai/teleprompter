package com.teleppapp.teleprompter.data.ai

import android.util.Log
import com.teleppapp.teleprompter.util.LocalizedException
import com.teleppapp.teleprompter.R
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.teleppapp.teleprompter.BuildConfig
import com.teleppapp.teleprompter.data.EntitlementRepository
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import com.teleppapp.teleprompter.firebase.FirebaseStatus
import com.teleppapp.teleprompter.util.TextUtils
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

enum class AiAction { CREATE, OPTIMIZE }

/** Loại nội dung ở S10: Livestream (chia thẻ) hoặc Video ngắn (văn bản cuộn). */
enum class ContentKind { LIVE, SHORT }

data class AiRequest(
    val action: AiAction,
    val format: ScriptMode,
    val input: String,
    val instruction: String? = null,
    val kind: ContentKind = ContentKind.LIVE,
    val targetSeconds: Int = 60,
    /** Ngôn ngữ app đang dùng (BCP 47, ví dụ "vi-VN"); AI viết kịch bản bằng ngôn ngữ này. Repository tự điền. */
    val locale: String = "",
    /** Tệp người dùng đính kèm làm nguồn dữ kiện (ảnh, PDF gửi nguyên tệp; Word/TXT gửi chữ). */
    val attachments: List<AiAttachment> = emptyList(),
)

/** Một tệp đính kèm: có [bytes] (ảnh, PDF) hoặc [text] (chữ đã trích từ Word/TXT/CSV). */
class AiAttachment(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray? = null,
    val text: String? = null,
)

/** Kết quả theo schema JSON của đặc tả. Luôn có cả body và cards để đổi tab không tốn lượt. */
data class AiResult(
    val title: String,
    val format: ScriptMode,
    val body: String,
    val cards: List<String>,
    val estimatedSeconds: Int,
    /** Con số xuất hiện trong kết quả mà không có trong đầu vào: tô vàng để người dùng kiểm tra. */
    val newNumbers: Set<String> = emptySet(),
    /** true khi chạy bản mô phỏng ngoại tuyến (chưa cấu hình Firebase). */
    val isDemo: Boolean = false,
)

/** Lỗi AI; thông báo là id chuỗi để hiện theo ngôn ngữ của app. */
sealed class AiException(id: Int, vararg args: Any) : LocalizedException(id, *args) {
    class Network : AiException(R.string.ai_error_network)
    class OutOfCredits(val limit: Int) : AiException(R.string.ai_error_out_of_credits, limit)
    class ServiceBusy : AiException(R.string.ai_error_busy)
    class BadResponse : AiException(R.string.ai_error_bad_response)
}

/** Nơi gọi mô hình thật sự (Firebase AI Logic hoặc bản mô phỏng). */
interface AiEngine {
    suspend fun generate(request: AiRequest): AiResult
}

@Singleton
class AiRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val entitlement: EntitlementRepository,
    private val firebaseEngine: FirebaseAiEngine,
    private val demoEngine: DemoAiEngine,
) {
    val dailyLimit: Int = BuildConfig.AI_DAILY_LIMIT

    /** Số lượt còn lại hôm nay (chỉ để hiển thị). */
    val remainingToday: Flow<Int> = settings.aiUsedToday.map { (dailyLimit - it).coerceAtLeast(0) }

    val isDemo: Boolean get() = !FirebaseStatus.isConfigured

    suspend fun run(input: AiRequest): AiResult {
        // Lấy ngôn ngữ hiện tại mỗi lần gọi (người dùng có thể đổi ngôn ngữ app giữa chừng).
        val request = if (input.locale.isNotEmpty()) input
        else input.copy(locale = context.resources.configuration.locales[0].toLanguageTag())
        if (!entitlement.isPro.value && remainingToday.first() <= 0) throw AiException.OutOfCredits(dailyLimit)
        val engine: AiEngine = if (FirebaseStatus.isConfigured) firebaseEngine else demoEngine
        val raw = try {
            engine.generate(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "AI network error", e)
            throw AiException.Network()
        } catch (e: Exception) {
            Log.w(TAG, "AI request failed", e)
            val msg = (e.message ?: "") + (e.cause?.message ?: "")
            when {
                msg.contains("Unable to resolve host", true) || msg.contains("timeout", true) ||
                    msg.contains("network", true) -> throw AiException.Network()
                msg.contains("quota", true) || msg.contains("429") || msg.contains("RESOURCE_EXHAUSTED") ||
                    msg.contains("503") -> throw AiException.ServiceBusy()
                else -> throw AiException.BadResponse()
            }
        }
        settings.consumeAiCredit()
        return postProcess(request, raw)
    }

    /** Dọn kết quả và đánh dấu con số mới (kiểm tra thật lời hứa "không bịa giá"). */
    private fun postProcess(request: AiRequest, r: AiResult): AiResult {
        val cards = r.cards.map { it.trim() }.filter { it.isNotEmpty() }.take(60)
        val body = r.body.trim().ifEmpty { TextUtils.joinCards(cards) }
        val finalCards = cards.ifEmpty { TextUtils.splitIntoCards(body) }
        val attachedText = request.attachments.mapNotNull { it.text }.joinToString(" ")
        val inputNumbers = TextUtils.numbers(request.input + " " + (request.instruction ?: "") + " " + attachedText)
        val outNumbers = TextUtils.numbers(body + " " + finalCards.joinToString(" "))
        val wpm = 140
        return r.copy(
            title = r.title.trim().ifEmpty { guessTitle(request.input, context.getString(R.string.ai_default_title)) }.take(80),
            body = body.take(TextUtils.MAX_SCRIPT_CHARS),
            cards = finalCards,
            estimatedSeconds = if (request.format == ScriptMode.CARDS) TextUtils.cardsSeconds(finalCards, wpm)
            else TextUtils.textSeconds(TextUtils.wordCount(body), wpm),
            newNumbers = outNumbers - inputNumbers,
        )
    }

    companion object {
        private const val TAG = "AiRepository"

        fun guessTitle(input: String, fallback: String): String {
            val first = input.trim().lineSequence().firstOrNull().orEmpty()
                .split(Regex("[,.;:!?\\n]")).firstOrNull().orEmpty().trim()
            val words = first.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(8)
            return if (words.isEmpty()) fallback else words.joinToString(" ").replaceFirstChar { it.uppercase() }
        }
    }
}
