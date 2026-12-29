package com.shahaabapps.watchdog.feature.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.ui.components.AboutSection
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.ThemeSettingsSection
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.AnimationCredits
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.ui.WeekendChoice
import com.shahaabapps.watchdog.ui.shell.FamilyGroup
import com.shahaabapps.watchdog.ui.shell.FamilyRow
import com.shahaabapps.watchdog.util.MapStyle

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSecurity: () -> Unit = {},
    onOpenChangePassword: () -> Unit = {},
    onOpenDeleteAccount: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onReadGuide: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val palette by viewModel.accentPalette.collectAsStateWithLifecycle()
    val mapStyle by viewModel.mapStyle.collectAsStateWithLifecycle()
    val resetMessage by viewModel.resetMessage.collectAsStateWithLifecycle()
    val sendingReset by viewModel.sendingReset.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 6.dp),
            ) {
                // A page reached from another page: a bare arrow and a small centred title.
                IconButton(onClick = onBack) {
                    Icon(OkIcons.Back, contentDescription = str(R.string.p_back), tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    str(R.string.p_settings),
                    style = OkType.label.copy(fontSize = 18.sp),
                    fontWeight = OkWeight.Title,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                ShowMeHowButton(FeatureGuides.SETTINGS)
            }

            ThemeSettingsSection(
                mode = mode,
                palette = palette,
                onModeChange = viewModel::setThemeMode,
                onPaletteChange = viewModel::setAccentPalette,
                modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("settings.appearance"),
            )

            SettingsGroup(str(R.string.p_map), Modifier.tourTarget("settings.mapStyle")) {
                MapStyleChips(selected = mapStyle, onSelect = viewModel::setMapStyle)
            }

            SettingsGroup(str(R.string.settings_language)) { LanguageChips() }

            SettingsGroup(str(R.string.settings_text_size)) { TextSizeChips() }

            SettingsGroup(str(R.string.settings_weekend)) { WeekendChips(viewModel::weekendChanged) }

            SettingsGroup(str(R.string.p_account)) {
                if (viewModel.email != null) {
                    FamilyRow(
                        OkIcons.Shield, str(R.string.p_two_factor_authentication), str(R.string.p_protect_sign_in_with_an), onOpenSecurity,
                        Modifier.tourTarget("settings.twoFactor"),
                    )
                    FamilyRow(
                        OkIcons.Key, str(R.string.p_change_password), str(
                            R.string.p_you_know_your_current_one_and_want,
                        ), onOpenChangePassword,
                        Modifier.tourTarget("settings.password"),
                    )
                    FamilyRow(
                        OkIcons.Mail,
                        if (sendingReset) str(R.string.p_sending_reset_link) else str(R.string.p_reset_password),
                        str(R.string.p_forgot_it_well_email_a_link_to_x, viewModel.email),
                        { if (!sendingReset) confirmReset = true },
                        Modifier.tourTarget("settings.reset"),
                    )
                    FamilyRow(
                        OkIcons.Trash, str(R.string.p_delete_account), str(
                            R.string.p_remove_your_account_and_everything,
                        ), onOpenDeleteAccount,
                        danger = true,
                    )
                }
                // Asks first: one stray tap signed out straight away.
                FamilyRow(
                    OkIcons.Door, str(R.string.p_sign_out), str(R.string.p_this_phone_stops_getting_alerts), { confirmSignOut = true },
                    Modifier.tourTarget("settings.signout"),
                )
            }

            SettingsGroup(str(R.string.p_help)) {
                // The walk-through first; the chapter guide stays as the reference.
                FamilyRow(
                    OkIcons.Tour, str(R.string.p_show_me_how_it_works), str(R.string.p_every_control_on_the_real_screens), onOpenGuide,
                    Modifier.tourTarget("settings.guide"),
                )
                FamilyRow(
                    OkIcons.Book, str(R.string.p_app_guide), str(R.string.p_every_screen_explained_in_short), onReadGuide,
                    Modifier.tourTarget("settings.readGuide"),
                )
                FamilyRow(
                    OkIcons.Log, str(R.string.p_diagnostics), str(R.string.p_crash_and_bug_reports_to_help_fix), onOpenDiagnostics,
                    Modifier.tourTarget("settings.diagnostics"),
                )
            }

            AboutSection(
                appName = str(R.string.p_okiddo),
                tagline = str(R.string.p_parental_controls_for_your_family),
                modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("settings.about"),
                credits = { AnimationCredits() },
            )
        }
        // A solid strip behind the clock and icons, so rows don't scroll under them.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(AppTheme.colors.groupedBackground),
        )
    }

    if (confirmSignOut) {
        ConfirmDialog(
            title = str(R.string.p_sign_out_2),
            message = str(R.string.p_this_phone_stops_getting_alerts_2),
            confirmText = str(R.string.p_sign_out),
            onConfirm = { confirmSignOut = false; viewModel.signOut() },
            onDismiss = { confirmSignOut = false },
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = str(R.string.p_reset_password_2),
            message = str(R.string.p_well_email_a_password_reset_link, viewModel.email),
            confirmText = str(R.string.p_send_link),
            onConfirm = { confirmReset = false; viewModel.sendPasswordReset() },
            onDismiss = { confirmReset = false },
        )
    }

    WeekendMoveDialogs(viewModel)

    resetMessage?.let { message ->
        AppDialog(
            onDismiss = viewModel::clearResetMessage,
            title = str(R.string.p_password_reset),
            icon = Icons.Filled.LockReset,
            dismissText = "OK",
        ) {
            Text(
                message,
                textAlign = TextAlign.Center,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

/** One settings section: a heading over a white card, at the screen's margins. */
@Composable
private fun SettingsGroup(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = Spacing.lg).then(modifier)) {
        Text(
            title,
            style = OkType.label,
            fontWeight = OkWeight.Title,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        )
        FamilyGroup { content() }
    }
}

/** The map styles as chips in one row that scrolls, with what the chosen one does under it. */
@Composable
private fun MapStyleChips(selected: MapStyle, onSelect: (MapStyle) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        ) {
            // Chosen is navy with white words (the other way round on dark), like every other chip.
            val chosenFill = if (AppTheme.colors.dark) Color.White else CHIP_NAVY
            val chosenInk = if (AppTheme.colors.dark) CHIP_NAVY else Color.White
            MapStyle.entries.forEach { style ->
                val on = style == selected
                Text(
                    style.label,
                    style = OkType.small,
                    fontWeight = OkWeight.Label,
                    color = if (on) chosenInk else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .clip(CHIP)
                        .background(if (on) chosenFill else AppTheme.colors.card)
                        .then(if (on) Modifier else Modifier.border(1.dp, AppTheme.colors.separator, CHIP))
                        .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(style) })
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp)
                        .wrapContentHeight(),
                )
            }
        }
        Text(
            selected.description,
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 10.dp, start = 2.dp),
        )
    }
}

