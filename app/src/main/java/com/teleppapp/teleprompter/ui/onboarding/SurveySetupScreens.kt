package com.teleppapp.teleprompter.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.ui.theme.TeleColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Bảng màu ấm của thiết kế v2 (V2b-Survey, V2c-Setup), chỉ dùng cho hai màn này. */
private object V2 {
    val Background = Color(0xFFFAF7F5)
    val Ink = Color(0xFF1A1411)
    val Muted = Color(0xFF6B605A)          // chữ phụ, ≈ 5.9:1 trên nền
    val Eyebrow = Color(0xFFB42F0C)        // "Câu 1 trên 3 · …"
    val Track = Color(0xFFEDE5E0)          // thanh tiến trình trống, bước chưa tới
    val Tile = Color(0xFFFBE7DE)           // ô biểu tượng của lựa chọn
    val Selected = Color(0xFFFFF3EE)       // nền lựa chọn đang chọn
    val DotBorder = Color(0xFFD9CEC8)      // vòng tròn chọn khi chưa chọn
    val RingTrack = Color(0xFFF3E4DC)      // nền vòng tiến độ, vệt xoay chờ
    val Shadow = Color(0xFF3C1E14)
}

/** cubic-bezier(.2,.8,.2,1) trong thiết kế: ra nhanh, dừng êm. */
private val EaseOut = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val EaseInOutQuad = Easing { t -> if (t < .5f) 2 * t * t else 1 - (-2 * t + 2).let { it * it } / 2 }

/** Thời gian chờ sau khi chọn, để kịp thấy dấu tích trước khi sang câu tiếp. */
private const val AUTO_ADVANCE_MS = 450L

/** Bóng nhẹ hai lớp của thẻ trắng trong thiết kế (0 1 2 / 0 6 16, màu nâu 6%). */
private fun Modifier.softCard(shape: Shape, elevation: Dp = 6.dp) =
    shadow(elevation, shape, ambientColor = V2.Shadow.copy(alpha = .10f), spotColor = V2.Shadow.copy(alpha = .14f))
        .clip(shape)

/** Hiện dần và trồi lên 14dp sau [delayMs] (keyframe v2rise). */
@Composable
private fun Modifier.riseIn(delayMs: Int, durationMs: Int = 420): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        p.animateTo(1f, tween(durationMs, easing = EaseOut))
    }
    val dy = with(LocalDensity.current) { 14.dp.toPx() }
    return graphicsLayer {
        alpha = p.value
        translationY = (1 - p.value) * dy
    }
}

/** Phóng to từ 0.5 → 1.1 → 1 khi xuất hiện (keyframe v2pop). */
@Composable
private fun Modifier.popIn(durationMs: Int): Modifier {
    val s = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        s.animateTo(1f, tween(durationMs, easing = LinearEasing))
    }
    return graphicsLayer {
        val t = s.value
        // 0 → 60%: 0.5 → 1.1 và hiện dần; 60% → 100%: 1.1 → 1.
        val scale = if (t < .6f) .5f + EaseOut.transform(t / .6f) * .6f else 1.1f - EaseOut.transform((t - .6f) / .4f) * .1f
        scaleX = scale; scaleY = scale
        alpha = EaseOut.transform((t / .6f).coerceAtMost(1f))
    }
}

