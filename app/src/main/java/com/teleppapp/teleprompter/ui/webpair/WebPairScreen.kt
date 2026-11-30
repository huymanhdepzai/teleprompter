package com.teleppapp.teleprompter.ui.webpair

import com.teleppapp.teleprompter.ui.components.NoticeTone
import com.teleppapp.teleprompter.ui.components.TeleSnackbarHost
import com.teleppapp.teleprompter.ui.components.notify
import com.teleppapp.teleprompter.util.res
import com.teleppapp.teleprompter.util.Fmt
import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.rememberModalBottomSheetState
import com.teleppapp.teleprompter.ui.components.GlassBackdropTop
import com.teleppapp.teleprompter.ui.components.glassBackdrop
import com.teleppapp.teleprompter.ui.editor.GlassWideButton
import com.teleppapp.teleprompter.ui.editor.LinkCard
import com.teleppapp.teleprompter.ui.editor.SheetHeader
import com.teleppapp.teleprompter.ui.editor.StatusPill
import kotlinx.coroutines.delay
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.data.model.ScriptMode
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.SecondaryButton
import com.teleppapp.teleprompter.ui.components.StepNumber
import com.teleppapp.teleprompter.ui.components.TeleTopBar
import com.teleppapp.teleprompter.ui.main.dashedBorder
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.util.TextUtils

