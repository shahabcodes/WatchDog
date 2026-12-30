package com.shahaabapps.shield.feature.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.PackageInfoCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.themeName
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ThemeMode
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.DeviceAdmin
import com.shahaabapps.shield.enforcement.PinUnlockActivity
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.feature.kid.KidCard
import com.shahaabapps.shield.feature.kid.KidHues
import com.shahaabapps.shield.feature.kid.KidIconBox
import com.shahaabapps.shield.feature.kid.KidLabel
import com.shahaabapps.shield.feature.kid.KidRow
import com.shahaabapps.shield.feature.kid.kidColors
import com.shahaabapps.shield.feature.pairing.QrCodeGenerator
import com.shahaabapps.shield.ui.ThemeViewModel

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: ThemeViewModel = hiltViewModel(),
    secureCodeViewModel: SecureCodeViewModel = hiltViewModel(),
    protectionViewModel: ProtectionStatusViewModel = hiltViewModel(),
) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val qrContent by secureCodeViewModel.qrContent.collectAsStateWithLifecycle()
    val resyncBusy by secureCodeViewModel.resyncBusy.collectAsStateWithLifecycle()
    var showCode by remember { mutableStateOf(false) }
    if (showCode) {
        SecureCodePage(qrContent, onBack = { showCode = false })
        return
    }
    var showNews by remember { mutableStateOf(false) }
    if (showNews) {
        KidNewsPage(onBack = { showNews = false })
        return
    }

    // Taking the app off needs the grown-up PIN only while a parent has locked removal on this phone.
    val context = LocalContext.current
    val protection by protectionViewModel.settings.collectAsStateWithLifecycle()
    var adminActive by remember { mutableStateOf(DeviceAdmin.isActive(context)) }
    LifecycleResumeEffect(Unit) {
        adminActive = DeviceAdmin.isActive(context)
        onPauseOrDispose { }
    }
    val removalLocked = adminActive && SetupChecks.uninstallWanted(context, protection.uninstallBlocked)
    val versionName = remember { installedVersion(context) }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        // The header stays put: only the page under it scrolls.
        GuardianHeader(title = str(R.string.k_settings), onBack = onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KidLabel(str(R.string.kz_look))
                ThemeModeControl(mode = mode, onSelect = viewModel::setThemeMode)
            }
            KidCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp), spacing = 8.dp) {
                KidLabel(str(R.string.kl_language))
                LanguageControl()
                KidLabel(str(R.string.kv_text_size))
                TextSizeControl()
            }
            KidCard {
                KidRow(
                    title = str(R.string.k_secure_code),
                    sub = str(R.string.kz_secure_code_note),
                    leading = { KidIconBox(OkIcons.Code, KidHues.Blue) },
                    onClick = { showCode = true },
                )
                KidRow(
                    title = str(R.string.kz_share_keys),
                    sub = if (resyncBusy) str(R.string.k_re_sharing_your_key_with_the) else str(R.string.kz_share_keys_note),
                    leading = { KidIconBox(OkIcons.Sync, KidHues.Blue) },
                    divider = true,
                    onClick = {
                        if (!resyncBusy) {
                            secureCodeViewModel.resyncSecurity()
                            OkToasts.show(str(R.string.ks_sharing_your_keys_again))
                        }
                    },
                )
                KidRow(
                    title = str(R.string.kw3_whats_new),
                    sub = versionName?.let { str(R.string.kw3_version_x, it) },
                    leading = { KidIconBox(OkIcons.Gift, KidHues.Coral) },
                    divider = true,
                    onClick = { showNews = true },
                )
                if (removalLocked) {
                    KidRow(
                        title = str(R.string.kz_take_off),
                        sub = str(R.string.kz_needs_pin),
                        leading = { KidIconBox(OkIcons.Key, KidHues.Yellow) },
                        divider = true,
                        onClick = { context.startActivity(Intent(context, PinUnlockActivity::class.java)) },
                    )
                }
            }
            ShieldAbout()
        }
    }
}

/** The secure code on a page of its own: a parent scans it from their phone. */
@Composable
private fun SecureCodePage(content: String?, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.k_secure_code), onBack = onBack)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 6.dp),
        ) {
            Text(
                str(R.string.k_let_a_parent_scan_this),
                color = kidColors.ink,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                str(R.string.kz_secure_page_note),
                color = kidColors.muted,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center,
            )
            // The code stays black on white in both themes, so a camera can read it.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(226.dp).clip(RoundedCornerShape(34.dp)).background(Color.White).padding(22.dp),
            ) {
                if (content != null) {
                    Image(
                        bitmap = QrCodeGenerator.generate(content, sizePx = QR_PIXELS),
                        contentDescription = str(R.string.k_secure_pairing_code),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(str(R.string.k_preparing), color = QR_WAIT, fontSize = 15.sp)
                }
            }
        }
        OkButton(
            str(R.string.k_done),
            onClick = onBack,
            modifier = Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        )
    }
}

private const val QR_PIXELS = 520
private val QR_WAIT = Color(0xFF5B6780)

/** Normal or Large, for the words on Okiddo Kids' own pages. */
@Composable
private fun TextSizeControl() {
    val context = LocalContext.current
    val choices = listOf(false to str(R.string.kv_text_normal), true to str(R.string.kv_text_large))
    SegmentedChoice(choices, KidTextSize.large) { KidTextSize.choose(context, it) }
}

/** Auto / Light / Dark, as a segmented switch. */
@Composable
private fun ThemeModeControl(mode: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val choices = ThemeMode.entries.map { it to themeName(it) }
    SegmentedChoice(choices, mode, onSelect)
}

/** The installed version's name ("0.1.409"), or null if the phone will not say. */
private fun installedVersion(context: Context): String? =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()?.takeIf { it.isNotBlank() }

/**
 * The installed version and the maps credit, centred under the list. The version, with its build
 * number, is the same one Okiddo shows for this phone.
 */
@Composable
private fun ShieldAbout() {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            str(R.string.k_version_x_x, info.versionName, PackageInfoCompat.getLongVersionCode(info))
        }.getOrDefault(str(R.string.k_version))
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(version, color = kidColors.muted, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        Text(
            str(R.string.k_maps_openfreemap_openstreetmap),
            color = kidColors.muted,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
    }
}
