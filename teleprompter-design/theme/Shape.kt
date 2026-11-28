package com.example.teleprompter.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Bo góc v2: mềm hơn v1 (thẻ 16 → 20, sheet 24 → 28), nút chính dạng viên thuốc. */
val TeleShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),   // huy hiệu LIVE
    small = RoundedCornerShape(12.dp),       // ô icon 40dp, chip vuông
    medium = RoundedCornerShape(16.dp),      // ô nhập, ô tìm kiếm, hộp thông báo
    large = RoundedCornerShape(20.dp),       // thẻ kịch bản, nhóm cài đặt, lựa chọn khảo sát
    extraLarge = RoundedCornerShape(28.dp),  // bottom sheet (chỉ 2 góc trên), minh họa lớn
)

val PillShape = CircleShape                  // nút chính 56dp, chip, tag, nút ▶
val SegmentTrackShape = RoundedCornerShape(14.dp)
val SegmentThumbShape = RoundedCornerShape(10.dp)
val OverlayPanelShape = RoundedCornerShape(24.dp)

/**
 * Độ nổi: thay cho viền 1dp của v1. Bóng có màu ink rất nhạt nên trông mềm, không bẩn.
 * Compose chỉ có một lớp bóng; ambient/spot dưới đây là ước lượng gần nhất với tokens.css (--e1, --e2, --e-ember).
 */
object TeleElevation {
    val Card = 3.dp          // --e1: thẻ, nhóm cài đặt, chip
    val Raised = 10.dp       // --e2: thẻ "Đang phát", xem trước cửa sổ nổi
    val Sheet = 16.dp        // --e3: bottom sheet
    val Ember = 12.dp        // --e-ember: nút chính (bóng màu cam)
    val InkShadow = Color(0xFF16181D)
}

fun Modifier.teleShadow(elevation: Dp, shape: Shape, tint: Color = TeleElevation.InkShadow): Modifier =
    shadow(elevation, shape, clip = false, ambientColor = tint.copy(alpha = 0.06f), spotColor = tint.copy(alpha = 0.14f))

/** Nút chính: bóng tông cam, giảm còn 1/3 khi nhấn (đi kèm scale 0.97 trong Motion.kt). */
fun Modifier.emberShadow(pressed: Boolean = false): Modifier =
    shadow(if (pressed) 4.dp else TeleElevation.Ember, PillShape, clip = false,
        ambientColor = TeleColors.Primary.copy(alpha = 0.18f), spotColor = TeleColors.Primary.copy(alpha = 0.40f))

/** Kích thước và khoảng cách chuẩn. */
object TeleDimens {
    val ScreenPadding = 20.dp
    val TouchTargetMin = 44.dp
    val ButtonHeight = 56.dp
    val ButtonHeightLargeMode = 60.dp // chế độ chữ rất lớn (nút tạo mới: 68dp)
    val ChipHeight = 40.dp
    val ListRowHeight = 60.dp
    val PlayButton = 48.dp            // nút ▶ tròn tông nhạt, giống nhau trên mọi thẻ
    val OverlayMainControl = 64.dp
    val OverlaySideControl = 52.dp
    val OverlayGrip = 36.dp           // thanh nắm kéo ở giữa mép trên cửa sổ nổi (36×5)
    val Gap8 = 8.dp
    val Gap10 = 10.dp
    val Gap12 = 12.dp
    val Gap16 = 16.dp
    val Gap20 = 20.dp
}
