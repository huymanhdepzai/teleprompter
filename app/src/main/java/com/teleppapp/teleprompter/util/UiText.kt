package com.teleppapp.teleprompter.util

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Chữ hiển thị do lớp dữ liệu / ViewModel tạo ra. Giữ id chuỗi thay vì chuỗi đã dịch,
 * để giao diện tự lấy theo ngôn ngữ hiện tại khi hiển thị.
 */
sealed interface UiText {
    fun resolve(res: Resources): String

    class Res(@StringRes val id: Int, vararg val args: Any) : UiText {
        override fun resolve(res: Resources): String =
            res.getString(id, *args.map { if (it is UiText) it.resolve(res) else it }.toTypedArray())
    }

    class Plural(@PluralsRes val id: Int, val count: Int, vararg val args: Any) : UiText {
        override fun resolve(res: Resources): String =
            res.getQuantityString(id, count, *(if (args.isEmpty()) arrayOf<Any>(count) else args))
    }

    /** Chữ người dùng nhập hoặc từ máy chủ, không dịch. */
    class Raw(val text: String) : UiText {
        override fun resolve(res: Resources): String = text
    }
}

@Composable
@ReadOnlyComposable
fun UiText.asString(): String = resolve(res())

/** Lỗi có sẵn thông báo cho người dùng (đã dịch qua resources). */
open class LocalizedException(val text: UiText, cause: Throwable? = null) : Exception(null, cause) {
    constructor(@StringRes id: Int, vararg args: Any) : this(UiText.Res(id, *args))
}

/** Thông báo của lỗi để hiện cho người dùng; lỗi không rõ thì dùng [fallback]. */
fun Throwable.toUiText(@StringRes fallback: Int): UiText =
    (this as? LocalizedException)?.text ?: UiText.Res(fallback)
