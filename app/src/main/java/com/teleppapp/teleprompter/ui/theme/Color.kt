package com.teleppapp.teleprompter.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Bảng màu "Studio sáng – đỏ cam" lấy từ các file screens/(tên).dc.html.
 * App chỉ có MỘT giao diện (sáng). Cửa sổ nổi luôn nền tối trong suốt.
 */
object TeleColors {
    // Thương hiệu
    val Primary = Color(0xFFD63A12)          // nút chính, link, trạng thái đang chọn (chữ trắng trên nền này ≈ 4.7:1)
    val PrimaryPressed = Color(0xFFB42F0C)   // khi bấm; chữ màu nhấn trên nền sáng
    val PrimarySoft = Color(0xFFFFF0EA)      // nền chip/ô phụ, lựa chọn đang chọn trong khảo sát
    val PrimarySofter = Color(0xFFFFF5F0)    // nền thẻ gợi ý (ví dụ "Gõ nhanh hơn trên máy tính")
    val PrimaryBorderSoft = Color(0xFFFFC2AC) // viền nét đứt của thẻ gợi ý
    val PrimaryTrack = Color(0xFFFFE3D8)     // nền vòng tiến trình, chữ phụ trên ô màu Primary
    val PrimaryOnDark = Color(0xFFFF8A5C)    // màu nhấn trên nền tối (cửa sổ nổi, dòng đang đọc)

    // Nền và bề mặt
    val Background = Color(0xFFF6F7F9)
    val Surface = Color(0xFFFFFFFF)
    val SegmentTrack = Color(0xFFF0F2F5)     // nền nhóm nút phân đoạn (Văn bản / Thẻ…)
    val Border = Color(0xFFE4E7EC)           // viền thẻ, ô nhập
    val Divider = Color(0xFFEEF0F3)          // đường kẻ giữa các dòng trong nhóm cài đặt
    val ControlBorder = Color(0xFFD5D9E0)    // viền nút phụ, chip chưa chọn
    val Disabled = Color(0xFFC7CCD5)         // công tắc tắt, bước chưa xong

    // Chữ
    val TextPrimary = Color(0xFF14161A)
    val TextSecondary = Color(0xFF5B6270)    // chú thích, metadata (≥ 4.5:1 trên trắng)
    val TextTertiary = Color(0xFF4A5160)     // nút phân đoạn chưa chọn

    // Trạng thái
    val Success = Color(0xFF067647)
    val SuccessBg = Color(0xFFE6F6EC)
    val SuccessDot = Color(0xFF12B76A)
    val Live = Color(0xFFD92D20)             // chỉ dùng cho huy hiệu LIVE / đang chạy
    val FillInBg = Color(0xFFFFE58A)         // chỗ AI chưa có dữ liệu: [GIÁ], [TÊN SẢN PHẨM]
    val FillInText = Color(0xFF5C4300)
    val FillInBorder = Color(0xFFE8C547)
    val NoticeBg = Color(0xFFFFF6CC)         // hộp thông báo "còn chỗ cần điền", "Cần bật"
    val NoticeIcon = Color(0xFF8A6100)

    // Cửa sổ nổi (luôn tối)
    val OverlayPanel = Color(0xC7101216)     // ≈ rgba(16,18,22,0.78) khi chạy; tăng lên 0.88 khi tạm dừng
    val OverlayControl = Color(0x1FFFFFFF)   // nút tròn trên cửa sổ nổi (trắng 12%)
    val OverlayTextNext = Color(0x8CFFFFFF)  // thẻ tiếp theo (trắng 55%)
}

val TeleLightColorScheme = lightColorScheme(
    primary = TeleColors.Primary,
    onPrimary = Color.White,
    primaryContainer = TeleColors.PrimarySoft,
    onPrimaryContainer = TeleColors.PrimaryPressed,
    secondary = TeleColors.TextPrimary,      // nút tối (ví dụ "Tạo kịch bản mới" ở chế độ chữ rất lớn)
    onSecondary = Color.White,
    background = TeleColors.Background,
    onBackground = TeleColors.TextPrimary,
    surface = TeleColors.Surface,
    onSurface = TeleColors.TextPrimary,
    surfaceVariant = TeleColors.SegmentTrack,
    onSurfaceVariant = TeleColors.TextSecondary,
    outline = TeleColors.ControlBorder,
    outlineVariant = TeleColors.Border,
    error = TeleColors.Live,
    onError = Color.White,
)
