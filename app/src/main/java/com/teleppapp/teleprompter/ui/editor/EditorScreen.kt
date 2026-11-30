package com.teleppapp.teleprompter.ui.editor

import com.teleppapp.teleprompter.ui.components.NoticeTone
import com.teleppapp.teleprompter.ui.components.TeleSnackbarHost
import com.teleppapp.teleprompter.ui.components.notify
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.ui.focus.onFocusChanged
import com.teleppapp.teleprompter.util.res
import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.teleppapp.teleprompter.ui.components.glass
import com.teleppapp.teleprompter.ui.components.glassButton
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.ui.components.GlassBackground
import com.teleppapp.teleprompter.ui.components.GlassChip
import com.teleppapp.teleprompter.ui.components.GlassSegmented
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.SegmentOption
import com.teleppapp.teleprompter.ui.theme.BeVietnamPro
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.util.TextUtils

/** S12 – Soạn kịch bản: tab Văn bản / Thẻ, sửa cho dễ nói, tách thẻ. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    onBack: () -> Unit,
    onOverlaySetup: (String) -> Unit,
    onNeedPermission: (String) -> Unit,
    vm: EditorViewModel = hiltViewModel(),
    webVm: WebLinkViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val webState by webVm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showOptimize by remember { mutableStateOf(false) }

    // Ô tên kịch bản: giữ vị trí con trỏ để khi bấm bút chì thì nhảy về cuối chữ.
    val titleFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var titleField by remember { mutableStateOf(TextFieldValue()) }
    LaunchedEffect(state.title) {
        // Đồng bộ khi tên đổi từ bên ngoài (tải xong, hoàn tác/làm lại).
        if (titleField.text != state.title) titleField = TextFieldValue(state.title, TextRange(state.title.length))
    }
    var titleFocused by remember { mutableStateOf(false) }
    // Đang gõ nội dung: bàn phím mở và không phải đang sửa tên → thu gọn đầu/cuối màn
    // để dành chỗ cho vùng soạn (thanh công cụ một hàng sát bàn phím, ẩn tên + chế độ + Tiếp tục).
    val compact = WindowInsets.isImeVisible && !titleFocused
    val editTitle: () -> Unit = {
        titleField = titleField.copy(selection = TextRange(titleField.text.length))
        titleFocus.requestFocus()
        keyboard?.show()
    }

    val leave: () -> Unit = { scope.launch { vm.flush(); onBack() } }
    BackHandler(onBack = leave)

    // Thông báo từ trình duyệt tự ẩn; có bản mới thì tính giờ lại. Người dùng trợ năng được giữ lâu hơn.
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(state.webNotice) {
        if (state.webNotice == 0) return@LaunchedEffect
        delay(accessibility?.calculateRecommendedTimeoutMillis(4_000, containsIcons = true, containsText = true, containsControls = true) ?: 4_000)
        vm.dismissWebNotice()
    }

    val res = res()
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                EditorEvent.Deleted -> onBack()
                is EditorEvent.Message -> {
                    val r = snackbar.notify(
                        e.text.resolve(res),
                        tone = if (e.tone == null && e.undoable) NoticeTone.SUCCESS else e.tone ?: NoticeTone.INFO,
                        actionLabel = if (e.undoable) res.getString(R.string.action_undo) else null,
                    )
                    if (r == SnackbarResult.ActionPerformed) vm.undo()
                }
            }
        }
    }

    GlassBackground {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { TeleSnackbarHost(snackbar) },
        topBar = {
            Row(
                Modifier.statusBarsPadding().fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = leave, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back))
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        stringResource(R.string.editor_title), fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (state.saved) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = TeleColors.Success, modifier = Modifier.size(13.dp))
                            Text(stringResource(R.string.editor_saved), fontSize = 12.sp, lineHeight = 16.sp, color = TeleColors.Success)
                        } else {
                            Text(stringResource(R.string.editor_saving), fontSize = 12.sp, lineHeight = 16.sp, color = TeleColors.TextSecondary)
                        }
                    }
                }
                IconButton(onClick = { vm.undo() }, enabled = state.canUndo || !state.saved, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.action_undo))
                }
                IconButton(onClick = { vm.redo() }, enabled = state.canRedo, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.action_redo))
                }
            }
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding().imePadding()) {
                val onWeb: () -> Unit = { scope.launch { vm.flush(); webVm.open() } }
                if (compact) {
                    // Thanh công cụ gọn khi đang gõ: một hàng, nút phụ chỉ có biểu tượng.
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            // Nhãn AI dài (bản dịch) thì tự rút gọn "…", không đẩy nút Xong ra ngoài.
                            GlassChip(
                                stringResource(R.string.editor_ai_optimize), { showOptimize = true },
                                Modifier.weight(1f, fill = false), icon = Icons.Rounded.AutoAwesome, accent = true, height = 38.dp,
                            )
                            CardGlassButton(Icons.Rounded.Computer, stringResource(R.string.editor_web_edit), iconSize = 20.dp, onClick = onWeb)
                            if (state.mode == ScriptMode.TEXT) CardGlassButton(Icons.Rounded.ViewAgenda, stringResource(R.string.editor_split), iconSize = 20.dp, onClick = vm::splitIntoCards)
                            else CardGlassButton(Icons.Rounded.Add, stringResource(R.string.editor_add_card), onClick = vm::addCard)
                        }
                        GlassChip(stringResource(R.string.action_done), { focusManager.clearFocus(); keyboard?.hide() }, icon = Icons.Rounded.KeyboardHide, height = 38.dp)
                    }
                } else {
                    // FlowRow: chip xuống dòng khi bản dịch dài hơn tiếng Anh, không bị cắt.
                    FlowRow(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassChip(stringResource(R.string.editor_ai_optimize), { showOptimize = true }, icon = Icons.Rounded.AutoAwesome, accent = true)
                        // Lưu bản mới nhất rồi mở link riêng của kịch bản để chỉnh tiếp trên máy tính.
                        GlassChip(stringResource(R.string.editor_web_edit), onWeb, icon = Icons.Rounded.Computer)
                        if (state.mode == ScriptMode.TEXT) GlassChip(stringResource(R.string.editor_split), vm::splitIntoCards, icon = Icons.Rounded.ViewAgenda)
                        else GlassChip(stringResource(R.string.editor_add_card), vm::addCard, icon = Icons.Rounded.Add)
                    }
                    // Một nút duy nhất: sang S14 "Tùy chỉnh hiển thị", phát từ đó.
                    PrimaryButton(
                        stringResource(R.string.action_continue),
                        { scope.launch { vm.flush(); onOverlaySetup(vm.scriptId) } },
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        enabled = state.words > 0,
                    )
                }
            }
        },
    ) { padding ->
        if (!state.loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding)) {
            AnimatedVisibility(
                visible = !compact,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        val titleHint = stringResource(R.string.editor_title_hint)
                        if (state.title.isEmpty()) Text(titleHint, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = TeleColors.TextSecondary)
                        BasicTextField(
                            value = titleField,
                            onValueChange = { titleField = it; if (it.text != state.title) vm.setTitle(it.text) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            textStyle = TextStyle(fontFamily = BeVietnamPro, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = TeleColors.TextPrimary),
                            cursorBrush = SolidColor(TeleColors.Primary),
                            modifier = Modifier.fillMaxWidth().focusRequester(titleFocus).onFocusChanged { titleFocused = it.isFocused }.semantics { contentDescription = titleHint },
                        )
                    }
                    IconButton(onClick = editTitle, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Edit, stringResource(R.string.editor_edit_title), tint = TeleColors.TextSecondary, modifier = Modifier.size(26.dp))
                    }
                }
                GlassSegmented(
                    options = listOf(SegmentOption(ScriptMode.TEXT, stringResource(R.string.mode_text_long)), SegmentOption(ScriptMode.CARDS, stringResource(R.string.mode_cards_long))),
                    selected = state.mode,
                    onSelect = vm::setMode,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
            } // AnimatedVisibility
            Box(Modifier.weight(1f).padding(top = if (compact) 4.dp else 14.dp)) {
                if (state.mode == ScriptMode.TEXT) {
                    TextTab(state.body, vm::setBody)
                } else {
                    CardsTab(state.cards, vm)
                }
                // Gọi tên đầy đủ để không chọn nhầm bản ColumnScope.AnimatedVisibility của cột bên ngoài.
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.webNotice > 0,
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    WebUpdatePill(state.webNotice, onUndo = { vm.undo() }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                }
            }
        }
    }

    } // GlassBackground

    if (webState.phase != WebLinkPhase.CLOSED) {
        WebLinkSheet(
            state = webState,
            onRetry = webVm::open,
            onRenew = webVm::renew,
            onMessageShown = webVm::clearMessage,
            onDismiss = webVm::close,
        )
    }

    if (showOptimize) {
        OptimizeSheet(
            state = state.optimize,
            currentMode = state.mode,
            onOptimize = vm::optimize,
            onApply = { vm.applyOptimized(); showOptimize = false },
            onDismiss = { vm.cancelOptimize(); showOptimize = false },
            onAddAttachments = vm::addAttachments,
            onRemoveAttachment = vm::removeAttachment,
        )
    }
}

@Composable
private fun TextTab(body: String, onChange: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        if (body.isEmpty()) {
            Text(
                stringResource(R.string.editor_body_hint),
                fontSize = 18.sp, lineHeight = 29.sp, color = TeleColors.TextSecondary,
            )
        }
        val bodyDesc = stringResource(R.string.editor_body_desc)
        BasicTextField(
            value = body,
            onValueChange = onChange,
            textStyle = TextStyle(fontFamily = BeVietnamPro, fontSize = 18.sp, lineHeight = 29.sp, color = TeleColors.TextPrimary),
            cursorBrush = SolidColor(TeleColors.Primary),
            modifier = Modifier.fillMaxWidth().heightIn(min = 300.dp).semantics { contentDescription = bodyDesc },
        )
    }
}

/** Tab Thẻ: mỗi thẻ sửa trực tiếp; giữ ⋮⋮ rồi kéo để sắp xếp, chạm ⋮⋮ để lên/xuống/nhân bản. */
@Composable
private fun CardsTab(cards: List<CardItem>, vm: EditorViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        cards.forEachIndexed { index, card ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(CardGlassShape)
                    .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
            ) {
                // Hàng trên: nhãn thẻ + nút xóa ở góc phải trên.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.editor_card_n, index + 1), fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.Primary,
                        modifier = Modifier.weight(1f),
                    )
                    CardGlassButton(Icons.Rounded.Close, stringResource(R.string.editor_card_delete, index + 1)) { vm.deleteCard(card.key) }
                }
                Box(Modifier.heightIn(min = 64.dp).padding(end = 10.dp, top = 4.dp, bottom = 4.dp)) {
                    if (card.text.isEmpty()) Text(stringResource(R.string.editor_card_hint), fontSize = 19.sp, lineHeight = 27.sp, color = TeleColors.TextSecondary)
                    BasicTextField(
                        value = card.text,
                        onValueChange = { vm.updateCard(card.key, it) },
                        textStyle = TextStyle(fontFamily = BeVietnamPro, fontSize = 19.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium, color = TeleColors.TextPrimary),
                        cursorBrush = SolidColor(TeleColors.Primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                // Hàng dưới: số từ + lên / xuống / nhân bản ở góc phải dưới.
                Row(
                    Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val words = TextUtils.wordCount(card.text)
                    Text(
                        pluralStringResource(R.plurals.count_words, words, words) +
                            if (words > 12) stringResource(R.string.editor_card_too_long, 12) else "",
                        fontSize = 13.sp, lineHeight = 18.sp,
                        color = if (words > 12) TeleColors.NoticeIcon else TeleColors.TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    CardGlassButton(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.editor_card_up, index + 1), enabled = index > 0) {
                        vm.moveCard(index, index - 1)
                    }
                    CardGlassButton(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.editor_card_down, index + 1), enabled = index < cards.size - 1) {
                        vm.moveCard(index, index + 1)
                    }
                    CardGlassButton(Icons.Rounded.ContentCopy, stringResource(R.string.editor_card_duplicate, index + 1), iconSize = 20.dp) {
                        vm.duplicateCard(card.key)
                    }
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .glassButton(CardGlassShape)
                .border(1.dp, TeleColors.PrimaryBorderSoft, CardGlassShape)
                .clickable(role = Role.Button, onClick = vm::addCard),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Add, null, tint = TeleColors.PrimaryPressed, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.editor_add_card), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.PrimaryPressed)
        }
        Spacer(Modifier.height(12.dp))
    }
}

private val CardGlassShape = RoundedCornerShape(18.dp)

/** Nút kính tròn trên thẻ: 40dp hiển thị, vùng chạm 44dp; mờ đi khi không bấm được. */
@Composable
private fun CardGlassButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp).graphicsLayer { alpha = if (enabled) 1f else 0.35f }.glassButton(CircleShape, 1.dp),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = TeleColors.TextPrimary, modifier = Modifier.size(iconSize)) }
    }
}
