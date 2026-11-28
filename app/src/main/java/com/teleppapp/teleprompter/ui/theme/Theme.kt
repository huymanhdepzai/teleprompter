package com.teleppapp.teleprompter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Cỡ chữ trong ứng dụng đang dùng (Cài đặt › Dễ đọc). Màn hình dùng để đổi bố cục, ví dụ MainLarge. */
val LocalAppTextScale = staticCompositionLocalOf { AppTextScale.Normal }

/**
 * Theme duy nhất của app: nền sáng, màu chủ đạo đỏ cam. Không có chế độ tối.
 * Cỡ chữ trong ứng dụng nhân trực tiếp vào fontScale, nên mọi chữ `sp` đều to theo.
 */
@Composable
fun TeleTheme(
    textScale: AppTextScale = AppTextScale.Normal,
    content: @Composable () -> Unit,
) {
    val base = LocalDensity.current
    val scaled = Density(base.density, base.fontScale * textScale.factor)
    MaterialTheme(
        colorScheme = TeleLightColorScheme,
        typography = TeleTypography,
        shapes = TeleShapes,
    ) {
        CompositionLocalProvider(
            LocalDensity provides scaled,
            LocalAppTextScale provides textScale,
            content = content,
        )
    }
}
