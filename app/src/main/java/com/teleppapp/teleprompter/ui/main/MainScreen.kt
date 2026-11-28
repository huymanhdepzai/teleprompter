package com.teleppapp.teleprompter.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextAlign
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.data.model.ScriptSource
import com.teleppapp.teleprompter.data.model.ScriptSummary
import com.teleppapp.teleprompter.overlay.OverlayStatus
import com.teleppapp.teleprompter.ui.components.GlassBackground
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.glass
import com.teleppapp.teleprompter.ui.components.glassButton
import com.teleppapp.teleprompter.ui.nav.rememberOverlayController
import com.teleppapp.teleprompter.ui.nav.rememberPlayAction
import com.teleppapp.teleprompter.ui.theme.AppTextScale
import com.teleppapp.teleprompter.ui.theme.BeVietnamPro
import com.teleppapp.teleprompter.ui.theme.LocalAppTextScale
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.util.TextUtils
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.util.Fmt
import com.teleppapp.teleprompter.util.res
import androidx.compose.ui.res.stringResource

/** S07 – Trang chủ "Kịch bản". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onOpenScript: (String) -> Unit,
    onSettings: () -> Unit,
    onAiCreate: () -> Unit,
    onWebPair: () -> Unit,
    onScanQr: () -> Unit,
    onNeedPermission: (String) -> Unit,
    vm: MainViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val overlay by vm.overlayStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val res = res()
    val controller = rememberOverlayController()
    val snackbar = remember { SnackbarHostState() }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ScriptSummary?>(null) }
    var deleting by remember { mutableStateOf<ScriptSummary?>(null) }
    val play = rememberPlayAction(onNeedPermission)
    val large = LocalAppTextScale.current == AppTextScale.ExtraLarge
    var showAllLarge by rememberSaveable { mutableStateOf(false) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFile(uri)
    }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is MainEvent.OpenEditor -> onOpenScript(e.id)
                is MainEvent.Message -> snackbar.showSnackbar(e.text.resolve(res))
                is MainEvent.Deleted -> {
                    val r = snackbar.showSnackbar(res.getString(R.string.main_deleted, e.title), actionLabel = res.getString(R.string.action_undo), duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) vm.undoDelete()
                }
            }
        }
    }

    GlassBackground {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(0f to Color(0x00F6F7F9), 0.45f to TeleColors.Background.copy(alpha = 0.94f)))
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            ) {
                if (large) {
                    PrimaryButton(
                        stringResource(R.string.main_new_script), { showCreate = true }, icon = Icons.Rounded.Add,
                        height = 68.dp, container = TeleColors.TextPrimary, fontSize = 20.sp,
                    )
                } else {
                    PrimaryButton(stringResource(R.string.main_new_script), { showCreate = true }, icon = Icons.Rounded.Add)
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()).statusBarsPadding()) {
            Header(large, onSettings, onScanQr)
            if (!large && state.all.isNotEmpty()) SearchField(state.query, vm::setQuery)
            if (overlay.running) {
                OverlayBanner(overlay) { controller.show(context) }
            }
            when {
                !state.loaded -> Unit
                state.all.isEmpty() -> EmptyState(large, Modifier.weight(1f).padding(bottom = 24.dp))
                large -> LargeList(
                    items = if (showAllLarge) state.all else state.all.take(2),
                    total = state.all.size,
                    showAll = showAllLarge,
                    onToggleAll = { showAllLarge = !showAllLarge },
                    onOpen = onOpenScript,
                    onPlay = play,
                )
                else -> LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val pinned = state.visible.filter { it.pinned }
                    val grouped = state.query.isBlank() && pinned.isNotEmpty() && pinned.size < state.visible.size
                    val sections = when {
                        state.query.isNotBlank() -> listOf(Section.RESULTS to state.visible)
                        grouped -> listOf(Section.PINNED to pinned, Section.RECENT to state.visible.filterNot { it.pinned })
                        else -> listOf((if (pinned.isNotEmpty()) Section.PINNED else Section.RECENT) to state.visible)
                    }
                    if (state.visible.isEmpty()) {
                        item { SectionHeader(Section.RESULTS, 0) }
                        item {
                            Text(
                                res.getString(R.string.main_no_results, state.query),
                                fontSize = 15.sp, color = TeleColors.TextSecondary, modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                    sections.forEach { (label, list) ->
                        if (list.isEmpty()) return@forEach
                        item(key = "h-$label") { SectionHeader(label, list.size) }
                        items(list, key = { it.id }) { item ->
                            SwipeableScriptRow(
                                item = item,
                                onOpen = { onOpenScript(item.id) },
                                onPlay = { play(item.id) },
                                onDelete = { deleting = item },
                                onDuplicate = { vm.duplicate(item.id) },
                                onRename = { renaming = item },
                                onPin = { vm.togglePin(item) },
                            )
                        }
                    }
                }
            }
        }
    }
    } // GlassBackground

    if (showCreate) {
        CreateSheet(onDismiss = { showCreate = false }) { option ->
            showCreate = false
            when (option) {
                CreateOption.AI -> onAiCreate()
                CreateOption.WEB -> onWebPair()
                CreateOption.BLANK -> vm.createBlank()
                CreateOption.PASTE -> {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                    vm.createFromClipboard(text)
                }
                CreateOption.FILE -> pickFile.launch(
                    arrayOf(
                        "text/plain", "text/markdown", "text/x-markdown", "text/csv", "text/comma-separated-values",
                        "application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/octet-stream",
                    )
                )
            }
        }
    }

    renaming?.let { item ->
        RenameDialog(item.title, onDismiss = { renaming = null }) { vm.rename(item.id, it); renaming = null }
    }
    deleting?.let { item ->
        DeleteScriptDialog(item.title, onDismiss = { deleting = null }) { vm.delete(item.id); deleting = null }
    }
}

@Composable
private fun Header(large: Boolean, onSettings: () -> Unit, onScanQr: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = if (large) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.main_title),
            style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineLarge,
            modifier = Modifier.weight(1f),
        )
        val scanDesc = stringResource(R.string.main_scan_qr_desc)
        val settingsDesc = stringResource(R.string.settings_title)
        // Quét mã QR trên trang soạn ở máy tính (thay thẻ "Gõ nhanh hơn trên máy tính").
        val scanSize = if (large) 52.dp else 44.dp
        Box(
            Modifier
                .padding(end = 10.dp)
                .size(scanSize)
                .glassButton(CircleShape, if (large) 1.5.dp else 1.2.dp)
                .clickable(role = Role.Button, onClick = onScanQr)
                .semantics { contentDescription = scanDesc },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.QrCodeScanner, null, modifier = Modifier.size(if (large) 26.dp else 22.dp)) }
        if (large) {
            Row(
                Modifier
                    .height(52.dp)
                    .glassButton(RoundedCornerShape(26.dp), 1.5.dp)
                    .clickable(role = Role.Button, onClick = onSettings)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Tune, null, modifier = Modifier.size(24.dp))
                Text(settingsDesc, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Box(
                Modifier
                    .size(44.dp)
                    .glassButton(CircleShape)
                    .clickable(role = Role.Button, onClick = onSettings)
                    .semantics { contentDescription = settingsDesc },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Settings, null, modifier = Modifier.size(22.dp)) }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
            .fillMaxWidth()
            .height(48.dp)
            .glass(RoundedCornerShape(24.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Search, null, tint = TeleColors.TextSecondary, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) {
            val searchDesc = stringResource(R.string.main_search_desc)
            if (query.isEmpty()) Text(stringResource(R.string.main_search_hint), fontSize = 16.sp, color = TeleColors.TextSecondary)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = TeleColors.TextPrimary, fontFamily = BeVietnamPro),
                cursorBrush = SolidColor(TeleColors.Primary),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = searchDesc },
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, stringResource(R.string.main_search_clear),
                modifier = Modifier.size(20.dp).clickable { onChange("") }, tint = TeleColors.TextSecondary,
            )
        }
    }
}

/** Banner khi cửa sổ nổi đang chạy. */
@Composable
private fun OverlayBanner(status: OverlayStatus, onControl: () -> Unit) {
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(TeleColors.TextPrimary)
            .clickable(role = Role.Button, onClick = onControl)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFF5A52)))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (status.playing) R.string.overlay_banner_playing else R.string.overlay_banner_paused, (status.progress * 100).toInt()),
                fontSize = 13.sp, color = Color(0xFFC9CDD6),
            )
            Text(status.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            stringResource(R.string.overlay_banner_control),
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2D33)).padding(horizontal = 12.dp, vertical = 8.dp),
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
        )
    }
}

