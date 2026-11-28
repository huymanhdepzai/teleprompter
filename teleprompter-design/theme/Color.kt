package com.example.teleprompter.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Bảng màu v2 "Studio Ember" – nguồn: theme/tokens.css.
 * Thay đổi so với v1:
 *  - Nền chuyển từ xám lạnh (#F6F7F9) sang trắng ngà ấm (#F7F6F3): bớt "văn phòng", hợp với màu cam.
 *  - Bỏ viền thẻ (Border); khối được tách bằng bóng mềm (xem Shape.kt › TeleElevation).
 *  - Thêm dải chuyển sắc EmberGradient, CHỈ dùng cho một điểm nhấn mỗi màn (nút chính / nút phát).
 * App vẫn chỉ có MỘT giao diện sáng. Cửa sổ nổi luôn tối, kiểu kính mờ.
 */
object TeleColors {
    // Thương hiệu
    val Primary = Color(0xFFD63A12)          // chữ trắng trên nền này ≈ 4.7:1
    val PrimaryPressed = Color(0xFFB42F0C)   // khi bấm; chữ nhấn trên nền sáng
    val PrimarySoft = Color(0xFFFCEDE6)      // nút ▶ trên thẻ, chip "Sửa cho dễ nói", lựa chọn đang chọn
    val PrimaryOnDark = Color(0xFFFF8A5C)    // màu nhấn trên nền tối (cửa sổ nổi, dòng đang đọc)
    val EmberStart = Color(0xFFE24B1A)       // đầu dải chuyển sắc (chữ trắng ≈ 4.9:1)
    val EmberEnd = Color(0xFFC8330D)
    val EmberGlow = Color(0x4DD63A12)        // bóng màu dưới nút chính (30%)

    // Nền và bề mặt
    val Background = Color(0xFFF7F6F3)
    val Surface = Color(0xFFFFFFFF)
    val Sunken = Color(0xFFEFEDE8)           // ô tìm kiếm, rãnh nút phân đoạn, thẻ gợi ý
    val Hairline = Color(0xFFE8E5DF)         // đường kẻ giữa các dòng trong nhóm (không làm viền thẻ)
    val SwitchOff = Color(0xFFCFCBC3)

    // Chữ
    val TextPrimary = Color(0xFF16181D)
    val TextSecondary = Color(0xFF5E6472)    // ≥ 5.3:1 trên Background
    val IconTertiary = Color(0xFF9AA1A9)     // chỉ cho icon trang trí (mũi tên ›, tay nắm kéo)

    // Trạng thái
    val Success = Color(0xFF067647)
    val SuccessBg = Color(0xFFE7F5EC)
    val SuccessDot = Color(0xFF12B76A)
    val Live = Color(0xFFE5372B)             // chấm/huy hiệu đang phát – có nhịp đập (Motion.kt › LivePulse)
    val FillInBg = Color(0xFFFFE58A)         // chỗ AI chưa có dữ liệu: [GIÁ], [TÊN SẢN PHẨM]
    val FillInText = Color(0xFF5C4300)
    val FillInBorder = Color(0xFFE8C547)
    val NoticeBg = Color(0xFFFFF4D1)
    val Notice = Color(0xFF7A5600)

    // Cửa sổ nổi (luôn tối, kính mờ)
    val Glass = Color(0xBD0E1014)            // 74% khi đang chạy
    val GlassStrong = Color(0xDB0E1014)      // 86% khi tạm dừng – chữ và nút nổi rõ hơn
    val GlassLine = Color(0x1AFFFFFF)        // viền sáng 10% bên trong
    val OverlayControl = Color(0x1FFFFFFF)   // nút tròn trên cửa sổ nổi (trắng 12%)
    val OverlayTextNext = Color(0x8CFFFFFF)  // thẻ tiếp theo (trắng 55%)
    val OverlayTrack = Color(0x2EFFFFFF)     // rãnh thanh tiến độ (trắng 18%)

    // Giữ tên cũ để code v1 vẫn biên dịch; nên chuyển dần sang tên mới.
    @Deprecated("v2: dùng Sunken") val SegmentTrack = Sunken
    @Deprecated("v2: bỏ viền thẻ, dùng TeleElevation") val Border = Hairline
    @Deprecated("v2: dùng Hairline") val Divider = Hairline
    @Deprecated("v2: dùng Hairline") val ControlBorder = Hairline
    @Deprecated("v2: dùng SwitchOff") val Disabled = SwitchOff
    @Deprecated("v2: dùng PrimarySoft") val PrimarySofter = PrimarySoft
    @Deprecated("v2: dùng TextSecondary") val TextTertiary = TextSecondary
    @Deprecated("v2: dùng Glass") val OverlayPanel = Glass
}

/** Điểm nhấn duy nhất mỗi màn: nút chính, nút phát trên cửa sổ nổi, thẻ "Tạo bằng AI". Góc 135°. */
val EmberGradient = Brush.linearGradient(listOf(TeleColors.EmberStart, TeleColors.Primary, TeleColors.EmberEnd))

val TeleLightColorScheme = lightColorScheme(
    primary = TeleColors.Primary,
    onPrimary = Color.White,
    primaryContainer = TeleColors.PrimarySoft,
    onPrimaryContainer = TeleColors.PrimaryPressed,
    secondary = TeleColors.TextPrimary,
    onSecondary = Color.White,
    background = TeleColors.Background,
    onBackground = TeleColors.TextPrimary,
    surface = TeleColors.Surface,
    onSurface = TeleColors.TextPrimary,
    surfaceVariant = TeleColors.Sunken,
    onSurfaceVariant = TeleColors.TextSecondary,
    surfaceContainerLowest = TeleColors.Surface,
    surfaceContainerLow = TeleColors.Background,
    surfaceContainerHighest = TeleColors.Sunken,
    outline = TeleColors.SwitchOff,
    outlineVariant = TeleColors.Hairline,
    error = TeleColors.Live,
    onError = Color.White,
)
