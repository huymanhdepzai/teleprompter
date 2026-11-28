package com.teleppapp.teleprompter.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.ui.theme.TeleColors
import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.stringResource

/** Thanh trên của màn con: ← + tiêu đề 22sp + phần bên phải. */
@Composable
fun TeleTopBar(
    title: String?,
    onBack: (() -> Unit)?,
    backLabel: String = stringResource(R.string.action_back),
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backLabel, tint = TeleColors.TextPrimary)
            }
        }
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        actions()
    }
}

/** Nút chính: cao 56dp, bo 16dp, nền đỏ cam. Khi khóa: nền xám, chữ phụ. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 56.dp,
    container: Color = TeleColors.Primary,
    fontSize: TextUnit = 17.sp,
) {
    val bg = if (enabled) container else TeleColors.Border
    val fg = if (enabled) Color.White else TeleColors.TextSecondary
    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = fg, fontSize = fontSize, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Nút phụ: nền trắng, viền #D5D9E0. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    fontSize: TextUnit = 16.sp,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(TeleColors.Surface)
            .border(1.dp, TeleColors.ControlBorder, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = TeleColors.TextPrimary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text, color = if (enabled) TeleColors.TextPrimary else TeleColors.TextSecondary,
            fontSize = fontSize, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** [icon] có thì nút hiện ký hiệu thay chữ; [label] vẫn được đọc cho trình đọc màn hình. */
data class SegmentOption<T>(val value: T, val label: String, val sub: String? = null, val icon: ImageVector? = null)

/** Nhóm nút phân đoạn (Văn bản cuộn / Thẻ ý chính…). */
@Composable
fun <T> SegmentedControl(
    options: List<SegmentOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    track: Color = TeleColors.SegmentTrack,
    itemHeight: Dp = 40.dp,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(track)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { o ->
            val on = o.value == selected
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = itemHeight)
                    .then(if (on) Modifier.shadow(1.dp, RoundedCornerShape(9.dp)) else Modifier)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) TeleColors.Surface else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(o.value) })
                    .padding(horizontal = 8.dp, vertical = if (o.sub != null) 8.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (o.icon != null) {
                    Icon(o.icon, o.label, tint = if (on) TeleColors.TextPrimary else TeleColors.TextTertiary, modifier = Modifier.size(22.dp))
                } else Text(
                    o.label,
                    fontSize = 15.sp,
                    fontWeight = if (on || o.sub != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) TeleColors.TextPrimary else TeleColors.TextTertiary,
                    textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (o.sub != null) {
                    Text(o.sub, fontSize = 12.sp, color = if (on) TeleColors.TextPrimary else TeleColors.TextTertiary, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Chip lựa chọn cao 44dp: đang chọn nền đen chữ trắng (Cỡ chữ, Dài khoảng…). */
@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    fontSize: TextUnit = 15.sp,
    description: String? = null,
) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) TeleColors.TextPrimary else TeleColors.Surface)
            .border(1.dp, if (selected) TeleColors.TextPrimary else TeleColors.ControlBorder, RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .then(if (description != null) Modifier.clearAndSetSemantics { contentDescription = description } else Modifier)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, fontSize = fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else TeleColors.TextPrimary,
        )
    }
}

