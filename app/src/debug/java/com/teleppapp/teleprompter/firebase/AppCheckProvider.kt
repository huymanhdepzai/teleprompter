package com.teleppapp.teleprompter.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.teleppapp.teleprompter.BuildConfig

/**
 * Bản debug: dùng debug provider của App Check.
 *
 * Nếu local.properties có `tele.appCheckDebugToken`, token đó được ghi vào đúng chỗ SDK lưu debug secret
 * trước khi cài provider. Nhờ vậy gỡ app, xóa dữ liệu hay cài sang máy khác vẫn dùng token đã đăng ký
 * trong Firebase Console, không phải đăng ký lại. Để trống thì SDK tự tạo token và in ra Logcat như mặc định.
 */
object AppCheckProvider {
    // Tên SharedPreferences / khóa mà firebase-appcheck-debug dùng để lưu debug secret.
    private const val PREFS_PREFIX = "com.google.firebase.appcheck.debug.store."
    private const val KEY_DEBUG_SECRET = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

    fun factory(context: Context, app: FirebaseApp): AppCheckProviderFactory {
        val token = BuildConfig.APP_CHECK_DEBUG_TOKEN.trim()
        if (token.isNotEmpty()) {
            context.getSharedPreferences(PREFS_PREFIX + app.persistenceKey, Context.MODE_PRIVATE)
                .edit().putString(KEY_DEBUG_SECRET, token).commit()
        }
        return DebugAppCheckProviderFactory.getInstance()
    }
}
