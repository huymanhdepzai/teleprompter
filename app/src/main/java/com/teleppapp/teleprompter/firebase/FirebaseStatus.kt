package com.teleppapp.teleprompter.firebase

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck

/**
 * Firebase là tùy chọn khi phát triển: thiếu google-services.json thì app vẫn chạy,
 * AI dùng bản mô phỏng và "Soạn trên máy tính" báo chưa cấu hình.
 */
object FirebaseStatus {
    @Volatile
    var isConfigured: Boolean = false
        private set

    fun init(context: Context) {
        isConfigured = try {
            val app = FirebaseApp.initializeApp(context)
            if (app != null) {
                // App Check: Play Integrity ở bản phát hành, debug provider khi phát triển.
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(AppCheckProvider.factory(context, app))
            }
            app != null
        } catch (e: Exception) {
            Log.w("FirebaseStatus", "Firebase chưa được cấu hình", e)
            false
        }
    }
}