/** Nhóm trong danh sách kịch bản. */
private enum class Section(@androidx.annotation.StringRes val label: Int) {
    RESULTS(R.string.main_section_results), PINNED(R.string.main_section_pinned), RECENT(R.string.main_section_recent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableScriptRow(
    item: ScriptSummary,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: () -> Unit,
    onPin: () -> Unit,
) {
    val dismiss = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            // Không xóa ngay: hỏi xác nhận, thẻ bật về chỗ cũ.
            if (it == SwipeToDismissBoxValue.EndToStart) onDelete()
            false
        },
    )
    SwipeToDismissBox(
        state = dismiss,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            // Chỉ hiện nền đỏ khi đang vuốt: thẻ kính trong suốt, nền đỏ luôn hiện sẽ làm thẻ ửng hồng.
            if (dismiss.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier.fillMaxSize().clip(CardShape).background(TeleColors.Live).padding(end = 24.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete), tint = Color.White) }
            }
        },
    ) {
        ScriptRow(item, onOpen, onPlay, onDelete, onDuplicate, onRename, onPin)
    }
}

private val CardShape = RoundedCornerShape(20.dp)

/** Tiêu đề nhóm "Đã ghim" / "Gần đây" / "Kết quả" kèm số lượng. */
@Composable
private fun SectionHeader(section: Section, count: Int) {
    Row(
        Modifier.padding(top = 6.dp, start = 4.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (section == Section.PINNED) Icon(Icons.Rounded.PushPin, null, tint = TeleColors.Primary, modifier = Modifier.size(16.dp))
        Text(stringResource(section.label), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.TextSecondary)
        Text(
            "%d".format(count),
            modifier = Modifier.glass(CircleShape).padding(horizontal = 8.dp, vertical = 1.dp),
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.TextSecondary,
        )
    }
}

/**
 * Màu thẻ kịch bản: tối ấm cùng sắc độ với màu chính đỏ cam (#D63A12, hue ≈ 14°).
 * - Nền: than ấm (charcoal ánh nâu, bão hòa thấp) – cùng họ màu với thương hiệu và nền đào của trang,
 *   gợi đúng "cửa sổ nhắc chữ" tối của app; có vầng sáng cam rất nhẹ ở góc phải trên.
 * - Nút Phát: gradient đỏ cam thương hiệu, giống nút "Tạo kịch bản mới" → một màu hành động duy nhất.
 * - Chữ: trắng / xám ấm, tương phản ≥ 7:1 trên nền.
 */
private object CardColors {
    val GradientStart = Color(0xFF2B201C)   // than ấm ánh nâu đỏ
    val GradientEnd = Color(0xFF181415)     // gần đen, hơi ấm
    val Glow = Color(0x40D63A12)            // vầng sáng màu chính (25%)
    val Border = Color.White.copy(alpha = 0.12f)
    val Divider = Color.White.copy(alpha = 0.08f)
    val Title = Color.White
    val TextLight = Color(0xFFE4DDDA)       // trạng thái, thời gian, icon hành động
    val TextMuted = Color(0xFFB3A9A5)       // "VĂN BẢN • 0 từ"
    val ChipBg = Color.White.copy(alpha = 0.08f)
    val DotDraft = Color(0xFF9C928E)
    val DotReady = TeleColors.PrimaryOnDark // cam sáng: sẵn sàng phát
    val PlayStart = Color(0xFFFF6B3D)
    val PlayEnd = TeleColors.Primary
}

/**
 * Thẻ kịch bản:
 *   [● Bản nháp]                     [0 phút trước]
 *   Tên kịch bản (18sp, đậm, tối đa 2 dòng)
 *   VĂN BẢN • 0 từ
 *   ─────────────────────────────────────────────
 *   [Nhân bản] [Xóa]                         (▶)
 * Bấm thân thẻ để sửa, nhấn giữ để đổi tên / ghim, bấm ▶ để phát.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScriptRow(
    item: ScriptSummary,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: () -> Unit,
    onPin: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val cards = item.mode == ScriptMode.CARDS
    val draft = item.wordCount == 0 && item.cardCount == 0
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(Brush.linearGradient(listOf(CardColors.GradientStart, CardColors.GradientEnd)))
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(CardColors.Glow, Color.Transparent),
                            center = Offset(size.width, 0f), radius = size.width * 0.6f,
                        ),
                        radius = size.width * 0.6f, center = Offset(size.width, 0f),
                    )
                }
                .border(1.dp, CardColors.Border, CardShape),
        ) {
            // Thân thẻ: bấm để sửa, nhấn giữ để mở tùy chọn.
            Column(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = onOpen, onClickLabel = stringResource(R.string.script_edit_label),
                        onLongClick = { menu = true }, onLongClickLabel = stringResource(R.string.script_options_label),
                    )
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
            ) {
                // Hàng 1: trạng thái + thời gian
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CardColors.ChipBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (draft) CardColors.DotDraft else CardColors.DotReady))
                        Text(
                            stringResource(if (draft) R.string.script_status_draft else R.string.script_status_ready),
                            fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = CardColors.TextLight,
                        )
                    }
                    if (item.pinned) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Rounded.PushPin, stringResource(R.string.script_pinned_desc), tint = TeleColors.PrimaryOnDark, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        Fmt.relativeTime(res(), item.updatedAt).replaceFirstChar { it.uppercase() },
                        fontSize = 12.sp, lineHeight = 16.sp, color = CardColors.TextMuted, maxLines = 1,
                    )
                }
                // Hàng 2: tiêu đề
                Text(
                    item.title,
                    modifier = Modifier.padding(top = 10.dp),
                    fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = CardColors.Title,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                // Hàng 3: thông tin phụ
                Text(
                    if (cards) stringResource(R.string.script_meta_cards, Fmt.cards(res(), item.cardCount))
                    else stringResource(R.string.script_meta_text, Fmt.words(res(), item.wordCount)),
                    modifier = Modifier.padding(top = 2.dp),
                    fontSize = 13.sp, lineHeight = 18.sp, color = CardColors.TextMuted, maxLines = 1,
                    letterSpacing = 0.3.sp,
                )
            }

            // Đường kẻ ngăn cách
            Box(Modifier.fillMaxWidth().height(1.dp).background(CardColors.Divider))

            // Hàng 4: hành động (vùng chạm vẫn 48dp theo hướng dẫn trợ năng)
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CardAction(Icons.Rounded.ContentCopy, stringResource(R.string.script_duplicate_desc, item.title), onDuplicate)
                CardAction(Icons.Rounded.DeleteOutline, stringResource(R.string.script_delete_desc, item.title), onDelete)
                Spacer(Modifier.weight(1f))
                val playDesc = stringResource(R.string.script_play_desc, item.title)
                // Hình tròn 40dp, vùng chạm vẫn 48dp.
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onPlay)
                        .semantics { contentDescription = playDesc },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(CardColors.PlayStart, CardColors.PlayEnd))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.script_rename)) }, onClick = { menu = false; onRename() })
            DropdownMenuItem(text = { Text(stringResource(R.string.script_duplicate)) }, onClick = { menu = false; onDuplicate() })
            DropdownMenuItem(text = { Text(stringResource(if (item.pinned) R.string.script_unpin else R.string.script_pin)) }, onClick = { menu = false; onPin() })
            DropdownMenuItem(text = { Text(stringResource(R.string.action_delete), color = TeleColors.Live) }, onClick = { menu = false; onDelete() })
        }
    }
}

/** Nút icon trên thẻ: icon 20dp, vùng chạm 48dp. */
@Composable
private fun CardAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = CardColors.TextLight, modifier = Modifier.size(20.dp)) }
}

