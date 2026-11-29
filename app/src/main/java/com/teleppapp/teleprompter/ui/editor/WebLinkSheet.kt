package com.teleppapp.teleprompter.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.ui.components.GlassBackdropTop
import androidx.compose.ui.graphics.vector.ImageVector
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.glass
import com.teleppapp.teleprompter.ui.components.glassBackdrop
import com.teleppapp.teleprompter.ui.components.glassButton
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.util.Fmt
import com.teleppapp.teleprompter.util.res
import kotlinx.coroutines.delay

/**
 * Bảng "Chỉnh sửa trên trình duyệt web" (giao diện kính):
 * đầu bảng có biểu tượng máy tính + lời dặn ngắn, trạng thái trình duyệt dạng viên kính,
 * thẻ kính chứa link (chạm để sao chép), nút chính "Sao chép", hai nút phụ Chia sẻ / Mở trên máy này,
 * và "Tạo link mới" để nhẹ ở cuối vì là thao tác ít dùng, có xác nhận.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebLinkSheet(
    state: WebLinkState,
    onRetry: () -> Unit,
    onRenew: () -> Unit,
    onMessageShown: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val res = res()
    var confirmRenew by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let { note = it.resolve(res); onMessageShown() }
    }
    // "Đã sao chép" hiện trên nút trong 2 giây rồi trở lại như cũ.
    LaunchedEffect(copied) {
        if (copied) { delay(2_000); copied = false }
    }

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("link", text))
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
            Header()

            when (state.phase) {
                WebLinkPhase.NOT_CONFIGURED -> NoticeCard(stringResource(R.string.web_relay_not_configured))
                WebLinkPhase.ERROR -> {
                    NoticeCard((state.error?.resolve(res)) ?: stringResource(R.string.web_error_link))
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(stringResource(R.string.action_retry), onRetry, icon = Icons.Rounded.Refresh)
                }
                else -> {
                    val link = state.link
                    BrowserStatus(state)
                    Spacer(Modifier.height(12.dp))
                    LinkCard(link, copied, onCopy = { link?.let(::copy) })

                    if (link != null) {
                        Spacer(Modifier.height(16.dp))
                        AnimatedContent(copied, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "copy") { done ->
                            PrimaryButton(
                                stringResource(if (done) R.string.web_copied else R.string.action_copy),
                                { copy(link) },
                                icon = if (done) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                container = if (done) TeleColors.Success else TeleColors.Primary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        GlassWideButton(stringResource(R.string.action_share), Icons.Rounded.Share) {
                            val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                            context.startActivity(Intent.createChooser(share, context.getString(R.string.web_share_title)))
                        }

                        note?.let {
                            Text(
                                it, fontSize = 13.sp, lineHeight = 18.sp, color = TeleColors.Success,
                                modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }

                        // Thao tác ít dùng: để dạng chữ nhẹ ở cuối, mỗi nút một nửa hàng.
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            QuietButton(
                                stringResource(R.string.web_open_here), Icons.Rounded.OpenInBrowser, Modifier.weight(1f),
                            ) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                            Box(Modifier.size(width = 1.dp, height = 20.dp).background(TeleColors.TextSecondary.copy(alpha = 0.25f)))
                            QuietButton(
                                stringResource(R.string.weblink_renew), Icons.Rounded.Refresh, Modifier.weight(1f), enabled = !state.busy,
                            ) { confirmRenew = true }
                        }
                    }
                }
            }
        }
    }

    if (confirmRenew) {
        AlertDialog(
            onDismissRequest = { confirmRenew = false },
            title = { Text(stringResource(R.string.weblink_renew_confirm_title)) },
            text = { Text(stringResource(R.string.weblink_renew_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { confirmRenew = false; onRenew() }) { Text(stringResource(R.string.weblink_renew)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRenew = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** Biểu tượng máy tính trong ô kính + tiêu đề + lời dặn một dòng. */
@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(52.dp).glassButton(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Laptop, null, tint = TeleColors.Primary, modifier = Modifier.size(28.dp))
        }
        Text(stringResource(R.string.editor_web_edit), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(12.dp))
    Text(stringResource(R.string.weblink_body_relay), fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextSecondary)
    Spacer(Modifier.height(18.dp))
}

/** Thẻ kính chứa link. Chạm cả thẻ để sao chép; biểu tượng bên phải đổi thành dấu tích khi đã chép. */
@Composable
private fun LinkCard(link: String?, copied: Boolean, onCopy: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val copyLabel = stringResource(R.string.action_copy)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .glass(shape)
            .clickable(enabled = link != null, role = Role.Button, onClickLabel = copyLabel, onClick = onCopy)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(TeleColors.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Link, null, tint = TeleColors.PrimaryPressed, modifier = Modifier.size(20.dp))
        }
        if (link == null) {
            Box(Modifier.weight(1f)) {
                CircularProgressIndicator(Modifier.size(20.dp), color = TeleColors.Primary, strokeWidth = 2.dp)
            }
        } else {
            Text(
                link, fontSize = 14.sp, lineHeight = 20.sp, color = TeleColors.PrimaryPressed, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Icon(
                if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null,
                tint = if (copied) TeleColors.Success else TeleColors.TextTertiary, modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Viên kính trạng thái: chấm xanh nhấp nháy khi đang có trình duyệt soạn, xám khi chưa có, vàng khi mất mạng. */
@Composable
private fun BrowserStatus(state: WebLinkState) {
    val editing = state.online && state.browsers.isNotEmpty()
    val text = when {
        !state.online -> stringResource(R.string.weblink_offline)
        editing -> stringResource(R.string.weblink_editing, Fmt.joinList(res(), state.browsers.map { Fmt.browserLabel(res(), it) }.distinct()))
        else -> stringResource(R.string.weblink_idle)
    }
    val dot = when {
        !state.online -> TeleColors.NoticeIcon
        editing -> TeleColors.SuccessDot
        else -> TeleColors.TextSecondary
    }
    val pulse = if (editing) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dot").value
    } else 1f
    Row(
        Modifier
            .glassButton(RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(9.dp).alpha(pulse).clip(CircleShape).background(dot))
        Text(
            text, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
            color = if (editing) TeleColors.Success else TeleColors.TextTertiary,
        )
    }
}

/** Thẻ kính cho thông báo (chưa cấu hình / lỗi). */
@Composable
private fun NoticeCard(text: String) {
    Text(
        text, fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextPrimary,
        modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(16.dp),
    )
}

/** Nút kính rộng hết hàng, nội dung ở giữa (nút phụ dưới nút chính). */
@Composable
private fun GlassWideButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .glassButton(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = TeleColors.TextPrimary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Nút chữ nhẹ cho thao tác ít dùng (Mở trên máy này, Tạo link mới). Chữ dài thì xuống dòng thay vì bị cắt. */
@Composable
private fun QuietButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val color = if (enabled) TeleColors.TextTertiary else TeleColors.TextSecondary.copy(alpha = 0.6f)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(text, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}
