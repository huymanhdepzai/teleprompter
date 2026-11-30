package com.teleppapp.teleprompter.overlay

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.teleppapp.teleprompter.data.model.OverlayAlign
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.model.OverlayFontWeight
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.ui.theme.BeVietnamPro
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.util.TextUtils
import androidx.compose.runtime.withFrameNanos
import kotlin.math.roundToInt
import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource

/** Cửa sổ chứa giao diện nổi: nhận tọa độ màn hình (rawX/rawY) để kéo và đổi kích thước. */
interface OverlayWindowHost {
    fun beginMove(rawX: Float, rawY: Float)
    fun moveTo(rawX: Float, rawY: Float)
    fun beginResize(rawX: Float, rawY: Float)
    fun resizeTo(rawX: Float, rawY: Float)
    fun endGesture()
    fun close()
    fun onConfigChanged(config: OverlayConfig)
}

private val OverlayAccent = TeleColors.PrimaryOnDark

/** Nền nút tua dưới khung chữ: tối đặc để vẫn thấy rõ trên mọi ứng dụng phía sau. */
private val ControlBg = Color(0xE6101216)

/** S15 – cửa sổ nổi đang chạy, S16 – hết kịch bản. Luôn nền tối trong suốt. */
@Composable
fun OverlayContent(session: OverlaySession, host: OverlayWindowHost) {
    val view = LocalView.current
    val haptic: () -> Unit = {
        if (session.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    val config = session.config

    // Tự mờ sau 3 giây không chạm (chỉ khi đang chạy).
    LaunchedEffect(session.lastInteraction, session.playing) {
        if (session.playing) {
            delay(3_000)
            session.dimmed = true
        }
    }

    // Nền giữ nguyên độ đậm khi chạy để chữ luôn dễ đọc; chỉ thanh điều khiển ẩn đi khi tự mờ.
    val bgAlpha by animateFloatAsState(
        if (session.playing) config.bgAlpha else (config.bgAlpha + 0.15f).coerceAtMost(0.95f),
        label = "bg",
    )
    val chromeAlpha by animateFloatAsState(if (session.dimmed) 0f else 1f, label = "chrome")
    val baseBg = Color(0xFF101216)

    // Nút điều khiển nằm dưới khung chữ, luôn hiện; mờ đi khi chữ đang chạy nhưng vẫn bấm được.
    val running = session.playing || session.countdown > 0
    val controlsAlpha by animateFloatAsState(if (running) 0.4f else 1f, label = "controls")

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    // Chạm vào khung chữ: hiện lại. Khi đang mờ, chạm đầu tiên chỉ để hiện lại, không bấm nhầm nút.
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press) {
                                val wasDimmed = session.dimmed
                                session.touch()
                                if (wasDimmed) event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .clip(RoundedCornerShape(22.dp))
                .background(baseBg.copy(alpha = bgAlpha))
                .border(1.dp, Color.White.copy(alpha = 0.14f * chromeAlpha), RoundedCornerShape(22.dp)),
        ) {
            // Vùng chữ chiếm toàn bộ khung; thanh trên nổi đè lên và ẩn đi khi tự mờ.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { haptic(); session.togglePlay() })
                    },
            ) {
                if (session.mode == ScriptMode.CARDS) {
                    CardsArea(session, topInset = HeaderHeight * chromeAlpha, bottomInset = 8.dp)
                } else {
                    TextScroller(session)
                }
            }

            // Bảng "Đã hết" nằm dưới thanh trên để vẫn bấm được nút chỉnh (cỡ chữ / nền) khi đã chạy xong.
            if (session.finished) EndPanel(session, haptic)

            // Thanh trên: nền chuyển sắc để nút và chữ không lẫn vào nhau.
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .alpha(chromeAlpha)
                    .background(Brush.verticalGradient(listOf(baseBg.copy(alpha = 0.92f), baseBg.copy(alpha = 0.6f), Color.Transparent))),
            ) {
                Header(session, host, haptic, Modifier)
                AnimatedVisibility(session.showQuickSettings && !session.dimmed, enter = fadeIn(), exit = fadeOut()) {
                    QuickSettings(session, host, haptic)
                }
                Spacer(Modifier.height(10.dp))
            }

            // Thanh trên ẩn đi thì hiện nhãn đếm ở góc phải.
            if (chromeAlpha < 1f) CountBadge(session, Modifier.align(Alignment.TopEnd).alpha(1f - chromeAlpha))

            // Thanh tiến độ mảnh sát mép dưới khung chữ.
            ProgressBar(session.progress, Modifier.align(Alignment.BottomCenter).alpha(chromeAlpha.coerceAtLeast(0.5f)))

            if (session.countdown > 0) CountdownOverlay(session.countdown)
            if (session.confirmClose) CloseConfirmPanel(session, host, haptic)

            // Góc kéo để đổi kích thước.
            ResizeHandle(host, Modifier.align(Alignment.BottomEnd).alpha(chromeAlpha))
        }

        Controls(session, haptic, Modifier.height(ControlsHeight).alpha(controlsAlpha))
    }
}