/** Auto (the phone's language), English or Arabic. Okiddo opens again so every page follows the choice. */
@Composable
private fun LanguageChips() {
    val context = LocalContext.current
    val current = remember { AppText.language(context) }
    val choices = listOf(AppText.AUTO to str(R.string.settings_language_auto), AppText.ENGLISH to "English", AppText.ARABIC to "العربية")
    ChoiceChips(choices, current, str(R.string.settings_language_note)) { changeLanguage(context, it) }
}

/** Normal or Large, for every text in Okiddo. */
@Composable
private fun TextSizeChips() {
    val context = LocalContext.current
    val choices = listOf(false to str(R.string.settings_text_normal), true to str(R.string.settings_text_large))
    ChoiceChips(choices, AppLook.largeText, str(R.string.settings_text_note)) { AppLook.chooseLargeText(context, it) }
}

/** Which two days are the weekend: school days are the others. [onChanged] hears the days before and after a choice. */
@Composable
private fun WeekendChips(onChanged: (oldWeekend: Set<Int>, newWeekend: Set<Int>) -> Unit) {
    val context = LocalContext.current
    val choices = listOf(
        WeekendChoice.AUTO to str(R.string.settings_language_auto),
        WeekendChoice.FRI_SAT to str(R.string.settings_weekend_fri_sat),
        WeekendChoice.SAT_SUN to str(R.string.settings_weekend_sat_sun),
    )
    val friday = IsoDays.FRIDAY in AppLook.weekendDays()
    val days = if (friday) str(R.string.settings_fri_and_sat) else str(R.string.settings_sat_and_sun)
    val note = if (AppLook.weekend == WeekendChoice.AUTO) {
        str(R.string.settings_weekend_auto_note, days) + " " + str(R.string.settings_weekend_note)
    } else {
        str(R.string.settings_weekend_note)
    }
    ChoiceChips(choices, AppLook.weekend, note) { choice ->
        val before = AppLook.weekendDays()
        AppLook.chooseWeekend(context, choice)
        // School times already saved keep their days: the parent is asked whether they should follow.
        onChanged(before, AppLook.weekendDays())
    }
}

/** One row of chips where exactly one is chosen, with a line under it saying what the choice does. */
@Composable
private fun <T> ChoiceChips(choices: List<Pair<T, String>>, current: T, note: String, onPick: (T) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        ) {
            val chosenFill = if (AppTheme.colors.dark) Color.White else CHIP_NAVY
            val chosenInk = if (AppTheme.colors.dark) CHIP_NAVY else Color.White
            choices.forEach { (tag, label) ->
                val on = tag == current
                Text(
                    label,
                    style = OkType.small,
                    fontWeight = OkWeight.Label,
                    color = if (on) chosenInk else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .clip(CHIP)
                        .background(if (on) chosenFill else AppTheme.colors.card)
                        .then(if (on) Modifier else Modifier.border(1.dp, AppTheme.colors.separator, CHIP))
                        .selectable(selected = on, role = Role.RadioButton, onClick = { if (!on) onPick(tag) })
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp)
                        .wrapContentHeight(),
                )
            }
        }
        Text(note, style = OkType.small, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 10.dp, start = 2.dp))
    }
}

/** Saves the language and opens Okiddo again, so no page is left in the old one. */
private fun changeLanguage(context: Context, tag: String) {
    AppText.setLanguage(context, tag)
    val restart = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    restart.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(restart)
    Runtime.getRuntime().exit(0)
}

private val CHIP = RoundedCornerShape(16.dp)
private val CHIP_NAVY = Color(0xFF14213D)
