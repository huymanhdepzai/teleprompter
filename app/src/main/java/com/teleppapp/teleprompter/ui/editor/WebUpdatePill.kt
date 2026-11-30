package com.teleppapp.teleprompter.ui.editor

import com.teleppapp.teleprompter.ui.components.TeleNotice
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import com.teleppapp.teleprompter.R

/**
 * Báo "trình duyệt vừa sửa kịch bản": viên kính nhỏ nổi ở đáy vùng soạn, không che thanh công cụ.
 * Máy tính gõ liên tục thì vẫn chỉ một viên, biểu tượng nảy nhẹ mỗi lần có bản mới ([count] tăng).
 */
@Composable
internal fun WebUpdatePill(count: Int, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val bump = remember { Animatable(1f) }
    LaunchedEffect(count) {
        if (count > 1) {
            bump.animateTo(1.18f, spring(stiffness = Spring.StiffnessHigh))
            bump.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }
    TeleNotice(
        stringResource(R.string.editor_web_updated),
        modifier,
        icon = Icons.Rounded.Laptop,
        iconModifier = Modifier.graphicsLayer { scaleX = bump.value; scaleY = bump.value },
        actionLabel = stringResource(R.string.action_undo),
        onAction = onUndo,
    )
}
