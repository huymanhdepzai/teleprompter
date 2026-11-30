package com.teleppapp.teleprompter.ui.editor

import com.teleppapp.teleprompter.ui.components.NoticeTone
import com.teleppapp.teleprompter.ui.components.TeleSnackbarHost
import com.teleppapp.teleprompter.ui.components.notify
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalConfiguration
import com.teleppapp.teleprompter.util.res
import com.teleppapp.teleprompter.util.Fmt
import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.teleppapp.teleprompter.data.importer.AttachmentReader
import java.io.File
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.ui.ai.highlightFillIns
import com.teleppapp.teleprompter.ui.components.FieldLabel
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.SecondaryButton
import com.teleppapp.teleprompter.ui.components.SegmentOption
import com.teleppapp.teleprompter.ui.components.GlassBackdropTop
import com.teleppapp.teleprompter.ui.components.GlassSegmented
import com.teleppapp.teleprompter.ui.components.glass
import com.teleppapp.teleprompter.ui.components.glassBackdrop
import com.teleppapp.teleprompter.ui.components.glassButton
import com.teleppapp.teleprompter.ui.theme.BeVietnamPro
import com.teleppapp.teleprompter.ui.theme.TeleColors

/** S13 – Tối ưu để dễ nói. Kết quả xem trước rồi mới ghi đè (có Hoàn tác). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptimizeSheet(
    state: OptimizeState,
    currentMode: ScriptMode,
    onOptimize: (ScriptMode, String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    onAddAttachments: (List<Uri>) -> Unit,
    onRemoveAttachment: (Long) -> Unit,
) {
    var format by remember { mutableStateOf(currentMode) }
    var instruction by remember { mutableStateOf("") }
    var showAttach by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (Int) -> Unit = { id -> scope.launch { snackbar.notify(context.getString(id)) } }
    val appendInstruction: (String) -> Unit = { add ->
        val t = add.trim()
        if (t.isNotEmpty()) instruction = (if (instruction.isBlank()) t else instruction.trimEnd() + " " + t).take(MAX_INSTRUCTION)
    }

    // Mic: dùng ứng dụng nhận dạng giọng nói của máy (giống nút "Nói" ở S10).
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(appendInstruction)
        }
    }
    val speechLocale = LocalConfiguration.current.locales[0].toLanguageTag()
    val startSpeech: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocale)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, context.getString(R.string.optimize_speak_prompt))
        runCatching { speech.launch(intent) }.onFailure {
            notify(R.string.ai_no_speech)
        }
    }
    val paste: () -> Unit = {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        if (text.isNullOrBlank()) notify(R.string.main_clipboard_empty)
        else appendInstruction(text)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassBackdropTop,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            Modifier
                .weight(1f, fill = false)   // chừa chỗ cho thông báo bên dưới khi bảng cao kín màn
                .glassBackdrop()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(stringResource(R.string.optimize_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TeleColors.SuccessBg).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Verified, null, tint = TeleColors.Success, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.optimize_promise),
                    fontSize = 14.sp, lineHeight = 20.sp, color = TeleColors.Success,
                )
            }

            val result = state.result
            if (result == null) {
                Spacer(Modifier.height(16.dp))
                FieldLabel(stringResource(R.string.optimize_format))
                GlassSegmented(
                    options = listOf(SegmentOption(ScriptMode.TEXT, stringResource(R.string.mode_text_long)), SegmentOption(ScriptMode.CARDS, stringResource(R.string.mode_cards_long))),
                    selected = format,
                    onSelect = { format = it },
                )
                Spacer(Modifier.height(16.dp))
                FieldLabel(stringResource(R.string.optimize_instruction_label))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(16.dp)),
                ) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
                        if (instruction.isEmpty()) {
                            Text(stringResource(R.string.optimize_instruction_hint), fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextSecondary)
                        }
                        val instructionDesc = stringResource(R.string.optimize_instruction_desc)
                        BasicTextField(
                            instruction, { instruction = it.take(MAX_INSTRUCTION) },
                            textStyle = TextStyle(fontFamily = BeVietnamPro, fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextPrimary),
                            cursorBrush = SolidColor(TeleColors.Primary),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = instructionDesc },
                        )
                    }
                    if (state.attachments.isNotEmpty() || state.attaching) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            state.attachments.forEach { item -> AttachmentChip(item) { onRemoveAttachment(item.id) } }
                            if (state.attaching) {
                                CircularProgressIndicator(color = TeleColors.Primary, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        InputToolButton(Icons.Rounded.Add, stringResource(R.string.attach_title), accent = true, onClick = { showAttach = true })
                        Spacer(Modifier.weight(1f))
                        InputToolButton(Icons.Rounded.ContentPaste, stringResource(R.string.optimize_paste_desc), onClick = paste)
                        InputToolButton(Icons.Rounded.Mic, stringResource(R.string.optimize_speak_desc), onClick = startSpeech)
                    }
                }
                state.error?.let {
                    Text(it.resolve(res()), fontSize = 14.sp, color = TeleColors.Live, modifier = Modifier.padding(top = 10.dp))
                }
                Spacer(Modifier.height(18.dp))
                if (state.loading) {
                    Row(
                        Modifier.fillMaxWidth().height(56.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(color = TeleColors.Primary, modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.optimize_loading), fontSize = 16.sp, color = TeleColors.TextSecondary)
                    }
                } else {
                    PrimaryButton(stringResource(R.string.optimize_run), { onOptimize(format, instruction) }, icon = Icons.Rounded.AutoAwesome)
                }
            } else {
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.optimize_preview), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (result.newNumbers.isNotEmpty()) {
                    Text(
                        stringResource(R.string.optimize_new_numbers, Fmt.joinList(res(), result.newNumbers.toList())),
                        fontSize = 13.sp, color = TeleColors.NoticeIcon, modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                val items = if (result.format == ScriptMode.CARDS) result.cards
                else result.body.split(Regex("\n\\s*\n")).filter { it.isNotBlank() }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEachIndexed { i, t ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .border(1.dp, TeleColors.Border, RoundedCornerShape(14.dp)).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (result.format == ScriptMode.CARDS) Text(Fmt.number(res(), i + 1), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TeleColors.Primary)
                            Text(highlightFillIns(t.trim(), result.newNumbers), fontSize = 16.sp, lineHeight = 23.sp)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(stringResource(R.string.optimize_keep_old), onDismiss, Modifier.weight(1f), height = 56.dp)
                    PrimaryButton(stringResource(R.string.optimize_use_new), onApply, Modifier.weight(1f), fontSize = 16.sp)
                }
            }
        }
        TeleSnackbarHost(snackbar, Modifier.align(Alignment.CenterHorizontally))
    }

    if (showAttach) {
        AttachSourceSheet(
            onPicked = { uris -> showAttach = false; onAddAttachments(uris) },
            onDismiss = { showAttach = false },
        )
    }
}

private const val MAX_INSTRUCTION = 2000

/** Nút kính tròn trong ô nhập (+, dán, mic): 44dp, icon 22dp. [accent] = viền và icon màu chính. */
@Composable
private fun InputToolButton(icon: ImageVector, description: String, onClick: () -> Unit, accent: Boolean = false) {
    Box(
        Modifier
            .size(44.dp)
            .glassButton(CircleShape)
            .then(if (accent) Modifier.border(1.dp, TeleColors.PrimaryBorderSoft, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (accent) TeleColors.PrimaryPressed else TeleColors.TextPrimary, modifier = Modifier.size(22.dp))
    }
}

/** Chip một tệp đính kèm: ảnh thu nhỏ hoặc icon tệp + tên + nút xóa. */
@Composable
private fun AttachmentChip(item: AttachmentItem, onRemove: () -> Unit) {
    Row(
        Modifier
            .height(44.dp)
            .widthIn(max = 200.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TeleColors.SegmentTrack)
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val thumb = item.thumbnail
        if (thumb != null) {
            Image(
                thumb, null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)),
            )
        } else {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(TeleColors.Surface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (item.mimeType == "application/pdf") Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
                    null, tint = TeleColors.Primary, modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            item.name, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false),
        )
        val removeDesc = stringResource(R.string.attach_remove, item.name)
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = removeDesc },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, null, tint = TeleColors.TextSecondary, modifier = Modifier.size(18.dp)) }
    }
}

