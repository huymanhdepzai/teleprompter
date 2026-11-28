package com.teleppapp.teleprompter.ui.main

import com.teleppapp.teleprompter.R
import androidx.compose.ui.res.stringResource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.ui.components.IconTile
import com.teleppapp.teleprompter.ui.theme.TeleColors

enum class CreateOption { AI, WEB, BLANK, PASTE, FILE }

/** S08 – Bottom sheet chọn 1 trong 5 cách tạo kịch bản. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSheet(onDismiss: () -> Unit, onPick: (CreateOption) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = TeleColors.Surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        scrimColor = Color(0x7314161A),
        dragHandle = {
            Box(
                Modifier.padding(top = 10.dp, bottom = 16.dp).size(40.dp, 4.dp)
                    .clip(RoundedCornerShape(2.dp)).background(TeleColors.ControlBorder),
            )
        },
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.create_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.create_subtitle), fontSize = 15.sp, color = TeleColors.TextSecondary)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigOption(
                    Modifier.weight(1f), Icons.Rounded.AutoAwesome, stringResource(R.string.ai_create_title),
                    stringResource(R.string.create_ai_sub),
                    bg = TeleColors.Primary, fg = Color.White, sub = TeleColors.PrimaryTrack,
                ) { onPick(CreateOption.AI) }
                BigOption(
                    Modifier.weight(1f), Icons.Rounded.Laptop, stringResource(R.string.create_web),
                    stringResource(R.string.create_web_sub),
                    bg = TeleColors.PrimarySoft, fg = TeleColors.TextPrimary, sub = Color(0xFF3D4452), badge = stringResource(R.string.badge_new),
                ) { onPick(CreateOption.WEB) }
            }
            Spacer(Modifier.height(14.dp))
            ListOption(Icons.Rounded.Edit, stringResource(R.string.create_blank), stringResource(R.string.create_blank_sub)) { onPick(CreateOption.BLANK) }
            HorizontalDivider(color = TeleColors.Divider)
            ListOption(Icons.Rounded.ContentPaste, stringResource(R.string.optimize_paste_desc), stringResource(R.string.create_paste_sub)) { onPick(CreateOption.PASTE) }
            HorizontalDivider(color = TeleColors.Divider)
            ListOption(Icons.Rounded.UploadFile, stringResource(R.string.attach_file), stringResource(R.string.create_file_sub)) { onPick(CreateOption.FILE) }
        }
    }
}

@Composable
private fun BigOption(
    modifier: Modifier, icon: ImageVector, title: String, desc: String,
    bg: Color, fg: Color, sub: Color, badge: String? = null, onClick: () -> Unit,
) {
    Box(
        modifier
            .heightIn(min = 140.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = if (bg == TeleColors.Primary) Color.White else TeleColors.Primary, modifier = Modifier.size(26.dp))
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = fg)
            Text(desc, fontSize = 13.sp, lineHeight = 18.sp, color = sub)
        }
        if (badge != null) {
            Text(
                badge,
                modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(6.dp)).background(Color.White)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TeleColors.Primary,
            )
        }
    }
}

@Composable
private fun ListOption(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 13.sp, color = TeleColors.TextSecondary)
        }
    }
}
