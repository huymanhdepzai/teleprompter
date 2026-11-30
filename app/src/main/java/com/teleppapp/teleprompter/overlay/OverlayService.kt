package com.teleppapp.teleprompter.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.MainActivity
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.data.ScriptRepository
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.model.OverlayLayout
import com.teleppapp.teleprompter.data.model.Script
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import com.teleppapp.teleprompter.util.TextUtils
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Foreground service giữ cửa sổ nổi (TYPE_APPLICATION_OVERLAY) chạy trên mọi ứng dụng.
 * ComposeView cần Lifecycle/SavedState/ViewModelStore owner gắn vào cây view, nếu thiếu Compose sẽ crash.
 */
@AndroidEntryPoint
class OverlayService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner, OverlayWindowHost, WindowGestureListener {

    @Inject lateinit var scripts: ScriptRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var controller: OverlayController
    /** Giữ kết nối link riêng khi đang live, để trình duyệt vẫn sửa được kịch bản. */
    @Inject lateinit var webSync: com.teleppapp.teleprompter.data.web.WebScriptSync

    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore get() = store

    private lateinit var windowManager: WindowManager
    private var composeView: ComposeView? = null
    /** View gắn vào WindowManager: khung bắt cử chỉ hai ngón, bọc ComposeView. */
    private var windowRoot: OverlayTouchFrame? = null
    private var params: WindowManager.LayoutParams? = null
    private var session: OverlaySession? = null
    private var rememberLast = true
    private var statusJob: Job? = null
    private var saveConfigJob: Job? = null

    // Kéo/đổi kích thước
    private var gestureStartRawX = 0f
    private var gestureStartRawY = 0f
    private var startX = 0
    private var startY = 0
    private var startW = 0
    private var startH = 0
    private var pinchStartSpan = 0f
    override var isResizing = false
        private set

