package com.teleppapp.teleprompter.util

import java.text.NumberFormat
import android.icu.text.ListFormatter
import android.content.res.Resources
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import com.teleppapp.teleprompter.R
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Định dạng số, thời lượng và thời gian theo ngôn ngữ đang dùng của app.
 * Luôn nhận Resources (lấy mới mỗi lần) để đổi ngôn ngữ là chữ đổi theo, không lưu chuỗi vào biến tĩnh.
 */
object Fmt {
    /** "about 25 seconds", "about 1 minute 40 seconds", "about 6 minutes". */
    fun duration(res: Resources, seconds: Int, approx: Boolean = true): String {
        val core = when {
            seconds <= 0 -> secs(res, 0)
            seconds < 60 -> {
                val s = max(5, (seconds / 5.0).roundToInt() * 5)
                if (s >= 60) mins(res, 1) else secs(res, s)
            }
            seconds < 180 -> {
                val total = (seconds / 10.0).roundToInt() * 10
                val m = total / 60
                val s = total % 60
                if (s == 0) mins(res, m) else res.getString(R.string.duration_min_sec, mins(res, m), secs(res, s))
            }
            else -> mins(res, (seconds / 60.0).roundToInt())
        }
        return if (approx) res.getString(R.string.duration_approx, core) else core
    }

    private fun secs(res: Resources, n: Int) = res.getQuantityString(R.plurals.duration_seconds, n, n)
    private fun mins(res: Resources, n: Int) = res.getQuantityString(R.plurals.duration_minutes, n, n)

    /** "Just now", "5 minutes ago", "Yesterday", "3 days ago", rồi ngày ngắn theo locale. */
    fun relativeTime(res: Resources, epochMs: Long, now: Long = System.currentTimeMillis()): String {
        val diff = max(0L, now - epochMs)
        return when {
            diff < DateUtils.MINUTE_IN_MILLIS -> res.getString(R.string.time_just_now)
            diff < 30 * DateUtils.DAY_IN_MILLIS ->
                DateUtils.getRelativeTimeSpanString(epochMs, now, DateUtils.MINUTE_IN_MILLIS).toString()
            else -> DateFormat.getDateInstance(DateFormat.SHORT, res.configuration.locales[0]).format(Date(epochMs))
        }
    }

    /** Số nguyên theo locale (chữ số và dấu phân cách hàng nghìn của ngôn ngữ đang dùng). */
    fun number(res: Resources, n: Int): String = NumberFormat.getIntegerInstance(res.configuration.locales[0]).format(n)

    /** "A, B and C" theo quy tắc liệt kê của ngôn ngữ đang dùng. */
    fun joinList(res: Resources, items: List<String>): String =
        ListFormatter.getInstance(res.configuration.locales[0]).format(items)

    /**
     * Tên trình duyệt theo ngôn ngữ của máy, từ khóa [com.teleppapp.teleprompter.data.web.WireMsg.browserKey]:
     * "Chrome\tWindows" → "Chrome trên Windows" / "Chrome on Windows" / "Windows 上的 Chrome"…
     * Khóa không có \t là câu do trang web cũ ghép sẵn: giữ nguyên.
     */
    fun browserLabel(res: Resources, key: String): String {
        val tab = key.indexOf('\t')
        if (tab < 0) return key
        val browser = key.substring(0, tab).trim()
        val os = key.substring(tab + 1).trim()
        val name = browser.ifEmpty { res.getString(R.string.web_browser_generic) }
        return if (os.isEmpty()) name else res.getString(R.string.web_browser_on_os, name, os)
    }

    fun words(res: Resources, n: Int) = res.getQuantityString(R.plurals.count_words, n, n)
    fun cards(res: Resources, n: Int) = res.getQuantityString(R.plurals.count_cards, n, n)
}

/** Resources hiện tại trong Compose (đổi ngôn ngữ thì Activity tạo lại, giá trị mới). */
@Composable
@ReadOnlyComposable
fun res(): Resources = LocalContext.current.resources
