package com.teleppapp.teleprompter.overlay

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.teleppapp.teleprompter.data.model.OverlayConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Trạng thái cửa sổ nổi mà Activity đọc để hiện banner "Cửa sổ nổi đang chạy · 42%". */
data class OverlayStatus(
    val running: Boolean = false,
    val scriptId: String? = null,
    val title: String = "",
    val progress: Float = 0f,
    val playing: Boolean = false,
)

/** Cầu nối Activity ↔ OverlayService: giữ StateFlow trạng thái và gửi lệnh qua Intent. */
@Singleton
class OverlayController @Inject constructor() {
    private val _status = MutableStateFlow(OverlayStatus())
    val status: StateFlow<OverlayStatus> = _status.asStateFlow()

    internal fun update(transform: (OverlayStatus) -> OverlayStatus) {
        _status.value = transform(_status.value)
    }

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /**
     * Bật cửa sổ nổi cho kịch bản. Gọi sau khi đã có quyền hiển thị trên ứng dụng khác.
     * [config]: dùng đúng thiết lập này (màn Tùy chỉnh hiển thị → "Phát với thiết lập này");
     * null thì cửa sổ tự lấy thiết lập của kịch bản / gần nhất / mặc định.
     */
    fun start(context: Context, scriptId: String, fromStart: Boolean = false, config: OverlayConfig? = null) {
        val intent = Intent(context, OverlayService::class.java)
            .setAction(OverlayService.ACTION_START)
            .putExtra(OverlayService.EXTRA_SCRIPT_ID, scriptId)
            .putExtra(OverlayService.EXTRA_FROM_START, fromStart)
        if (config != null) intent.putExtra(OverlayService.EXTRA_CONFIG, config.toJson())
        ContextCompat.startForegroundService(context, intent)
    }

    /** Hiện lại cửa sổ (bỏ mờ) – nút "Điều khiển" trên banner trang chủ. */
    fun show(context: Context) = send(context, OverlayService.ACTION_SHOW)

    fun togglePlay(context: Context) = send(context, OverlayService.ACTION_TOGGLE)

    fun close(context: Context) = send(context, OverlayService.ACTION_CLOSE)

    private fun send(context: Context, action: String) {
        if (!_status.value.running) return
        context.startService(Intent(context, OverlayService::class.java).setAction(action))
    }
}