fun Modifier.dashedBorder(color: Color, radius: androidx.compose.ui.unit.Dp, width: androidx.compose.ui.unit.Dp = 1.dp) = drawBehind {
    val stroke = Stroke(width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
    drawRoundRect(color, style = stroke, cornerRadius = CornerRadius(radius.toPx()))
}

/**
 * Trạng thái trống: minh họa + lời mời + 3 bước dùng app, căn giữa vùng trống.
 * Không đặt nút tạo ở đây: nút "Tạo kịch bản mới" dưới đáy là hành động duy nhất,
 * tránh hai nút cùng chức năng trên một màn.
 */
@Composable
private fun EmptyState(large: Boolean, modifier: Modifier = Modifier) {
    val titleSize = if (large) 26.sp else 22.sp
    val bodySize = if (large) 18.sp else 15.sp
    Column(
        modifier.fillMaxWidth().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Minh họa: vòng sáng màu chính + thẻ tối kiểu "cửa sổ nhắc chữ".
        Box(
            Modifier
                .size(if (large) 132.dp else 116.dp)
                .drawBehind {
                    drawCircle(Brush.radialGradient(listOf(CardColors.Glow, Color.Transparent)))
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .size(width = if (large) 84.dp else 74.dp, height = if (large) 64.dp else 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(CardColors.GradientStart, CardColors.GradientEnd)))
                    .border(1.dp, CardColors.Border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            ) {
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White))
                Box(Modifier.fillMaxWidth(0.75f).height(5.dp).clip(CircleShape).background(CardColors.TextMuted))
                Box(Modifier.fillMaxWidth(0.5f).height(5.dp).clip(CircleShape).background(CardColors.TextMuted.copy(alpha = 0.5f)))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.main_empty_title),
            fontSize = titleSize, lineHeight = titleSize * 1.3f, fontWeight = FontWeight.Bold,
            color = TeleColors.TextPrimary, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.main_empty_body),
            fontSize = bodySize, lineHeight = bodySize * 1.45f,
            color = TeleColors.TextSecondary, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (large) 24.dp else 20.dp))
        Column(
            Modifier.fillMaxWidth().glass(CardShape).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EmptyStep(1, stringResource(R.string.main_empty_step1), large)
            EmptyStep(2, stringResource(R.string.main_empty_step2), large)
            EmptyStep(3, stringResource(R.string.main_empty_step3), large)
        }
    }
}

