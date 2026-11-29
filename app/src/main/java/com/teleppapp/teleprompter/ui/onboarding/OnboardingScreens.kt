package com.teleppapp.teleprompter.ui.onboarding

import com.teleppapp.teleprompter.BuildConfig
import java.util.Locale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.teleppapp.teleprompter.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teleppapp.teleprompter.ui.components.PrimaryButton
import com.teleppapp.teleprompter.ui.theme.TeleColors

/** Trang trên web (web/legal/build.mjs): bản tiếng Việt ở /vi/…, ngôn ngữ khác dùng bản tiếng Anh. */
private fun legalUrl(page: String) =
    "https://${BuildConfig.WEB_HOST}${if (Locale.getDefault().language == "vi") "/vi" else ""}/$page"

val TERMS_URL: String get() = legalUrl("terms")
val PRIVACY_URL: String get() = legalUrl("privacy")

/** S01 – Chào mừng (chỉ lần đầu). */
@Composable
fun OnboardingScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .background(TeleColors.Background)
            .safeDrawingPadding()
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 28.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HeroImage()
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.onb_title), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.onb_subtitle),
                style = MaterialTheme.typography.bodyMedium, color = TeleColors.TextSecondary,
            )
            Spacer(Modifier.height(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Benefit(Icons.Rounded.PictureInPicture, stringResource(R.string.onb_benefit_float))
                Benefit(Icons.Rounded.ViewAgenda, stringResource(R.string.onb_benefit_modes))
                Benefit(Icons.Rounded.AutoAwesome, stringResource(R.string.onb_benefit_ai))
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(stringResource(R.string.action_continue), onContinue)
        Spacer(Modifier.height(14.dp))
        val terms = stringResource(R.string.onb_terms)
        val privacy = stringResource(R.string.onb_privacy)
        val text = linkedText(stringResource(R.string.onb_consent, terms, privacy), terms to TERMS_URL, privacy to PRIVACY_URL)
        @Suppress("DEPRECATION")
        ClickableText(
            text,
            style = MaterialTheme.typography.labelSmall.copy(color = TeleColors.TextSecondary, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        ) { offset ->
            text.getStringAnnotations("url", offset, offset).firstOrNull()?.let {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it.item)))
            }
        }
    }
}

/** Câu đã dịch có chèn cụm link; tô màu và gắn URL theo vị trí cụm (khác nhau theo ngôn ngữ). */
private fun linkedText(full: String, vararg links: Pair<String, String>): AnnotatedString =
    buildAnnotatedString {
        append(full)
        links.forEach { (label, url) ->
            val start = full.indexOf(label)
            if (start >= 0) {
                addStyle(SpanStyle(color = TeleColors.Primary), start, start + label.length)
                addStringAnnotation("url", url, start, start + label.length)
            }
        }
    }

@Composable
private fun Benefit(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(TeleColors.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = TeleColors.Primary, modifier = Modifier.size(18.dp)) }
        Text(text, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

/** Ảnh minh họa: điện thoại trên giá đang livestream, cửa sổ chữ nổi hiện trên màn hình. */
@Composable
private fun HeroImage() {
    Image(
        painterResource(R.drawable.onboarding_hero),
        contentDescription = stringResource(R.string.onb_hero_desc),
        contentScale = ContentScale.Crop,
        // Ảnh dọc: lệch khung xuống dưới một chút để giữ trọn chiếc điện thoại.
        alignment = BiasAlignment(0f, 0.25f),
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(24.dp)),
    )
}
