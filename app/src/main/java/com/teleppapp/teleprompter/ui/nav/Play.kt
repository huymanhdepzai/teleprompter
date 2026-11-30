package com.teleppapp.teleprompter.ui.nav

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.overlay.OverlayController

@EntryPoint
@InstallIn(SingletonComponent::class)
interface OverlayEntryPoint {
    fun overlayController(): OverlayController
}

@Composable
fun rememberOverlayController(): OverlayController {
    val context = LocalContext.current.applicationContext
    return remember { EntryPointAccessors.fromApplication(context, OverlayEntryPoint::class.java).overlayController() }
}

/**
 * Bật cửa sổ nổi cho kịch bản: chưa có quyền overlay → mở màn giải thích S17;
 * Android 13+ chưa có quyền thông báo → xin (từ chối vẫn chạy được, chỉ không thấy thông báo điều khiển).
 */
@Composable
fun rememberPlayAction(
    onNeedPermission: (scriptId: String) -> Unit,
    onStarted: (scriptId: String) -> Unit = {},
    /** true: luôn đếm ngược rồi chạy từ từ/thẻ đầu tiên, bỏ qua vị trí đọc dở. */
    fromStart: Boolean = false,
    /** Thiết lập dùng cho lần phát này (màn Tùy chỉnh hiển thị); null = cửa sổ tự chọn. */
    config: () -> OverlayConfig? = { null },
): (String) -> Unit {
    val context = LocalContext.current
    val controller = rememberOverlayController()
    val needPermission by rememberUpdatedState(onNeedPermission)
    val started by rememberUpdatedState(onStarted)
    val playConfig by rememberUpdatedState(config)
    val pending = remember { mutableStateOf<String?>(null) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending.value?.let { id -> controller.start(context, id, fromStart, playConfig()); started(id); goHome(context) }
        pending.value = null
    }
    return remember(controller, notifLauncher) {
        { id: String ->
            when {
                !controller.canDrawOverlays(context) -> needPermission(id)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED -> {
                    pending.value = id
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                else -> {
                    controller.start(context, id, fromStart, playConfig())
                    started(id)
                    goHome(context)
                }
            }
        }
    }
}

/** Đưa người dùng ra launcher để cửa sổ nổi hiện ngay trên màn hình chính; app vẫn chạy nền. */
private fun goHome(context: Context) {
    val home = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_HOME)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(home) }
}