/** S02 – Ba câu hỏi: mỗi câu một trang, chọn xong tự sang câu tiếp. */
@Composable
fun SurveyScreen(vm: OnboardingViewModel, onBackToWelcome: () -> Unit, onDone: () -> Unit) {
    val step by vm.step.collectAsState()
    val answers by vm.answers.collectAsState()
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Job?>(null) }

    fun goBack() {
        pending?.cancel(); pending = null
        if (step == 0) onBackToWelcome() else vm.back()
    }
    BackHandler(enabled = step > 0) { goBack() }

    Column(
        Modifier
            .fillMaxSize()
            .background(V2.Background)
            .safeDrawingPadding()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 28.dp),
    ) {
        // Nút quay lại lệch trái 10dp như thiết kế; khoảng cách tới thanh tiến trình vẫn là 12dp.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::goBack, modifier = Modifier.size(44.dp).offset(x = (-10).dp)) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    stringResource(if (step == 0) R.string.action_back else R.string.survey_prev),
                    tint = V2.Ink,
                )
            }
            Spacer(Modifier.width(2.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(vm.questions.size) { i ->
                    val fill by animateFloatAsState(
                        when {
                            i < step || (i == step && answers[i] != null) -> 1f
                            i == step -> .35f
                            else -> 0f
                        },
                        tween(480, easing = EaseOut), label = "bar$i",
                    )
                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(V2.Track)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(fill).clip(RoundedCornerShape(3.dp)).background(TeleColors.Primary))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.survey_skip),
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { pending?.cancel(); pending = null; onDone() }
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = V2.Muted,
            )
        }

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(380, easing = EaseOut)) { dir * it / 14 } + fadeIn(tween(380, easing = EaseOut)))
                    .togetherWith(fadeOut(tween(120)))
            },
            label = "question",
        ) { s ->
            val q = vm.questions[s]
            val last = s == vm.questions.size - 1
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(28.dp))
                Text(
                    stringResource(q.question),
                    fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = V2.Ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(stringResource(q.sub), fontSize = 16.sp, lineHeight = 24.sp, color = V2.Muted)
                Spacer(Modifier.height(22.dp))
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    q.options.forEachIndexed { i, o ->
                        SurveyOptionRow(
                            label = stringResource(o.label),
                            sub = stringResource(o.sub),
                            icon = o.icon,
                            on = answers[s] == o.id,
                            modifier = Modifier.riseIn(80 + i * 60),
                        ) {
                            if (pending?.isActive == true) return@SurveyOptionRow
                            vm.pick(o.id)
                            pending = scope.launch {
                                delay(AUTO_ADVANCE_MS)
                                pending = null
                                if (last) onDone() else vm.next()
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SurveyOptionRow(
    label: String,
    sub: String,
    @DrawableRes icon: Int,
    on: Boolean,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val bg by animateColorAsState(if (on) V2.Selected else Color.White, tween(220), label = "bg")
    val tile by animateColorAsState(if (on) Color.White else V2.Tile, tween(220), label = "tile")
    val lift by animateDpAsState(if (on) (-1).dp else 0.dp, tween(220), label = "lift")
    val elevation by animateDpAsState(if (on) 10.dp else 6.dp, tween(220), label = "elev")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .offset(y = lift)
            .shadow(
                elevation, shape,
                ambientColor = (if (on) TeleColors.Primary else V2.Shadow).copy(alpha = .10f),
                spotColor = (if (on) TeleColors.Primary else V2.Shadow).copy(alpha = .16f),
            )
            .clip(shape)
            .background(bg)
            .then(if (on) Modifier.border(2.dp, TeleColors.Primary, shape) else Modifier)
            .selectable(selected = on, role = Role.RadioButton, onClick = onPick)
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(tile), contentAlignment = Alignment.Center) {
            Image(painterResource(icon), null, modifier = Modifier.size(26.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = V2.Ink)
            Text(sub, fontSize = 14.sp, lineHeight = 20.sp, color = V2.Muted, modifier = Modifier.padding(top = 2.dp))
        }
        val dot by animateColorAsState(if (on) TeleColors.Primary else Color.White, tween(220), label = "dot")
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(dot)
                .then(if (on) Modifier else Modifier.border(2.dp, V2.DotBorder, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp).popIn(360))
        }
    }
}

private data class SetupStep(val at: Int, val label: String, val sub: String)

/** S03 – Đang chuẩn bị: áp dụng thiết lập thật theo câu trả lời, vòng tiến độ ~2,8 giây rồi chờ bấm "Bắt đầu thôi". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupLoadingScreen(vm: OnboardingViewModel, onEnter: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        vm.applyAndFinish { }
        progress.animateTo(1f, tween(durationMillis = 2_800, easing = EaseInOutQuad))
        vm.markDone()
    }
    val pct = (progress.value * 100).toInt()
    val done = pct >= 100
    val a = vm.surveyAnswers

    // Mỗi dòng mô tả đúng thiết lập SettingsRepository.applySurvey vừa áp dụng.
    val rememberLast = a.frequency == "daily" || a.pain == "slow" || a.frequency == null
    val steps = listOf(
        when (a.purpose) {
            "live" -> SetupStep(34, stringResource(R.string.setup_step_live), stringResource(R.string.setup_step_live_sub))
            "short" -> SetupStep(34, stringResource(R.string.setup_step_short), stringResource(R.string.setup_step_pace_sub, 150, 3))
            "talk" -> SetupStep(34, stringResource(R.string.setup_step_slow_pace), stringResource(R.string.setup_step_talk_sub))
            "meet" -> SetupStep(34, stringResource(R.string.setup_step_slow_pace), stringResource(R.string.setup_step_meet_sub))
            else -> SetupStep(34, stringResource(R.string.setup_step_default), stringResource(R.string.setup_step_pace_sub, 140, 3))
        },
        when (a.pain) {
            "eyes" -> SetupStep(67, stringResource(R.string.setup_step_eyes), stringResource(R.string.setup_step_eyes_sub))
            "cover" -> SetupStep(67, stringResource(R.string.setup_step_cover), stringResource(R.string.setup_step_cover_sub))
            "slow" -> SetupStep(67, stringResource(R.string.setup_step_slow), stringResource(R.string.setup_step_slow_sub))
            else -> SetupStep(67, stringResource(R.string.setup_step_forget), stringResource(R.string.setup_step_forget_sub))
        },
        when {
            a.frequency == "weekly" -> SetupStep(100, stringResource(R.string.setup_step_weekly), stringResource(R.string.setup_step_weekly_sub))
            rememberLast -> SetupStep(100, stringResource(R.string.setup_step_daily), stringResource(R.string.setup_step_daily_sub))
            else -> SetupStep(100, stringResource(R.string.setup_step_some), stringResource(R.string.setup_step_some_sub))
        },
    )
    // Chip tóm tắt chỉ cho những câu đã trả lời (Bỏ qua thì không bịa câu trả lời).
    val chips = listOfNotNull(
        a.purpose?.let { id ->
            chipFor(id, when (id) {
                "short" -> R.string.setup_chip_short
                "talk" -> R.string.setup_chip_talk
                "meet" -> R.string.setup_chip_meet
                else -> R.string.setup_chip_live
            })
        },
        a.frequency?.let { id -> vm.labelFor(1)?.let { chipFor(id, it) } },
        a.pain?.let { id ->
            chipFor(id, when (id) {
                "eyes" -> R.string.setup_chip_eyes
                "cover" -> R.string.setup_chip_cover
                "slow" -> R.string.setup_chip_slow
                else -> R.string.setup_chip_forget
            })
        },
    )

    val progressDesc = stringResource(R.string.setup_progress_desc)
    Column(
        Modifier
            .fillMaxSize()
            .background(V2.Background)
            .safeDrawingPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Phần nội dung cuộn được để nút dưới cùng luôn nằm trong màn hình (màn thấp, cỡ chữ lớn).
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 56.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chips.forEachIndexed { i, (icon, label) ->
                        val shape = RoundedCornerShape(17.dp)
                        Row(
                            Modifier
                                .riseIn(100 + i * 80)
                                .softCard(shape, 4.dp)
                                .background(Color.White)
                                .heightIn(min = 34.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Image(painterResource(icon), null, modifier = Modifier.size(16.dp))
                            Text(label, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = V2.Ink)
                        }
                    }
                }
                Spacer(Modifier.height(36.dp))
            }

            ProgressRing(progress.value, pct, done, Modifier.semantics {
                contentDescription = progressDesc
                progressBarRangeInfo = ProgressBarRangeInfo(progress.value, 0f..1f)
            })

            Spacer(Modifier.height(30.dp))
            Text(
                stringResource(
                    when {
                        !done -> R.string.setup_title_loading
                        a.purpose == "live" -> R.string.setup_title_ready_live
                        else -> R.string.setup_title_ready
                    }
                ),
                fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp,
                color = V2.Ink, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(
                    when {
                        done -> R.string.setup_sub_ready
                        chips.isNotEmpty() -> R.string.setup_sub_loading
                        else -> R.string.setup_sub_loading_default
                    }
                ),
                fontSize = 16.sp, lineHeight = 24.sp, color = V2.Muted, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                steps.forEachIndexed { i, s ->
                    val stepDone = pct >= s.at
                    val active = !stepDone && pct >= (if (i == 0) 0 else steps[i - 1].at)
                    SetupStepRow(s, stepDone, active, Modifier.riseIn(260 + i * 90))
                }
            }
        }

        // Xong thì để dấu tích kịp hiện rồi tự vào app, không cần bấm nút.
        if (done) {
            LaunchedEffect(Unit) {
                delay(1000)
                onEnter()
            }
        }
    }
}

@Composable
private fun chipFor(id: String, label: Int): Pair<Int, String> = chipIcon(id) to stringResource(label)

@DrawableRes
private fun chipIcon(id: String): Int = when (id) {
    "short" -> R.drawable.ic_survey_short
    "talk" -> R.drawable.ic_survey_talk
    "meet" -> R.drawable.ic_survey_meet
    "daily" -> R.drawable.ic_survey_daily
    "weekly" -> R.drawable.ic_survey_weekly
    "some" -> R.drawable.ic_survey_some
    "forget" -> R.drawable.ic_survey_forget
    "eyes" -> R.drawable.ic_survey_eyes
    "cover" -> R.drawable.ic_survey_cover
    "slow" -> R.drawable.ic_survey_slow
    else -> R.drawable.ic_survey_live
}

/** Vòng tiến độ 168dp: quầng sáng phía sau, nền trắng, vệt Primary; xong thì nảy dấu tích và lan một vòng sóng. */
@Composable
private fun ProgressRing(value: Float, pct: Int, done: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(168.dp), contentAlignment = Alignment.Center) {
        // Quầng sáng radial rộng hơn vòng 18dp mỗi phía.
        Canvas(Modifier.size(204.dp)) {
            drawCircle(
                Brush.radialGradient(
                    listOf(TeleColors.Primary.copy(alpha = .16f), TeleColors.Primary.copy(alpha = 0f)),
                    center = center, radius = size.minDimension / 2,
                ),
            )
        }
        if (done) {
            val burst = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(120)
                burst.animateTo(1f, tween(900, easing = EaseOut))
            }
            Box(
                Modifier
                    .size(168.dp)
                    .graphicsLayer {
                        val s = .9f + .55f * burst.value
                        scaleX = s; scaleY = s
                        alpha = .6f * (1 - burst.value)
                    }
                    .border(3.dp, TeleColors.Primary, CircleShape),
            )
        }
        Canvas(Modifier.size(168.dp)) {
            val stroke = 10.dp.toPx()
            val r = 72.dp.toPx()
            val topLeft = Offset(center.x - r, center.y - r)
            drawCircle(Color.White, r)
            drawCircle(V2.RingTrack, r, style = Stroke(stroke))
            drawArc(
                TeleColors.Primary, -90f, 360f * value, false, topLeft, Size(r * 2, r * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        if (done) {
            Box(
                Modifier
                    .popIn(520)
                    .size(84.dp)
                    .shadow(14.dp, CircleShape, ambientColor = TeleColors.Primary.copy(alpha = .25f), spotColor = TeleColors.Primary.copy(alpha = .35f))
                    .background(TeleColors.Primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(48.dp)) }
        } else {
            Text(stringResource(R.string.setup_percent, pct), fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, color = V2.Ink)
        }
    }
}

@Composable
private fun SetupStepRow(s: SetupStep, done: Boolean, active: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val alpha by animateFloatAsState(if (done || active) 1f else .45f, tween(360), label = "alpha")
    val iconBg by animateColorAsState(
        when {
            done -> TeleColors.Primary
            active -> Color.White
            else -> V2.Track
        },
        tween(300), label = "iconBg",
    )
    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha }
            .softCard(shape)
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(iconBg), contentAlignment = Alignment.Center) {
            when {
                done -> Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp).popIn(420))
                active -> CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = TeleColors.Primary, trackColor = V2.RingTrack, strokeWidth = 2.5.dp,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(s.label, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = V2.Ink)
            Text(s.sub, fontSize = 13.sp, lineHeight = 18.sp, color = V2.Muted, modifier = Modifier.padding(top = 1.dp))
        }
    }
}