    override fun onCreate() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        // Gọi startForeground ngay trong onCreate (yêu cầu của Android cho foreground service).
        startInForeground(buildNotification(getString(R.string.overlay_opening), playing = false))
        webSync.setLive(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> intent.getStringExtra(EXTRA_SCRIPT_ID)
                ?.let {
                    open(
                        it, intent.getBooleanExtra(EXTRA_FROM_START, false),
                        intent.getStringExtra(EXTRA_CONFIG)?.let(OverlayConfig::fromJson),
                    )
                } ?: stopSelf()
            ACTION_TOGGLE -> session?.togglePlay()
            ACTION_SHOW -> session?.touch()
            ACTION_CLOSE -> close()
            else -> if (session == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun open(scriptId: String, fromStart: Boolean, requested: OverlayConfig? = null) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, getString(R.string.overlay_no_permission), Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        lifecycleScope.launch {
            // Đang chạy kịch bản khác: lưu vị trí rồi thay.
            saveProgress()
            val script = scripts.get(scriptId)
            if (script == null) {
                Toast.makeText(this@OverlayService, getString(R.string.overlay_script_not_found), Toast.LENGTH_SHORT).show()
                if (session == null) stopSelf()
                return@launch
            }
            val app = settings.current()
            rememberLast = app.rememberLastOverlay
            // Phát từ màn Tùy chỉnh hiển thị: dùng đúng thiết lập vừa chỉnh, kể cả khi không bật
            // "Nhớ thiết lập này" / "Nhớ thiết lập gần nhất" (trước đây rơi về thiết lập mặc định).
            val config = requested?.clamped() ?: settings.effectiveOverlay(script)
            showWindow(script, config, app.haptics, fromStart)
        }
    }

    private fun showWindow(script: Script, config: OverlayConfig, haptics: Boolean, fromStart: Boolean = false) {
        session?.dispose()
        val cards = script.cards.filter { it.isNotBlank() }
        // Kịch bản dạng thẻ nhưng chưa có thẻ → tách từ văn bản; dạng văn bản mà trống → ghép từ thẻ.
        val mode = script.mode
        val finalCards = if (mode == ScriptMode.CARDS && cards.isEmpty()) TextUtils.splitIntoCards(script.body) else cards
        val body = script.body.ifBlank { TextUtils.joinCards(cards) }
        if ((mode == ScriptMode.CARDS && finalCards.isEmpty()) || (mode == ScriptMode.TEXT && body.isBlank())) {
            Toast.makeText(this, getString(R.string.overlay_script_empty), Toast.LENGTH_SHORT).show()
            if (session == null) stopSelf()
            return
        }
        val s = OverlaySession(
            scriptId = script.id, title = script.title, mode = mode,
            body = body, cards = finalCards, initialConfig = config,
            hapticsEnabled = haptics,
            startPosition = if (fromStart) 0 else script.lastPosition, scope = lifecycleScope,
            onPlayingChanged = ::onPlayingChanged,
        )
        session = s

        val view = composeView ?: ComposeView(this).also { v ->
            v.setViewTreeLifecycleOwner(this)
            v.setViewTreeSavedStateRegistryOwner(this)
            v.setViewTreeViewModelStoreOwner(this)
            v.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        }
        view.setContent { OverlayContent(s, this) }

        val p = params ?: layoutParams(config).also { params = it }
        try {
            if (composeView == null) {
                // Compose tìm Lifecycle/SavedState owner trên view gốc của cửa sổ, tức là khung bọc này.
                val root = OverlayTouchFrame(this, this).apply {
                    setViewTreeLifecycleOwner(this@OverlayService)
                    setViewTreeSavedStateRegistryOwner(this@OverlayService)
                    setViewTreeViewModelStoreOwner(this@OverlayService)
                    addView(view)
                }
                windowManager.addView(root, p)
                composeView = view
                windowRoot = root
            } else {
                applyBounds(config)
            }
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.overlay_open_failed), Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        controller.update { OverlayStatus(true, script.id, script.title, 0f, false) }
        observeStatus(s)
        if (fromStart) s.beginFromStart() else s.begin()
    }

    private fun observeStatus(s: OverlaySession) {
        statusJob?.cancel()
        statusJob = lifecycleScope.launch {
            var lastNotified = -1
            while (true) {
                if (!Settings.canDrawOverlays(this@OverlayService)) {
                    // Người dùng thu hồi quyền khi đang chạy: không crash, báo rồi dừng.
                    Toast.makeText(this@OverlayService, getString(R.string.overlay_permission_revoked), Toast.LENGTH_LONG).show()
                    close()
                    break
                }
                val pct = (s.progress * 100).roundToInt()
                controller.update { it.copy(progress = s.progress, playing = s.playing) }
                val bucket = pct / 10 + if (s.playing) 1000 else 0
                if (bucket != lastNotified) {
                    lastNotified = bucket
                    notify(s)
                }
                delay(500)
            }
        }
    }

    private fun onPlayingChanged(playing: Boolean, userAction: Boolean) {
        val s = session ?: return
        if (playing && userAction) Toast.makeText(this, getString(R.string.overlay_resumed), Toast.LENGTH_SHORT).show()
        if (!playing) lifecycleScope.launch { saveProgress() }
        controller.update { it.copy(playing = playing) }
        notify(s)
    }

    private suspend fun saveProgress() {
        val s = session ?: return
        scripts.updatePosition(s.scriptId, s.positionToSave())
    }

    // ---------------- Cửa sổ ----------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    /** Dải nút tua/chạy nằm dưới khung chữ (xem ControlsHeight trong OverlayContent). */
    private fun controlsH() = dp(ControlsHeight.value.roundToInt())

    /** Chiều cao tối thiểu của cửa sổ: khung chữ 120dp + dải nút. */
    private fun minH() = dp(120) + controlsH()

    /** Khung chữ vừa đủ 3 dòng (1 dòng đọc + 1 dòng trên + 1 dòng dưới) dưới thanh trên. */
    private fun threeLinesH(config: OverlayConfig): Int {
        val lineH = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, config.fontSizeSp * 1.35f, resources.displayMetrics)
        return dp(HeaderHeight.value.roundToInt()) + (lineH * 3).roundToInt() + dp(16)
    }

    private fun screenSize(): Pair<Int, Int> {
        val m = resources.displayMetrics
        return m.widthPixels to m.heightPixels
    }

    private fun isLandscape() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Kích thước mặc định: Tiêu chuẩn (dọc) hoặc Ngang (thấp, rộng). Xoay máy thì tự đổi nếu bật "Tự xoay". */
    private fun defaultSize(config: OverlayConfig): Pair<Int, Int> {
        val (sw, sh) = screenSize()
        val landscape = config.layout == OverlayLayout.LANDSCAPE || (config.autoRotate && isLandscape())
        return if (landscape) {
            val textH = if (session?.mode == ScriptMode.CARDS) dp(210) else threeLinesH(config)
            minOf(sw - dp(24), dp(720)) to minOf(textH + controlsH(), sh - dp(24))
        } else {
            val textH = if (session?.mode == ScriptMode.CARDS) dp(290) else threeLinesH(config)
            minOf(sw - dp(24), dp(480)) to minOf(textH + controlsH(), sh * 2 / 3)
        }
    }

