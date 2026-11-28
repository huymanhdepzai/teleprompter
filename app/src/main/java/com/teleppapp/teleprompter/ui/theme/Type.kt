package com.teleppapp.teleprompter.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.R

/**
 * Font: Be Vietnam Pro (Google Fonts, giấy phép OFL) – hiển thị đầy đủ dấu tiếng Việt.
 * Tải 4 độ đậm 400/500/600/700, đặt vào res/font/ với tên như dưới đây
 * (hoặc dùng androidx.compose.ui:ui-text-google-fonts để tải động).
 */
val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = BeVietnamPro, fontSize = size.sp, lineHeight = line.sp,
    fontWeight = weight, letterSpacing = tracking.sp,
)

/** Ánh xạ các cỡ chữ dùng trong thiết kế sang Material 3 Typography. */
val TeleTypography = Typography(
    displaySmall = style(34, 42, FontWeight.Bold, -0.5),    // tiêu đề trang chủ ở chế độ chữ rất lớn
    headlineLarge = style(28, 36, FontWeight.Bold, -0.5),   // "Kịch bản", tiêu đề màn chào mừng
    headlineMedium = style(26, 34, FontWeight.Bold, -0.4),  // câu hỏi khảo sát, màn xin quyền, đang thiết lập
    headlineSmall = style(22, 30, FontWeight.Bold),         // tiêu đề màn con, tên kịch bản trong trình soạn
    titleLarge = style(17, 24, FontWeight.SemiBold),        // chữ trên nút chính, lựa chọn khảo sát
    titleMedium = style(16, 22, FontWeight.SemiBold),       // tên kịch bản trong danh sách, dòng cài đặt
    titleSmall = style(15, 22, FontWeight.SemiBold),        // nhãn nhóm ("Bạn quay gì?", "Cỡ chữ")
    bodyLarge = style(18, 29, FontWeight.Normal),           // nội dung trong trình soạn
    bodyMedium = style(16, 24, FontWeight.Normal),          // đoạn văn, mô tả
    bodySmall = style(13, 18, FontWeight.Normal),           // metadata: "Văn bản · 230 từ · khoảng 1 phút 40 giây"
    labelLarge = style(15, 20, FontWeight.SemiBold),        // chip, nút phân đoạn
    labelMedium = style(13, 18, FontWeight.SemiBold),       // tiêu đề nhóm cài đặt (viết hoa, letterSpacing 0.4)
    labelSmall = style(12, 18, FontWeight.Normal),          // chú thích nhỏ, phiên bản
)

/** Chữ trên cửa sổ nổi: thẻ đang đọc 24/32 Bold, thẻ tiếp theo 16/22 Normal. Cỡ chữ người dùng chọn: Vừa 17 · Lớn 21 · Rất lớn 26 (xem trước), mặc định 26sp khi phát. */
val OverlayCurrentLine = style(24, 32, FontWeight.Bold)
val OverlayNextLine = style(16, 22, FontWeight.Normal)

/**
 * Chế độ "Cỡ chữ trong ứng dụng" (Cài đặt › Dễ đọc): Thường 1.0 · Lớn 1.15 · Rất lớn 1.3.
 * Nhân với fontSize/lineHeight khi tạo Typography, và tăng chiều cao nút tối thiểu lên 60–68dp.
 */
enum class AppTextScale(val factor: Float) { Normal(1.0f), Large(1.15f), ExtraLarge(1.3f) }