/** Độ đậm của các dòng ngoài dòng đọc (dòng trên đã đọc, dòng dưới chưa tới). */
private const val UpcomingAlpha = 0.35f

/** Lớp đỏ đánh dấu dòng đang đọc. */
private val ReadingRed = Color(0xFFFF3B30)
private const val ReadingBandAlpha = 0.42f

/** Chiều cao gần đúng của thanh trên; OverlayService dùng để tính chiều cao mặc định vừa 3 dòng. */
val HeaderHeight = 58.dp
/** Cỡ nút trên thanh trên. */
private val HeaderButton = 46.dp
/** Dải nút dưới khung chữ; OverlayService cộng thêm phần này vào chiều cao cửa sổ. */
val ControlsHeight = 76.dp

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.rawDrag(
    onStart: (Float, Float) -> Unit,
    onMove: (Float, Float) -> Unit,
    onEnd: () -> Unit,
): Modifier = pointerInteropFilter { e ->
    when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> onStart(e.rawX, e.rawY)
        MotionEvent.ACTION_MOVE -> onMove(e.rawX, e.rawY)
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onEnd()
    }
    true
}

/** "555/1000 từ" ở chế độ văn bản, "3/7 thẻ" ở chế độ thẻ. */
@Composable
private fun progressCountLabel(session: OverlaySession): String =
    if (session.mode == ScriptMode.CARDS) {
        stringResource(R.string.overlay_count_cards, (session.cardIndex + 1).coerceAtMost(session.totalCards), session.totalCards)
    } else {
        stringResource(R.string.overlay_count_words, session.wordsRead(), session.totalWords)
    }

/** Nhãn đếm nhỏ ở góc, hiện khi thanh trên đã tự ẩn để vẫn biết đang tới đâu. */
@Composable
private fun CountBadge(session: OverlaySession, modifier: Modifier) {
    Text(
        progressCountLabel(session),
        color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold, fontFamily = BeVietnamPro, maxLines = 1,
        modifier = modifier
            .padding(top = 8.dp, end = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun Header(session: OverlaySession, host: OverlayWindowHost, haptic: () -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val button = if (maxWidth < 280.dp) 40.dp else HeaderButton
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                progressCountLabel(session), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                fontFamily = BeVietnamPro, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            RoundButton("−", stringResource(R.string.overlay_slower), button) {
                haptic(); session.touch()
                session.config = session.config.copy(wpm = (session.config.wpm - 10).coerceAtLeast(OverlayConfig.MIN_WPM))
                host.onConfigChanged(session.config)
            }
            Text(
                "%d".format(session.config.wpm), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                fontFamily = BeVietnamPro, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 38.dp),
            )
            RoundButton("+", stringResource(R.string.overlay_faster), button) {
                haptic(); session.touch()
                session.config = session.config.copy(wpm = (session.config.wpm + 10).coerceAtMost(OverlayConfig.MAX_WPM))
                host.onConfigChanged(session.config)
            }
            IconTap(Icons.Rounded.Tune, stringResource(R.string.overlay_quick_settings), button) {
                haptic(); session.toggleQuickSettings()
            }
            IconTap(Icons.Rounded.Close, stringResource(R.string.overlay_close), button) { haptic(); session.askClose() }
        }
    }
}

