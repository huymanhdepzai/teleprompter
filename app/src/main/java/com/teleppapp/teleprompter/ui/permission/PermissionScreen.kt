package com.teleppapp.teleprompter.ui.permission

import com.teleppapp.teleprompter.R
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import dagger.hilt.android.lifecycle.HiltViewModel
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.components.StepNumber
import com.teleppapp.teleprompter.ui.components.TeleSwitch
import com.teleppapp.teleprompter.ui.nav.rememberOverlayController
import com.teleppapp.teleprompter.ui.nav.rememberPlayAction
import com.teleppapp.teleprompter.ui.theme.TeleColors
import javax.inject.Inject

@HiltViewModel
class PermissionViewModel @Inject constructor(savedState: SavedStateHandle) : ViewModel() {
    /** Kịch bản cần phát ngay sau khi cấp quyền (null khi mở từ Cài đặt). */
    val scriptId: String? = savedState["scriptId"]
}

/** S17 – Xin quyền hiển thị trên ứng dụng khác (chỉ khi phát lần đầu). */
@Composable
fun PermissionScreen(onLater: () -> Unit, onDone: () -> Unit, vm: PermissionViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val controller = rememberOverlayController()
    var guide by remember { mutableStateOf(false) }
    var handled by remember { mutableStateOf(false) }
    val play = rememberPlayAction(onNeedPermission = {}, onStarted = { onDone() })

    // Quay lại từ cài đặt hệ thống: kiểm tra Settings.canDrawOverlays() trong onResume.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!handled && controller.canDrawOverlays(context)) {
            handled = true
            val id = vm.scriptId
            if (id != null) play(id) else onDone()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(TeleColors.Background)
            .safeDrawingPadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                stringResource(R.string.perm_later),
                modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onLater).padding(horizontal = 12.dp, vertical = 12.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.TextTertiary,
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Illustration()
            Text(
                stringResource(R.string.perm_title),
                style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 28.dp, bottom = 8.dp),
            )
            Text(
                stringResource(R.string.perm_body),
                fontSize = 16.sp, lineHeight = 24.sp, color = TeleColors.TextTertiary,
            )
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val open = stringResource(R.string.perm_open_settings)
                Step(1, styled(stringResource(R.string.perm_step1, open), open, SpanStyle(fontWeight = FontWeight.SemiBold)))
                Step(2, AnnotatedString(stringResource(R.string.perm_step2)))
                Step(3, AnnotatedString(stringResource(R.string.perm_step3)))
            }
        }
        PrimaryButton(stringResource(R.string.perm_open_settings), {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            runCatching { context.startActivity(intent) }
                .onFailure { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) }
        })
        Text(
            stringResource(R.string.perm_brand_link).let { link ->
                styled(
                    stringResource(R.string.perm_brand_question, link), link,
                    SpanStyle(color = TeleColors.PrimaryPressed, fontWeight = FontWeight.SemiBold),
                )
            },
            fontSize = 13.sp, lineHeight = 19.sp, color = TeleColors.TextSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clickable(role = Role.Button) { guide = true }.padding(vertical = 6.dp),
        )
    }

    if (guide) BrandGuideDialog { guide = false }
}

/** Câu đã dịch, tô kiểu [style] cho cụm [part] ở đúng vị trí của nó trong câu. */
private fun styled(full: String, part: String, style: SpanStyle): AnnotatedString = buildAnnotatedString {
    append(full)
    val at = full.indexOf(part)
    if (at >= 0) addStyle(style, at, at + part.length)
}

@Composable
private fun Step(n: Int, text: androidx.compose.ui.text.AnnotatedString) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StepNumber(n, filled = false)
        Text(text, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

/** Minh họa trang cài đặt hệ thống với công tắc đã bật. */
@Composable
private fun Illustration() {
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(TeleColors.Surface)
            .border(1.dp, TeleColors.Border, RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Text(stringResource(R.string.perm_illustration_path), fontSize = 13.sp, color = TeleColors.TextSecondary)
        Row(
            Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TeleColors.PrimarySofter)
                .border(1.5.dp, TeleColors.Primary, RoundedCornerShape(16.dp)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(TeleColors.Primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ViewAgenda, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Text(stringResource(R.string.app_name), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TeleSwitch(true, null)
        }
        Row(
            Modifier.padding(top = 10.dp).fillMaxWidth().alpha(0.45f).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(TeleColors.ControlBorder))
            Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(TeleColors.ControlBorder))
        }
    }
}

/** Hướng dẫn riêng theo hãng: các hãng này hay tắt dịch vụ nền và có công tắc cửa sổ bật lên riêng. */
@Composable
fun BrandGuideDialog(onDismiss: () -> Unit) {
    val guides = listOf(
        "Xiaomi / Redmi / POCO" to stringResource(R.string.guide_xiaomi),
        "Oppo / Realme" to stringResource(R.string.guide_oppo),
        "Vivo / iQOO" to stringResource(R.string.guide_vivo),
        "Samsung" to stringResource(R.string.guide_samsung),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_brand_guide)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                guides.forEach { (brand, text) ->
                    Column {
                        Text(brand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Spacer(Modifier.width(4.dp))
                        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = TeleColors.TextTertiary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_got_it)) } },
        containerColor = TeleColors.Surface,
    )
}

