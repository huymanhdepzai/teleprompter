package com.teleppapp.teleprompter.ui.settings

import com.teleppapp.teleprompter.util.res
import com.teleppapp.teleprompter.R
import android.content.res.Resources
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.teleppapp.teleprompter.BuildConfig
import com.teleppapp.teleprompter.data.model.OverlayConfig
import com.teleppapp.teleprompter.data.prefs.AppSettings
import com.teleppapp.teleprompter.data.prefs.SettingsRepository
import com.teleppapp.teleprompter.ui.components.GlassBackground
import com.teleppapp.teleprompter.ui.components.GlassSegmented
import com.teleppapp.teleprompter.ui.components.SectionHeader
import com.teleppapp.teleprompter.ui.components.glass
import com.teleppapp.teleprompter.ui.components.glassButton
import com.teleppapp.teleprompter.ui.components.SegmentOption
import com.teleppapp.teleprompter.ui.components.SwitchRow
import com.teleppapp.teleprompter.ui.onboarding.PRIVACY_URL
import com.teleppapp.teleprompter.ui.permission.BrandGuideDialog
import com.teleppapp.teleprompter.ui.theme.AppTextScale
import com.teleppapp.teleprompter.ui.theme.TeleColors
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: SettingsRepository) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setScale(s: AppTextScale) = viewModelScope.launch { repo.setTextScale(s) }
    fun setAutoDim(on: Boolean) = viewModelScope.launch { repo.setAutoDim(on) }
    fun setHaptics(on: Boolean) = viewModelScope.launch { repo.setHaptics(on) }
    fun setRememberLast(on: Boolean) = viewModelScope.launch { repo.setRememberLast(on) }
    fun setAutoRotate(on: Boolean) = viewModelScope.launch { repo.updateAllOverlays { it.copy(autoRotate = on) } }
}

private fun sizeLabel(sp: Int) = when {
    sp <= 22 -> R.string.summary_size_medium
    sp <= 30 -> R.string.summary_size_large
    else -> R.string.summary_size_xlarge
}

private fun bgLabel(a: Float) = when {
    a < 0.5f -> R.string.summary_bg_clear
    a < 0.8f -> R.string.summary_bg_medium
    else -> R.string.summary_bg_dark
}

/** "Large text · 140 words/min · dark background" theo ngôn ngữ đang dùng. */
fun overlaySummary(res: Resources, c: OverlayConfig) = res.getString(
    R.string.overlay_summary,
    res.getString(sizeLabel(c.fontSizeSp)), res.getString(R.string.setup_wpm, c.wpm), res.getString(bgLabel(c.bgAlpha)),
)

