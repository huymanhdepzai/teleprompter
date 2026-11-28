package com.teleppapp.teleprompter.ui.ai

import androidx.compose.ui.text.style.TextOverflow
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.data.ai.ContentKind
import com.teleppapp.teleprompter.ui.components.GlassBackground
import com.teleppapp.teleprompter.ui.components.GlassChip
import com.teleppapp.teleprompter.ui.components.GlassSegmented
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.SegmentOption
import com.teleppapp.teleprompter.ui.components.StepNumber
import com.teleppapp.teleprompter.ui.components.glass
import com.teleppapp.teleprompter.ui.components.glassButton
import com.teleppapp.teleprompter.ui.theme.BeVietnamPro
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.util.TextUtils
import com.teleppapp.teleprompter.util.res

/**
 * S10 – Tạo bằng AI (giao diện kính, 3 bước: loại nội dung → ý tưởng → độ dài).
 * AI viết xong thì kịch bản được lưu và mở thẳng màn Soạn kịch bản qua [onResult] (id kịch bản).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCreateScreen(vm: AiViewModel, onBack: () -> Unit, onResult: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val remaining by vm.remaining.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = res()
    val speechLocale = LocalConfiguration.current.locales[0].toLanguageTag()

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(vm::appendIdea)
        }
    }

    LaunchedEffect(state.error) {
        val err = state.error ?: return@LaunchedEffect
        val r = snackbar.showSnackbar(err.resolve(res), actionLabel = res.getString(R.string.action_retry), duration = SnackbarDuration.Long)
        vm.clearError()
        if (r == SnackbarResult.ActionPerformed) vm.generate(onResult)
    }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = { AiTopBar(remaining, vm.dailyLimit, onBack) },
            bottomBar = {
                Column(Modifier.navigationBarsPadding().imePadding().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Info, null, tint = TeleColors.TextSecondary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(
                            stringResource(if (vm.isDemo) R.string.ai_demo_footer else R.string.ai_no_invent_footer),
                            fontSize = 12.sp, lineHeight = 17.sp, color = TeleColors.TextSecondary, textAlign = TextAlign.Center,
                        )
                    }
                    PrimaryButton(
                        stringResource(R.string.ai_generate), { vm.generate(onResult) },
                        enabled = state.idea.isNotBlank() && remaining > 0 && !state.loading, icon = Icons.Rounded.AutoAwesome,
                    )
                }
            },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                // Bước 1 – Bạn quay gì? Thanh kính trượt, mô tả của lựa chọn hiện ngay bên dưới.
                Column {
                    StepHeader(1, stringResource(R.string.ai_kind_label))
                    val live = SegmentOption(ContentKind.LIVE, stringResource(R.string.ai_kind_live), stringResource(R.string.ai_kind_live_sub), Icons.Rounded.LiveTv)
                    val short = SegmentOption(ContentKind.SHORT, stringResource(R.string.ai_kind_short), stringResource(R.string.ai_kind_short_sub), Icons.Rounded.Videocam)
                    GlassSegmented(options = listOf(live, short), selected = state.kind, onSelect = vm::setKind, height = 52.dp)
                    AnimatedContent(
                        targetState = if (state.kind == ContentKind.LIVE) live.sub.orEmpty() else short.sub.orEmpty(),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "kindHint",
                    ) { hint ->
                        Text(
                            hint, fontSize = 13.sp, color = TeleColors.TextSecondary, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }

                // Bước 2 – Ý tưởng: thẻ kính chứa ô nhập, bộ đếm ký tự và các nút dán / xóa / nói.
                Column {
                    StepHeader(2, stringResource(R.string.ai_idea_label))
                    IdeaCard(
                        idea = state.idea,
                        onIdeaChange = vm::setIdea,
                        onPaste = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                            if (text.isNullOrBlank()) scope.launch { snackbar.showSnackbar(res.getString(R.string.main_clipboard_empty)) }
                            else vm.appendIdea(text)
                        },
                        onSpeak = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocale)
                                .putExtra(RecognizerIntent.EXTRA_PROMPT, res.getString(R.string.ai_speak_prompt))
                            runCatching { speech.launch(intent) }.onFailure {
                                scope.launch { snackbar.showSnackbar(res.getString(R.string.ai_no_speech)) }
                            }
                        },
                    )
                    Text(
                        stringResource(R.string.ai_quick_add), fontSize = 13.sp, color = TeleColors.TextSecondary,
                        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(stringResource(R.string.ai_add_price), { vm.appendIdea(res.getString(R.string.ai_add_price_text)) })
                        GlassChip(stringResource(R.string.ai_add_audience), { vm.appendIdea(res.getString(R.string.ai_add_audience_text)) })
                        GlassChip(stringResource(R.string.ai_add_order), { vm.appendIdea(res.getString(R.string.ai_add_order_text)) })
                        GlassChip(stringResource(R.string.ai_add_tone), { vm.appendIdea(res.getString(R.string.ai_add_tone_text)) })
                    }
                }

                // Bước 3 – Độ dài.
                Column {
                    StepHeader(3, stringResource(R.string.ai_length_label))
                    GlassSegmented(
                        options = listOf(
                            SegmentOption(30, pluralStringResource(R.plurals.duration_seconds, 30, 30)),
                            SegmentOption(60, pluralStringResource(R.plurals.duration_minutes, 1, 1)),
                            SegmentOption(180, pluralStringResource(R.plurals.duration_minutes, 3, 3)),
                        ),
                        selected = state.lengthSec,
                        onSelect = vm::setLength,
                    )
                }
            }
        }
    }

    if (state.loading) {
        AlertDialog(
            onDismissRequest = {},
            icon = { CircularProgressIndicator(color = TeleColors.Primary, modifier = Modifier.size(32.dp)) },
            title = { Text(stringResource(R.string.ai_writing), textAlign = TextAlign.Center) },
            text = { Text(stringResource(R.string.ai_writing_body), color = TeleColors.TextSecondary) },
            confirmButton = {},
            dismissButton = { TextButton(onClick = vm::cancel) { Text(stringResource(R.string.action_cancel), color = TeleColors.PrimaryPressed) } },
            containerColor = TeleColors.Surface,
        )
    }
}

/** Thanh trên: nút quay lại kính tròn, tiêu đề, viên kính số lượt AI còn lại. */
@Composable
private fun AiTopBar(remaining: Int, limit: Int, onBack: () -> Unit) {
    val backDesc = stringResource(R.string.action_back)
    Row(
        Modifier.statusBarsPadding().fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(44.dp).glassButton(CircleShape).clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = backDesc },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = TeleColors.TextPrimary, modifier = Modifier.size(22.dp)) }
        // Tiêu đề và số lượt còn lại xếp dọc để tiêu đề không bị cắt khi bản dịch dài.
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.ai_create_title), style = MaterialTheme.typography.headlineSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = if (remaining > 0) TeleColors.Primary else TeleColors.TextSecondary, modifier = Modifier.size(13.dp))
                Text(
                    stringResource(R.string.ai_credits_left, remaining, limit), fontSize = 13.sp,
                    color = if (remaining > 0) TeleColors.TextSecondary else TeleColors.Live, maxLines = 1,
                )
            }
        }
    }
}

