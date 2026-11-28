package com.teleppapp.teleprompter.ui.components

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teleppapp.teleprompter.ui.theme.TeleColors

/**
 * Kính mờ (glassmorphism) nhẹ, chạy được trên mọi API: lớp trắng trong suốt dạng gradient
 * + viền sáng phía trên. Cần đặt trên [GlassBackground] để thấy màu nền xuyên qua.
 * Chữ trên kính vẫn đạt tương phản ≥ 4.5:1 vì lớp trắng đủ đục (≥ 70%).
 */
fun Modifier.glass(shape: Shape, borderWidth: Dp = 1.dp, tint: Color = Color.White): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.90f), tint.copy(alpha = 0.72f))))
    .border(
        borderWidth,
        Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.55f), GlassEdge)),
        shape,
    )

/** Viền dưới hơi tối để thẻ tách khỏi nền sáng. */
private val GlassEdge = Color(0x1A14161A)

/** Màu trên cùng của nền kính: dùng làm màu bottom sheet để phần tay kéo liền với [glassBackdrop]. */
val GlassBackdropTop = Color(0xFFFFF1EA)

/** Nền ấm có các vệt màu mờ (đỏ cam thương hiệu, đào, xanh nhạt) để lớp kính phía trên hiện rõ. */
fun Modifier.glassBackdrop(): Modifier = this
    .background(Brush.verticalGradient(listOf(GlassBackdropTop, Color(0xFFF7F4F2), TeleColors.Background)))
    .drawBehind {
        fun blob(color: Color, cx: Float, cy: Float, r: Float) = drawCircle(
            Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = Offset(cx, cy), radius = r),
            radius = r, center = Offset(cx, cy),
        )
        val w = size.width
        blob(Color(0x55FF8A5C), w * 0.95f, w * 0.10f, w * 0.65f)
        blob(Color(0x40FFC2AC), w * 0.05f, w * 0.55f, w * 0.60f)
        blob(Color(0x2E7FA7FF), w * 0.80f, w * 1.25f, w * 0.70f)
    }

/** Nền toàn màn hình phía sau lớp kính. */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().glassBackdrop(), content = content)
}

/**
 * Nút kính hiện đại (nút tròn / viên thuốc trên đầu trang):
 * - bóng mềm ánh màu chính phía dưới (vẽ tay, không dùng elevation để khỏi làm xám lớp trong suốt);
 * - nền trắng trong suốt dạng chéo (55% → 22%) để màu nền xuyên qua;
 * - vệt sáng phản chiếu ở nửa trên;
 * - viền khúc xạ: sáng ở góc trên trái, mờ ở giữa, sáng lại nhẹ ở góc dưới phải.
 */
fun Modifier.glassButton(shape: Shape = androidx.compose.foundation.shape.CircleShape, borderWidth: Dp = 1.2.dp): Modifier = this
    .drawBehind {
        // Bóng mềm: vầng tỏa tròn dịch xuống dưới, mép mờ dần (không có cạnh cứng).
        // Nút dài (viên thuốc, thanh phân đoạn): kéo giãn vầng bóng theo chiều ngang thành elip.
        val center = Offset(size.width / 2f, size.height * 0.62f + 4.dp.toPx())
        val radius = size.height * 0.62f
        val stretch = (size.width - size.height * 0.4f).coerceAtLeast(size.height) / size.height
        scale(scaleX = stretch, scaleY = 1f, pivot = center) {
            drawCircle(
                Brush.radialGradient(
                    0f to GlassShadow, 0.55f to GlassShadow.copy(alpha = GlassShadow.alpha * 0.5f), 1f to Color.Transparent,
                    center = center, radius = radius,
                ),
                radius = radius, center = center,
            )
        }
    }
    .clip(shape)
    .background(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.22f)),
            start = Offset.Zero, end = Offset.Infinite,
        )
    )
    .drawBehind {
        // Vệt sáng phản chiếu nửa trên.
        drawOval(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0f)), endY = size.height * 0.55f),
            topLeft = Offset(size.width * 0.12f, size.height * 0.04f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.76f, size.height * 0.5f),
        )
    }
    .border(
        borderWidth,
        Brush.linearGradient(
            listOf(Color.White, Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.7f)),
            start = Offset.Zero, end = Offset.Infinite,
        ),
        shape,
    )

/** Bóng ánh màu chính (đỏ cam) rất nhẹ. */
private val GlassShadow = Color(0x2EB42F0C)

/**
 * Thanh phân đoạn kính (Văn bản cuộn / Thẻ ý chính): rãnh kính trong, ô đang chọn là viên kính
 * trắng đặc hơn có chữ màu chính; đổi lựa chọn có hiệu ứng trượt.
 */
@Composable
fun <T> GlassSegmented(
    options: List<SegmentOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
) {
    val index = options.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val pos by androidx.compose.animation.core.animateFloatAsState(index.toFloat(), label = "segment")
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .glassButton(RoundedCornerShape(height / 2))
            .padding(4.dp),
    ) {
        val itemW = maxWidth / options.size
        // Viên kính đang chọn
        Box(
            Modifier
                .offset(x = itemW * pos)
                .width(itemW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(height / 2))
                .background(Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.85f))))
                .border(1.dp, TeleColors.PrimaryBorderSoft.copy(alpha = 0.7f), RoundedCornerShape(height / 2)),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { o ->
                val on = o.value == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(height / 2))
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(o.value) }),
                    contentAlignment = Alignment.Center,
                ) {
                    // Có icon: hiện icon cạnh chữ (thanh "Bạn quay gì?", độ dài…).
                    Row(
                        Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val tint = if (on) TeleColors.PrimaryPressed else TeleColors.TextTertiary
                        o.icon?.let { Icon(it, null, tint = tint, modifier = Modifier.size(18.dp)) }
                        Text(
                            o.label, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                        )
                    }
                }
            }
        }
    }
}

/** Nút chip kính (Sửa cho dễ nói, Tách thành thẻ…). [accent] = viền và chữ màu chính. */
@Composable
fun GlassChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
    height: Dp = 42.dp,
) {
    val shape = RoundedCornerShape(height / 2)
    val color = if (accent) TeleColors.PrimaryPressed else TeleColors.TextPrimary
    Row(
        modifier
            .height(height)
            .glassButton(shape)
            .then(if (accent) Modifier.border(1.dp, TeleColors.PrimaryBorderSoft, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = color)
    }
}