/** S09 – Cài đặt: Dễ đọc, cửa sổ nổi, quyền, trợ giúp. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOverlayDefaults: () -> Unit,
    onOverlayPermission: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var guide by remember { mutableStateOf(false) }
    // Tăng mỗi lần quay lại màn hình để đọc lại trạng thái quyền.
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }
    val overlayOk = remember(resumeTick) { Settings.canDrawOverlays(context) }
    val batteryOk = remember(resumeTick) { isIgnoringBattery(context) }
    val notifOk = remember(resumeTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val shownConfig = if (s.rememberLastOverlay) s.lastOverlay ?: s.defaultOverlay else s.defaultOverlay

    GlassBackground {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        GlassTopBar(stringResource(R.string.settings_title), onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                SectionHeader(stringResource(R.string.settings_readability), color = TeleColors.Primary)
                Group(Modifier.padding(top = 12.dp)) {
                    Text(stringResource(R.string.settings_app_text_size), fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp))
                    GlassSegmented(
                        options = listOf(
                            SegmentOption(AppTextScale.Normal, stringResource(R.string.settings_scale_normal)),
                            SegmentOption(AppTextScale.Large, stringResource(R.string.settings_scale_large)),
                            SegmentOption(AppTextScale.ExtraLarge, stringResource(R.string.settings_scale_xlarge)),
                        ),
                        selected = s.textScale,
                        onSelect = vm::setScale,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    GlassDivider(Modifier.padding(top = 10.dp))
                    NavRow(stringResource(R.string.setup_title_global), overlaySummary(res(), shownConfig), onOverlayDefaults)
                }
            }
            Column {
                SectionHeader(stringResource(R.string.overlay_channel_name), color = TeleColors.Primary)
                Group {
                    SwitchRow(stringResource(R.string.settings_autodim), stringResource(R.string.settings_autodim_sub), s.autoDim, vm::setAutoDim)
                    GlassDivider()
                    SwitchRow(stringResource(R.string.settings_haptics), stringResource(R.string.settings_haptics_sub), s.haptics, vm::setHaptics)
                    GlassDivider()
                    SwitchRow(stringResource(R.string.setup_autorotate), stringResource(R.string.setup_autorotate_hint), s.defaultOverlay.autoRotate, vm::setAutoRotate)
                    GlassDivider()
                    SwitchRow(stringResource(R.string.settings_remember_last), stringResource(R.string.settings_remember_last_sub), s.rememberLastOverlay, vm::setRememberLast)
                }
            }
            Column {
                SectionHeader(stringResource(R.string.settings_permissions), color = TeleColors.Primary)
                Group {
                    StatusRow(stringResource(R.string.perm_overlay), overlayOk, okText = stringResource(R.string.status_granted), needText = stringResource(R.string.status_grant), onClick = onOverlayPermission)
                    GlassDivider()
                    StatusRow(stringResource(R.string.perm_battery), batteryOk, okText = stringResource(R.string.status_ready), needText = stringResource(R.string.status_needs_on)) {
                        requestIgnoreBattery(context)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        GlassDivider()
                        StatusRow(stringResource(R.string.perm_notifications), notifOk, okText = stringResource(R.string.status_on), needText = stringResource(R.string.status_needs_on)) {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            )
                        }
                    }
                    GlassDivider()
                    NavRow(stringResource(R.string.settings_brand_guide), stringResource(R.string.settings_brand_guide_sub)) { guide = true }
                }
            }
            Column {
                Group {
                    NavRow(stringResource(R.string.onb_privacy), null) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))
                    }
                    GlassDivider()
                    NavRow(stringResource(R.string.settings_share), null) {
                        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
                            Intent.EXTRA_TEXT,
                            context.getString(R.string.settings_share_text, "https://play.google.com/store/apps/details?id=${context.packageName}"),
                        )
                        context.startActivity(Intent.createChooser(share, context.getString(R.string.settings_share)))
                    }
                    GlassDivider()
                    NavRow(stringResource(R.string.settings_feedback), null) {
                        context.startActivity(
                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                                .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.settings_feedback_subject, BuildConfig.VERSION_NAME))
                        )
                    }
                }
                Text(
                    stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    fontSize = 12.sp, color = TeleColors.TextSecondary, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }
    } // GlassBackground
    if (guide) BrandGuideDialog { guide = false }
}

@Composable
private fun Group(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        Modifier
            .then(modifier)
            .fillMaxWidth()
            .glass(RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) { content() }
}

/** Đường kẻ mảnh giữa các dòng trên kính (đường xám đặc sẽ bị gắt trên nền trong). */
@Composable
private fun GlassDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = 1.dp, color = TeleColors.TextPrimary.copy(alpha = 0.07f))
}

/** Thanh trên cùng: nút quay lại kính tròn + tiêu đề lớn. */
@Composable
private fun GlassTopBar(title: String, onBack: () -> Unit) {
    val backDesc = stringResource(R.string.action_back)
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .glassButton(CircleShape)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = backDesc },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = TeleColors.TextPrimary, modifier = Modifier.size(22.dp)) }
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    }
}

@Composable
private fun NavRow(title: String, sub: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, fontSize = 16.sp)
            if (sub != null) Text(sub, fontSize = 13.sp, color = TeleColors.TextSecondary)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = TeleColors.TextSecondary, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun StatusRow(title: String, ok: Boolean, okText: String, needText: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = !ok, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Box(
            Modifier.clip(CircleShape)
                .background(if (ok) TeleColors.SuccessBg else TeleColors.NoticeBg)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Text(
                if (ok) okText else needText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = if (ok) TeleColors.Success else TeleColors.NoticeIcon,
            )
        }
    }
}

private fun isIgnoringBattery(context: Context): Boolean =
    (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName)

@SuppressLint("BatteryLife")
private fun requestIgnoreBattery(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    runCatching { context.startActivity(intent) }
        .onFailure { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
}