@Composable
private fun EmptyStep(n: Int, text: String, large: Boolean) {
    val size = if (large) 17.sp else 14.sp
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(if (large) 30.dp else 26.dp).clip(CircleShape).background(TeleColors.Primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("%d".format(n), fontSize = size, fontWeight = FontWeight.Bold, color = TeleColors.Primary)
        }
        Text(text, fontSize = size, lineHeight = size * 1.4f, color = TeleColors.TextPrimary, modifier = Modifier.weight(1f))
    }
}

/** S07 ở cỡ chữ "Rất lớn": thẻ lớn có hai nút Sửa / Phát. */
@Composable
private fun LargeList(
    items: List<ScriptSummary>,
    total: Int,
    showAll: Boolean,
    onToggleAll: () -> Unit,
    onOpen: (String) -> Unit,
    onPlay: (String) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(items, key = { it.id }) { item ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(CardShape, 1.5.dp)
                    .padding(18.dp),
            ) {
                Column(Modifier.fillMaxWidth().clickable { onOpen(item.id) }) {
                    Text(item.title, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                    val r = res()
                    val meta = stringResource(
                        R.string.script_meta_large,
                        if (item.mode == ScriptMode.CARDS) Fmt.cards(r, item.cardCount) else Fmt.words(r, item.wordCount),
                        Fmt.duration(r, item.estimatedSeconds),
                    )
                    Text(meta, fontSize = 18.sp, color = TeleColors.TextTertiary, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(60.dp)
                            .glass(RoundedCornerShape(16.dp), 1.5.dp).border(1.5.dp, TeleColors.Disabled, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { onOpen(item.id) },
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(R.string.action_edit), fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Row(
                        Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(16.dp)).background(TeleColors.Primary)
                            .clickable(role = Role.Button) { onPlay(item.id) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_play), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (total > 2) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        if (showAll) stringResource(R.string.main_show_less) else stringResource(R.string.main_show_all, total),
                        modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onToggleAll).padding(12.dp),
                        fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.PrimaryPressed,
                    )
                }
            }
        }
    }
}

/** Hỏi lại trước khi xóa kịch bản (nút xóa trên thẻ, menu, vuốt sang trái). Hai nút rộng bằng nhau. */
@Composable
fun DeleteScriptDialog(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.DeleteOutline, null, tint = TeleColors.Live) },
        title = { Text(stringResource(R.string.delete_dialog_title), textAlign = TextAlign.Center) },
        text = {
            Text(
                stringResource(R.string.delete_dialog_body, title.ifBlank { stringResource(R.string.script_untitled) }),
                fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextSecondary,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        },
        // Cả hai nút đặt chung một hàng, chia đôi chiều ngang để đối xứng.
        confirmButton = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TeleColors.ControlBorder),
                ) { Text(stringResource(R.string.action_cancel), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.TextPrimary) }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TeleColors.Live, contentColor = Color.White),
                ) { Text(stringResource(R.string.action_delete), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        },
        containerColor = TeleColors.Surface,
    )
}

@Composable
fun RenameDialog(current: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = { OutlinedTextField(text, { text = it.take(200) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        containerColor = TeleColors.Surface,
    )
}
