package com.teleppapp.teleprompter.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.model.Script
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.model.SurveyAnswers
import com.teleppapp.teleprompter.ui.theme.AppTextScale
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Thiết lập chung (Preferences DataStore). */
data class AppSettings(
    val onboardingDone: Boolean = false,
    val survey: SurveyAnswers = SurveyAnswers(),
    val textScale: AppTextScale = AppTextScale.Normal,
    val rememberLastOverlay: Boolean = true,
    val autoDim: Boolean = true,
    val haptics: Boolean = true,
    val defaultOverlay: OverlayConfig = OverlayConfig(),
    val lastOverlay: OverlayConfig? = null,
    /** Dạng mặc định cho kịch bản AI, suy từ khảo sát (livestream → Thẻ). */
    val preferredMode: ScriptMode = ScriptMode.TEXT,
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object K {
        val onboardingDone = booleanPreferencesKey("onboardingDone")
        val surveyPurpose = stringPreferencesKey("survey_purpose")
        val surveyFrequency = stringPreferencesKey("survey_frequency")
        val surveyPain = stringPreferencesKey("survey_pain")
        val textScale = stringPreferencesKey("appTextScale")
        val rememberLast = booleanPreferencesKey("rememberLastOverlay")
        val autoDim = booleanPreferencesKey("autoDim")
        val haptics = booleanPreferencesKey("haptics")
        val defaultOverlay = stringPreferencesKey("defaultOverlayConfig")
        val lastOverlay = stringPreferencesKey("lastOverlayConfig")
        val preferredMode = stringPreferencesKey("preferredMode")
        val aiUsed = intPreferencesKey("aiCreditsUsedToday")
        val aiResetDay = longPreferencesKey("aiCreditsResetAt")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            onboardingDone = p[K.onboardingDone] ?: false,
            survey = SurveyAnswers(p[K.surveyPurpose], p[K.surveyFrequency], p[K.surveyPain]),
            textScale = p[K.textScale]?.let { runCatching { AppTextScale.valueOf(it) }.getOrNull() } ?: AppTextScale.Normal,
            rememberLastOverlay = p[K.rememberLast] ?: true,
            autoDim = p[K.autoDim] ?: true,
            haptics = p[K.haptics] ?: true,
            defaultOverlay = p[K.defaultOverlay]?.let(::decode) ?: OverlayConfig(),
            lastOverlay = p[K.lastOverlay]?.let(::decode),
            preferredMode = p[K.preferredMode]?.let { runCatching { ScriptMode.valueOf(it) }.getOrNull() } ?: ScriptMode.TEXT,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    private fun decode(s: String): OverlayConfig? =
        runCatching { json.decodeFromString(OverlayConfig.serializer(), s).clamped() }.getOrNull()

    private fun encode(c: OverlayConfig) = json.encodeToString(OverlayConfig.serializer(), c)

    /**
     * Thiết lập dùng khi phát: riêng của kịch bản (nếu đã bật "Nhớ thiết lập này"),
     * rồi tới thiết lập gần nhất (nếu bật "Nhớ thiết lập gần nhất"), cuối cùng là mặc định.
     */
    suspend fun effectiveOverlay(script: Script?): OverlayConfig {
        val s = current()
        return (script?.overlayConfig ?: s.lastOverlay.takeIf { s.rememberLastOverlay } ?: s.defaultOverlay).clamped()
    }

    suspend fun setTextScale(scale: AppTextScale) = context.dataStore.edit { it[K.textScale] = scale.name }
    suspend fun setRememberLast(on: Boolean) = context.dataStore.edit { it[K.rememberLast] = on }
    suspend fun setAutoDim(on: Boolean) = context.dataStore.edit { it[K.autoDim] = on }
    suspend fun setHaptics(on: Boolean) = context.dataStore.edit { it[K.haptics] = on }

    suspend fun setDefaultOverlay(c: OverlayConfig) = context.dataStore.edit { it[K.defaultOverlay] = encode(c.clamped()) }

    suspend fun setLastOverlay(c: OverlayConfig) = context.dataStore.edit { it[K.lastOverlay] = encode(c.clamped()) }

    /** Cập nhật mọi thiết lập cửa sổ nổi đang lưu (ví dụ công tắc "Xoay theo màn hình"). */
    suspend fun updateAllOverlays(transform: (OverlayConfig) -> OverlayConfig) = context.dataStore.edit { p ->
        val def = p[K.defaultOverlay]?.let(::decode) ?: OverlayConfig()
        p[K.defaultOverlay] = encode(transform(def))
        p[K.lastOverlay]?.let(::decode)?.let { p[K.lastOverlay] = encode(transform(it)) }
    }

    /** Lưu vị trí/kích thước cửa sổ lần cuối mà không đổi các thiết lập khác. */
    suspend fun saveWindowBounds(x: Int, y: Int, w: Int, h: Int) = context.dataStore.edit { p ->
        val last = p[K.lastOverlay]?.let(::decode) ?: p[K.defaultOverlay]?.let(::decode) ?: OverlayConfig()
        p[K.lastOverlay] = encode(last.copy(x = x, y = y, width = w, height = h))
        p[K.defaultOverlay]?.let(::decode)?.let { p[K.defaultOverlay] = encode(it.copy(x = x, y = y, width = w, height = h)) }
    }

    /**
     * S02 → S03: dùng câu trả lời để đặt giá trị mặc định thật.
     * Livestream → Thẻ + tự lặp; "cửa sổ che giao diện" → nền trong hơn, tự mờ;
     * "nhìn lệch camera" → đặt cửa sổ sát mép trên; dùng hằng ngày / ngại thiết lập → nhớ thiết lập gần nhất.
     */
    suspend fun applySurvey(answers: SurveyAnswers) {
        var c = OverlayConfig()
        var mode = ScriptMode.TEXT
        when (answers.purpose) {
            "live" -> { mode = ScriptMode.CARDS; c = c.copy(loopDelaySec = 8) }
            "short" -> c = c.copy(wpm = 150, countdownSec = 3, loopDelaySec = 0)
            "talk", "meet" -> c = c.copy(wpm = 130, fontSizeSp = 24, loopDelaySec = 0)
        }
        when (answers.pain) {
            "forget" -> { mode = ScriptMode.CARDS; c = c.copy(loopDelaySec = 8) }
            "eyes" -> c = c.copy(y = 0)
            "cover" -> c = c.copy(bgAlpha = 0.45f)
        }
        val remember = answers.frequency == "daily" || answers.pain == "slow" || answers.frequency == null
        context.dataStore.edit { p ->
            answers.purpose?.let { p[K.surveyPurpose] = it }
            answers.frequency?.let { p[K.surveyFrequency] = it }
            answers.pain?.let { p[K.surveyPain] = it }
            p[K.defaultOverlay] = encode(c)
            p[K.preferredMode] = mode.name
            p[K.rememberLast] = remember
            p[K.autoDim] = true
        }
    }

    suspend fun setOnboardingDone() = context.dataStore.edit { it[K.onboardingDone] = true }

    // ---- Lượt AI: chỉ đếm trên máy để hiển thị; giới hạn thật nằm ở Firebase AI Logic / server ----

    private fun today(): Long = LocalDate.now().toEpochDay()

    val aiUsedToday: Flow<Int> = context.dataStore.data.map { p ->
        if ((p[K.aiResetDay] ?: -1L) == today()) p[K.aiUsed] ?: 0 else 0
    }

    suspend fun consumeAiCredit() = context.dataStore.edit { p ->
        val day = today()
        val used = if ((p[K.aiResetDay] ?: -1L) == day) p[K.aiUsed] ?: 0 else 0
        p[K.aiResetDay] = day
        p[K.aiUsed] = used + 1
    }
}
