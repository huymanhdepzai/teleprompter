package com.teleppapp.teleprompter.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.ui.theme.TeleColors

/**
 * Hộp thoại hỏi lại của app: biểu tượng, tiêu đề và lời giải thích canh giữa,
 * hai nút "Hủy" / hành động chia đôi chiều ngang. [accent] là màu biểu tượng và nút hành động.
 */
@Composable
fun TeleConfirmDialog(
    icon: ImageVector,
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    accent: Color = TeleColors.Primary,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, null, tint = accent) },
        title = { Text(title, textAlign = TextAlign.Center) },
        text = {
            Text(
                body, fontSize = 15.sp, lineHeight = 22.sp, color = TeleColors.TextSecondary,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        },
        // Cả hai nút đặt chung một hàng, chia đôi chiều ngang và cao bằng nhau kể cả khi chữ xuống dòng.
        confirmButton = {
            val shape = RoundedCornerShape(14.dp)
            val padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                    shape = shape,
                    border = BorderStroke(1.dp, TeleColors.ControlBorder),
                    contentPadding = padding,
                ) { ButtonLabel(stringResource(R.string.action_cancel), TeleColors.TextPrimary) }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                    shape = shape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    contentPadding = padding,
                ) { ButtonLabel(confirmLabel, Color.White) }
            }
        },
        containerColor = TeleColors.Surface,
    )
}

@Composable
private fun ButtonLabel(text: String, color: Color) {
    Text(text, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = color, textAlign = TextAlign.Center)
}
