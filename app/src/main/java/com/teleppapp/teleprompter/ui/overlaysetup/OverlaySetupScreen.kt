package com.teleppapp.teleprompter.ui.overlaysetup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.model.OverlayAlign
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.model.OverlayFontWeight
import com.teleppapp.teleprompter.data.model.OverlayLayout
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.ui.components.ChoiceChip
import com.teleppapp.teleprompter.ui.components.FieldLabel as BaseFieldLabel
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.SegmentOption
import com.teleppapp.teleprompter.ui.components.SegmentedControl
import com.teleppapp.teleprompter.ui.components.SwitchRow
import com.teleppapp.teleprompter.ui.components.TeleTopBar
import com.teleppapp.teleprompter.ui.nav.rememberPlayAction
import com.teleppapp.teleprompter.ui.theme.TeleColors
import kotlin.math.roundToInt
import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.stringResource
import com.teleppapp.teleprompter.util.res

/** Cỡ chữ (pt) · tên đọc cho trình đọc màn hình · cỡ chữ "A" hiện trên nút. */
private val SIZE_PRESETS = listOf(Triple(20, R.string.setup_size_medium, 15), Triple(26, R.string.setup_size_large, 20), Triple(34, R.string.setup_size_xlarge, 26))
private val BG_PRESETS = listOf(0.35f to R.string.setup_bg_clear, 0.65f to R.string.setup_bg_medium, 0.9f to R.string.setup_bg_dark)
/** Tên màu chữ, cùng thứ tự với OverlayConfig.TEXT_COLORS. */
private val TEXT_COLOR_NAMES = listOf(R.string.color_white, R.string.color_cream, R.string.color_mint, R.string.color_light_blue, R.string.color_peach)