/** Chip nhỏ dạng viên thuốc (36–40dp), ví dụ "+ Giá và ưu đãi", "Viết lại". */
@Composable
fun PillChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    soft: Boolean = false,
    height: Dp = 36.dp,
) {
    Row(
        modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(if (soft) TeleColors.PrimarySoft else TeleColors.Surface)
            .then(if (soft) Modifier else Modifier.border(1.dp, TeleColors.ControlBorder, RoundedCornerShape(height / 2)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = if (soft) TeleColors.PrimaryPressed else TeleColors.TextPrimary, modifier = Modifier.size(18.dp))
        Text(
            text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (soft) FontWeight.SemiBold else FontWeight.Normal,
            color = if (soft) TeleColors.PrimaryPressed else TeleColors.TextPrimary,
        )
    }
}

/** Công tắc 52×32 theo thiết kế. */
@Composable
fun TeleSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val track by animateColorAsState(if (checked) TeleColors.Primary else TeleColors.Disabled, label = "track")
    val knob by animateDpAsState(if (checked) 23.dp else 3.dp, label = "knob")
    Box(
        modifier
            .size(52.dp, 32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(track)
            .then(
                if (onCheckedChange != null) Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                else Modifier
            ),
    ) {
        Box(
            Modifier
                .offset(x = knob, y = 3.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/** Dòng có tiêu đề, mô tả và công tắc (Cài đặt, Tùy chỉnh hiển thị). */
@Composable
fun SwitchRow(
    title: String,
    hint: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp, top = 8.dp, bottom = 8.dp)) {
            Text(title, fontSize = 16.sp, color = TeleColors.TextPrimary)
            if (hint != null) Text(hint, fontSize = 13.sp, color = TeleColors.TextSecondary)
        }
        // Cả dòng là vùng chạm; công tắc chỉ để hiển thị nên không nhận chạm riêng.
        TeleSwitch(checked, null)
    }
}

/** Thẻ trắng viền mảnh, bo 16dp. */
@Composable
fun TeleCard(
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    border: Color = TeleColors.Border,
    borderWidth: Dp = 1.dp,
    background: Color = TeleColors.Surface,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(radius),
        color = background,
        border = BorderStroke(borderWidth, border),
    ) {
        Box(Modifier.padding(padding)) { content() }
    }
}

/** Tiêu đề nhóm cài đặt: viết hoa, 13sp. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, color: Color = TeleColors.TextSecondary) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = color, letterSpacing = 0.4.sp,
    )
}

/** Nhãn nhóm 15sp đậm ("Bạn quay gì?", "Cỡ chữ"). */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null, color: Color = Color.Unspecified) {
    Row(modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, fontSize = 13.sp, color = TeleColors.TextSecondary)
    }
}

/** Số thứ tự tròn 28dp (bước hướng dẫn). */
@Composable
fun StepNumber(n: Int, filled: Boolean = true) {
    // Be Vietnam Pro có phần trên dòng rất cao (chỗ cho dấu tiếng Việt), nên Text thường làm chữ số
    // tụt xuống dưới tâm vòng tròn. Vẽ bằng Paint và căn theo khung thật của nét chữ để số luôn ở giữa.
    val context = androidx.compose.ui.platform.LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val background = if (filled) TeleColors.Primary else TeleColors.PrimarySoft
    val textColor = if (filled) Color.White else TeleColors.PrimaryPressed
    val paint = androidx.compose.runtime.remember(textColor, density) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = androidx.core.content.res.ResourcesCompat.getFont(context, com.teleppapp.teleprompter.R.font.be_vietnam_pro_bold)
                ?: android.graphics.Typeface.DEFAULT_BOLD
            // Theo dp (không theo cỡ chữ hệ thống) vì vòng tròn có kích thước cố định.
            textSize = with(density) { 14.dp.toPx() }
            color = textColor.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val label = "%d".format(n)
    val stepDesc = stringResource(R.string.step_n_desc, n)
    androidx.compose.foundation.Canvas(
        Modifier
            .size(28.dp)
            .semantics { contentDescription = stepDesc },
    ) {
        drawCircle(background)
        val bounds = android.graphics.Rect()
        paint.getTextBounds(label, 0, label.length, bounds)
        drawContext.canvas.nativeCanvas.drawText(label, center.x, center.y - bounds.exactCenterY(), paint)
    }
}

/** Ô icon 36–40dp bo 12dp. */
@Composable
fun IconTile(icon: ImageVector, size: Dp = 40.dp, background: Color = Color(0xFFF2F3F5), tint: Color = TeleColors.TextPrimary) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}