    private fun layoutParams(config: OverlayConfig): WindowManager.LayoutParams {
        val (w, h) = boundsFor(config)
        return WindowManager.LayoutParams(
            w.first, w.second,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = h.first
            y = h.second
        }
    }

    /** ((width, height), (x, y)) đã giới hạn trong màn hình. */
    private fun boundsFor(config: OverlayConfig): Pair<Pair<Int, Int>, Pair<Int, Int>> {
        val (sw, sh) = screenSize()
        val (dw, dh) = defaultSize(config)
        val useSaved = config.width > 0 && config.height > 0 && !(config.autoRotate && isLandscape())
        val w = (if (useSaved) config.width else dw).coerceIn(dp(220), sw)
        val h = (if (useSaved) config.height else dh).coerceIn(minH(), sh)
        val x = (if (config.x >= 0 && useSaved) config.x else (sw - w) / 2).coerceIn(0, (sw - w).coerceAtLeast(0))
        val y = (if (config.y >= 0) config.y else dp(64)).coerceIn(0, (sh - h).coerceAtLeast(0))
        return (w to h) to (x to y)
    }

    private fun applyBounds(config: OverlayConfig) {
        val p = params ?: return
        val (size, pos) = boundsFor(config)
        p.width = size.first; p.height = size.second; p.x = pos.first; p.y = pos.second
        update()
    }

    private fun update() {
        val v = windowRoot ?: return
        runCatching { windowManager.updateViewLayout(v, params) }
    }

    private fun clampToScreen() {
        val p = params ?: return
        val (sw, sh) = screenSize()
        p.width = p.width.coerceAtMost(sw)
        p.height = p.height.coerceAtMost(sh)
        p.x = p.x.coerceIn(0, (sw - p.width).coerceAtLeast(0))
        p.y = p.y.coerceIn(0, (sh - p.height).coerceAtLeast(0))
    }

    // Thẻ dài hơn khung thì vuốt dọc là cuộn thẻ, còn lại kéo đâu cũng di chuyển cửa sổ.
    override fun canDragWindow(dx: Float, dy: Float): Boolean =
        !(session?.cardOverflows == true && abs(dy) > abs(dx))

    override fun beginMove(rawX: Float, rawY: Float) {
        val p = params ?: return
        gestureStartRawX = rawX; gestureStartRawY = rawY
        startX = p.x; startY = p.y; startW = p.width; startH = p.height
        session?.touch()
    }

    override fun moveTo(rawX: Float, rawY: Float) {
        val p = params ?: return
        p.x = startX + (rawX - gestureStartRawX).roundToInt()
        p.y = startY + (rawY - gestureStartRawY).roundToInt()
        clampToScreen()
        update()
    }

    override fun beginResize(rawX: Float, rawY: Float) {
        val p = params ?: return
        gestureStartRawX = rawX; gestureStartRawY = rawY
        startW = p.width; startH = p.height
        isResizing = true
        session?.touch()
    }

    override fun resizeTo(rawX: Float, rawY: Float) {
        val p = params ?: return
        val (sw, sh) = screenSize()
        p.width = (startW + (rawX - gestureStartRawX).roundToInt()).coerceIn(dp(220), sw - p.x)
        p.height = (startH + (rawY - gestureStartRawY).roundToInt()).coerceIn(minH(), sh - p.y)
        update()
    }

    // Hai ngón: kéo theo trung điểm, chụm/mở để thu nhỏ/phóng to cửa sổ (giữ tỉ lệ).
    override fun beginPinch(centerX: Float, centerY: Float, span: Float) {
        val p = params ?: return
        gestureStartRawX = centerX; gestureStartRawY = centerY
        startX = p.x; startY = p.y; startW = p.width; startH = p.height
        pinchStartSpan = span
        session?.touch()
    }

