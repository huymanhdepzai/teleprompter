package com.example.teleprompter.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry

/**
 * Hệ chuyển động v2 – nguồn: theme/tokens.css (--ease-*, --d-*), mô tả: docs/nang-cap-giao-dien-v2.md §4.
 *
 * Ba nguyên tắc:
 *  1. NHẸ: quãng di chuyển ngắn (≤ 24dp hoặc 8% màn), luôn đi kèm mờ dần. Không lật, không nảy mạnh.
 *  2. CÓ HƯỚNG: tiến tới → nội dung đến từ phải; quay lại → từ trái; sheet → từ dưới lên.
 *  3. MỘT ĐIỂM NHẤN: mỗi màn chỉ một chuyển động "ăn mừng" (sheet trượt lên, dấu tích tự vẽ, thẻ AI hiện lần lượt…).
 * Người dùng bật "Giảm chuyển động" (Cài đặt) hoặc hệ thống tắt animation → chỉ còn mờ dần 150ms.
 */
object TeleMotion {
    // Thời lượng (ms)
    const val Micro = 120   // nhấn nút, đổi icon
    const val Short = 200   // mờ dần, đổi màu, thoát màn
    const val Medium = 320  // vào màn, nút phân đoạn, công tắc
    const val Long = 480    // sheet, minh họa, khoảnh khắc nhấn
    const val Stagger = 45  // trễ giữa các mục danh sách (tối đa 8 mục, sau đó hiện cùng lúc)

    // Đường cong
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Enter = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)   // giảm tốc mạnh: vào nhanh, dừng êm
    val Exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)    // tăng tốc: rời đi gọn

    /** Lò xo "mềm": thanh trượt phân đoạn, công tắc, đổi icon Phát ⇄ Dừng. Vượt nhẹ ~3%, không rung. */
    fun <T> softSpring(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
    /** Lò xo cho sheet và cửa sổ nổi: không vượt, dừng chắc. */
    fun <T> settleSpring(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)

    fun <T> enter(duration: Int = Medium, delay: Int = 0) = tween<T>(duration, delay, Enter)
    fun <T> exit(duration: Int = Short) = tween<T>(duration, 0, Exit)
}

/** true khi người dùng bật "Giảm chuyển động" hoặc hệ thống đặt animator duration scale = 0. */
val LocalReduceMotion = staticCompositionLocalOf { false }

// ---------------- Chuyển màn (Navigation Compose) ----------------
// Trục ngang dùng chung: màn mới trượt 8% + hiện dần; màn cũ lùi 4% + mờ đi. Quay lại thì ngược chiều.

private const val SHIFT_IN = 0.08f
private const val SHIFT_OUT = 0.04f

fun AnimatedContentTransitionScope<NavBackStackEntry>.teleEnter(reduce: Boolean): EnterTransition =
    if (reduce) fadeIn(tween(150)) else
        slideInHorizontally(TeleMotion.enter<IntOffset>()) { (it * SHIFT_IN).toInt() } + fadeIn(TeleMotion.enter(TeleMotion.Medium))

fun AnimatedContentTransitionScope<NavBackStackEntry>.teleExit(reduce: Boolean): ExitTransition =
    if (reduce) fadeOut(tween(150)) else
        slideOutHorizontally(TeleMotion.exit<IntOffset>()) { -(it * SHIFT_OUT).toInt() } + fadeOut(TeleMotion.exit())

fun AnimatedContentTransitionScope<NavBackStackEntry>.telePopEnter(reduce: Boolean): EnterTransition =
    if (reduce) fadeIn(tween(150)) else
        slideInHorizontally(TeleMotion.enter<IntOffset>()) { -(it * SHIFT_OUT).toInt() } + fadeIn(TeleMotion.enter(TeleMotion.Medium))

fun AnimatedContentTransitionScope<NavBackStackEntry>.telePopExit(reduce: Boolean): ExitTransition =
    if (reduce) fadeOut(tween(150)) else
        slideOutHorizontally(TeleMotion.exit<IntOffset>()) { (it * SHIFT_IN).toInt() } + fadeOut(TeleMotion.exit())

/** Màn "lên tầng" (Permission, OverlaySetup, AiPreview): đi lên 24dp thay vì sang ngang – báo hiệu bước phụ/ kết quả. */
fun teleRiseEnter(reduce: Boolean): EnterTransition =
    if (reduce) fadeIn(tween(150)) else
        slideInVertically(TeleMotion.enter<IntOffset>(TeleMotion.Long)) { it / 12 } + fadeIn(TeleMotion.enter(TeleMotion.Medium))

/** Đổi nội dung tại chỗ (Văn bản ⇄ Thẻ, đang chờ ⇄ đã nhận, câu khảo sát). */
fun teleSwap(forward: Boolean = true): ContentTransform =
    (slideInHorizontally(TeleMotion.enter<IntOffset>()) { if (forward) it / 16 else -it / 16 } + fadeIn(TeleMotion.enter())) togetherWith
        (slideOutHorizontally(TeleMotion.exit<IntOffset>()) { if (forward) -it / 24 else it / 24 } + fadeOut(TeleMotion.exit(150)))

/** Cửa sổ nổi mở ra: phóng 0.92 → 1 + hiện dần, lò xo mềm (điểm nhấn của luồng phát). */
val OverlayOpen: EnterTransition = scaleIn(TeleMotion.softSpring(), initialScale = 0.92f) + fadeIn(TeleMotion.enter(TeleMotion.Short))
val OverlayClose: ExitTransition = scaleOut(TeleMotion.exit(), targetScale = 0.96f) + fadeOut(TeleMotion.exit(160))

/** Thẻ trên cửa sổ nổi đổi sang thẻ sau: thẻ mới trượt lên 12dp, thẻ cũ trượt lên và mờ – như đọc tiếp xuống dưới. */
fun overlayCardSwap(forward: Boolean): ContentTransform =
    (slideInVertically(TeleMotion.enter<IntOffset>()) { if (forward) it / 6 else -it / 6 } + fadeIn(TeleMotion.enter())) togetherWith
        (slideOutVertically(TeleMotion.exit<IntOffset>()) { if (forward) -it / 8 else it / 8 } + fadeOut(TeleMotion.exit(140)))

// ---------------- Vi tương tác ----------------

/** Nhấn: co 0.97 (nút lớn) hoặc 0.92 (nút icon), nhả ra bật lại bằng lò xo mềm. Dùng chung InteractionSource với clickable. */
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.97f): Modifier = composed {
    val isPressed by source.collectIsPressedAsState()
    val reduce = LocalReduceMotion.current
    val s by animateFloatAsState(if (isPressed && !reduce) pressed else 1f, TeleMotion.softSpring(), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** Mục thứ [index] trong danh sách hiện ra lần lượt khi vào màn (mờ + nổi lên 14dp). */
@Composable
fun rememberStaggerDelay(index: Int): Int = remember(index) { 60 + index.coerceAtMost(8) * TeleMotion.Stagger }

/**
 * Chấm "đang phát": vòng sáng lan ra 0 → 8dp rồi tắt, chu kỳ 1.8s (rememberInfiniteTransition).
 * Không nhấp nháy bật/tắt – an toàn cho người nhạy cảm ánh sáng.
 */
const val LivePulsePeriodMs = 1800
