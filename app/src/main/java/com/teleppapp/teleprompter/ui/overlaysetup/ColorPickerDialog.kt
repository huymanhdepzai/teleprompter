package com.teleppapp.teleprompter.ui.overlaysetup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.stringResource

/** Danh sách màu cầu vồng cho vòng chọn màu và thanh sắc độ. */
internal val HUE_COLORS = listOf(
    Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red,
)

/**
 * Bảng màu tự chọn cho chữ trên cửa sổ nổi: ô vuông độ bão hòa/độ sáng + thanh sắc độ (HSV).
 * Xem trước trên nền tối giống cửa sổ nổi thật.
 */
@Composable
fun ColorPickerDialog(initial: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    val color = Color.hsv(hue, sat, value)
    val hex = "#%06X".format(color.toArgb() and 0xFFFFFF)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.color_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Xem trước trên nền tối
                Box(
                    Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF14161A)),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.color_picker_preview, hex), color = color, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }

                val svDesc = stringResource(R.string.color_picker_sv_desc)
                val hueDesc = stringResource(R.string.color_picker_hue_desc)
                // Ô độ bão hòa (ngang) × độ sáng (dọc)
                val pickSv: (Offset, androidx.compose.ui.unit.IntSize) -> Unit = { p, s ->
                    sat = (p.x / s.width).coerceIn(0f, 1f)
                    value = 1f - (p.y / s.height).coerceIn(0f, 1f)
                }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics { contentDescription = svDesc }
                        .pointerInput(Unit) { detectTapGestures { pickSv(it, size) } }
                        .pointerInput(Unit) {
                            detectDragGestures(onDragStart = { pickSv(it, size) }) { change, _ -> pickSv(change.position, size) }
                        },
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val c = Offset(sat * size.width, (1f - value) * size.height)
                    drawCircle(Color.White, 10.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.4f), 11.5.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                }

                // Thanh sắc độ
                val pickHue: (Float, Int) -> Unit = { x, w -> hue = (x / w).coerceIn(0f, 1f) * 360f }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .semantics { contentDescription = hueDesc }
                        .pointerInput(Unit) { detectTapGestures { pickHue(it.x, size.width) } }
                        .pointerInput(Unit) {
                            detectDragGestures(onDragStart = { pickHue(it.x, size.width) }) { change, _ ->
                                pickHue(change.position.x, size.width)
                            }
                        },
                ) {
                    val r = size.height / 2
                    drawRoundRect(
                        Brush.horizontalGradient(HUE_COLORS),
                        size = Size(size.width, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                    )
                    val x = (hue / 360f * size.width).coerceIn(r, size.width - r)
                    drawCircle(Color.hsv(hue, 1f, 1f), r - 3.dp.toPx(), Offset(x, r))
                    drawCircle(Color.White, r - 3.dp.toPx(), Offset(x, r), style = Stroke(3.dp.toPx()))
                }
            }
        },
        confirmButton = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TeleColors.ControlBorder),
                ) { Text(stringResource(R.string.action_cancel), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TeleColors.TextPrimary) }
                Button(
                    onClick = { onConfirm(color.toArgb().toLong() and 0xFFFFFFFFL) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TeleColors.Primary, contentColor = Color.White),
                ) { Text(stringResource(R.string.color_picker_choose), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        },
        containerColor = TeleColors.Surface,
    )
}

/** Ô tròn mở bảng màu: vòng cầu vồng, hoặc màu tự chọn đang dùng (có viền chọn). */
@Composable
internal fun CustomColorSwatch(custom: Long?, onClick: () -> Unit) {
    val on = custom != null
    val desc = stringResource(if (on) R.string.color_custom_current else R.string.color_custom_pick)
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Brush.sweepGradient(HUE_COLORS))
            .border(if (on) 3.dp else 1.dp, if (on) TeleColors.Primary else TeleColors.Disabled, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(if (on) 26.dp else 22.dp).clip(CircleShape)
                .background(if (on) Color(custom!!.toInt()) else Color.White)
                .border(1.dp, Color.Black.copy(alpha = 0.15f), CircleShape),
        )
    }
}
