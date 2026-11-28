package com.teleppapp.teleprompter.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Bo góc dùng trong thiết kế. */
val TeleShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),   // huy hiệu LIVE, nhãn "MỚI"
    small = RoundedCornerShape(12.dp),       // chip, nút phân đoạn (bên trong 9dp), ô icon 40dp
    medium = RoundedCornerShape(16.dp),      // nút chính/phụ, thẻ kịch bản, nhóm cài đặt, lựa chọn khảo sát
    large = RoundedCornerShape(20.dp),       // khung hướng dẫn, thẻ lớn ở chế độ chữ rất lớn
    extraLarge = RoundedCornerShape(24.dp),  // bottom sheet (chỉ bo 2 góc trên), minh họa
)

/** Kích thước và khoảng cách chuẩn. */
object TeleDimens {
    val ScreenPadding = 20.dp
    val TouchTargetMin = 44.dp
    val ButtonHeight = 56.dp          // nút chính
    val ButtonHeightSecondary = 52.dp
    val ButtonHeightLargeMode = 60.dp // chế độ chữ rất lớn (nút tạo mới: 68dp)
    val ChipHeight = 44.dp
    val ListRowHeight = 56.dp         // dòng cài đặt; dòng có 2 dòng chữ: 60–64dp
    val PlayButton = 52.dp            // nút ▶ tròn trên thẻ kịch bản
    val OverlayMainControl = 64.dp    // nút dừng/chạy trên cửa sổ nổi
    val OverlaySideControl = 52.dp    // nút lùi/tiến trên cửa sổ nổi
    val OverlayPanelRadius = 22.dp
    val Gap8 = 8.dp
    val Gap10 = 10.dp
    val Gap12 = 12.dp
    val Gap16 = 16.dp
}