    override fun pinchTo(centerX: Float, centerY: Float, span: Float) {
        val p = params ?: return
        val (sw, sh) = screenSize()
        val raw = if (pinchStartSpan > dp(8)) span / pinchStartSpan else 1f
        // Giới hạn tỉ lệ để cửa sổ không nhỏ hơn mức tối thiểu hay lớn hơn màn hình.
        val minScale = maxOf(dp(220).toFloat() / startW, minH().toFloat() / startH)
        val maxScale = minOf(sw.toFloat() / startW, sh.toFloat() / startH)
        val scale = raw.coerceIn(minOf(minScale, 1f), maxOf(maxScale, 1f))
        p.width = (startW * scale).roundToInt()
        p.height = (startH * scale).roundToInt()
        // Điểm dưới hai ngón đứng yên tương đối với cửa sổ khi phóng to/thu nhỏ.
        p.x = (centerX - (gestureStartRawX - startX) * scale).roundToInt()
        p.y = (centerY - (gestureStartRawY - startY) * scale).roundToInt()
        clampToScreen()
        update()
    }

    override fun endGesture() {
        isResizing = false
        val p = params ?: return
        session?.let {
            // Đổi chiều rộng làm chữ dàn lại dòng: quay về đúng câu đang đọc.
            if (it.mode == ScriptMode.TEXT && p.width != startW) it.restoreCharOffset = it.currentCharOffset
            it.config = it.config.copy(x = p.x, y = p.y, width = p.width, height = p.height)
        }
        lifecycleScope.launch { settings.saveWindowBounds(p.x, p.y, p.width, p.height) }
    }

    override fun onConfigChanged(config: OverlayConfig) {
        // Lưu chỉnh nhanh (tốc độ, cỡ chữ, độ đục) làm thiết lập gần nhất, gộp các lần bấm liên tiếp.
        if (!rememberLast) return
        saveConfigJob?.cancel()
        saveConfigJob = lifecycleScope.launch {
            delay(600)
            settings.setLastOverlay(config)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Xoay màn hình: tính lại kích thước và vị trí (lỗi xoay ngang của app gốc).
        val s = session ?: return
        if (s.config.autoRotate) {
            val (size, pos) = boundsFor(s.config.copy(width = -1, height = -1))
            params?.apply { width = size.first; height = size.second; x = pos.first; y = pos.second.coerceAtMost(y) }
        }
        clampToScreen()
        update()
    }

    override fun close() {
        lifecycleScope.launch {
            saveProgress()
            removeWindow()
            controller.update { OverlayStatus() }
            ServiceCompat.stopForeground(this@OverlayService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun removeWindow() {
        statusJob?.cancel()
        session?.dispose()
        session = null
        windowRoot?.let { runCatching { windowManager.removeView(it) } }
        windowRoot = null
        composeView = null
        params = null
    }

    override fun onDestroy() {
        webSync.setLive(false)
        removeWindow()
        controller.update { OverlayStatus() }
        store.clear()
        super.onDestroy()
    }

    // ---------------- Thông báo thường trực ----------------

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.overlay_channel_name), NotificationManager.IMPORTANCE_LOW)
            .apply { description = getString(R.string.overlay_channel_desc); setShowBadge(false) }
        nm.createNotificationChannel(channel)
    }

    private fun startInForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun notify(s: OverlaySession) {
        val pct = (s.progress * 100).roundToInt()
        val text = getString(if (s.playing) R.string.notif_playing else R.string.notif_paused, pct)
        val n = buildNotification(text, s.playing, s.title)
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, n)
    }

    private fun buildNotification(text: String, playing: Boolean, title: String = getString(R.string.app_name)): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        fun action(a: String, code: Int) = PendingIntent.getService(this, code, Intent(this, OverlayService::class.java).setAction(a), flags)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, getString(if (playing) R.string.notif_action_pause else R.string.notif_action_play), action(ACTION_TOGGLE, 1))
            .addAction(0, getString(R.string.notif_action_close), action(ACTION_CLOSE, 2))
            .build()
    }

    companion object {
        const val ACTION_START = "com.teleppapp.teleprompter.overlay.START"
        const val ACTION_TOGGLE = "com.teleppapp.teleprompter.overlay.TOGGLE"
        const val ACTION_SHOW = "com.teleppapp.teleprompter.overlay.SHOW"
        const val ACTION_CLOSE = "com.teleppapp.teleprompter.overlay.CLOSE"
        const val EXTRA_SCRIPT_ID = "scriptId"
        const val EXTRA_FROM_START = "fromStart"
        const val EXTRA_CONFIG = "config"
        private const val CHANNEL_ID = "overlay"
        private const val NOTIFICATION_ID = 42
    }
}