@Composable
private fun QuickSettings(session: OverlaySession, host: OverlayWindowHost, haptic: () -> Unit) {
    fun change(c: OverlayConfig) {
        haptic(); session.touch()
        if (c.fontSizeSp != session.config.fontSizeSp) session.restoreCharOffset = session.currentCharOffset
        session.config = c.clamped()
        host.onConfigChanged(session.config)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Stepper(stringResource(R.string.overlay_text_size), "%d".format(session.config.fontSizeSp), Modifier.weight(1f),
            onMinus = { change(session.config.copy(fontSizeSp = session.config.fontSizeSp - 2)) },
            onPlus = { change(session.config.copy(fontSizeSp = session.config.fontSizeSp + 2)) })
        Stepper(stringResource(R.string.overlay_background), stringResource(R.string.setup_percent, (session.config.bgAlpha * 100).roundToInt()), Modifier.weight(1f),
            onMinus = { change(session.config.copy(bgAlpha = session.config.bgAlpha - 0.05f)) },
            onPlus = { change(session.config.copy(bgAlpha = session.config.bgAlpha + 0.05f)) })
    }
}

@Composable
private fun Stepper(label: String, value: String, modifier: Modifier, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(TeleColors.OverlayControl)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton("−", stringResource(R.string.overlay_decrease, label), 32.dp, onMinus)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontFamily = BeVietnamPro)
            Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = BeVietnamPro)
        }
        RoundButton("+", stringResource(R.string.overlay_increase, label), 32.dp, onPlus)
    }
}

private fun overlayTextStyle(config: OverlayConfig, sizeSp: Int = config.fontSizeSp) = TextStyle(
    fontFamily = BeVietnamPro,
    fontSize = sizeSp.sp,
    lineHeight = (sizeSp * 1.35f).sp,
    fontWeight = when (config.fontWeight) {
        OverlayFontWeight.NORMAL -> FontWeight.Normal
        OverlayFontWeight.MEDIUM -> FontWeight.SemiBold
        OverlayFontWeight.BOLD -> FontWeight.Bold
    },
    color = Color(config.textColor.toInt()),
    textAlign = when (config.align) {
        OverlayAlign.START -> TextAlign.Start
        OverlayAlign.CENTER -> TextAlign.Center
        OverlayAlign.END -> TextAlign.End
    },
)

