package com.teleppapp.teleprompter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.ui.theme.TeleColors

/** Mức của thông báo: quyết định biểu tượng và màu ô biểu tượng. */
enum class NoticeTone(val icon: ImageVector, val tint: Color, val background: Color) {
    INFO(Icons.Rounded.Info, TeleColors.PrimaryPressed, TeleColors.PrimarySoft),
    SUCCESS(Icons.Rounded.Check, TeleColors.Success, TeleColors.SuccessBg),
    ERROR(Icons.Rounded.PriorityHigh, Color(0xFFB42318), Color(0xFFFDECEC)),
}

/**
 * Thông báo nổi của app: viên kính nền trắng, ô biểu tượng tròn, chữ, và (tùy chọn) một nút bên phải.
 * Chữ dài thì xuống dòng, viên thành thẻ bo góc.
 */
@Composable
fun TeleNotice(
    text: String,
    modifier: Modifier = Modifier,
    tone: NoticeTone = NoticeTone.INFO,
    icon: ImageVector = tone.icon,
    iconModifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier
            .shadow(10.dp, shape, ambientColor = Color(0x33B42F0C), spotColor = Color(0x55B42F0C))
            .clip(shape)
            .background(Color.White.copy(alpha = 0.97f))
            .border(1.dp, TeleColors.Border, shape)
            .heightIn(min = 52.dp)
            .padding(start = 8.dp, end = if (actionLabel == null) 18.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(iconModifier.size(36.dp).clip(CircleShape).background(tone.background), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tone.tint, modifier = Modifier.size(20.dp))
        }
        Text(
            text,
            fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.TextPrimary,
            modifier = Modifier.weight(1f, fill = false).padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (actionLabel != null) {
            Box(Modifier.width(1.dp).heightIn(min = 20.dp).background(TeleColors.Border))
            Box(
                Modifier.heightIn(min = 44.dp).clip(shape).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(actionLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TeleColors.PrimaryPressed)
            }
        }
    }
}

private class NoticeVisuals(
    override val message: String,
    val tone: NoticeTone,
    override val actionLabel: String?,
) : SnackbarVisuals {
    override val withDismissAction = false
    // Luôn tự ẩn; có nút thì để lâu hơn cho kịp bấm.
    override val duration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long
}

/** Hiện thông báo của app qua [SnackbarHostState]; vẽ bằng [TeleSnackbarHost]. */
suspend fun SnackbarHostState.notify(
    message: String,
    tone: NoticeTone = NoticeTone.INFO,
    actionLabel: String? = null,
): SnackbarResult = showSnackbar(NoticeVisuals(message, tone, actionLabel))

@Composable
fun TeleSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        TeleNotice(
            data.visuals.message,
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            tone = (data.visuals as? NoticeVisuals)?.tone ?: NoticeTone.INFO,
            actionLabel = data.visuals.actionLabel,
            onAction = data::performAction,
        )
    }
}