/** Bảng chọn nguồn tệp đính kèm: Chụp ảnh / Thư viện ảnh / Nhập từ tệp. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachSourceSheet(onPicked: (List<Uri>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (Int) -> Unit = { id -> scope.launch { snackbar.notify(context.getString(id), NoticeTone.ERROR) } }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri?.let(Uri::parse)
        if (ok && uri != null) onPicked(listOf(uri)) else onDismiss()
    }
    val launchCamera: () -> Unit = {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "chup_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraUri = uri.toString()
        runCatching { takePicture.launch(uri) }.onFailure {
            notify(R.string.attach_camera_failed)
        }
    }
    // App có khai báo quyền CAMERA (trình quét QR) nên phải xin quyền trước khi gọi máy ảnh hệ thống.
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera()
        else notify(R.string.attach_camera_denied)
    }
    val pickImages = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AttachmentReader.MAX_ATTACHMENTS),
    ) { uris -> if (uris.isNotEmpty()) onPicked(uris) }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onPicked(uris)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TeleColors.Surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 24.dp).navigationBarsPadding()) {
            Text(
                stringResource(R.string.attach_title), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )
            Text(
                stringResource(R.string.attach_body),
                fontSize = 14.sp, lineHeight = 20.sp, color = TeleColors.TextSecondary,
                modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
            )
            AttachSourceRow(Icons.Rounded.PhotoCamera, stringResource(R.string.attach_camera), stringResource(R.string.attach_camera_sub)) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted) launchCamera() else cameraPermission.launch(Manifest.permission.CAMERA)
            }
            AttachSourceRow(Icons.Rounded.PhotoLibrary, stringResource(R.string.attach_gallery), pluralStringResource(R.plurals.attach_gallery_sub, AttachmentReader.MAX_ATTACHMENTS, AttachmentReader.MAX_ATTACHMENTS)) {
                pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            AttachSourceRow(Icons.Rounded.UploadFile, stringResource(R.string.attach_file), stringResource(R.string.attach_file_sub)) {
                pickFiles.launch(ATTACH_MIME_TYPES)
            }
        }
        TeleSnackbarHost(snackbar, Modifier.align(Alignment.CenterHorizontally))
    }
}

private val ATTACH_MIME_TYPES = arrayOf(
    "application/pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "text/plain", "text/markdown", "text/csv", "text/comma-separated-values",
    "image/*",
)

@Composable
private fun AttachSourceRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(TeleColors.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = TeleColors.Primary, modifier = Modifier.size(24.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 13.sp, lineHeight = 18.sp, color = TeleColors.TextSecondary)
        }
    }
}