/** S18 – Soạn trên máy tính: hướng dẫn 3 bước, quét QR, trạng thái đang nhận. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebPairScreen(
    onBack: () -> Unit,
    autoScan: Boolean = false,
    onUseScript: (String) -> Unit,
    vm: WebPairViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = res()

    LaunchedEffect(state.openScriptId) {
        state.openScriptId?.let { vm.consumeOpenScript(); onUseScript(it) }
    }

    LaunchedEffect(state.error) {
        state.error?.let { snackbar.notify(it.resolve(res), NoticeTone.ERROR); vm.clearError() }
    }

    // Trình quét dự phòng (ZXing, dùng camera trực tiếp) cho máy không có Google Play Services
    // hoặc khi trình quét của Google lỗi. Tự xin quyền camera khi mở.
    val zxingLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let(vm::onScanned)
    }

    fun scanWithZxing() {
        zxingLauncher.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt(res.getString(R.string.web_scan_prompt))
                .setBeepEnabled(false)
                .setOrientationLocked(false)
        )
    }

    fun scan() {
        val gms = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        if (gms != ConnectionResult.SUCCESS) { scanWithZxing(); return }
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
        val scanner = GmsBarcodeScanning.getClient(context, options)

        fun fail(e: Exception) {
            if (e is MlKitException && e.errorCode == MlKitException.CODE_SCANNER_CANCELLED) return
            scanWithZxing()
        }

        fun start() {
            scanner.startScan()
                .addOnSuccessListener { code -> code.rawValue?.let(vm::onScanned) }
                .addOnFailureListener(::fail)
        }

        // Module giao diện quét chỉ được tải sẵn khi cài từ Play Store; APK cài tay phải tải lúc dùng.
        val installer = ModuleInstall.getClient(context)
        installer.areModulesAvailable(scanner)
            .addOnSuccessListener { res ->
                if (res.areModulesAvailable()) { start(); return@addOnSuccessListener }
                scope.launch { snackbar.notify(context.getString(R.string.web_scanner_loading)) }
                lateinit var listener: InstallStatusListener
                listener = InstallStatusListener { update ->
                    when (update.installState) {
                        ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> {
                            installer.unregisterListener(listener); start()
                        }
                        ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                        ModuleInstallStatusUpdate.InstallState.STATE_CANCELED -> {
                            installer.unregisterListener(listener)
                            scanWithZxing()
                        }
                        else -> Unit
                    }
                }
                val req = ModuleInstallRequest.newBuilder().addApi(scanner).setListener(listener).build()
                installer.installModules(req)
                    .addOnSuccessListener { if (it.areModulesAlreadyInstalled()) { installer.unregisterListener(listener); start() } }
                    .addOnFailureListener(::fail)
            }
            .addOnFailureListener(::fail)
    }

    // Vào từ nút quét QR ở trang chủ: mở trình quét ngay (một lần, không lặp lại khi xoay màn hình).
    var autoScanned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (autoScan && !autoScanned && state.phase == PairPhase.IDLE) {
            autoScanned = true
            scan()
        }
    }

    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("link", text))
    }

    fun copy(text: String) {
        copyToClipboard(text)
        scope.launch { snackbar.notify(res.getString(R.string.web_copied), NoticeTone.SUCCESS) }
    }

    Scaffold(
        containerColor = TeleColors.Background,
        snackbarHost = { TeleSnackbarHost(snackbar) },
        topBar = { Box(Modifier.statusBarsPadding()) { TeleTopBar(stringResource(R.string.create_web), onBack) } },
        bottomBar = {
            Column(
                Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state.phase) {
                    PairPhase.NOT_CONFIGURED -> SecondaryButton(stringResource(R.string.action_back), onBack)
                    PairPhase.PAIRED -> {
                        PrimaryButton(stringResource(R.string.web_use_script), { vm.useScript(onUseScript) }, enabled = state.hasContent)
                        SecondaryButton(stringResource(R.string.web_disconnect), { vm.cancel() })
                    }
                    PairPhase.EXPIRED -> PrimaryButton(stringResource(R.string.web_new_session), { vm.newSession() })
                    PairPhase.WAITING_LINK -> {
                        PrimaryButton(stringResource(R.string.web_resend_link), vm::openLinkSheet, icon = Icons.Rounded.Share)
                        SecondaryButton(stringResource(R.string.action_cancel), { vm.cancel() })
                    }
                    else -> {
                        PrimaryButton(stringResource(R.string.web_scan), ::scan, icon = Icons.Rounded.QrCodeScanner, enabled = !state.busy)
                        SecondaryButton(stringResource(R.string.web_send_link), vm::openLinkSheet, enabled = !state.busy)
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Đã ghép với máy tính thì không cần hướng dẫn nữa: thu gọn 3 bước, chỉ còn thẻ đang nhận.
            AnimatedVisibility(
                visible = state.phase != PairPhase.PAIRED,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Steps(vm.host) { copy("https://${vm.host}") }
            }
            when (state.phase) {
                PairPhase.NOT_CONFIGURED -> StatusBox(
                    stringResource(R.string.web_relay_not_configured),
                    spinner = false,
                )
                PairPhase.IDLE -> StatusBox(stringResource(R.string.web_waiting))
                PairPhase.CONNECTING -> StatusBox(stringResource(R.string.web_connecting))
                PairPhase.WAITING_LINK -> StatusBox(stringResource(R.string.web_waiting_link))
                PairPhase.EXPIRED -> StatusBox(pluralStringResource(R.plurals.web_expired, 30, 30), spinner = false)
                PairPhase.PAIRED -> ReceivingCard(state)
            }
        }
    }

    if (state.offlineQr != null || state.offlineLink) {
        AlertDialog(
            onDismissRequest = vm::dismissOffline,
            containerColor = TeleColors.Surface,
            icon = { Icon(Icons.Rounded.WifiOff, null, tint = TeleColors.Primary) },
            title = { Text(stringResource(R.string.web_offline_title)) },
            text = { Text(stringResource(R.string.web_offline_body), fontSize = 15.sp, lineHeight = 22.sp) },
            confirmButton = { TextButton(onClick = vm::retryOffline) { Text(stringResource(R.string.action_retry)) } },
            dismissButton = {
                TextButton(onClick = vm::dismissOffline) { Text(stringResource(R.string.action_cancel)) }
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }) {
                    Text(stringResource(R.string.perm_open_settings))
                }
            },
        )
    }

    if (state.linkSheet) {
        SendLinkSheet(state.link, onCopy = ::copyToClipboard, onDismiss = vm::closeLinkSheet)
    }
}

/**
 * Bảng "Gửi link cho chính mình" (giao diện kính, cùng bộ với bảng soạn trên web):
 * đầu bảng, viên trạng thái đang chờ, thẻ link (chạm để sao chép), nút chính "Chia sẻ",
 * và nút kính "Sao chép".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SendLinkSheet(link: String?, onCopy: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    // "Đã sao chép" hiện trên nút trong 2 giây (snackbar của màn bị bảng che).
    LaunchedEffect(copied) {
        if (copied) { delay(2_000); copied = false }
    }
    fun copy(text: String) {
        onCopy(text)
        copied = true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassBackdropTop,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            Modifier
                .glassBackdrop()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            SheetHeader(
                Icons.AutoMirrored.Rounded.Send,
                stringResource(R.string.web_send_link),
                pluralStringResource(R.plurals.web_link_body, 30, 30),
            )
            StatusPill(stringResource(R.string.web_waiting), TeleColors.SuccessDot, pulsing = true)
            Spacer(Modifier.height(12.dp))
            LinkCard(link, copied, onCopy = { link?.let(::copy) })

            if (link != null) {
                Spacer(Modifier.height(16.dp))
                PrimaryButton(stringResource(R.string.action_share), {
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                    context.startActivity(Intent.createChooser(share, context.getString(R.string.web_share_title)))
                }, icon = Icons.Rounded.Share)
                Spacer(Modifier.height(10.dp))
                GlassWideButton(
                    stringResource(if (copied) R.string.web_copied else R.string.action_copy),
                    if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                ) { copy(link) }
            }
        }
    }
}

@Composable
private fun Steps(host: String, onCopy: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(TeleColors.Surface)
            .border(1.dp, TeleColors.Border, RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                StepNumber(1)
                Text(stringResource(R.string.web_step1), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            // Thụt vào bằng vòng số (28) + khoảng cách (12) để thẳng hàng với chữ của bước.
            Column(Modifier.padding(start = 40.dp)) {
                Row(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TeleColors.PrimarySofter)
                        .border(1.dp, Color(0xFFFFD3C2), RoundedCornerShape(12.dp))
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(host, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TeleColors.PrimaryPressed, letterSpacing = 0.2.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val copyDesc = stringResource(R.string.web_copy_address)
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)
                            .clickable(role = Role.Button, onClick = onCopy).semantics { contentDescription = copyDesc },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(20.dp)) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StepNumber(2); Text(stringResource(R.string.web_step2), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StepNumber(3); Text(stringResource(R.string.web_step3), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StatusBox(text: String, spinner: Boolean = true) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .dashedBorder(TeleColors.Disabled, 16.dp)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (spinner) {
            CircularProgressIndicator(
                Modifier.size(22.dp), color = TeleColors.Primary, trackColor = TeleColors.ControlBorder, strokeWidth = 3.dp,
            )
        }
        Text(text, fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextTertiary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ReceivingCard(state: WebPairState) {
    val s = state.session ?: return
    val isCards = s.mode == ScriptMode.CARDS
    val words = if (isCards) TextUtils.wordCount(s.cards) else TextUtils.wordCount(s.body)
    val seconds = if (isCards) TextUtils.cardsSeconds(s.cards, 140) else TextUtils.textSeconds(words, 140)
    val preview = if (isCards) s.cards.take(3).joinToString(stringResource(R.string.list_sep_dot)) else s.body.lineSequence().filter { it.isNotBlank() }.take(3).joinToString(" ")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(TeleColors.Surface)
            .border(1.5.dp, TeleColors.Primary, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (state.reconnecting) TeleColors.NoticeIcon else TeleColors.SuccessDot))
            Text(
                when {
                    state.reconnecting -> stringResource(R.string.web_reconnecting)
                    s.clientInfo.isNotBlank() -> stringResource(R.string.web_connected_to, Fmt.browserLabel(res(), s.clientInfo))
                    else -> stringResource(R.string.web_connected)
                },
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = if (state.reconnecting) TeleColors.NoticeIcon else TeleColors.Success,
            )
        }
        if (!state.hasContent && s.title.isBlank()) {
            Text(stringResource(R.string.web_start_typing), fontSize = 15.sp, lineHeight = 22.sp, color = Color(0xFF3D4452), modifier = Modifier.padding(top = 10.dp))
        } else {
            Text(s.title.ifBlank { stringResource(R.string.script_untitled) }, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            if (preview.isNotBlank()) {
                Text(preview, fontSize = 15.sp, lineHeight = 22.sp, color = Color(0xFF3D4452), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.width(0.dp))
            Text(
                stringResource(
                    R.string.ai_result_meta,
                    if (isCards) Fmt.cards(res(), s.cards.size) else Fmt.words(res(), words),
                    Fmt.duration(res(), seconds),
                    stringResource(if (s.status == "done") R.string.web_status_done else R.string.web_status_receiving),
                ),
                fontSize = 13.sp, color = TeleColors.TextSecondary, modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}
