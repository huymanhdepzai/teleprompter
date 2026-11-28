package com.teleppapp.teleprompter.ui.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.data.model.SurveyAnswers
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import javax.inject.Inject

data class SurveyOption(val id: String, @StringRes val label: Int, @StringRes val sub: Int, @DrawableRes val icon: Int)

/** [hint]: cụm ngắn cạnh "Câu n trên 3"; [sub]: câu giải thích dưới câu hỏi. */
data class SurveyQuestion(@StringRes val question: Int, @StringRes val hint: Int, @StringRes val sub: Int, val options: List<SurveyOption>)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {

    val questions = listOf(
        SurveyQuestion(
            R.string.survey_q_purpose, R.string.survey_hint_q1, R.string.survey_sub_purpose, listOf(
                SurveyOption("live", R.string.survey_live, R.string.survey_live_sub, R.drawable.ic_survey_live),
                SurveyOption("short", R.string.survey_short, R.string.survey_short_sub, R.drawable.ic_survey_short),
                SurveyOption("talk", R.string.survey_talk, R.string.survey_talk_sub, R.drawable.ic_survey_talk),
                SurveyOption("meet", R.string.survey_meet, R.string.survey_meet_sub, R.drawable.ic_survey_meet),
            )
        ),
        SurveyQuestion(
            R.string.survey_q_frequency, R.string.survey_hint_q2, R.string.survey_sub_frequency, listOf(
                SurveyOption("daily", R.string.survey_daily, R.string.survey_daily_sub, R.drawable.ic_survey_daily),
                SurveyOption("weekly", R.string.survey_weekly, R.string.survey_weekly_sub, R.drawable.ic_survey_weekly),
                SurveyOption("some", R.string.survey_some, R.string.survey_some_sub, R.drawable.ic_survey_some),
            )
        ),
        SurveyQuestion(
            R.string.survey_q_pain, R.string.survey_hint_q3, R.string.survey_sub_pain, listOf(
                SurveyOption("forget", R.string.survey_forget, R.string.survey_forget_sub, R.drawable.ic_survey_forget),
                SurveyOption("eyes", R.string.survey_eyes, R.string.survey_eyes_sub, R.drawable.ic_survey_eyes),
                SurveyOption("cover", R.string.survey_cover, R.string.survey_cover_sub, R.drawable.ic_survey_cover),
                SurveyOption("slow", R.string.survey_slow, R.string.survey_slow_sub, R.drawable.ic_survey_slow),
            )
        ),
    )

    private val _step = MutableStateFlow(0)
    val step: StateFlow<Int> = _step.asStateFlow()

    private val _answers = MutableStateFlow(listOf<String?>(null, null, null))
    val answers: StateFlow<List<String?>> = _answers.asStateFlow()

    fun pick(id: String) = _answers.update { it.toMutableList().also { l -> l[_step.value] = id } }
    fun next() = _step.update { (it + 1).coerceAtMost(questions.size - 1) }
    fun back() = _step.update { (it - 1).coerceAtLeast(0) }

    val surveyAnswers get() = _answers.value.let { SurveyAnswers(it[0], it[1], it[2]) }

    /** S03: áp dụng thiết lập mặc định thật theo câu trả lời (kể cả khi Bỏ qua). */
    fun applyAndFinish(onApplied: () -> Unit) = viewModelScope.launch {
        settings.applySurvey(surveyAnswers)
        onApplied()
    }

    fun markDone() = viewModelScope.launch { settings.setOnboardingDone() }

    /** Id chuỗi của câu trả lời đã chọn cho câu [question] (giao diện tự dịch khi hiển thị). */
    @StringRes
    fun labelFor(question: Int): Int? {
        val id = _answers.value[question] ?: return null
        return questions[question].options.firstOrNull { it.id == id }?.label
    }
}