/** Chế độ thẻ: thẻ đang đọc lớn, đậm, có vạch nhấn; thẻ tiếp theo mờ bên dưới. */
@Composable
private fun CardsArea(session: OverlaySession, topInset: Dp, bottomInset: Dp) {
    LaunchedEffect(session.playing, session.cardIndex, session.config.wpm) {
        if (!session.playing) return@LaunchedEffect
        var last = 0L
        while (isActive && session.playing) {
            withFrameNanos { t ->
                if (last != 0L) session.cardElapsedMs += (t - last) / 1_000_000
                last = t
            }
            session.updateCardProgress()
            if (session.cardElapsedMs >= session.cardDurationMs(session.cardIndex)) session.autoAdvance()
        }
    }
    val current = session.cards.getOrElse(session.cardIndex) { "" }
    val next = session.cards.getOrNull(session.cardIndex + 1)
    val loop = session.config.loopDelaySec
    val mirror = if (session.config.mirror) Modifier.graphicsLayer { scaleX = -1f } else Modifier
    // Nội dung thẻ nằm giữa khung theo chiều dọc; thẻ dài quá khung thì vẫn cuộn được.
    val cardScroll = rememberScrollState()
    LaunchedEffect(cardScroll.maxValue) { session.cardOverflows = cardScroll.maxValue > 0 }
    LaunchedEffect(session.cardIndex) { cardScroll.scrollTo(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val minH = maxHeight
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(cardScroll)
            .heightIn(min = minH)
            .padding(start = 18.dp, end = 18.dp, top = 8.dp + topInset, bottom = 4.dp + bottomInset)
            .then(mirror),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .width(4.dp)
                    .height(with(LocalDensity.current) { (session.config.fontSizeSp * 1.35f).sp.toDp() })
                    .background(OverlayAccent, RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                current,
                style = overlayTextStyle(session.config).copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(
                R.string.overlay_next_prefix,
                next ?: if (loop > 0) stringResource(R.string.overlay_end_loop, loop) else stringResource(R.string.overlay_end),
            ),
            color = TeleColors.OverlayTextNext, fontSize = 16.sp, lineHeight = 22.sp, fontFamily = BeVietnamPro,
            maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
    }
    }
}

/**
 * Chế độ văn bản cuộn. Dòng đang đọc nằm giữa vùng chữ (dưới thanh trên), rõ nhất và có lớp đỏ chuyển sắc
 * theo căn lề; các dòng phía trên và dưới để mờ.
 * Tốc độ (px/giây) = chiều cao chữ đã dàn trang ÷ thời lượng (số từ ÷ wpm × 60).
 * Kéo một ngón là di chuyển cửa sổ (OverlayTouchFrame); lùi/tới bằng nút tua; chạm đúp để dừng/phát.
 */
@Composable
private fun TextScroller(session: OverlaySession) {
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val body = session.body
    val sentenceStarts = remember(body) {
        buildList {
            add(0)
            Regex("(?<=[.!?…])\\s+|\n+").findAll(body).forEach { add(it.range.last + 1) }
        }.distinct().filter { it < body.length }
    }

    // Khôi phục vị trí (mở lại kịch bản đang đọc dở, hoặc sau khi đổi cỡ chữ).
    LaunchedEffect(layout, session.restoreCharOffset) {
        val l = layout ?: return@LaunchedEffect
        val offset = session.restoreCharOffset
        if (offset in 1 until body.length) {
            scroll.scrollTo(l.getLineTop(l.getLineForOffset(offset)).roundToInt())
        }
        if (offset >= 0) session.restoreCharOffset = -1
    }
    LaunchedEffect(session.restartToken) {
        if (session.restartToken > 0) scroll.scrollTo(0)
    }
    // Vòng cuộn mượt theo khung hình.
    LaunchedEffect(session.playing, session.config.wpm, layout) {
        val l = layout ?: return@LaunchedEffect
        if (!session.playing) return@LaunchedEffect
        val seconds = TextUtils.textSeconds(TextUtils.wordCount(body), session.config.wpm).coerceAtLeast(1)
        val pxPerSec = l.size.height.toFloat() / seconds
        var last = 0L
        while (isActive && session.playing) {
            withFrameNanos { t ->
                if (last != 0L) scroll.dispatchRawDelta(pxPerSec * (t - last) / 1_000_000_000f)
                last = t
            }
            if (scroll.maxValue > 0 && scroll.value >= scroll.maxValue) {
                session.onReachedEnd()
                break
            }
        }
    }
    // Tiến độ và vị trí ký tự ở dòng đọc.
    LaunchedEffect(layout) {
        val l = layout ?: return@LaunchedEffect
        snapshotFlow { scroll.value to scroll.maxValue }.collect { (v, max) ->
            session.progress = if (max > 0) v.toFloat() / max else 0f
            session.currentCharOffset = l.getOffsetForPosition(Offset(1f, v.toFloat() + 1f))
        }
    }
    // Lùi về câu trước / tới câu sau.
    LaunchedEffect(session.jumpRequest) {
        val (dir, _) = session.jumpRequest ?: return@LaunchedEffect
        val l = layout ?: return@LaunchedEffect
        val cur = session.currentCharOffset
        val target = when (dir) {
            JumpDirection.BACK -> sentenceStarts.lastOrNull { it < cur - 1 } ?: 0
            JumpDirection.FORWARD -> sentenceStarts.firstOrNull { it > cur + 1 } ?: return@LaunchedEffect
        }
        scroll.animateScrollTo(l.getLineTop(l.getLineForOffset(target)).roundToInt())
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxHeight: Dp = maxHeight
        val markerH = with(LocalDensity.current) { (session.config.fontSizeSp * 1.35f).sp.toDp() }
        // Dòng đọc nằm giữa phần khung dưới thanh trên: cửa sổ vừa 3 dòng thì có 1 dòng trên, 1 dòng dưới.
        val readingLine: Dp = (HeaderHeight + (boxHeight - HeaderHeight - markerH) / 2)
            .coerceAtMost((boxHeight - markerH).coerceAtLeast(0.dp))
            .coerceAtLeast(0.dp)
        val mirror = if (session.config.mirror) Modifier.graphicsLayer { scaleX = -1f } else Modifier
        val density = LocalDensity.current

        // Lớp đỏ ở dòng đọc, đậm phía lề chữ rồi nhạt dần (căn giữa thì đậm ở giữa, nhạt ra hai bên).
        val bandPad = 3.dp
        val red = ReadingRed.copy(alpha = ReadingBandAlpha)
        val clear = ReadingRed.copy(alpha = 0f)
        val align = when {
            !session.config.mirror -> session.config.align
            session.config.align == OverlayAlign.START -> OverlayAlign.END
            session.config.align == OverlayAlign.END -> OverlayAlign.START
            else -> OverlayAlign.CENTER
        }
        val bandBrush = when (align) {
            OverlayAlign.START -> Brush.horizontalGradient(0f to red, 0.75f to red.copy(alpha = ReadingBandAlpha * 0.25f), 1f to clear)
            OverlayAlign.CENTER -> Brush.horizontalGradient(0f to clear, 0.5f to red, 1f to clear)
            OverlayAlign.END -> Brush.horizontalGradient(0f to clear, 0.25f to red.copy(alpha = ReadingBandAlpha * 0.25f), 1f to red)
        }
        Box(
            Modifier
                .padding(top = (readingLine - bandPad).coerceAtLeast(0.dp), start = 6.dp, end = 6.dp)
                .fillMaxWidth()
                .height(markerH + bandPad * 2)
                .clip(RoundedCornerShape(10.dp))
                .background(bandBrush),
        )
        // Vạch đỏ đậm ở mép lề chữ (căn giữa thì không cần).
        if (align != OverlayAlign.CENTER) {
            Box(
                Modifier
                    .align(if (align == OverlayAlign.START) Alignment.TopStart else Alignment.TopEnd)
                    .padding(top = readingLine, start = 6.dp, end = 6.dp)
                    .width(4.dp)
                    .height(markerH)
                    .background(ReadingRed, RoundedCornerShape(2.dp)),
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                // Chỉ dòng đọc hiện rõ; dòng trên (đã đọc) và dòng dưới (chưa tới) để mờ.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val h = size.height.coerceAtLeast(1f)
                    val fade = with(density) { 8.dp.toPx() } / h
                    val clearStart = with(density) { (readingLine - bandPad).toPx() } / h
                    val clearEnd = with(density) { (readingLine + markerH + bandPad).toPx() } / h
                    val dim = Color.Black.copy(alpha = UpcomingAlpha)
                    drawRect(
                        Brush.verticalGradient(
                            0f to dim,
                            (clearStart - fade).coerceIn(0f, 1f) to dim,
                            clearStart.coerceIn(0f, 1f) to Color.Black,
                            clearEnd.coerceIn(0f, 1f) to Color.Black,
                            (clearEnd + fade).coerceIn(0f, 1f) to dim,
                            1f to dim,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
                .verticalScroll(scroll, enabled = false)
                .padding(horizontal = 18.dp)
                .then(mirror),
        ) {
            Spacer(Modifier.height(readingLine))
            Text(
                body,
                style = overlayTextStyle(session.config),
                onTextLayout = { layout = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(boxHeight - readingLine))
        }
    }
}

@Composable
private fun ProgressBar(progress: Float, modifier: Modifier) {
    Box(
        modifier
            .padding(start = 22.dp, end = 22.dp, bottom = 6.dp)
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.16f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(3.dp)
                .background(OverlayAccent),
        )
    }
}

@Composable
private fun Controls(session: OverlaySession, haptic: () -> Unit, modifier: Modifier) {
    val isCards = session.mode == ScriptMode.CARDS
    Row(
        modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIcon(Icons.Rounded.SkipPrevious, stringResource(if (isCards) R.string.overlay_prev_card else R.string.overlay_prev_sentence), 52.dp, ControlBg) {
            haptic(); session.previous()
        }
        val playing = session.playing || session.countdown > 0
        CircleIcon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (playing) R.string.overlay_pause else R.string.overlay_resume), 64.dp, TeleColors.Primary,
        ) { haptic(); session.togglePlay() }
        CircleIcon(Icons.Rounded.SkipNext, stringResource(if (isCards) R.string.overlay_next_card else R.string.overlay_next_sentence), 52.dp, ControlBg) {
            haptic(); session.next()
        }
    }
}

@Composable
private fun CountdownOverlay(n: Int) {
    Box(Modifier.fillMaxSize().background(Color(0x99101216)), contentAlignment = Alignment.Center) {
        Text(n.toString(), color = Color.White, fontSize = 96.sp, fontWeight = FontWeight.Bold, fontFamily = BeVietnamPro)
    }
}

/** S16 – Hết kịch bản: tự chạy lại sau N giây; "Bắt đầu lại" / "Kết thúc". */
@Composable
private fun EndPanel(session: OverlaySession, haptic: () -> Unit) {
    // Chừa chỗ cho thanh trên (vẫn hiện và bấm được phía trên bảng này).
    Box(
        Modifier.fillMaxSize().background(Color(0xE6101216)).padding(top = HeaderHeight),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            Text(stringResource(R.string.overlay_finished_title), color = Color.White, textAlign = TextAlign.Center, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = BeVietnamPro)
            if (session.loopRemaining > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    pluralStringResource(R.plurals.overlay_restart_in, session.loopRemaining, session.loopRemaining),
                    color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp, fontFamily = BeVietnamPro,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.overlay_restart), filled = true) { haptic(); session.restart() }
                PillButton(stringResource(R.string.overlay_finish), filled = false) { haptic(); session.endAtFinish() }
            }
        }
    }
}

