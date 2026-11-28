package com.teleppapp.teleprompter.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.SecondaryButton
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.util.res

/** Bảng "Chỉnh sửa trên trình duyệt web": link riêng của kịch bản, trạng thái trình duyệt đang gắn. */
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

    LaunchedEffect(state.message) {
        state.message?.let { note = it.resolve(res); onMessageShown() }
    }

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("link", text))
        note = res.getString(R.string.web_copied)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TeleColors.Surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.editor_web_edit), style = MaterialTheme.typography.headlineSmall)

            when (state.phase) {
                WebLinkPhase.NOT_CONFIGURED -> Text(
                    stringResource(R.string.web_relay_not_configured), fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextSecondary,
                )
                WebLinkPhase.ERROR -> {
                    Text(
                        (state.error?.resolve(res)) ?: stringResource(R.string.web_error_link),
                        fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextSecondary,
                    )
                    PrimaryButton(stringResource(R.string.action_retry), onRetry)
                }
                else -> {
                    Text(stringResource(R.string.weblink_body_relay), fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextSecondary)
                    val link = state.link
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(TeleColors.PrimarySofter)
                            .border(1.dp, Color(0xFFFFD3C2), RoundedCornerShape(12.dp))
                            .padding(14.dp),
                    ) {
                        if (link == null) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = TeleColors.Primary, strokeWidth = 2.dp)
                        } else {
                            Text(link, fontSize = 14.sp, lineHeight = 20.sp, color = TeleColors.PrimaryPressed)
                        }
                    }
                    BrowserStatus(state)
                    if (link != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecondaryButton(stringResource(R.string.action_copy), { copy(link) }, Modifier.weight(1f), icon = Icons.Rounded.ContentCopy)
                            SecondaryButton(stringResource(R.string.action_share), {
                                val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                                context.startActivity(Intent.createChooser(share, context.getString(R.string.web_share_title)))
                            }, Modifier.weight(1f), icon = Icons.Rounded.Share)
                        }
                        SecondaryButton(stringResource(R.string.web_open_here), {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                        }, icon = Icons.Rounded.OpenInBrowser)
                        SecondaryButton(stringResource(R.string.weblink_renew), { confirmRenew = true }, enabled = !state.busy)
                    }
                    note?.let {
                        Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = TeleColors.Success)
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

@Composable
private fun BrowserStatus(state: WebLinkState) {
    val (text, ok) = when {
        !state.online -> stringResource(R.string.weblink_offline) to false
        state.browsers.isNotEmpty() -> stringResource(R.string.weblink_editing, state.browsers.distinct().joinToString(", ")) to true
        else -> stringResource(R.string.weblink_idle) to false
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (ok) TeleColors.SuccessDot else TeleColors.NoticeIcon))
        Text(
            text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
            color = if (ok) TeleColors.Success else TeleColors.TextSecondary,
        )
    }
}