/** S14 – Tùy chỉnh hiển thị có xem trước trực tiếp (bước không bắt buộc). */
@Composable
fun OverlaySetupScreen(
    onBack: () -> Unit,
    onNeedPermission: (String) -> Unit,
    onPlayed: () -> Unit,
    vm: OverlaySetupViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val play = rememberPlayAction(onNeedPermission, onStarted = { onPlayed() }, fromStart = true)
    var advanced by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val c = state.config

    Scaffold(
        containerColor = TeleColors.Background,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                TeleTopBar(stringResource(if (state.scriptId == null) R.string.setup_title_global else R.string.setup_title_script), onBack) {
                    Text(
                        stringResource(R.string.action_reset),
                        modifier = Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = vm::reset).padding(horizontal = 12.dp, vertical = 10.dp),
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.PrimaryPressed,
                    )
                }
            }
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp)) {
                Text(
                    summary(res(), c, state.mode), fontSize = 13.sp, color = TeleColors.TextSecondary,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                )
                if (state.scriptId != null) {
                    PrimaryButton(stringResource(R.string.setup_play), {
                        scope.launch { vm.commit(); play(state.scriptId!!) }
                    }, icon = Icons.Rounded.PlayArrow)
                } else {
                    PrimaryButton(stringResource(R.string.setup_save), { scope.launch { vm.commit(); onBack() } })
                }
            }
        },
    ) { padding ->
        if (!state.loaded) return@Scaffold
        if (picking) {
            ColorPickerDialog(c.textColor, onDismiss = { picking = false }) { color ->
                vm.update { it.copy(textColor = color) }
                picking = false
            }
        }
        Column(Modifier.fillMaxSize().padding(padding)) {
            // Xem trước được ghim cố định để đối chiếu khi cuộn xuống chỉnh Cỡ chữ, Nền…
            Box(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
                Preview(c, state.previewText ?: stringResource(R.string.setup_preview_sample))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(TeleColors.Border))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column {
                    FieldLabel(stringResource(R.string.setup_font_size), trailing = stringResource(R.string.setup_size_pt, c.fontSizeSp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SIZE_PRESETS.forEach { (sp, label, glyph) ->
                            ChoiceChip(
                                stringResource(R.string.setup_size_glyph), c.fontSizeSp == sp, { vm.update { it.copy(fontSizeSp = sp) } }, Modifier.weight(1f),
                                height = 52.dp, fontSize = glyph.sp, description = stringResource(R.string.setup_size_desc, stringResource(label)),
                            )
                        }
                    }
                }
                Column {
                    FieldLabel(
                        stringResource(R.string.setup_speed),
                        trailing = stringResource(
                            when {
                                c.wpm < 130 -> R.string.setup_speed_slow
                                c.wpm > 170 -> R.string.setup_speed_fast
                                else -> R.string.setup_speed_normal
                            },
                        ),
                    )
                    Text(stringResource(R.string.setup_wpm, c.wpm), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    val speedDesc = stringResource(R.string.setup_speed_desc, c.wpm)
                    Slider(
                        c.wpm.toFloat(), { v -> vm.update { it.copy(wpm = (v / 5).roundToInt() * 5) } },
                        valueRange = OverlayConfig.MIN_WPM.toFloat()..OverlayConfig.MAX_WPM.toFloat(), colors = sliderColors(),
                        modifier = Modifier.semantics { contentDescription = speedDesc },
                    )
                }
                Column {
                    FieldLabel(stringResource(R.string.setup_background), trailing = stringResource(R.string.setup_percent, (c.bgAlpha * 100).roundToInt()))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BG_PRESETS.forEach { (a, label) ->
                            ChoiceChip(stringResource(label), kotlin.math.abs(c.bgAlpha - a) < 0.01f, { vm.update { it.copy(bgAlpha = a) } }, Modifier.weight(1f))
                        }
                    }
                }
                Column {
                    FieldLabel(stringResource(R.string.setup_text_color))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OverlayConfig.TEXT_COLORS.forEachIndexed { i, color ->
                            val on = c.textColor == color
                            val colorName = stringResource(TEXT_COLOR_NAMES[i])
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(color.toInt()))
                                    .border(if (on) 3.dp else 1.dp, if (on) TeleColors.Primary else TeleColors.Disabled, CircleShape)
                                    .selectable(on, role = Role.RadioButton) { vm.update { it.copy(textColor = color) } }
                                    .semantics { contentDescription = colorName },
                            )
                        }
                        CustomColorSwatch(c.textColor.takeIf { it !in OverlayConfig.TEXT_COLORS }) { picking = true }
                    }
                }
                SwitchRow(
                    stringResource(R.string.setup_countdown, if (c.countdownSec > 0) c.countdownSec else 3),
                    stringResource(R.string.setup_countdown_hint),
                    c.countdownSec > 0,
                    { on -> vm.update { it.copy(countdownSec = if (on) 3 else 0) } },
                )

                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { advanced = !advanced },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.setup_advanced), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(if (advanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, stringResource(if (advanced) R.string.setup_collapse else R.string.setup_expand))
                }
                AnimatedVisibility(advanced) {
                    Advanced(c, state.scriptId != null, state.rememberForScript, vm)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private fun summary(res: android.content.res.Resources, c: OverlayConfig, mode: ScriptMode): String =
    listOf(
        res.getString(if (mode == ScriptMode.CARDS) R.string.setup_mode_cards else R.string.setup_mode_text),
        res.getString(if (c.layout == OverlayLayout.LANDSCAPE) R.string.setup_layout_landscape else R.string.setup_layout_standard),
        res.getString(R.string.setup_wpm, c.wpm),
        res.getString(R.string.setup_size_pt, c.fontSizeSp),
        res.getString(R.string.setup_percent, (c.bgAlpha * 100).roundToInt()),
    ).joinToString(res.getString(R.string.setup_summary_sep))

/**
 * Xem trước cửa sổ nổi: chữ chạy demo với đúng thiết lập hiện tại (tốc độ, cỡ chữ, độ đậm,
 * màu, căn lề, gương, độ đục nền). Tốc độ cuộn tính theo từ/phút như khi phát thật.
 */
@Composable
private fun Preview(c: OverlayConfig, text: String) {
    var boxH by remember { mutableIntStateOf(0) }
    var textH by remember { mutableIntStateOf(0) }
    val offset = remember { Animatable(0f) }
    val words = remember(text) { text.split(Regex("\\s+")).count { it.isNotBlank() }.coerceAtLeast(1) }
    val previewSize = (c.fontSizeSp * 0.8f).coerceIn(12f, 40f)
    val previewDesc = stringResource(R.string.setup_preview_desc, c.wpm)

    LaunchedEffect(text, c.wpm, boxH, textH) {
        if (boxH == 0 || textH == 0) return@LaunchedEffect
        val pxPerMs = textH / (words * 60_000f / c.wpm.coerceAtLeast(1))
        val startY = boxH * 0.45f
        var from = offset.value.takeIf { it < startY && it > -textH } ?: startY
        while (true) {
            offset.snapTo(from)
            val dist = from + textH
            offset.animateTo(-textH.toFloat(), tween((dist / pxPerMs).toInt().coerceAtLeast(1), easing = LinearEasing))
            delay(700)
            from = startY
        }
    }

    Box(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3B4252), Color(0xFF2A2F3A))))
            .semantics { contentDescription = previewDesc },
    ) {
        Box(
            Modifier
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF14161A).copy(alpha = c.bgAlpha))
                .padding(horizontal = 14.dp)
                .onSizeChanged { boxH = it.height }
                // Mờ dần ở mép trên/dưới như cửa sổ nổi thật.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent, 0.18f to Color.Black, 0.82f to Color.Black, 1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            Text(
                text,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .onSizeChanged { textH = it.height }
                    .graphicsLayer {
                        translationY = offset.value
                        if (c.mirror) scaleX = -1f
                    },
                color = Color(c.textColor.toInt()),
                fontSize = previewSize.sp,
                lineHeight = (previewSize * 1.35f).sp,
                fontWeight = when (c.fontWeight) {
                    OverlayFontWeight.NORMAL -> FontWeight.Normal
                    OverlayFontWeight.MEDIUM -> FontWeight.SemiBold
                    OverlayFontWeight.BOLD -> FontWeight.Bold
                },
                textAlign = when (c.align) {
                    OverlayAlign.START -> TextAlign.Start
                    OverlayAlign.CENTER -> TextAlign.Center
                    OverlayAlign.END -> TextAlign.End
                },
            )
        }
    }
}