/** Hộp hỏi lại trước khi tắt cửa sổ nổi; chặn chạm xuống phần chữ bên dưới. */
@Composable
private fun CloseConfirmPanel(session: OverlaySession, host: OverlayWindowHost, haptic: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE6101216))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
            Text(
                stringResource(R.string.overlay_close_confirm_title), color = Color.White, textAlign = TextAlign.Center,
                fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = BeVietnamPro,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.action_cancel), filled = false) { haptic(); session.cancelClose() }
                PillButton(stringResource(R.string.overlay_close_confirm_ok), filled = true) { haptic(); host.close() }
            }
        }
    }
}

@Composable
private fun PillButton(text: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (filled) TeleColors.Primary else Color.Transparent)
            .border(1.dp, if (filled) Color.Transparent else Color.White.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .pointerInput(onClick) { detectTapGestures { onClick() } }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = BeVietnamPro)
    }
}

@Composable
private fun RoundButton(symbol: String, description: String, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(TeleColors.OverlayControl)
            .semantics { contentDescription = description }
            .pointerInput(onClick) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color.White, fontSize = if (size >= 40.dp) 24.sp else 18.sp, fontFamily = BeVietnamPro)
    }
}

@Composable
private fun IconTap(icon: ImageVector, description: String, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .semantics { contentDescription = description }
            .pointerInput(onClick) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

@Composable
private fun CircleIcon(icon: ImageVector, description: String, size: Dp, bg: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .semantics { contentDescription = description }
            .pointerInput(onClick) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
    }
}

@SuppressLint("ModifierParameter")
@Composable
private fun ResizeHandle(host: OverlayWindowHost, modifier: Modifier) {
    val desc = stringResource(R.string.overlay_drag_resize)
    Box(
        modifier
            .size(28.dp)
            .semantics { contentDescription = desc }
            .rawDrag(host::beginResize, host::resizeTo, host::endGesture),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .padding(start = 8.dp, top = 8.dp)
                .size(10.dp)
                .border(2.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(bottomEnd = 6.dp)),
        )
    }
}