/** Tiêu đề bước: vòng số + nhãn. */
@Composable
private fun StepHeader(n: Int, text: String) {
    Row(
        Modifier.padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StepNumber(n)
        Text(text, style = MaterialTheme.typography.titleSmall)
    }
}

/** Thẻ kính nhập ý tưởng. Viền màu chính khi đã có chữ để biết đang soạn ở đâu. */
@Composable
private fun IdeaCard(idea: String, onIdeaChange: (String) -> Unit, onPaste: () -> Unit, onSpeak: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val ideaDesc = stringResource(R.string.ai_idea_desc)
    Column(
        Modifier
            .fillMaxWidth()
            .glass(shape)
            .then(if (idea.isNotEmpty()) Modifier.border(1.5.dp, TeleColors.Primary.copy(alpha = 0.55f), shape) else Modifier)
            .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 140.dp).padding(end = 6.dp)) {
            if (idea.isEmpty()) {
                Text(stringResource(R.string.ai_idea_hint), fontSize = 16.sp, lineHeight = 24.sp, color = TeleColors.TextSecondary)
            }
            BasicTextField(
                value = idea,
                onValueChange = onIdeaChange,
                textStyle = TextStyle(fontFamily = BeVietnamPro, fontSize = 16.sp, lineHeight = 24.sp, color = TeleColors.TextPrimary),
                cursorBrush = SolidColor(TeleColors.Primary),
                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp).semantics { contentDescription = ideaDesc },
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.ai_char_count, idea.length, AiViewModel.MAX_IDEA),
                fontSize = 12.sp, color = TeleColors.TextSecondary, modifier = Modifier.weight(1f),
            )
            if (idea.isNotEmpty()) {
                GlassIconButton(Icons.Rounded.Close, stringResource(R.string.ai_clear_desc), onClick = { onIdeaChange("") })
            } else {
                GlassIconButton(Icons.Rounded.ContentPaste, stringResource(R.string.ai_paste_desc), onPaste)
            }
            Spacer(Modifier.size(6.dp))
            GlassIconButton(Icons.Rounded.Mic, stringResource(R.string.ai_speak), onSpeak, accent = true)
        }
    }
}

/** Nút kính tròn 44dp trong thẻ nhập. [accent] = viền và icon màu chính (nút nói). */
@Composable
private fun GlassIconButton(icon: ImageVector, description: String, onClick: () -> Unit, accent: Boolean = false) {
    Box(
        Modifier
            .size(44.dp)
            .glassButton(CircleShape)
            .then(if (accent) Modifier.border(1.dp, TeleColors.PrimaryBorderSoft, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (accent) TeleColors.PrimaryPressed else TeleColors.TextPrimary, modifier = Modifier.size(21.dp))
    }
}

/** Tô vàng chỗ cần điền [GIÁ] và con số AI tự thêm (dùng ở bảng "Sửa cho dễ nói"). */
fun highlightFillIns(text: String, newNumbers: Set<String>): AnnotatedString = buildAnnotatedString {
    val fill = SpanStyle(background = TeleColors.FillInBg, color = TeleColors.FillInText, fontWeight = FontWeight.SemiBold)
    val pattern = if (newNumbers.isEmpty()) TextUtils.PLACEHOLDER
    else Regex(TextUtils.PLACEHOLDER.pattern + "|" + newNumbers.joinToString("|") { Regex.escape(it) })
    var last = 0
    pattern.findAll(text).forEach { m ->
        append(text.substring(last, m.range.first))
        withStyle(fill) { append(m.value) }
        last = m.range.last + 1
    }
    append(text.substring(last))
}