@Composable
private fun Advanced(c: OverlayConfig, forScript: Boolean, rememberForScript: Boolean, vm: OverlaySetupViewModel) {
    val sliderColors = sliderColors()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            FieldLabel(stringResource(R.string.setup_layout))
            SegmentedControl(
                listOf(
                    SegmentOption(OverlayLayout.STANDARD, stringResource(R.string.setup_layout_standard)),
                    SegmentOption(OverlayLayout.LANDSCAPE, stringResource(R.string.setup_layout_landscape)),
                ),
                c.layout, { l -> vm.update { it.copy(layout = l, width = -1, height = -1) } },
            )
        }
        Column {
            FieldLabel(stringResource(R.string.setup_font_size), trailing = stringResource(R.string.setup_size_pt, c.fontSizeSp))
            Slider(c.fontSizeSp.toFloat(), { v -> vm.update { it.copy(fontSizeSp = v.roundToInt()) } }, valueRange = 14f..100f, colors = sliderColors)
        }
        Column {
            FieldLabel(stringResource(R.string.setup_opacity), trailing = stringResource(R.string.setup_percent, (c.bgAlpha * 100).roundToInt()))
            Slider(c.bgAlpha, { v -> vm.update { it.copy(bgAlpha = (v * 20).roundToInt() / 20f) } }, valueRange = 0.3f..1f, colors = sliderColors)
        }
        Column {
            FieldLabel(stringResource(R.string.setup_countdown_before))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayConfig.COUNTDOWNS.forEach { s ->
                    ChoiceChip(if (s == 0) stringResource(R.string.setup_countdown_now) else stringResource(R.string.setup_seconds_short, s), c.countdownSec == s, { vm.update { it.copy(countdownSec = s) } }, Modifier.weight(1f))
                }
            }
        }
        Column {
            FieldLabel(stringResource(R.string.setup_loop))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayConfig.LOOP_DELAYS.forEach { s ->
                    ChoiceChip(if (s == 0) stringResource(R.string.setup_off) else stringResource(R.string.setup_seconds_short, s), c.loopDelaySec == s, { vm.update { it.copy(loopDelaySec = s) } }, Modifier.weight(1f))
                }
            }
        }
        Column {
            FieldLabel(stringResource(R.string.setup_align))
            SegmentedControl(
                listOf(
                    SegmentOption(OverlayAlign.START, stringResource(R.string.setup_align_start), icon = Icons.AutoMirrored.Rounded.FormatAlignLeft),
                    SegmentOption(OverlayAlign.CENTER, stringResource(R.string.setup_align_center), icon = Icons.Rounded.FormatAlignCenter),
                    SegmentOption(OverlayAlign.END, stringResource(R.string.setup_align_end), icon = Icons.AutoMirrored.Rounded.FormatAlignRight),
                ),
                c.align, { a -> vm.update { it.copy(align = a) } },
            )
        }
        Column {
            FieldLabel(stringResource(R.string.setup_weight))
            SegmentedControl(
                listOf(
                    SegmentOption(OverlayFontWeight.NORMAL, stringResource(R.string.setup_weight_normal)),
                    SegmentOption(OverlayFontWeight.MEDIUM, stringResource(R.string.setup_weight_medium)),
                    SegmentOption(OverlayFontWeight.BOLD, stringResource(R.string.setup_weight_bold)),
                ),
                c.fontWeight, { w -> vm.update { it.copy(fontWeight = w) } },
            )
        }
        Column(
            Modifier.clip(RoundedCornerShape(16.dp)).background(TeleColors.Surface)
                .border(1.dp, TeleColors.Border, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            SwitchRow(stringResource(R.string.setup_autoplay), null, c.autoPlay, { on -> vm.update { it.copy(autoPlay = on) } })
            SwitchRow(stringResource(R.string.setup_autorotate), stringResource(R.string.setup_autorotate_hint), c.autoRotate, { on -> vm.update { it.copy(autoRotate = on) } })
            SwitchRow(stringResource(R.string.setup_mirror), stringResource(R.string.setup_mirror_hint), c.mirror, { on -> vm.update { it.copy(mirror = on) } })
            if (forScript) {
                SwitchRow(stringResource(R.string.setup_remember), stringResource(R.string.setup_remember_hint), rememberForScript, vm::setRememberForScript)
            }
        }
    }
}

/** Nhãn nhóm trên màn Tùy chỉnh hiển thị dùng màu đỏ nhấn của ứng dụng. */
@Composable
private fun FieldLabel(text: String, trailing: String? = null) =
    BaseFieldLabel(text, trailing = trailing, color = TeleColors.PrimaryPressed)

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = TeleColors.Primary, activeTrackColor = TeleColors.Primary, inactiveTrackColor = TeleColors.PrimaryTrack,
)
