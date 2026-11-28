package com.teleppapp.teleprompter

import com.teleppapp.teleprompter.ui.splash.SplashScreen
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import com.teleppapp.teleprompter.data.prefs.AppSettings
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import com.teleppapp.teleprompter.data.web.WebScriptSync
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.teleppapp.teleprompter.ui.nav.TeleNavHost
import com.teleppapp.teleprompter.ui.theme.TeleTheme
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    settings: SettingsRepository,
) : ViewModel() {
    /** null khi DataStore chưa đọc xong (giữ màn splash). */
    val settings: StateFlow<AppSettings?> = settings.settings
        .map<AppSettings, AppSettings?> { it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val root: RootViewModel by viewModels()

    /** Link riêng chỉnh trên trình duyệt; chỉ giữ kết nối tới server chuyển tiếp khi app đang hiện. */
    @Inject lateinit var webSync: WebScriptSync

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setKeepOnScreenCondition { root.settings.value == null }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = webSync.setForeground(true)
            override fun onStop(owner: LifecycleOwner) = webSync.setForeground(false)
        })
        // Splash động chỉ khi mở app từ đầu: không chạy lại khi xoay màn hình / khôi phục,
        // và bỏ qua khi mở từ App Link (QR) để vào thẳng màn ghép phiên.
        val playSplash = savedInstanceState == null && intent?.data == null
        setContent {
            val settings by root.settings.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            var showSplash by rememberSaveable { mutableStateOf(playSplash) }
            TeleTheme(textScale = s.textScale) {
                Crossfade(showSplash, animationSpec = tween(350), label = "splash") { splash ->
                    if (splash) SplashScreen(onFinished = { showSplash = false })
                    else TeleNavHost(startOnboarding = !s.onboardingDone)
                }
            }
        }
    }
}
