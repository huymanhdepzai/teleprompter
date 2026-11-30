package com.teleppapp.teleprompter.ui.splash

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.R

/** Màu theo thiết kế V2Splash (canvas "v2 – Nâng cấp", artboard "00 Splash"). */
private object SplashColors {
    val Background = Color(0xFFFAF7F5)
    /** Đỏ nhấn: quầng sáng, bóng logo, thanh tiến trình. */
    val Accent = Color(0xFFF14B3D)
    /** Viền sóng lan ra từ chấm REC trên logo. */
    val Rec = Color(0xFFF2240E)
    val Ink = Color(0xFF1A1411)
    val Muted = Color(0xFF6B605A)
    val Track = Color(0xFFEDE5E0)
}

/** cubic-bezier(.2,.8,.2,1) của thiết kế: vào nhanh, dừng êm. */
private val EaseOutSoft = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
/** ease-out của CSS, cho sóng REC. */
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
/** ease-in-out của CSS, dùng cho nhịp "thở" của quầng sáng. */
private val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private val LogoSize = 136.dp
/** Quầng sáng tràn ra ngoài logo 36dp mỗi phía. */
private val HaloSize = LogoSize + 72.dp
/** Chấm REC trong ảnh logo: vòng 24dp, góc trên-trái tại (89, 15) trong khung 136dp. */
private val RecSize = 24.dp
private val RecX = 89.dp
private val RecY = 15.dp

/** Tổng thời gian splash: thanh tiến trình chạy xong ở 2400 ms, giữ thêm một nhịp rồi vào app. */
private const val SPLASH_TOTAL_MS = 2_550L

/**
 * Màn khởi động có chuyển động: logo bật vào, quầng sáng "thở", chấm REC lan sóng,
 * tên app và khẩu hiệu trồi lên, thanh tiến trình chạy. Chạm bất kỳ đâu để bỏ qua.
 * Máy tắt hiệu ứng chuyển động thì hiện tĩnh và vào app ngay.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    fun start() = if (reduceMotion) 1f else 0f

    val logoScale = remember { Animatable(if (reduceMotion) 1f else 0.82f) }
    val logoAlpha = remember { Animatable(start()) }
    val halo = remember { Animatable(0f) }
    val rec = remember { Animatable(0f) }
    val title = remember { Animatable(start()) }
    val tagline = remember { Animatable(start()) }
    val bar = remember { Animatable(start()) }
    val footer = remember { Animatable(start()) }
    val fill = remember { Animatable(start()) }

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
            // Quầng sáng: từ 700 ms, mỗi nhịp 2400 ms (rõ dần rồi nhạt lại).
            launch {
                delay(700)
                while (true) {
                    halo.animateTo(1f, tween(1200, easing = EaseInOut))
                    halo.animateTo(0f, tween(1200, easing = EaseInOut))
                }
            }
            // Chấm REC: từ 900 ms, lan sóng 3 lần, mỗi lần 1600 ms.
            launch {
                delay(900)
                repeat(3) {
                    rec.snapTo(0f)
                    rec.animateTo(1f, tween(1600, easing = EaseOut))
                }
            }
            launch { title.animateTo(1f, tween(520, delayMillis = 520, easing = EaseOutSoft)) }
            launch { tagline.animateTo(1f, tween(520, delayMillis = 620, easing = EaseOutSoft)) }
            launch { bar.animateTo(1f, tween(400, delayMillis = 700)) }
            launch { footer.animateTo(1f, tween(520, delayMillis = 760, easing = EaseOutSoft)) }
            launch { fill.animateTo(1f, tween(1600, delayMillis = 800, easing = FastOutSlowInEasing)) }
            launch { delay(SPLASH_TOTAL_MS); finish() }
        }
    }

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
            Box(Modifier.size(LogoSize), contentAlignment = Alignment.Center) {
                // Quầng sáng đỏ phía sau logo, "thở" nhẹ (độ rõ .55 ↔ .9, phóng 1 ↔ 1.06).
                Canvas(
                    Modifier.requiredSize(HaloSize).graphicsLayer {
                        val p = halo.value
                        alpha = logoAlpha.value * (0.55f + 0.35f * p)
                        scaleX = 1f + 0.06f * p
                        scaleY = 1f + 0.06f * p
                    },
                ) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(SplashColors.Accent.copy(alpha = 0.22f), SplashColors.Accent.copy(alpha = 0f)),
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
                    recProgress = rec.value,
                )
            }

            Text(
                stringResource(R.string.splash_title),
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
                        .clip(RoundedCornerShape(2.dp)).background(SplashColors.Accent),
                )
            }
        }

        Text(
            stringResource(R.string.splash_domain),
            fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp,
            color = SplashColors.Muted,
            modifier = Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 36.dp).rise(footer.value),
        )
    }
}

/**
 * Logo ảnh 136dp (bo 30dp, bóng đỏ) và vòng sóng lan ra từ chấm REC.
 * Logo là hình thương hiệu nên không lật theo RTL.
 */
@Composable
private fun SplashLogo(modifier: Modifier, recProgress: Float) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier
            .size(LogoSize)
            .shadow(22.dp, shape, ambientColor = SplashColors.Accent, spotColor = SplashColors.Accent),
    ) {
        Image(
            painterResource(R.drawable.splash_logo),
            contentDescription = null,
            modifier = Modifier.size(LogoSize).clip(shape),
        )
        // Sóng REC: phóng 1 → 2.1, nhạt .9 → 0.
        if (recProgress > 0f && recProgress < 1f) {
            Box(
                Modifier
                    .offset(x = RecX, y = RecY)
                    .size(RecSize)
                    .graphicsLayer {
                        val s = 1f + 1.1f * recProgress
                        scaleX = s
                        scaleY = s
                        alpha = 0.9f * (1f - recProgress)
                    }
                    .border(2.dp, SplashColors.Rec, CircleShape),
            )
        }
    }
}

/** Hiện dần và trồi lên [distance] (mặc định 12dp) theo [progress] 0..1. */
private fun Modifier.rise(progress: Float, distance: Dp = 12.dp): Modifier = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * distance.toPx()
}
