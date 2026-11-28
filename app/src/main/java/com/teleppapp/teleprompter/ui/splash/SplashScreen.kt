package com.teleppapp.teleprompter.ui.splash

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.R

/** Màu theo thiết kế V2Splash (canvas "v2 – Splash"). */
private object SplashColors {
    val Background = Color(0xFFFAF7F5)
    val Brand = Color(0xFFD63A12)
    val Ink = Color(0xFF1A1411)
    val Muted = Color(0xFF6B605A)
    val Track = Color(0xFFEDE5E0)
    val LineSoft = Color(0xFFFFD8C8)
}

/** cubic-bezier(.2,.8,.2,1) của thiết kế: vào nhanh, dừng êm. */
private val EaseOutSoft = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** Tổng thời gian splash: thanh tiến trình chạy xong ở 2400 ms, giữ thêm một nhịp rồi vào app. */
private const val SPLASH_TOTAL_MS = 2_550L

/**
 * Màn khởi động có chuyển động (logo bật vào, ba dòng chữ chạy ra, chữ trồi lên, thanh tiến trình).
 * Chạm bất kỳ đâu để bỏ qua. Máy tắt hiệu ứng chuyển động thì hiện tĩnh và vào app ngay.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    val logoScale = remember { Animatable(if (reduceMotion) 1f else 0.82f) }
    val logoAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val lines = remember { List(3) { Animatable(if (reduceMotion) 1f else 0f) } }
    val title = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val tagline = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val bar = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val footer = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val fill = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            delay(400)
            finish()
            return@LaunchedEffect
        }
        coroutineScope {
            // Logo: 0 → 60% phóng hơi quá (1.04) rồi về 1, mờ → rõ trong 60% đầu.
            launch {
                logoScale.animateTo(1f, keyframes {
                    durationMillis = 640
                    0.82f at 0 using EaseOutSoft
                    1.04f at 384 using EaseOutSoft
                })
            }
            launch { logoAlpha.animateTo(1f, tween(384, easing = EaseOutSoft)) }
            lines.forEachIndexed { i, a -> launch { a.animateTo(1f, tween(420, delayMillis = 360 + i * 80, easing = EaseOutSoft)) } }
            launch { title.animateTo(1f, tween(520, delayMillis = 520, easing = EaseOutSoft)) }
            launch { tagline.animateTo(1f, tween(520, delayMillis = 620, easing = EaseOutSoft)) }
            launch { bar.animateTo(1f, tween(400, delayMillis = 700)) }
            launch { footer.animateTo(1f, tween(520, delayMillis = 760, easing = EaseOutSoft)) }
            launch { fill.animateTo(1f, tween(1600, delayMillis = 800, easing = FastOutSlowInEasing)) }
            launch { delay(SPLASH_TOTAL_MS); finish() }
        }
    }

    // Quầng sáng sau logo "thở" nhẹ, bắt đầu sau khi logo đã hiện.
    val halo = rememberInfiniteTransition(label = "halo")
    val haloPhase by halo.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, delayMillis = 0, easing = LinearEasing), RepeatMode.Reverse),
        label = "haloPhase",
    )

    val skipDesc = stringResource(R.string.splash_skip_desc)
    val loadingDesc = stringResource(R.string.setup_entering)
    Column(
        Modifier
            .fillMaxSize()
            .background(SplashColors.Background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = { finish() },
            )
            .semantics { contentDescription = skipDesc },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(top = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                // Quầng sáng: tràn ra ngoài logo 34dp mỗi phía.
                Canvas(
                    Modifier.size(200.dp).graphicsLayer {
                        val p = if (reduceMotion) 0f else haloPhase
                        alpha = logoAlpha.value * (0.55f + 0.35f * p)
                        scaleX = 1f + 0.06f * p
                        scaleY = 1f + 0.06f * p
                    },
                ) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(SplashColors.Brand.copy(alpha = 0.20f), SplashColors.Brand.copy(alpha = 0f)),
                            center = center, radius = size.minDimension / 2,
                        ),
                    )
                }
                SplashLogo(
                    Modifier.graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    },
                    lines = lines.map { it.value },
                )
            }

            Text(
                stringResource(R.string.app_name),
                fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                color = SplashColors.Ink, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 36.dp, start = 24.dp, end = 24.dp).rise(title.value),
            )
            Text(
                stringResource(R.string.splash_tagline),
                fontSize = 16.sp, lineHeight = 24.sp, color = SplashColors.Muted, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, start = 24.dp, end = 24.dp).rise(tagline.value),
            )
            Box(
                Modifier
                    .padding(top = 40.dp)
                    .width(120.dp)
                    .height(4.dp)
                    .rise(bar.value, distance = 0.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SplashColors.Track)
                    .semantics {
                        contentDescription = loadingDesc
                        progressBarRangeInfo = ProgressBarRangeInfo(fill.value, 0f..1f)
                    },
            ) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(fill.value)
                        .clip(RoundedCornerShape(2.dp)).background(SplashColors.Brand),
                )
            }
        }

        Text(
            stringResource(R.string.splash_domain),
            fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp,
            color = SplashColors.Muted,
            modifier = Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 36.dp).rise(footer.value),
        )
        Spacer(Modifier.height(0.dp))
    }
}

/**
 * Logo: khối 132dp màu thương hiệu bo 36dp, ba dòng chữ trắng ngắn dần (dòng cuối màu đào).
 * [lines] = tiến độ 0..1 của từng dòng, chạy ra từ mép trái (logo là hình thương hiệu, không lật theo RTL).
 */
@Composable
private fun SplashLogo(modifier: Modifier, lines: List<Float>) {
    val shape = RoundedCornerShape(36.dp)
    Column(
        modifier
            .size(132.dp)
            .shadow(24.dp, shape, ambientColor = SplashColors.Brand, spotColor = SplashColors.Brand)
            .clip(shape)
            .background(SplashColors.Brand)
            .padding(horizontal = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        LogoLine(72.dp, Color.White, lines.getOrElse(0) { 1f })
        LogoLine(54.dp, Color.White.copy(alpha = 0.85f), lines.getOrElse(1) { 1f })
        LogoLine(36.dp, SplashColors.LineSoft, lines.getOrElse(2) { 1f })
    }
}

@Composable
private fun LogoLine(width: Dp, color: Color, progress: Float) {
    Box(
        Modifier
            .width(width)
            .height(10.dp)
            .graphicsLayer {
                scaleX = progress
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .clip(RoundedCornerShape(5.dp))
            .background(color),
    )
}

/** Hiện dần và trồi lên [distance] (mặc định 12dp) theo [progress] 0..1. */
private fun Modifier.rise(progress: Float, distance: Dp = 12.dp): Modifier = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * distance.toPx()
}
