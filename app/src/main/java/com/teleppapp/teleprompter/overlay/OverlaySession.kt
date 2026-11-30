package com.teleppapp.teleprompter.overlay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.util.TextUtils

/** Yêu cầu nhảy trong chế độ văn bản: về câu trước / tới câu sau. */
enum class JumpDirection { BACK, FORWARD }

/**
 * Trạng thái một lần chạy cửa sổ nổi (S15/S16). Compose đọc trực tiếp các state này;
 * hẹn giờ đếm ngược và tự lặp chạy trên scope của Service.
 */
class OverlaySession(
    val scriptId: String,
    val title: String,
    val mode: ScriptMode,
    val body: String,
    val cards: List<String>,
    initialConfig: OverlayConfig,
    val hapticsEnabled: Boolean,
    startPosition: Int,
    private val scope: CoroutineScope,
    private val onPlayingChanged: (playing: Boolean, userAction: Boolean) -> Unit,
) {
    var config by mutableStateOf(initialConfig)

    var playing by mutableStateOf(false)
        private set

    /** Số đang đếm ngược 3-2-1 (0 = không đếm). */
    var countdown by mutableIntStateOf(0)
        private set

    /** Đã chạy hết kịch bản: hiện panel S16. */
    var finished by mutableStateOf(false)
        private set

    /** Người dùng bấm "Kết thúc" ở S16: dừng ở cuối, giữ cửa sổ. */
    var endedByUser by mutableStateOf(false)
        private set

    /** Số giây còn lại trước khi tự chạy lại (0 = không tự lặp). */
    var loopRemaining by mutableIntStateOf(0)
        private set

    var dimmed by mutableStateOf(false)

    /** Thẻ đang hiện dài hơn khung: vuốt dọc dành để cuộn thẻ thay vì kéo cửa sổ. */
    var cardOverflows = false

    /** Đang hỏi "Tắt cửa sổ nổi?" sau khi bấm X. */
    var confirmClose by mutableStateOf(false)
        private set
    private var resumeAfterConfirm = false

    /** Bấm X: tạm dừng và hỏi lại trước khi tắt. */
    fun askClose() {
        touch()
        resumeAfterConfirm = playing || countdown > 0
        pause()
        confirmClose = true
    }

    /** Chọn "Huỷ": đóng hộp hỏi, đang chạy dở thì chạy tiếp. */
    fun cancelClose() {
        touch()
        confirmClose = false
        if (resumeAfterConfirm) setPlaying(true, userAction = true)
        resumeAfterConfirm = false
    }
    var showQuickSettings by mutableStateOf(false)
        private set

    /** Nút chỉnh nhanh (cỡ chữ / nền): mở ra thì tạm dừng để chỉnh mà chữ không chạy mất. */
    fun toggleQuickSettings() {
        touch()
        showQuickSettings = !showQuickSettings
        if (showQuickSettings) {
            pause()
            // Đã chạy xong: huỷ đếm ngược tự chạy lại để người dùng chỉnh thoải mái.
            loopJob?.cancel()
            loopRemaining = 0
        }
    }

    /** Tiến độ 0..1 (cập nhật từ vòng cuộn hoặc đồng hồ thẻ). */
    var progress by mutableFloatStateOf(0f)

    // ---- Chế độ thẻ ----
    var cardIndex by mutableIntStateOf(if (mode == ScriptMode.CARDS) startPosition.coerceIn(0, (cards.size - 1).coerceAtLeast(0)) else 0)
    /** Thời gian đã hiện thẻ hiện tại (ms). */
    var cardElapsedMs by mutableLongStateOf(0L)

    // ---- Chế độ văn bản ----
    /** Vị trí ký tự để khôi phục khi mở lại; -1 sau khi đã áp dụng. */
    var restoreCharOffset by mutableIntStateOf(if (mode == ScriptMode.TEXT) startPosition else -1)
    /** Ký tự đang ở dòng đọc (để lưu lastPosition). */
    var currentCharOffset by mutableIntStateOf(0)
    var jumpRequest by mutableStateOf<Pair<JumpDirection, Long>?>(null)
    /** Tăng mỗi lần chạy lại từ đầu để vòng cuộn về 0. */
    var restartToken by mutableIntStateOf(0)
        private set

    var lastInteraction by mutableLongStateOf(System.currentTimeMillis())

    private var countdownJob: Job? = null
    private var loopJob: Job? = null

    val totalCards get() = cards.size

    /** Vị trí ký tự đầu mỗi từ trong [body], để đếm số từ đã đọc mà không cắt chuỗi mỗi khung hình. */
    private val wordStarts: IntArray = Regex("\\S+").findAll(body).map { it.range.first }.toList().toIntArray()
    val totalWords get() = wordStarts.size

    /** Số từ đã chạy qua dòng đọc (chế độ văn bản). */
    fun wordsRead(): Int {
        if (finished || progress >= 1f) return totalWords
        var lo = 0
        var hi = wordStarts.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (wordStarts[mid] < currentCharOffset) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun cardDurationMs(index: Int): Long =
        TextUtils.cardSeconds(cards.getOrElse(index) { "" }, config.wpm) * 1000L

    fun touch() {
        lastInteraction = System.currentTimeMillis()
        dimmed = false
    }

    /** Mở cửa sổ: tự phát (có đếm ngược) nếu bật autoPlay. */
    fun begin() {
        if (config.autoPlay) startWithCountdown(userAction = false)
    }

    /** Nút "Phát với thiết lập này": luôn đếm ngược (mặc định 3 giây nếu đang tắt) rồi chạy từ đầu. */
    fun beginFromStart() {
        startWithCountdown(userAction = false, seconds = config.countdownSec.takeIf { it > 0 } ?: 3)
    }

    private fun startWithCountdown(userAction: Boolean, seconds: Int = config.countdownSec) {
        countdownJob?.cancel()
        val n = seconds
        if (n <= 0) {
            setPlaying(true, userAction)
            return
        }
        countdownJob = scope.launch {
            for (i in n downTo 1) {
                countdown = i
                delay(1000)
            }
            countdown = 0
            setPlaying(true, userAction)
        }
    }

    fun togglePlay() {
        touch()
        when {
            finished || endedByUser -> restart()
            countdown > 0 -> {
                countdownJob?.cancel(); countdown = 0
            }
            playing -> setPlaying(false, userAction = true)
            else -> setPlaying(true, userAction = true)
        }
    }

    fun pause() {
        countdownJob?.cancel(); countdown = 0
        setPlaying(false, userAction = false)
    }

    private fun setPlaying(value: Boolean, userAction: Boolean) {
        if (playing == value) return
        playing = value
        onPlayingChanged(value, userAction)
    }

    fun previous() {
        touch()
        if (finished || endedByUser) clearFinish()
        if (mode == ScriptMode.CARDS) {
            cardIndex = (cardIndex - 1).coerceAtLeast(0)
            cardElapsedMs = 0
            updateCardProgress()
        } else {
            jumpRequest = JumpDirection.BACK to System.nanoTime()
        }
    }

    fun next() {
        touch()
        if (mode == ScriptMode.CARDS) {
            if (cardIndex >= cards.size - 1) {
                onReachedEnd()
            } else {
                cardIndex++
                cardElapsedMs = 0
                updateCardProgress()
            }
        } else {
            jumpRequest = JumpDirection.FORWARD to System.nanoTime()
        }
    }

    /** Đồng hồ thẻ hết giờ: sang thẻ sau mà không làm sáng lại cửa sổ. */
    fun autoAdvance() {
        if (cardIndex >= cards.size - 1) {
            onReachedEnd()
        } else {
            cardIndex++
            cardElapsedMs = 0
            updateCardProgress()
        }
    }

    fun updateCardProgress() {
        if (cards.isEmpty()) return
        val frac = (cardElapsedMs.toFloat() / cardDurationMs(cardIndex)).coerceIn(0f, 1f)
        progress = ((cardIndex + frac) / cards.size).coerceIn(0f, 1f)
    }

    /** Gọi khi chạy hết kịch bản. */
    fun onReachedEnd() {
        if (finished) return
        setPlaying(false, userAction = false)
        finished = true
        progress = 1f
        val delaySec = config.loopDelaySec
        loopJob?.cancel()
        if (delaySec > 0) {
            loopJob = scope.launch {
                for (i in delaySec downTo 1) {
                    loopRemaining = i
                    delay(1000)
                }
                loopRemaining = 0
                restart()
            }
        }
    }

    /** "Bắt đầu lại": về đầu và chạy, có đếm ngược nếu bật. */
    fun restart() {
        clearFinish()
        cardIndex = 0
        cardElapsedMs = 0
        progress = 0f
        restoreCharOffset = -1
        restartToken++
        startWithCountdown(userAction = false)
    }

    /** "Kết thúc": dừng và giữ cửa sổ. */
    fun endAtFinish() {
        loopJob?.cancel()
        loopRemaining = 0
        finished = false
        endedByUser = true
    }

    private fun clearFinish() {
        loopJob?.cancel()
        loopRemaining = 0
        finished = false
        endedByUser = false
    }

    /** Vị trí để lưu vào lastPosition. */
    fun positionToSave(): Int = when {
        finished || endedByUser -> 0
        mode == ScriptMode.CARDS -> cardIndex
        else -> currentCharOffset
    }

    fun dispose() {
        countdownJob?.cancel()
        loopJob?.cancel()
    }
}
